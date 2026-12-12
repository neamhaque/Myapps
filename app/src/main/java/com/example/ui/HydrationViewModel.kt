package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityLevel
import com.example.data.BeverageType
import com.example.data.DaySummary
import com.example.data.HydrationDataSource
import com.example.data.HydrationLog
import com.example.data.UserProfile
import com.example.data.VolumeUnit
import com.example.data.WeatherCondition
import com.example.data.WeightUnit
import com.example.data.dateKeyForMillis
import com.example.data.formatVolume
import com.example.data.todayDateKey
import com.example.reminders.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppDestination(val route: String) {
    TODAY("today"),
    HISTORY("history"),
    REMINDERS("reminders")
}

data class HydrationDashboardData(
    val profile: UserProfile,
    val allLogs: List<HydrationLog>,
    val todayLogs: List<HydrationLog>,
    val todayTotalMl: Int,
    val dailyGoalMl: Int,
    val progress: Float,
    val streakDays: Int,
    val weeklySummaries: List<DaySummary>,
    val weeklyAverageMl: Int,
    val bestDayMl: Int,
    val weeklyGoalsMet: Int,
    val upcomingSlotsToday: List<Pair<Int, Int>>,
    val nextReminderMillis: Long
)

sealed interface HydrationEvent {
    data class DrinkAdded(val formattedAmount: String, val log: HydrationLog) : HydrationEvent
    data class DrinkDeleted(val log: HydrationLog) : HydrationEvent
    data class Message(val text: String) : HydrationEvent
}

