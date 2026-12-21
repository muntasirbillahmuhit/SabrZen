package com.example.data

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

data class Surah(
    val number: Int,
    val name: String,
    val englishName: String,
    val englishNameTranslation: String,
    val numberOfAyahs: Int,
    val revelationType: String,
    val ayahs: List<Ayah> = emptyList()
)

data class Ayah(
    val number: Int,
    val text: String,
    val numberInSurah: Int,
    val juz: Int,
    val translation: String,
    val transliteration: String? = null,
    val tafsir: String? = null,
    val bengaliTranslation: String = ""
)

enum class RecitationRepeatMode(val label: String) {
    OFF("Off"),
    REPEAT_AYAH("Repeat Ayah"),
    REPEAT_SURAH("Repeat Surah")
}

data class Reciter(
    val id: String,
    val name: String,
    val arabicName: String,
    val style: String,
    val bitrateLabel: String,
    val audioSourceType: AudioSourceType = AudioSourceType.ISLAMIC_NETWORK,
    val pathKey: String
) {
    enum class AudioSourceType {
        ISLAMIC_NETWORK,
        EVERY_AYAH
    }

    fun audioUrl(surahNumber: Int, ayahInSurah: Int, globalAyahNumber: Int): String {
        return when (audioSourceType) {
            AudioSourceType.ISLAMIC_NETWORK ->
                "https://cdn.islamic.network/quran/audio/$pathKey/$globalAyahNumber.mp3"
            AudioSourceType.EVERY_AYAH -> {
                val s = surahNumber.toString().padStart(3, '0')
                val a = ayahInSurah.toString().padStart(3, '0')
                "https://everyayah.com/data/$pathKey/$s$a.mp3"
            }
        }
    }
}

enum class SurahDownloadStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    DOWNLOADED,
    ERROR
}

data class SurahDownloadState(
    val surahNumber: Int,
    val reciterId: String,
    val status: SurahDownloadStatus = SurahDownloadStatus.NOT_DOWNLOADED,
    val downloadedAyahs: Int = 0,
    val totalAyahs: Int = 0
) {
    val progressFraction: Float
        get() = if (totalAyahs <= 0) 0f else (downloadedAyahs.toFloat() / totalAyahs.toFloat()).coerceIn(0f, 1f)
}

data class RecitationState(
    val selectedReciter: Reciter,
    val currentSurahNumber: Int? = null,
    val currentSurahName: String = "",
    val currentSurahArabicName: String = "",
    val currentSurahMeaning: String = "",
    val currentAyahInSurah: Int = 1,
    val currentGlobalAyah: Int = 1,
    val totalAyahsInSurah: Int = 0,
    val currentAyahArabicText: String = "",
    val currentAyahBengaliText: String = "",
    val currentAyahEnglishText: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: RecitationRepeatMode = RecitationRepeatMode.OFF,
    val autoPlayNextSurah: Boolean = true,
    val isCurrentOffline: Boolean = false,
    val errorMessage: String? = null
) {
    val hasActiveTrack: Boolean get() = currentSurahNumber != null

    val currentAyahProgressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val continuousSurahProgressFraction: Float
        get() {
            if (totalAyahsInSurah <= 0) return 0f
            val completedAyahs = (currentAyahInSurah - 1).coerceAtLeast(0)
            return ((completedAyahs + currentAyahProgressFraction) / totalAyahsInSurah.toFloat()).coerceIn(0f, 1f)
        }
}

data class TafsirSource(
    val id: Int,
    val name: String,
    val language: String, // "en", "bn", or "ar"
    val author: String,
    val slug: String = "",
    val provider: String = "quran_com" // "quran_com" or "alquran_cloud"
)

data class AyahTafsirState(
    val surahNumber: Int = 1,
    val ayahNumberInSurah: Int = 1,
    val selectedSource: TafsirSource = TafsirCatalog.sources.first(),
    val tafsirText: String = "",
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val isUnavailable: Boolean = false,
    val errorMessage: String? = null
)

data class TranslationEdition(
    val key: String,
    val author: String,
    val language: String,
    val languageName: String,
    val resourceId: Int? = null,
    val isBundled: Boolean = false
)

object TranslationCatalog {
    val editions: List<TranslationEdition> = listOf(
        TranslationEdition(
            key = "muhiuddin",
            author = "মুহিউদ্দীন খান",
            language = "bn",
            languageName = "Bangla",
            isBundled = true
        ),
        TranslationEdition(
            key = "taisirul",
            author = "তাইসিরুল কুরআন (তাওহীদ পাবলিকেশন)",
            language = "bn",
            languageName = "Bangla",
            resourceId = 161
        ),
        TranslationEdition(
            key = "zakaria",
            author = "ড. আবু বকর মুহাম্মাদ জাকারিয়া",
            language = "bn",
            languageName = "Bangla",
            resourceId = 213
        ),
        TranslationEdition(
            key = "sahih",
            author = "Saheeh International",
            language = "en",
            languageName = "English",
            resourceId = 20,
            isBundled = true
        ),
        TranslationEdition(
            key = "abdel_haleem",
            author = "M.A.S. Abdel Haleem (Oxford)",
            language = "en",
            languageName = "English",
            resourceId = 85
        ),
        TranslationEdition(
            key = "clear_quran",
            author = "Dr. Mustafa Khattab (The Clear Quran)",
            language = "en",
            languageName = "English",
            resourceId = 131
        ),
        TranslationEdition(
            key = "usmani",
            author = "Mufti Taqi Usmani",
            language = "en",
            languageName = "English",
            resourceId = 84
        ),
        TranslationEdition(
            key = "yusuf_ali",
            author = "Abdullah Yusuf Ali",
            language = "en",
            languageName = "English",
            resourceId = 22
        )
    )

