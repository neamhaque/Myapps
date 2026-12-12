package com.example.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.UserProfile
import java.util.Calendar

object ReminderScheduler {
    const val CHANNEL_ID = "dewdrop_hydration_reminders"
    const val ACTION_SHOW_REMINDER = "com.example.action.SHOW_HYDRATION_REMINDER"
    const val ACTION_SNOOZE_REMINDER = "com.example.action.SNOOZE_HYDRATION_REMINDER"
    const val EXTRA_QUICK_LOG_ML = "extra_quick_log_ml"
    private const val REQUEST_CODE_ALARM = 1001
    private const val REQUEST_CODE_OPEN = 1002
    private const val REQUEST_CODE_LOG_250 = 1003
    private const val REQUEST_CODE_SNOOZE = 1004
    private const val NOTIFICATION_ID = 4201

    private val REMINDER_MESSAGES = listOf(
        "Time for a calm sip of water to stay refreshed.",
        "A quick glass of water keeps your focus crisp.",
        "Gentle check-in: hydrate and stretch your shoulders.",
        "Take a breath and have a few sips of water.",
        "Keep your Dewdrop streak glowing with a glass now."
    )

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun syncAndSchedule(context: Context, profile: UserProfile, todayTotalMl: Int): Long {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        ReminderPrefs.saveFromProfile(appContext, profile, todayTotalMl)
        val settings = ReminderPrefs.load(appContext)
        return if (settings.enabled) {
            scheduleNextFromSettings(appContext, settings)
        } else {
            cancel(appContext)
            0L
        }
    }

    fun scheduleNextFromSettings(context: Context, settings: LocalReminderSettings): Long {
        val appContext = context.applicationContext
        if (!settings.enabled) {
            cancel(appContext)
            return 0L
        }
        val triggerAt = computeNextTriggerMillis(
            nowMillis = System.currentTimeMillis(),
            intervalMinutes = settings.intervalMinutes,
            wakeHour = settings.wakeHour,
            wakeMinute = settings.wakeMinute,
            sleepHour = settings.sleepHour,
            sleepMinute = settings.sleepMinute,
            skipRemainingToday = settings.skipWhenGoalMet && settings.todayTotalMl >= settings.dailyGoalMl
        )
        scheduleAlarmAt(appContext, triggerAt)
        return triggerAt
    }

    fun snoozeMinutes(context: Context, minutes: Int = 15): Long {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        scheduleAlarmAt(appContext, triggerAt)
        return triggerAt
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(alarmPendingIntent(appContext))
        ReminderPrefs.saveNextTrigger(appContext, 0L)
    }

    private fun scheduleAlarmAt(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = alarmPendingIntent(context)
        alarmManager.cancel(pendingIntent)
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
        ReminderPrefs.saveNextTrigger(context, triggerAtMillis)
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, HydrationReminderReceiver::class.java).apply {
            action = ACTION_SHOW_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun dismissNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun showReminderNotification(context: Context, isTest: Boolean = false) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        if (!hasNotificationPermission(appContext)) return

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            appContext,
            REQUEST_CODE_OPEN,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val log250Intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_QUICK_LOG_ML, 250)
        }
        val log250Pending = PendingIntent.getActivity(
            appContext,
            REQUEST_CODE_LOG_250,
            log250Intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(appContext, HydrationReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE_REMINDER
        }
        val snoozePending = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_SNOOZE,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = if (isTest) {
            "This is how your Dewdrop reminders will gently nudge you to drink water."
        } else {
            REMINDER_MESSAGES[(System.currentTimeMillis() / 60_000L).toInt().mod(REMINDER_MESSAGES.size)]
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_dewdrop)
            .setContentTitle(if (isTest) "Dewdrop reminder preview" else "Time to drink water")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(
                R.drawable.ic_stat_dewdrop,
                appContext.getString(R.string.notification_action_log_250),
                log250Pending
            )
            .addAction(
                0,
                appContext.getString(R.string.notification_action_snooze),
                snoozePending
            )
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked between check and notify
        }
    }

    fun computeNextTriggerMillis(
        nowMillis: Long,
        intervalMinutes: Int,
        wakeHour: Int,
        wakeMinute: Int,
        sleepHour: Int,
        sleepMinute: Int,
        skipRemainingToday: Boolean = false
    ): Long {
        val safeInterval = intervalMinutes.coerceIn(15, 360)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val wakeTotal = wakeHour * 60 + wakeMinute
        val sleepTotal = sleepHour * 60 + sleepMinute

        if (skipRemainingToday) {
            return Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, wakeHour.coerceIn(0, 23))
                set(Calendar.MINUTE, wakeMinute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val effectiveSleep = if (sleepTotal > wakeTotal) sleepTotal else 23 * 60 + 59

        // If before wake time today, trigger at wake time
        if (nowMinutes < wakeTotal) {
            return Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, wakeHour.coerceIn(0, 23))
                set(Calendar.MINUTE, wakeMinute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        // Next slot aligned from wakeTotal
        val elapsedSinceWake = nowMinutes - wakeTotal
        val nextOffset = ((elapsedSinceWake / safeInterval) + 1) * safeInterval
        val nextMinutes = wakeTotal + nextOffset

        return if (nextMinutes <= effectiveSleep) {
            Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, (nextMinutes / 60).coerceIn(0, 23))
                set(Calendar.MINUTE, (nextMinutes % 60).coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        } else {
            // Next morning at wake time
            Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, wakeHour.coerceIn(0, 23))
                set(Calendar.MINUTE, wakeMinute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
    }

    fun computeUpcomingSlotsToday(
        profile: UserProfile,
        nowMillis: Long = System.currentTimeMillis(),
        maxSlots: Int = 6
    ): List<Pair<Int, Int>> {
        val wakeTotal = profile.wakeHour.toInt() * 60 + profile.wakeMinute.toInt()
        val sleepTotal = profile.sleepHour.toInt() * 60 + profile.sleepMinute.toInt()
        val effectiveSleep = if (sleepTotal > wakeTotal) sleepTotal else 23 * 60 + 59
        val interval = profile.reminderIntervalMinutes.toInt().coerceIn(15, 360)

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val slots = mutableListOf<Pair<Int, Int>>()
        var current = wakeTotal
        while (current <= effectiveSleep && slots.size < maxSlots) {
            if (current > nowMinutes) {
                slots.add((current / 60) to (current % 60))
            }
            current += interval
        }
        return slots
    }
}
