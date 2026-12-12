package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class HydrationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : HydrationDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    override fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeLogs(userId: String): Flow<List<HydrationLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid/logs"
        emitAll(
            db.collection("users").document(uid).collection("logs")
                .orderBy("loggedAtMillis", Query.Direction.DESCENDING)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HydrationLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureProfileExists(userId: String, initialDisplayName: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = initialDisplayName.trim().ifBlank { "Hydrator" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "dailyGoalMl" to 2500L,
                    "unit" to VolumeUnit.ML.name,
                    "remindersEnabled" to true,
                    "reminderIntervalMinutes" to 60L,
                    "wakeHour" to 8L,
                    "wakeMinute" to 0L,
                    "sleepHour" to 22L,
                    "sleepMinute" to 0L,
                    "skipWhenGoalMet" to true,
                    "quickPresetsMl" to listOf(150L, 250L, 350L, 500L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(
        userId: String,
        displayName: String?,
        dailyGoalMl: Int?,
        unit: VolumeUnit?,
        remindersEnabled: Boolean?,
        reminderIntervalMinutes: Int?,
        wakeHour: Int?,
        wakeMinute: Int?,
        sleepHour: Int?,
        sleepMinute: Int?,
        skipWhenGoalMet: Boolean?,
        quickPresetsMl: List<Int>?,
        weightKg: Int?,
        weightUnit: WeightUnit?,
        activityLevel: ActivityLevel?,
        weatherCondition: WeatherCondition?,
        humidOrDryAir: Boolean?
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val rawUpdates = mutableMapOf<String, Any?>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.let {
                val safe = it.trim().ifBlank { "Hydrator" }.take(80)
                rawUpdates["displayName"] = safe
            }
            dailyGoalMl?.let {
                rawUpdates["dailyGoalMl"] = it.coerceIn(500, 10000).toLong()
            }
            unit?.let {
                rawUpdates["unit"] = it.name
            }
            remindersEnabled?.let {
                rawUpdates["remindersEnabled"] = it
            }
            reminderIntervalMinutes?.let {
                rawUpdates["reminderIntervalMinutes"] = it.coerceIn(15, 360).toLong()
            }
            wakeHour?.let {
                rawUpdates["wakeHour"] = it.coerceIn(0, 23).toLong()
            }
            wakeMinute?.let {
                rawUpdates["wakeMinute"] = it.coerceIn(0, 59).toLong()
            }
            sleepHour?.let {
                rawUpdates["sleepHour"] = it.coerceIn(0, 23).toLong()
            }
            sleepMinute?.let {
                rawUpdates["sleepMinute"] = it.coerceIn(0, 59).toLong()
            }
            skipWhenGoalMet?.let {
                rawUpdates["skipWhenGoalMet"] = it
            }
            quickPresetsMl?.let { list ->
                val bounded = list.map { it.coerceIn(50, 2000).toLong() }.take(6)
                if (bounded.isNotEmpty()) {
                    rawUpdates["quickPresetsMl"] = bounded
                }
            }
            weightKg?.let {
                rawUpdates["weightKg"] = it.coerceIn(25, 300).toLong()
            }
            weightUnit?.let {
                rawUpdates["weightUnit"] = it.name
            }
            activityLevel?.let {
                rawUpdates["activityLevel"] = it.name
            }
            weatherCondition?.let {
                rawUpdates["weatherCondition"] = it.name
            }
            humidOrDryAir?.let {
                rawUpdates["humidOrDryAir"] = it
            }

            @Suppress("UNCHECKED_CAST")
            val filtered = rawUpdates.filterValues { it != null } as Map<String, Any>
            db.collection("users").document(uid).update(filtered).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addLog(
        userId: String,
        amountMl: Int,
        beverageType: BeverageType,
        note: String?,
        loggedAtMillis: Long
    ): Result<HydrationLog> {
        var docPath = "users/$userId/logs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeAmount = amountMl.coerceIn(10, 5000)
            val safeNote = note?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
            val safeMillis = loggedAtMillis.coerceIn(1L, 4102444800000L)
            val dateKey = dateKeyForMillis(safeMillis)
            val docRef = db.collection("users").document(uid).collection("logs").document()
            docPath = docRef.path

            val rawPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "amountMl" to safeAmount.toLong(),
                "beverageType" to beverageType.name,
                "dateKey" to dateKey,
                "loggedAtMillis" to safeMillis,
                "note" to safeNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()

            Result.success(
                HydrationLog(
                    id = docRef.id,
                    userId = uid,
                    amountMl = safeAmount.toLong(),
                    beverageType = beverageType.name,
                    dateKey = dateKey,
                    loggedAtMillis = safeMillis,
                    note = safeNote
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteLog(userId: String, logId: String): Result<Unit> {
        val docPath = "users/$userId/logs/$logId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(logId.isNotBlank()) { "Log ID must not be blank for delete." }
            db.collection("users").document(uid).collection("logs").document(logId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun restoreLog(userId: String, log: HydrationLog): Result<Unit> {
        val targetId = log.id.takeIf { it.isNotBlank() }
        var docPath = if (targetId != null) "users/$userId/logs/$targetId" else "users/$userId/logs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user restore." }
            val collection = db.collection("users").document(uid).collection("logs")
            val docRef = if (targetId != null) collection.document(targetId) else collection.document()
            docPath = docRef.path

            val safeNote = log.note?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
            val rawPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "amountMl" to log.amountMl.coerceIn(10L, 5000L),
                "beverageType" to log.beverage.name,
                "dateKey" to log.dateKey,
                "loggedAtMillis" to log.loggedAtMillis.coerceIn(1L, 4102444800000L),
                "note" to safeNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