    val supportedLanguages: Set<String> = setOf("bn", "en")

    const val defaultKey: String = "sahih"

    private val editionsByKey: Map<String, TranslationEdition> = editions.associateBy { it.key }

    private val defaultEdition: TranslationEdition = editionsByKey.getValue(defaultKey)

    val validKeys: Set<String> = editionsByKey.keys

    fun findByKey(key: String): TranslationEdition? = editionsByKey[key]

    fun resolveSingle(key: String?): TranslationEdition =
        key?.let(editionsByKey::get) ?: defaultEdition

    fun displayLabel(edition: TranslationEdition): String =
        "${edition.author} (${edition.languageName})"
}

data class AyahTranslationItem(
    val key: String,
    val author: String,
    val language: String,
    val text: String,
    val languageName: String = ""
)

data class AyahTranslationsState(
    val surahNumber: Int = 1,
    val ayahNumberInSurah: Int = 1,
    val selectedKey: String = TranslationCatalog.defaultKey,
    val items: List<AyahTranslationItem> = emptyList(),
    val isLoading: Boolean = false,
    val unavailableKeys: Set<String> = emptySet()
) {
    val activeItem: AyahTranslationItem?
        get() = items.firstOrNull { it.key == selectedKey }
}

object TafsirCatalog {
    val sources: List<TafsirSource> = listOf(
        TafsirSource(
            id = 169,
            name = "Tafsir Ibn Kathir (Abridged)",
            language = "en",
            author = "Hafiz Ibn Kathir",
            slug = "en-tafisr-ibn-kathir",
            provider = "quran_com"
        ),
        TafsirSource(
            id = 164,
            name = "তাফসীর ইবনে কাসীর (বাংলা)",
            language = "bn",
            author = "আল্লামা ইবনে কাসীর (অনুবাদ: তাওহীদ পাবলিকেশন)",
            slug = "bn-tafsir-ibn-kathir",
            provider = "quran_com"
        ),
        TafsirSource(
            id = 2001,
            name = "Tafsir Al-Jalalayn (تفسير الجلالين)",
            language = "ar",
            author = "Jalal ad-Din al-Mahalli & Jalal ad-Din as-Suyuti",
            slug = "ar.jalalayn",
            provider = "alquran_cloud"
        ),
        TafsirSource(
            id = 91,
            name = "Tafsir As-Sa'di (تيسير الكريم الرحمن)",
            language = "ar",
            author = "Shaykh Abd ar-Rahman as-Sa'di",
            slug = "ar-tafseer-al-saddi",
            provider = "quran_com"
        ),
        TafsirSource(
            id = 168,
            name = "Ma'arif al-Qur'an",
            language = "en",
            author = "Mufti Muhammad Shafi",
            slug = "en-tafsir-maarif-ul-quran",
            provider = "quran_com"
        ),
        TafsirSource(
            id = 15,
            name = "Tafsir At-Tabari (جامع البيان)",
            language = "ar",
            author = "Imam Abu Ja'far Muhammad ibn Jarir at-Tabari",
            slug = "ar-tafsir-al-tabari",
            provider = "quran_com"
        ),
        TafsirSource(
            id = 166,
            name = "তাফসীর আবু বকর জাকারিয়া",
            language = "bn",
            author = "ড. আবু বকর মুহাম্মাদ জাকারিয়া",
            slug = "bn-tafsir-abu-bakr-zakaria",
            provider = "quran_com"
        ),
        TafsirSource(
            id = 165,
            name = "তাফসীর আহসানুল বায়ান",
            language = "bn",
            author = "সালাহুদ্দীন ইউসুফ",
            slug = "bn-tafsir-ahsanul-bayaan",
            provider = "quran_com"
        ),
        TafsirSource(
            id = 16,
            name = "Tafsir Al-Muyassar (التفسير الميسر)",
            language = "ar",
            author = "King Fahd Quran Printing Complex",
            slug = "ar-tafsir-muyassar",
            provider = "quran_com"
        )
    )

    fun findById(id: Int): TafsirSource =
        sources.firstOrNull { it.id == id } ?: sources.first()
}

enum class PrayerTimeSource {
    API_LIVE,
    API_CACHED,
    LOCAL_ASTRONOMICAL
}

