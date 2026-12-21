package com.example.alerts

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.PrayerCalculator
import com.example.data.PrayerTimeData
import com.example.data.UserSettings
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

data class ScheduledPrayerAlarm(
    val prayerName: String,
    val triggerAtMillis: Long,
    val isPreReminder: Boolean,
    val leadMinutes: Int,
    val prayerTimeText: String
)

object PrayerAlarmScheduler {
    val PRAYER_NAMES: List<String> = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
    val LEAD_MINUTE_OPTIONS: List<Int> = listOf(0, 5, 10, 15, 30)

    const val EXTRA_PRAYER_NAME = "extra_prayer_name"
    const val EXTRA_PRAYER_TIME_TEXT = "extra_prayer_time_text"
    const val EXTRA_IS_PRE_REMINDER = "extra_is_pre_reminder"
    const val EXTRA_LEAD_MINUTES = "extra_lead_minutes"
    const val EXTRA_TRIGGER_AT_MILLIS = "extra_trigger_at_millis"

    private const val REQUEST_CODE_BASE = 4100
    private const val REQUEST_CODE_PRE_OFFSET = 50
    private const val NOTIFICATION_ID_BASE = 2200
    private const val NOTIFICATION_ID_TEST = 2999

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun exactAlarmSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun computeUpcomingAlarms(
        settings: UserSettings,
        nowMillis: Long = System.currentTimeMillis(),
        altitudeMeters: Double = 0.0
    ): List<ScheduledPrayerAlarm> {
        if (!settings.prayerAlertsEnabled) return emptyList()
        val enabledSet = settings.enabledPrayerAlerts
        if (enabledSet.isEmpty()) return emptyList()

        val tz = if (settings.timezone.isNotBlank()) {
            TimeZone.getTimeZone(settings.timezone)
        } else {
            TimeZone.getDefault()
        }
        val today = Date(nowMillis)
        val tomorrow = Calendar.getInstance(tz).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }.time

        val todayTimes = PrayerCalculator.getPrayerTimes(settings, today, altitudeMeters)
        val tomorrowTimes = PrayerCalculator.getPrayerTimes(settings, tomorrow, altitudeMeters)
        val leadMinutes = settings.reminderLeadMinutes.coerceIn(0, 60)
        val result = ArrayList<ScheduledPrayerAlarm>(PRAYER_NAMES.size * 2)

