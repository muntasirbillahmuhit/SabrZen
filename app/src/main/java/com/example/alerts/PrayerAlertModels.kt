package com.example.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.example.R

enum class AdhanAlertStyle(
    val key: String,
    val label: String,
    val description: String,
    val channelId: String,
    val importance: Int,
    val useAlarmStream: Boolean,
    val playSound: Boolean,
    val vibrationPattern: LongArray?
) {
    FULL_ALARM(
        key = "full_alarm",
        label = "Full Alarm",
        description = "Alarm tone, strong vibration, heads-up alert",
        channelId = "sabrzen_adhan_alarm_v1",
        importance = NotificationManager.IMPORTANCE_HIGH,
        useAlarmStream = true,
        playSound = true,
        vibrationPattern = longArrayOf(0L, 450L, 220L, 450L, 220L, 650L)
    ),
    CHIME_VIBRATE(
        key = "chime_vibrate",
        label = "Chime & Vibrate",
        description = "Clear chime with crisp vibration",
        channelId = "sabrzen_adhan_chime_v1",
        importance = NotificationManager.IMPORTANCE_HIGH,
        useAlarmStream = false,
        playSound = true,
        vibrationPattern = longArrayOf(0L, 240L, 140L, 240L)
    ),
    GENTLE_BELL(
        key = "gentle_bell",
        label = "Gentle Reminder",
        description = "Soft tone with brief pulse",
        channelId = "sabrzen_adhan_gentle_v1",
        importance = NotificationManager.IMPORTANCE_DEFAULT,
        useAlarmStream = false,
        playSound = true,
        vibrationPattern = longArrayOf(0L, 120L)
    ),
    VIBRATE_ONLY(
        key = "vibrate_only",
        label = "Vibrate Only",
        description = "No sound, discreet vibration pattern",
        channelId = "sabrzen_adhan_vibrate_v1",
        importance = NotificationManager.IMPORTANCE_DEFAULT,
        useAlarmStream = false,
        playSound = false,
        vibrationPattern = longArrayOf(0L, 200L, 120L, 200L, 120L, 200L)
    ),
    SILENT(
        key = "silent",
        label = "Silent",
        description = "Quiet banner without sound or vibration",
        channelId = "sabrzen_adhan_silent_v1",
        importance = NotificationManager.IMPORTANCE_LOW,
        useAlarmStream = false,
        playSound = false,
        vibrationPattern = null
    );

    companion object {
        fun fromStoredValue(raw: String?): AdhanAlertStyle {
            val normalized = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.key.equals(normalized, ignoreCase = true) ||
                    it.label.equals(normalized, ignoreCase = true) ||
                    it.name.equals(normalized, ignoreCase = true)
            } ?: CHIME_VIBRATE
        }
    }
}

object PrayerAlertChannels {
    fun ensureAllChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val baseDesc = context.getString(R.string.notification_channel_prayer_desc)

        val alarmSound = runCatching {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }.getOrNull()
        val notificationSound = runCatching {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }.getOrNull()

        AdhanAlertStyle.entries.forEach { style ->
            if (manager.getNotificationChannel(style.channelId) != null) return@forEach
            val channel = NotificationChannel(
                style.channelId,
                "Prayer Alerts • ${style.label}",
                style.importance
            ).apply {
                description = "$baseDesc (${style.description})"
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                setShowBadge(true)
                if (style.useAlarmStream) {
                    setBypassDnd(false)
                }
                if (style.playSound) {
                    val soundUri = if (style.useAlarmStream) alarmSound else notificationSound
                    val audioAttrs = AudioAttributes.Builder()
                        .setUsage(
                            if (style.useAlarmStream) AudioAttributes.USAGE_ALARM
                            else AudioAttributes.USAGE_NOTIFICATION
                        )
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    setSound(soundUri, audioAttrs)
                } else {
                    setSound(null, null)
                }
                if (style.vibrationPattern != null) {
                    enableVibration(true)
                    vibrationPattern = style.vibrationPattern
                } else {
                    enableVibration(false)
                }
            }
            manager.createNotificationChannel(channel)
        }
    }
}