data class PrayerTimeData(
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String,
    val date: String,
    val hijriDate: String,
    val location: String,
    val timezone: String = "",
    val isLocationAvailable: Boolean = true,
    val imsak: String = "",
    val firstThird: String = "",
    val midnight: String = "",
    val lastThird: String = "",
    val calculationMethod: String = "",
    val isHighLatitudeAdjusted: Boolean = false,
    val source: PrayerTimeSource = PrayerTimeSource.LOCAL_ASTRONOMICAL,
    val lastSyncedAtMillis: Long? = null
)

data class PrayerScheduleDayState(
    val dayOffset: Int = 0,
    val prayerTimes: PrayerTimeData = PrayerCalculator.getPrayerTimes(UserSettings()),
    val hijriDate: HijriDateInfo = PrayerCalculator.gregorianToHijri(),
    val isLoading: Boolean = false,
    val statusNote: String? = null
)

data class NextPrayerInfo(
    val name: String,
    val time: String,
    val countdown: String,
    val progressFraction: Float = 0f
)

data class HijriDateInfo(
    val day: Int,
    val month: Int,
    val year: Int,
    val monthName: String,
    val monthNameArabic: String,
    val dayName: String,
    val formatted: String,
    val formattedShort: String,
    val isSacred: Boolean,
    val isBlessed: Boolean
)

data class Hadith(
    val id: String,
    val collection: String,
    val hadithNumber: String,
    val chapter: String,
    val arabic: String,
    val english: String,
    val grade: String,
    val narrator: String,
    val explanation: String = "",
    val bookReference: String = ""
)

data class Dua(
    val id: String,
    val title: String,
    val category: String,
    val arabic: String,
    val transliteration: String,
    val translation: String,
    val reference: String,
    val virtue: String = ""
)

data class AsmaName(
    val number: Int,
    val arabic: String,
    val transliteration: String,
    val english: String,
    val meaning: String
)

data class IslamicEvent(
    val hijriDate: String,
    val title: String,
    val description: String,
    val isHoliday: Boolean
)

enum class HighLatitudeRule(val label: String) {
    SEVENTH_OF_NIGHT("1/7 Night"),
    ANGLE_BASED("Angle-Based"),
    MIDNIGHT("Midnight")
}

enum class QuranScriptStyle(val label: String) {
    UTHMANI("Uthmani"),
    SIMPLE("Simple"),
    INDOPAK("IndoPak")
}

enum class DateFormatOption(val label: String) {
    DUAL("Dual"),
    HIJRI_FIRST("Hijri First"),
    GREGORIAN_FIRST("Gregorian First")
}

enum class LocationSource {
    AUTO_GPS,
    MANUAL
}

data class PrayerDayEntry(
    val dateKey: String,
    val dayOfMonth: Int,
    val monthShort: String,
    val completedCount: Int,
    val isToday: Boolean = false
)

data class PrayerHistorySummary(
    val days: List<PrayerDayEntry> = emptyList(),
    val perfectDays: Int = 0,
    val totalCompleted: Int = 0,
    val completionRatePercent: Int = 0,
    val longestStreak: Int = 0,
    val currentStreak: Int = 0
)

data class UserSettings(
    val userName: String = "Traveler",
    val location: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val hasCoordinates: Boolean = (latitude != 0.0 || longitude != 0.0),
    val locationSource: LocationSource = LocationSource.AUTO_GPS,
    val timezone: String = "",
    val calculationMethod: String = "Muslim World League",
    val madhab: String = "Hanafi",
    val highLatitudeRule: HighLatitudeRule = HighLatitudeRule.SEVENTH_OF_NIGHT,
    val fontSize: Int = 26,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val quranScript: QuranScriptStyle = QuranScriptStyle.UTHMANI,
    val translationLanguage: String = TranslationCatalog.displayLabel(TranslationCatalog.resolveSingle(null)),
    val showTranslation: Boolean = true,
    val showTransliteration: Boolean = true,
    val showTajweed: Boolean = true,
    val keepScreenOnReading: Boolean = true,
    val prayerAlertsEnabled: Boolean = true,
    val enabledPrayerAlerts: Set<String> = setOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"),
    val adhanAlertStyle: String = "Chime & Vibrate",
    val dailyQuranReminder: Boolean = true,
    val dailyHadithReminder: Boolean = false,
    val islamicEventAlerts: Boolean = true,
    val reminderLeadMinutes: Int = 0,
    val appLanguage: String = "English",
    val arabicLabelsEnabled: Boolean = false,
    val dateFormat: DateFormatOption = DateFormatOption.DUAL,
    val use24HourFormat: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val selectedReciterId: String = "ar.alafasy",
    val recitationRepeatMode: RecitationRepeatMode = RecitationRepeatMode.OFF,
    val autoPlayNextSurah: Boolean = true,
    val selectedTafsirSourceId: Int = 169,
    val selectedTranslationKey: String = TranslationCatalog.defaultKey,
    val selectedTranslationKeys: Set<String> = setOf(selectedTranslationKey)
)
