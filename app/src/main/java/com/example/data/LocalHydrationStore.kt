package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Device-local hydration store used exclusively when the user chooses "Skip for now"
 * on the sign-in screen. Keeps guest data fully offline without calling FirebaseAuth
 * anonymous sign-in or Firestore.
 */
class LocalHydrationStore(context: Context) : HydrationDataSource {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val profileFlow = MutableStateFlow(loadProfile())
    private val logsFlow = MutableStateFlow(loadLogs())

    override fun observeProfile(userId: String): Flow<UserProfile?> = profileFlow.asStateFlow()

    override fun observeLogs(userId: String): Flow<List<HydrationLog>> = logsFlow.asStateFlow()

    override suspend fun ensureProfileExists(
        userId: String,
        initialDisplayName: String
    ): Result<Unit> {
        val current = profileFlow.value
        if (current == null) {
            val fresh = UserProfile(
                id = GUEST_USER_ID,
                userId = GUEST_USER_ID,
                displayName = initialDisplayName.ifBlank { "Guest" }
            )
            saveProfile(fresh)
            profileFlow.value = fresh
        }
        return Result.success(Unit)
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
        val existing = profileFlow.value ?: UserProfile(id = GUEST_USER_ID, userId = GUEST_USER_ID, displayName = "Guest")
        val updated = existing.copy(
            displayName = displayName?.trim()?.ifBlank { "Guest" }?.take(80) ?: existing.displayName,
            dailyGoalMl = dailyGoalMl?.coerceIn(500, 10000)?.toLong() ?: existing.dailyGoalMl,
            unit = unit?.name ?: existing.unit,
            remindersEnabled = remindersEnabled ?: existing.remindersEnabled,
            reminderIntervalMinutes = reminderIntervalMinutes?.coerceIn(15, 360)?.toLong()
                ?: existing.reminderIntervalMinutes,
            wakeHour = wakeHour?.coerceIn(0, 23)?.toLong() ?: existing.wakeHour,
            wakeMinute = wakeMinute?.coerceIn(0, 59)?.toLong() ?: existing.wakeMinute,
            sleepHour = sleepHour?.coerceIn(0, 23)?.toLong() ?: existing.sleepHour,
            sleepMinute = sleepMinute?.coerceIn(0, 59)?.toLong() ?: existing.sleepMinute,
            skipWhenGoalMet = skipWhenGoalMet ?: existing.skipWhenGoalMet,
            quickPresetsMl = quickPresetsMl?.map { it.coerceIn(50, 2000).toLong() }?.take(6)
                ?.ifEmpty { existing.quickPresetsMl } ?: existing.quickPresetsMl,
            weightKg = weightKg?.coerceIn(25, 300)?.toLong() ?: existing.weightKg,
            weightUnit = weightUnit?.name ?: existing.weightUnit,
            activityLevel = activityLevel?.name ?: existing.activityLevel,
            weatherCondition = weatherCondition?.name ?: existing.weatherCondition,
            humidOrDryAir = humidOrDryAir ?: existing.humidOrDryAir
        )
        saveProfile(updated)
        profileFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun addLog(
        userId: String,
        amountMl: Int,
        beverageType: BeverageType,
        note: String?,
        loggedAtMillis: Long
    ): Result<HydrationLog> {
        val safeAmount = amountMl.coerceIn(10, 5000)
        val safeNote = note?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
        val safeMillis = loggedAtMillis.coerceIn(1L, 4102444800000L)
        val log = HydrationLog(
            id = "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            userId = GUEST_USER_ID,
            amountMl = safeAmount.toLong(),
            beverageType = beverageType.name,
            dateKey = dateKeyForMillis(safeMillis),
            loggedAtMillis = safeMillis,
            note = safeNote
        )
        val next = (listOf(log) + logsFlow.value)
            .sortedByDescending { it.loggedAtMillis }
            .take(200)
        saveLogs(next)
        logsFlow.value = next
        return Result.success(log)
    }

    override suspend fun deleteLog(userId: String, logId: String): Result<Unit> {
        val next = logsFlow.value.filterNot { it.id == logId }
        saveLogs(next)
        logsFlow.value = next
        return Result.success(Unit)
    }

    override suspend fun restoreLog(userId: String, log: HydrationLog): Result<Unit> {
        val restored = if (log.id.isBlank()) {
            log.copy(id = "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}")
        } else {
            log
        }
        val next = (logsFlow.value.filterNot { it.id == restored.id } + restored)
            .sortedByDescending { it.loggedAtMillis }
            .take(200)
        saveLogs(next)
        logsFlow.value = next
        return Result.success(Unit)
    }

    private fun loadProfile(): UserProfile? {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val presetsArr = obj.optJSONArray("quickPresetsMl")
            val presets = buildList {
                if (presetsArr != null) {
                    for (i in 0 until presetsArr.length()) {
                        add(presetsArr.optLong(i, 250L).coerceIn(50L, 2000L))
                    }
                }
            }.ifEmpty { listOf(150L, 250L, 350L, 500L) }

            UserProfile(
                id = GUEST_USER_ID,
                userId = GUEST_USER_ID,
                displayName = obj.optString("displayName", "Guest"),
                dailyGoalMl = obj.optLong("dailyGoalMl", 2500L).coerceIn(500L, 10000L),
                unit = obj.optString("unit", VolumeUnit.ML.name),
                remindersEnabled = obj.optBoolean("remindersEnabled", true),
                reminderIntervalMinutes = obj.optLong("reminderIntervalMinutes", 60L).coerceIn(15L, 360L),
                wakeHour = obj.optLong("wakeHour", 8L).coerceIn(0L, 23L),
                wakeMinute = obj.optLong("wakeMinute", 0L).coerceIn(0L, 59L),
                sleepHour = obj.optLong("sleepHour", 22L).coerceIn(0L, 23L),
                sleepMinute = obj.optLong("sleepMinute", 0L).coerceIn(0L, 59L),
                skipWhenGoalMet = obj.optBoolean("skipWhenGoalMet", true),
                quickPresetsMl = presets,
                weightKg = if (obj.has("weightKg") && !obj.isNull("weightKg")) obj.optLong("weightKg") else null,
                weightUnit = if (obj.has("weightUnit") && !obj.isNull("weightUnit")) obj.optString("weightUnit") else null,
                activityLevel = if (obj.has("activityLevel") && !obj.isNull("activityLevel")) obj.optString("activityLevel") else null,
                weatherCondition = if (obj.has("weatherCondition") && !obj.isNull("weatherCondition")) obj.optString("weatherCondition") else null,
                humidOrDryAir = if (obj.has("humidOrDryAir") && !obj.isNull("humidOrDryAir")) obj.optBoolean("humidOrDryAir") else null
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun saveProfile(profile: UserProfile) {
        val obj = JSONObject().apply {
            put("displayName", profile.displayName)
            put("dailyGoalMl", profile.dailyGoalMl)
            put("unit", profile.unit)
            put("remindersEnabled", profile.remindersEnabled)
            put("reminderIntervalMinutes", profile.reminderIntervalMinutes)
            put("wakeHour", profile.wakeHour)
            put("wakeMinute", profile.wakeMinute)
            put("sleepHour", profile.sleepHour)
            put("sleepMinute", profile.sleepMinute)
            put("skipWhenGoalMet", profile.skipWhenGoalMet)
            put("quickPresetsMl", JSONArray(profile.quickPresetsMl))
            profile.weightKg?.let { put("weightKg", it) }
            profile.weightUnit?.let { put("weightUnit", it) }
            profile.activityLevel?.let { put("activityLevel", it) }
            profile.weatherCondition?.let { put("weatherCondition", it) }
            profile.humidOrDryAir?.let { put("humidOrDryAir", it) }
        }
        prefs.edit().putString(KEY_PROFILE, obj.toString()).apply()
    }

    private fun loadLogs(): List<HydrationLog> {
        val raw = prefs.getString(KEY_LOGS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").ifBlank { continue }
                    val millis = obj.optLong("loggedAtMillis", 0L)
                    if (millis <= 0L) continue
                    add(
                        HydrationLog(
                            id = id,
                            userId = GUEST_USER_ID,
                            amountMl = obj.optLong("amountMl", 250L).coerceIn(10L, 5000L),
                            beverageType = obj.optString("beverageType", BeverageType.WATER.name),
                            dateKey = obj.optString("dateKey", dateKeyForMillis(millis)),
                            loggedAtMillis = millis,
                            note = obj.optString("note", "").ifBlank { null }
                        )
                    )
                }
            }.sortedByDescending { it.loggedAtMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveLogs(logs: List<HydrationLog>) {
        val arr = JSONArray()
        logs.forEach { log ->
            val obj = JSONObject().apply {
                put("id", log.id)
                put("amountMl", log.amountMl)
                put("beverageType", log.beverage.name)
                put("dateKey", log.dateKey)
                put("loggedAtMillis", log.loggedAtMillis)
                log.note?.let { put("note", it) }
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_LOGS, arr.toString()).apply()
    }

    companion object {
        const val GUEST_USER_ID = "local_guest_user"
        private const val PREFS_NAME = "dewdrop_guest_store"
        private const val KEY_PROFILE = "guest_profile_json"
        private const val KEY_LOGS = "guest_logs_json"
        private const val KEY_GUEST_MODE_ACTIVE = "guest_mode_active"

        fun isGuestModeActive(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_GUEST_MODE_ACTIVE, false)

        fun setGuestModeActive(context: Context, active: Boolean) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_GUEST_MODE_ACTIVE, active)
                .apply()
        }
    }
}
