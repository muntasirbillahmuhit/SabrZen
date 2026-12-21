package com.example.alerts

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.PreferencesRepository

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext ?: context
        val repo = PreferencesRepository(appContext)
        val settings = repo.loadSettings()

        if (action == ACTION_MARK_PRAYED) {
            val prayerName = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_NAME) ?: return
            val checked = repo.loadPrayerTrackerForToday().toMutableMap()
            checked[prayerName] = true
            repo.savePrayerTracker(checked, repo.loadStreak())
            val notifId = PrayerAlarmScheduler.notificationIdFor(prayerName, isPreReminder = false)
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.cancel(notifId)
            return
        }

        if (action != ACTION_PRAYER_ALARM) return
        val prayerName = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_NAME) ?: return
        val timeText = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_TIME_TEXT).orEmpty()
        val isPreReminder = intent.getBooleanExtra(PrayerAlarmScheduler.EXTRA_IS_PRE_REMINDER, false)
        val leadMinutes = intent.getIntExtra(PrayerAlarmScheduler.EXTRA_LEAD_MINUTES, 0)

        // Always reschedule upcoming prayer alarms so daily reminders continue seamlessly.
        PrayerAlarmScheduler.rescheduleAll(appContext, settings)

        if (!settings.prayerAlertsEnabled) return
        if (!settings.enabledPrayerAlerts.contains(prayerName)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        PrayerAlertChannels.ensureAllChannels(appContext)
        val style = AdhanAlertStyle.fromStoredValue(settings.adhanAlertStyle)
        val notifId = PrayerAlarmScheduler.notificationIdFor(prayerName, isPreReminder)
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val openIntent = PendingIntent.getActivity(
            appContext,
            notifId,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val locationSuffix = if (settings.location.isNotBlank()) " • ${settings.location}" else ""
        val title = if (isPreReminder && leadMinutes > 0) {
            "$prayerName in $leadMinutes min"
        } else {
            "SabrZen • $prayerName"
        }
        val body = if (isPreReminder && leadMinutes > 0) {
            "Upcoming at $timeText$locationSuffix"
        } else {
            "Time for $prayerName at $timeText$locationSuffix"
        }

        val priority = when {
            isPreReminder && style == AdhanAlertStyle.FULL_ALARM -> NotificationCompat.PRIORITY_DEFAULT
            style == AdhanAlertStyle.FULL_ALARM || style == AdhanAlertStyle.CHIME_VIBRATE ->
                NotificationCompat.PRIORITY_HIGH
            style == AdhanAlertStyle.SILENT -> NotificationCompat.PRIORITY_LOW
            else -> NotificationCompat.PRIORITY_DEFAULT
        }

        val builder = NotificationCompat.Builder(appContext, style.channelId)
            .setSmallIcon(R.drawable.ic_notification_recitation)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(priority)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(
                if (style == AdhanAlertStyle.FULL_ALARM && !isPreReminder) NotificationCompat.CATEGORY_ALARM
                else NotificationCompat.CATEGORY_REMINDER
            )
            .setContentIntent(openIntent)
            .setAutoCancel(true)

        if (!style.playSound && style.vibrationPattern == null) {
            builder.setSilent(true)
        }

        if (!isPreReminder) {
            val markIntent = PendingIntent.getBroadcast(
                appContext,
                notifId + 500,
                Intent(appContext, PrayerAlarmReceiver::class.java).apply {
                    this.action = ACTION_MARK_PRAYED
                    putExtra(PrayerAlarmScheduler.EXTRA_PRAYER_NAME, prayerName)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Mark Prayed", markIntent)
        }

        manager.notify(notifId, builder.build())
    }

    companion object {
        const val ACTION_PRAYER_ALARM = "com.example.sabrzen.ACTION_PRAYER_ALARM"
        const val ACTION_MARK_PRAYED = "com.example.sabrzen.ACTION_MARK_PRAYED"
    }
}
