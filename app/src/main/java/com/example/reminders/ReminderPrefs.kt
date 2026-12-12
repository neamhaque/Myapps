package com.example.reminders

import android.content.Context
import com.example.data.UserProfile
import com.example.data.todayDateKey

data class LocalReminderSettings(
    val enabled: Boolean = true,
    val intervalMinutes: Int = 60,
    val wakeHour: Int = 8,
    val wakeMinute: Int = 0,
    val sleepHour: Int = 22,
    val sleepMinute: Int = 0,
    val skipWhenGoalMet: Boolean = true,
    val dailyGoalMl: Int = 2500,
    val todayTotalMl: Int = 0,
    val cachedDateKey: String = todayDateKey(),
    val nextTriggerMillis: Long = 0L
)

object ReminderPrefs {
    private const val PREFS_NAME = "dewdrop_reminder_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_INTERVAL = "interval_minutes"
    private const val KEY_WAKE_HOUR = "wake_hour"
    private const val KEY_WAKE_MINUTE = "wake_minute"
    private const val KEY_SLEEP_HOUR = "sleep_hour"
    private const val KEY_SLEEP_MINUTE = "sleep_minute"
    private const val KEY_SKIP_GOAL = "skip_goal"
    private const val KEY_DAILY_GOAL = "daily_goal_ml"
    private const val KEY_TODAY_TOTAL = "today_total_ml"
    private const val KEY_DATE_KEY = "date_key"
    private const val KEY_NEXT_TRIGGER = "next_trigger_millis"

    fun saveFromProfile(context: Context, profile: UserProfile, todayTotalMl: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ENABLED, profile.remindersEnabled)
            .putInt(KEY_INTERVAL, profile.reminderIntervalMinutes.toInt().coerceIn(15, 360))
            .putInt(KEY_WAKE_HOUR, profile.wakeHour.toInt().coerceIn(0, 23))
            .putInt(KEY_WAKE_MINUTE, profile.wakeMinute.toInt().coerceIn(0, 59))
            .putInt(KEY_SLEEP_HOUR, profile.sleepHour.toInt().coerceIn(0, 23))
            .putInt(KEY_SLEEP_MINUTE, profile.sleepMinute.toInt().coerceIn(0, 59))
            .putBoolean(KEY_SKIP_GOAL, profile.skipWhenGoalMet)
            .putInt(KEY_DAILY_GOAL, profile.dailyGoalMl.toInt().coerceIn(500, 10000))
            .putInt(KEY_TODAY_TOTAL, todayTotalMl.coerceAtLeast(0))
            .putString(KEY_DATE_KEY, todayDateKey())
            .apply()
    }

    fun saveNextTrigger(context: Context, triggerMillis: Long) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_NEXT_TRIGGER, triggerMillis).apply()
    }

    fun clearAll(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    fun load(context: Context): LocalReminderSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedDate = prefs.getString(KEY_DATE_KEY, todayDateKey()) ?: todayDateKey()
        val currentTotal = if (savedDate == todayDateKey()) {
            prefs.getInt(KEY_TODAY_TOTAL, 0)
        } else {
            0
        }
        return LocalReminderSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            intervalMinutes = prefs.getInt(KEY_INTERVAL, 60),
            wakeHour = prefs.getInt(KEY_WAKE_HOUR, 8),
            wakeMinute = prefs.getInt(KEY_WAKE_MINUTE, 0),
            sleepHour = prefs.getInt(KEY_SLEEP_HOUR, 22),
            sleepMinute = prefs.getInt(KEY_SLEEP_MINUTE, 0),
            skipWhenGoalMet = prefs.getBoolean(KEY_SKIP_GOAL, true),
            dailyGoalMl = prefs.getInt(KEY_DAILY_GOAL, 2500),
            todayTotalMl = currentTotal,
            cachedDateKey = todayDateKey(),
            nextTriggerMillis = prefs.getLong(KEY_NEXT_TRIGGER, 0L)
        )
    }
}
