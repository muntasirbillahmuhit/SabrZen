package com.example.data

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.util.TimeZone

class PreferencesRepository(context: Context) {
    private val appContext = context.applicationContext ?: context
    private val prefs: SharedPreferences = run {
        val current = appContext.getSharedPreferences("sabrzen_prefs", Context.MODE_PRIVATE)
        if (current.all.isEmpty()) {
            val legacy = appContext.getSharedPreferences("ayahzen_prefs", Context.MODE_PRIVATE)
            if (legacy.all.isNotEmpty()) {
                val editor = current.edit()
                legacy.all.forEach { (key, value) ->
                    when (value) {
                        is Boolean -> editor.putBoolean(key, value)
                        is Float -> editor.putFloat(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is String -> editor.putString(key, value)
                        is Set<*> -> {
                            @Suppress("UNCHECKED_CAST")
                            editor.putStringSet(key, value as Set<String>)
                        }
                    }
                }
                editor.apply()
            }
        }
        current
    }

    private inline fun <reified T : Enum<T>> readEnum(key: String, default: T): T {
        val raw = prefs.getString(key, null) ?: return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    private fun todayDateKey(): String = LocalDate.now(TimeZone.getDefault().toZoneId()).toString()

    fun loadSettings(): UserSettings {
        val themeMode = readEnum("theme_mode", ThemeMode.DARK)
        val highLatRule = readEnum("high_lat_rule", HighLatitudeRule.SEVENTH_OF_NIGHT)
        val quranScript = readEnum("quran_script", QuranScriptStyle.UTHMANI)
        val dateFormat = readEnum("date_format", DateFormatOption.DUAL)

        val locationSourceStr = prefs.getString("location_source", null)
        val locationSource = locationSourceStr?.let {
            runCatching { LocationSource.valueOf(it) }.getOrDefault(LocationSource.AUTO_GPS)
        } ?: LocationSource.AUTO_GPS

        val hasCoordinates = if (locationSourceStr != null) {
            prefs.getBoolean("has_coordinates", false)
        } else {
            false
        }

        val savedLocation = if (hasCoordinates) {
            prefs.getString("location", "") ?: ""
        } else {
            ""
        }

        val savedLat = if (hasCoordinates) {
            java.lang.Double.longBitsToDouble(
                prefs.getLong("lat_bits", java.lang.Double.doubleToRawLongBits(0.0))
            )
        } else {
            0.0
        }

        val savedLng = if (hasCoordinates) {
            java.lang.Double.longBitsToDouble(
                prefs.getLong("lng_bits", java.lang.Double.doubleToRawLongBits(0.0))
            )
        } else {
            0.0
        }

        val savedTimezone = if (locationSource == LocationSource.MANUAL && hasCoordinates) {
            prefs.getString("timezone", "") ?: ""
        } else {
            ""
        }

        val reciterId = prefs.getString("selected_reciter_id", "ar.alafasy") ?: "ar.alafasy"
        val repeatMode = readEnum("recitation_repeat_mode", RecitationRepeatMode.OFF)
        val tafsirSourceId = prefs.getInt("selected_tafsir_source_id", 169)
        val explicitTranslationKey = prefs.getString("selected_translation_key", null)
            ?.takeIf { it in TranslationCatalog.validKeys }
        val legacyLangKey = when (prefs.getString("translation_lang", null)) {
            "Bengali (Muhiuddin)" -> "muhiuddin"
            "English (Clear Quran)" -> "clear_quran"
            "English (Sahih)" -> "sahih"
            else -> null
        }
        val legacyTranslationKeys = prefs.getStringSet("selected_translation_keys", null)
            ?.filterTo(linkedSetOf()) { it in TranslationCatalog.validKeys }
        val resolvedTranslationKey = explicitTranslationKey
            ?: legacyLangKey
            ?: legacyTranslationKeys?.firstOrNull { it == TranslationCatalog.defaultKey }
            ?: legacyTranslationKeys?.let { set ->
                TranslationCatalog.editions.firstOrNull { it.key in set }?.key
            }
            ?: TranslationCatalog.defaultKey
        val resolvedEdition = TranslationCatalog.resolveSingle(resolvedTranslationKey)

        return UserSettings(
            userName = prefs.getString("user_name", "Traveler") ?: "Traveler",
            location = savedLocation,
            latitude = savedLat,
            longitude = savedLng,
            hasCoordinates = hasCoordinates,
            locationSource = locationSource,
            timezone = savedTimezone,
            calculationMethod = prefs.getString("calc_method", "Muslim World League")
                ?: "Muslim World League",
            madhab = prefs.getString("madhab", "Hanafi") ?: "Hanafi",
            highLatitudeRule = highLatRule,
            fontSize = prefs.getInt("font_size", 26),
            themeMode = themeMode,
            quranScript = quranScript,
            translationLanguage = TranslationCatalog.displayLabel(resolvedEdition),
            showTranslation = prefs.getBoolean("show_translation", true),
            showTransliteration = prefs.getBoolean("show_translit", true),
            showTajweed = prefs.getBoolean("show_tajweed", true),
            keepScreenOnReading = prefs.getBoolean("keep_screen_on", true),
            prayerAlertsEnabled = prefs.getBoolean("prayer_alerts", true),
            enabledPrayerAlerts = prefs.getStringSet("enabled_prayer_alerts", null)
                ?.filterTo(linkedSetOf()) { it in PRAYER_NAMES }
                ?: PRAYER_NAMES.toSet(),
            adhanAlertStyle = prefs.getString("adhan_style", "Chime & Vibrate") ?: "Chime & Vibrate",
            dailyQuranReminder = prefs.getBoolean("daily_quran_reminder", true),
            dailyHadithReminder = prefs.getBoolean("daily_hadith_reminder", false),
            islamicEventAlerts = prefs.getBoolean("islamic_event_alerts", true),
            reminderLeadMinutes = prefs.getInt("reminder_lead_mins", 0),
            appLanguage = prefs.getString("app_language", "English") ?: "English",
            arabicLabelsEnabled = prefs.getBoolean("arabic_labels", false),
            dateFormat = dateFormat,
            use24HourFormat = prefs.getBoolean("use_24h", false),
            onboardingCompleted = prefs.getBoolean("onboarding_done", false),
            selectedReciterId = reciterId,
            recitationRepeatMode = repeatMode,
            autoPlayNextSurah = prefs.getBoolean("auto_play_next_surah", true),
            selectedTafsirSourceId = tafsirSourceId,
            selectedTranslationKey = resolvedEdition.key,
            selectedTranslationKeys = setOf(resolvedEdition.key)
        )
    }

    fun saveSettings(settings: UserSettings) {
        val resolvedEdition = TranslationCatalog.resolveSingle(settings.selectedTranslationKey)
        prefs.edit()
            .putString("user_name", settings.userName)
            .putString("location", settings.location)
            .putLong("lat_bits", java.lang.Double.doubleToRawLongBits(settings.latitude))
            .putLong("lng_bits", java.lang.Double.doubleToRawLongBits(settings.longitude))
            .putBoolean("has_coordinates", settings.hasCoordinates)
            .putString("location_source", settings.locationSource.name)
            .putString("timezone", settings.timezone)
            .putString("calc_method", settings.calculationMethod)
            .putString("madhab", settings.madhab)
            .putString("high_lat_rule", settings.highLatitudeRule.name)
            .putInt("font_size", settings.fontSize)
            .putString("theme_mode", settings.themeMode.name)
            .putString("quran_script", settings.quranScript.name)
            .putString("translation_lang", TranslationCatalog.displayLabel(resolvedEdition))
            .putBoolean("show_translation", settings.showTranslation)
            .putBoolean("show_translit", settings.showTransliteration)
            .putBoolean("show_tajweed", settings.showTajweed)
            .putBoolean("keep_screen_on", settings.keepScreenOnReading)
            .putBoolean("prayer_alerts", settings.prayerAlertsEnabled)
            .putStringSet("enabled_prayer_alerts", HashSet(settings.enabledPrayerAlerts.filter { it in PRAYER_NAMES }))
            .putString("adhan_style", settings.adhanAlertStyle)
            .putBoolean("daily_quran_reminder", settings.dailyQuranReminder)
            .putBoolean("daily_hadith_reminder", settings.dailyHadithReminder)
            .putBoolean("islamic_event_alerts", settings.islamicEventAlerts)
            .putInt("reminder_lead_mins", settings.reminderLeadMinutes)
            .putString("app_language", settings.appLanguage)
            .putBoolean("arabic_labels", settings.arabicLabelsEnabled)
            .putString("date_format", settings.dateFormat.name)
            .putBoolean("use_24h", settings.use24HourFormat)
            .putBoolean("onboarding_done", settings.onboardingCompleted)
            .putString("selected_reciter_id", settings.selectedReciterId)
            .putString("recitation_repeat_mode", settings.recitationRepeatMode.name)
            .putBoolean("auto_play_next_surah", settings.autoPlayNextSurah)
            .putInt("selected_tafsir_source_id", settings.selectedTafsirSourceId)
            .putString("selected_translation_key", resolvedEdition.key)
            .putStringSet("selected_translation_keys", hashSetOf(resolvedEdition.key))
            .apply()
    }

    fun clearAllData() {
        prefs.edit().clear().apply()
    }

    fun loadPrayerTrackerForToday(): Map<String, Boolean> {
        val todayKey = todayDateKey()
        val savedDay = prefs.getString("tracker_date", "")
        if (savedDay != todayKey) {
            return PRAYER_NAMES.associateWith { false }
        }
        return PRAYER_NAMES.associateWith { prayer ->
            prefs.getBoolean("tracker_$prayer", false)
        }
    }

    fun savePrayerTracker(
        checked: Map<String, Boolean>,
        streak: Int,
        streakDate: String? = null
    ) {
        val today = LocalDate.now(TimeZone.getDefault().toZoneId())
        val todayKey = today.toString()
        val todayCount = PRAYER_NAMES.count { checked[it] == true }
        val updatedHistory = loadPrayerHistoryMap(today).toMutableMap()
        updatedHistory[todayKey] = todayCount
        val encodedHistory = encodePrayerHistoryMap(updatedHistory, today)

        val editor = prefs.edit()
            .putString("tracker_date", todayKey)
            .putInt("tracker_streak", streak)
            .putString("prayer_history_v1", encodedHistory)
        if (streakDate != null) {
            editor.putString("tracker_streak_date", streakDate)
        }
        checked.forEach { (prayer, value) ->
            editor.putBoolean("tracker_$prayer", value)
        }
        editor.apply()
    }

    fun loadPrayerHistorySummary(
        todayChecked: Map<String, Boolean>? = null
    ): PrayerHistorySummary {
        val today = LocalDate.now(TimeZone.getDefault().toZoneId())
        val historyMap = loadPrayerHistoryMap(today).toMutableMap()
        if (todayChecked != null) {
            historyMap[today.toString()] = PRAYER_NAMES.count { todayChecked[it] == true }
        }
        return buildPrayerHistorySummary(historyMap, today)
    }

    private fun loadPrayerHistoryMap(today: LocalDate): Map<String, Int> {
        val raw = prefs.getString("prayer_history_v1", null).orEmpty()
        val cutoff = today.minusDays(HISTORY_WINDOW_DAYS.toLong() - 1L)
        val result = linkedMapOf<String, Int>()
        if (raw.isNotBlank()) {
            raw.split(',').forEach { token ->
                val parts = token.split(':')
                if (parts.size != 2) return@forEach
                val dateKey = parts[0].trim()
                val count = parts[1].trim().toIntOrNull()?.coerceIn(0, 5) ?: return@forEach
                val parsedDate = runCatching { LocalDate.parse(dateKey) }.getOrNull() ?: return@forEach
                if (!parsedDate.isBefore(cutoff) && !parsedDate.isAfter(today)) {
                    result[dateKey] = count
                }
            }
        }
        return result
    }

    private fun encodePrayerHistoryMap(map: Map<String, Int>, today: LocalDate): String {
        val cutoff = today.minusDays(HISTORY_WINDOW_DAYS.toLong() - 1L)
        return map.entries
            .mapNotNull { (key, count) ->
                val parsed = runCatching { LocalDate.parse(key) }.getOrNull() ?: return@mapNotNull null
                if (parsed.isBefore(cutoff) || parsed.isAfter(today)) null
                else key to count.coerceIn(0, 5)
            }
            .sortedBy { it.first }
            .joinToString(",") { "${it.first}:${it.second}" }
    }

    private fun buildPrayerHistorySummary(
        historyMap: Map<String, Int>,
        today: LocalDate
    ): PrayerHistorySummary {
        val days = ArrayList<PrayerDayEntry>(HISTORY_WINDOW_DAYS)
        var perfectDays = 0
        var totalCompleted = 0
        var longestStreak = 0
        var runningStreak = 0

        for (offset in (HISTORY_WINDOW_DAYS - 1) downTo 0) {
            val date = today.minusDays(offset.toLong())
            val key = date.toString()
            val count = (historyMap[key] ?: 0).coerceIn(0, 5)
            val isToday = offset == 0
            if (count == 5) {
                perfectDays++
                runningStreak++
                if (runningStreak > longestStreak) longestStreak = runningStreak
            } else {
                runningStreak = 0
            }
            totalCompleted += count
            days.add(
                PrayerDayEntry(
                    dateKey = key,
                    dayOfMonth = date.dayOfMonth,
                    monthShort = date.month.name.take(3),
                    completedCount = count,
                    isToday = isToday
                )
            )
        }

        // Current streak counts consecutive 5/5 days ending today, or ending yesterday if today is still in progress.
        var currentStreak = 0
        val startIndex = if (days.lastOrNull()?.completedCount == 5) days.lastIndex else days.lastIndex - 1
        for (idx in startIndex downTo 0) {
            if (days[idx].completedCount == 5) currentStreak++ else break
        }
        val maxPossible = HISTORY_WINDOW_DAYS * 5
        val rate = if (maxPossible > 0) ((totalCompleted * 100f) / maxPossible).toInt() else 0

        return PrayerHistorySummary(
            days = days,
            perfectDays = perfectDays,
            totalCompleted = totalCompleted,
            completionRatePercent = rate,
            longestStreak = longestStreak,
            currentStreak = currentStreak
        )
    }

    fun loadStreak(): Int = prefs.getInt("tracker_streak", 1)

    fun loadStreakDate(): String = prefs.getString("tracker_streak_date", "") ?: ""

    fun loadTasbeehCount(): Int = prefs.getInt("tasbeeh_count", 0)
    fun loadTasbeehTarget(): Int = prefs.getInt("tasbeeh_target", 33)
    fun loadTasbeehPhraseIndex(): Int = prefs.getInt("tasbeeh_phrase", 0)
    fun loadTasbeehLifetime(): Int = prefs.getInt("tasbeeh_lifetime", 0)

    fun saveTasbeeh(count: Int, target: Int, phraseIndex: Int, lifetime: Int) {
        prefs.edit()
            .putInt("tasbeeh_count", count)
            .putInt("tasbeeh_target", target)
            .putInt("tasbeeh_phrase", phraseIndex)
            .putInt("tasbeeh_lifetime", lifetime)
            .apply()
    }

    fun loadBookmarks(): Set<String> =
        prefs.getStringSet("quran_bookmarks", emptySet())?.toSet() ?: emptySet()

    fun saveBookmarks(bookmarks: Set<String>) {
        prefs.edit().putStringSet("quran_bookmarks", HashSet(bookmarks)).apply()
    }

    fun savePlaybackBookmark(
        surahNumber: Int,
        ayahInSurah: Int,
        reciterId: String,
        positionMs: Long
    ) {
        if (surahNumber !in 1..114) return
        prefs.edit()
            .putInt("playback_surah", surahNumber)
            .putInt("playback_ayah", ayahInSurah.coerceAtLeast(1))
            .putString("playback_reciter", reciterId)
            .putLong("playback_position_ms", positionMs.coerceAtLeast(0L))
            .apply()
    }

    fun loadPlaybackBookmark(): PlaybackBookmark? {
        val surah = prefs.getInt("playback_surah", 0)
        if (surah !in 1..114) return null
        val ayah = prefs.getInt("playback_ayah", 1).coerceAtLeast(1)
        val reciter = prefs.getString("playback_reciter", null)
            ?.takeIf { it.isNotBlank() }
            ?: prefs.getString("selected_reciter_id", "ar.alafasy")
            ?: "ar.alafasy"
        val positionMs = prefs.getLong("playback_position_ms", 0L).coerceAtLeast(0L)
        return PlaybackBookmark(
            surahNumber = surah,
            ayahInSurah = ayah,
            reciterId = reciter,
            positionMs = positionMs
        )
    }

    fun clearPlaybackBookmark() {
        prefs.edit()
            .remove("playback_surah")
            .remove("playback_ayah")
            .remove("playback_reciter")
            .remove("playback_position_ms")
            .apply()
    }

    fun saveRecitationRepeatMode(mode: RecitationRepeatMode) {
        prefs.edit().putString("recitation_repeat_mode", mode.name).apply()
    }

    companion object {
        private val PRAYER_NAMES = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
        private const val HISTORY_WINDOW_DAYS = 30
    }
}

data class PlaybackBookmark(
    val surahNumber: Int,
    val ayahInSurah: Int,
    val reciterId: String,
    val positionMs: Long
)
