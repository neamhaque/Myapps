package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class HydrationReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ReminderScheduler.ACTION_SNOOZE_REMINDER -> {
                ReminderScheduler.dismissNotification(context)
                ReminderScheduler.snoozeMinutes(context, 15)
            }

            ReminderScheduler.ACTION_SHOW_REMINDER, null -> {
                val settings = ReminderPrefs.load(context)
                if (!settings.enabled) return

                val goalReached = settings.skipWhenGoalMet && settings.todayTotalMl >= settings.dailyGoalMl
                if (!goalReached) {
                    ReminderScheduler.showReminderNotification(context, isTest = false)
                }
                ReminderScheduler.scheduleNextFromSettings(context, settings)
            }
        }
    }
}