class HydrationViewModel(
    private val repository: HydrationDataSource,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val onSyncReminders: (UserProfile, Int) -> Long
) : ViewModel() {

    private val _events = MutableSharedFlow<HydrationEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HydrationEvent> = _events.asSharedFlow()

    private val _nextReminderOverride = MutableStateFlow<Long?>(null)
    val nextReminderOverride: StateFlow<Long?> = _nextReminderOverride.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(todayDateKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val profileStream = repository.observeProfile(currentUserId)
    private val logsStream = repository.observeLogs(currentUserId)

    val uiState: StateFlow<UiState<HydrationDashboardData>> = combine(
        profileStream,
        logsStream,
        _nextReminderOverride
    ) { profileOrNull, logs, snoozeOverride ->
        val profile = profileOrNull ?: UserProfile(
            userId = currentUserId,
            displayName = initialDisplayName.ifBlank { "Hydrator" }
        )
        val todayKey = todayDateKey()
        val todayLogs = logs.filter { it.dateKey == todayKey }
            .sortedByDescending { it.loggedAtMillis }
        val todayTotalMl = todayLogs.sumOf { it.amountMl.toInt() }
        val dailyGoalMl = profile.dailyGoalMl.toInt().coerceIn(500, 10000)
        val progress = (todayTotalMl.toFloat() / dailyGoalMl.toFloat()).coerceIn(0f, 1.5f)

        val scheduledNext = onSyncReminders(profile, todayTotalMl)
        val effectiveNext = if (snoozeOverride != null && snoozeOverride > System.currentTimeMillis()) {
            snoozeOverride
        } else {
            scheduledNext
        }

        val summaries = buildWeeklySummaries(logs, dailyGoalMl)
        val weeklyAvg = if (summaries.isNotEmpty()) summaries.sumOf { it.totalMl } / summaries.size else 0
        val bestDay = summaries.maxOfOrNull { it.totalMl } ?: 0
        val goalsMet = summaries.count { it.goalMet }
        val streak = computeStreakDays(logs, dailyGoalMl)
        val upcoming = ReminderScheduler.computeUpcomingSlotsToday(profile)

        UiState.Success(
            HydrationDashboardData(
                profile = profile,
                allLogs = logs.sortedByDescending { it.loggedAtMillis },
                todayLogs = todayLogs,
                todayTotalMl = todayTotalMl,
                dailyGoalMl = dailyGoalMl,
                progress = progress,
                streakDays = streak,
                weeklySummaries = summaries,
                weeklyAverageMl = weeklyAvg,
                bestDayMl = bestDay,
                weeklyGoalsMet = goalsMet,
                upcomingSlotsToday = upcoming,
                nextReminderMillis = effectiveNext
            )
        ) as UiState<HydrationDashboardData>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing hydration data", rootError)
            emit(UiState.Error(rootError.message ?: "Unable to load your hydration data."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(currentUserId, initialDisplayName)
        }
    }

    fun selectHistoryDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun clearSnoozeOverride() {
        _nextReminderOverride.value = null
    }

    fun notifySnoozedUntil(triggerMillis: Long) {
        _nextReminderOverride.value = triggerMillis
        _events.tryEmit(HydrationEvent.Message("Reminder snoozed for 15 minutes"))
    }

    fun addDrink(
        amountMl: Int,
        beverageType: BeverageType = BeverageType.WATER,
        note: String? = null,
        unit: VolumeUnit = VolumeUnit.ML
    ) {
        viewModelScope.launch {
            val result = repository.addLog(
                userId = currentUserId,
                amountMl = amountMl,
                beverageType = beverageType,
                note = note
            )
            result.onSuccess { created ->
                _events.emit(
                    HydrationEvent.DrinkAdded(
                        formattedAmount = formatVolume(created.amountMl.toInt(), unit),
                        log = created
                    )
                )
            }.onFailure { err ->
                _events.emit(HydrationEvent.Message(err.localizedMessage ?: "Couldn't save drink."))
            }
        }
    }

    fun deleteDrink(log: HydrationLog) {
        viewModelScope.launch {
            val result = repository.deleteLog(currentUserId, log.id)
            result.onSuccess {
                _events.emit(HydrationEvent.DrinkDeleted(log))
            }.onFailure { err ->
                _events.emit(HydrationEvent.Message(err.localizedMessage ?: "Couldn't remove drink."))
            }
        }
    }

    fun restoreDrink(log: HydrationLog) {
        viewModelScope.launch {
            repository.restoreLog(currentUserId, log).onFailure { err ->
                _events.emit(HydrationEvent.Message(err.localizedMessage ?: "Couldn't undo removal."))
            }
        }
    }

    fun updatePreferences(
        dailyGoalMl: Int? = null,
        unit: VolumeUnit? = null,
        remindersEnabled: Boolean? = null,
        reminderIntervalMinutes: Int? = null,
        wakeHour: Int? = null,
        wakeMinute: Int? = null,
        sleepHour: Int? = null,
        sleepMinute: Int? = null,
        skipWhenGoalMet: Boolean? = null,
        quickPresetsMl: List<Int>? = null,
        weightKg: Int? = null,
        weightUnit: WeightUnit? = null,
        activityLevel: ActivityLevel? = null,
        weatherCondition: WeatherCondition? = null,
        humidOrDryAir: Boolean? = null,
        confirmationMessage: String? = null
    ) {
        viewModelScope.launch {
            _nextReminderOverride.value = null
            repository.updateProfile(
                userId = currentUserId,
                dailyGoalMl = dailyGoalMl,
                unit = unit,
                remindersEnabled = remindersEnabled,
                reminderIntervalMinutes = reminderIntervalMinutes,
                wakeHour = wakeHour,
                wakeMinute = wakeMinute,
                sleepHour = sleepHour,
                sleepMinute = sleepMinute,
                skipWhenGoalMet = skipWhenGoalMet,
                quickPresetsMl = quickPresetsMl,
                weightKg = weightKg,
                weightUnit = weightUnit,
                activityLevel = activityLevel,
                weatherCondition = weatherCondition,
                humidOrDryAir = humidOrDryAir
            ).onSuccess {
                confirmationMessage?.let { _events.emit(HydrationEvent.Message(it)) }
            }.onFailure { err ->
                _events.emit(HydrationEvent.Message(err.localizedMessage ?: "Couldn't update settings."))
            }
        }
    }

    private fun buildWeeklySummaries(logs: List<HydrationLog>, dailyGoalMl: Int): List<DaySummary> {
        val grouped = logs.groupBy { it.dateKey }
        val dayLabelFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val dayNumFmt = SimpleDateFormat("d", Locale.getDefault())
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)

        return (0..6).map { offset ->
            val key = dateKeyForMillis(cal.timeInMillis)
            val entries = grouped[key].orEmpty()
            val total = entries.sumOf { it.amountMl.toInt() }
            val summary = DaySummary(
                dateKey = key,
                shortDayLabel = dayLabelFmt.format(cal.time).take(3),
                dayNumberLabel = dayNumFmt.format(cal.time),
                totalMl = total,
                logCount = entries.size,
                goalMet = total >= dailyGoalMl
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
            summary
        }
    }

    private fun computeStreakDays(logs: List<HydrationLog>, dailyGoalMl: Int): Int {
        val totalsByDate = logs.groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.amountMl.toInt() } }
        val cal = Calendar.getInstance()
        val todayKey = dateKeyForMillis(cal.timeInMillis)
        var streak = 0
        if ((totalsByDate[todayKey] ?: 0) >= dailyGoalMl) {
            streak = 1
        }
        cal.add(Calendar.DAY_OF_YEAR, -1)
        while (streak < 365) {
            val key = dateKeyForMillis(cal.timeInMillis)
            if ((totalsByDate[key] ?: 0) >= dailyGoalMl) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    private companion object {
        const val TAG = "HydrationVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