        for (prayer in PRAYER_NAMES) {
            if (!enabledSet.contains(prayer)) continue

            val exactTrigger = nextTriggerForPrayer(
                prayerName = prayer,
                todayTimes = todayTimes,
                tomorrowTimes = tomorrowTimes,
                tz = tz,
                nowMillis = nowMillis,
                leadMinutes = 0
            )
            if (exactTrigger != null) {
                result.add(
                    ScheduledPrayerAlarm(
                        prayerName = prayer,
                        triggerAtMillis = exactTrigger.first,
                        isPreReminder = false,
                        leadMinutes = 0,
                        prayerTimeText = exactTrigger.second
                    )
                )
            }

            if (leadMinutes > 0) {
                val preTrigger = nextTriggerForPrayer(
                    prayerName = prayer,
                    todayTimes = todayTimes,
                    tomorrowTimes = tomorrowTimes,
                    tz = tz,
                    nowMillis = nowMillis,
                    leadMinutes = leadMinutes
                )
                if (preTrigger != null) {
                    result.add(
                        ScheduledPrayerAlarm(
                            prayerName = prayer,
                            triggerAtMillis = preTrigger.first,
                            isPreReminder = true,
                            leadMinutes = leadMinutes,
                            prayerTimeText = preTrigger.second
                        )
                    )
                }
            }
        }
        return result
    }

    fun rescheduleAll(
        context: Context,
        settings: UserSettings,
        nowMillis: Long = System.currentTimeMillis(),
        altitudeMeters: Double = 0.0
    ) {
        val appContext = context.applicationContext ?: context
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        PrayerAlertChannels.ensureAllChannels(appContext)

        // Clear all previously scheduled prayer & pre-reminder alarms first to prevent duplicates.
        cancelAll(appContext)

        val upcoming = computeUpcomingAlarms(settings, nowMillis, altitudeMeters)
        val useExact = canScheduleExactAlarms(appContext)

        upcoming.forEach { alarm ->
            val intent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
                action = PrayerAlarmReceiver.ACTION_PRAYER_ALARM
                putExtra(EXTRA_PRAYER_NAME, alarm.prayerName)
                putExtra(EXTRA_PRAYER_TIME_TEXT, alarm.prayerTimeText)
                putExtra(EXTRA_IS_PRE_REMINDER, alarm.isPreReminder)
                putExtra(EXTRA_LEAD_MINUTES, alarm.leadMinutes)
                putExtra(EXTRA_TRIGGER_AT_MILLIS, alarm.triggerAtMillis)
            }
            val requestCode = requestCodeFor(alarm.prayerName, alarm.isPreReminder)
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleAlarm(alarmManager, alarm.triggerAtMillis, pendingIntent, useExact)
        }
    }

    fun cancelAll(context: Context) {
        val appContext = context.applicationContext ?: context
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        PRAYER_NAMES.forEach { prayer ->
            listOf(false, true).forEach { isPre ->
                val intent = Intent(appContext, PrayerAlarmReceiver::class.java).apply {
                    action = PrayerAlarmReceiver.ACTION_PRAYER_ALARM
                }
                val pi = PendingIntent.getBroadcast(
                    appContext,
                    requestCodeFor(prayer, isPre),
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pi != null) {
                    alarmManager.cancel(pi)
                    pi.cancel()
                }
            }
        }
    }

    private fun scheduleAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
        useExact: Boolean
    ) {
        if (useExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun nextTriggerForPrayer(
        prayerName: String,
        todayTimes: PrayerTimeData,
        tomorrowTimes: PrayerTimeData,
        tz: TimeZone,
        nowMillis: Long,
        leadMinutes: Int
    ): Pair<Long, String>? {
        val todayStr = prayerTimeString(todayTimes, prayerName) ?: return null
        val todayMillis = toEpochMillis(todayStr, tz, nowMillis, dayOffset = 0)
        if (todayMillis != null) {
            val adjusted = todayMillis - leadMinutes * 60_000L
            if (adjusted > nowMillis + 1_000L) {
                return adjusted to todayStr
            }
        }

        val tomorrowStr = prayerTimeString(tomorrowTimes, prayerName) ?: todayStr
        val tomorrowMillis = toEpochMillis(tomorrowStr, tz, nowMillis, dayOffset = 1) ?: return null
        return (tomorrowMillis - leadMinutes * 60_000L) to tomorrowStr
    }

    private fun prayerTimeString(data: PrayerTimeData, name: String): String? = when (name) {
        "Fajr" -> data.fajr
        "Dhuhr" -> data.dhuhr
        "Asr" -> data.asr
        "Maghrib" -> data.maghrib
        "Isha" -> data.isha
        else -> null
    }

    private fun toEpochMillis(
        timeStr: String,
        tz: TimeZone,
        baseNowMillis: Long,
        dayOffset: Int
    ): Long? {
        val seconds = PrayerCalculator.parseTimeToSeconds(timeStr) ?: return null
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = baseNowMillis
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, seconds / 3600)
            set(Calendar.MINUTE, (seconds % 3600) / 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun requestCodeFor(prayerName: String, isPreReminder: Boolean): Int {
        val idx = PRAYER_NAMES.indexOf(prayerName).coerceAtLeast(0)
        return REQUEST_CODE_BASE + idx + if (isPreReminder) REQUEST_CODE_PRE_OFFSET else 0
    }

    fun notificationIdFor(prayerName: String, isPreReminder: Boolean): Int {
        val idx = PRAYER_NAMES.indexOf(prayerName).coerceAtLeast(0)
        return NOTIFICATION_ID_BASE + idx + if (isPreReminder) REQUEST_CODE_PRE_OFFSET else 0
    }

    fun sendTestNotification(
        context: Context,
        style: AdhanAlertStyle
    ): Boolean {
        val appContext = context.applicationContext ?: context
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        PrayerAlertChannels.ensureAllChannels(appContext)
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        val openIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID_TEST,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val priority = when (style) {
            AdhanAlertStyle.FULL_ALARM, AdhanAlertStyle.CHIME_VIBRATE -> NotificationCompat.PRIORITY_HIGH
            AdhanAlertStyle.SILENT -> NotificationCompat.PRIORITY_LOW
            else -> NotificationCompat.PRIORITY_DEFAULT
        }
        val builder = NotificationCompat.Builder(appContext, style.channelId)
            .setSmallIcon(R.drawable.ic_notification_recitation)
            .setContentTitle("SabrZen • Test Alert")
            .setContentText("Adhan style: ${style.label} — ${style.description}")
            .setPriority(priority)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(
                if (style == AdhanAlertStyle.FULL_ALARM) NotificationCompat.CATEGORY_ALARM
                else NotificationCompat.CATEGORY_REMINDER
            )
            .setContentIntent(openIntent)
            .setAutoCancel(true)
        if (!style.playSound && style.vibrationPattern == null) {
            builder.setSilent(true)
        }
        manager.notify(NOTIFICATION_ID_TEST, builder.build())
        return true
    }
}
