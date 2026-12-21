package com.example.data

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationListener
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.QuranAudioDownloader
import com.example.audio.QuranPlaybackManager
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SabrZenUiState(
    val settings: UserSettings = UserSettings(),
    val currentTimeText: String = "00:00",
    val currentSecondsText: String = "00",
    val currentPeriodText: String = "AM",
    val gregorianDateText: String = "",
    val hijriDate: HijriDateInfo = PrayerCalculator.gregorianToHijri(),
    val prayerTimes: PrayerTimeData = PrayerCalculator.getPrayerTimes(UserSettings()),
    val nextPrayer: NextPrayerInfo = NextPrayerInfo("Fajr", "05:00 AM", "00:00:00", 0.5f),
    val currentPrayerName: String = "",
    val isSyncingPrayerTimes: Boolean = false,
    val prayerSyncStatusNote: String? = null,
    val prayerChecked: Map<String, Boolean> = mapOf(
        "Fajr" to false,
        "Dhuhr" to false,
        "Asr" to false,
        "Maghrib" to false,
        "Isha" to false
    ),
    val streakDays: Int = 1,
    val tasbeehCount: Int = 0,
    val tasbeehTarget: Int = 33,
    val tasbeehPhraseIndex: Int = 0,
    val tasbeehLifetime: Int = 0,
    val bookmarkedAyahKeys: Set<String> = emptySet(),
    val lastPlayedBookmark: PlaybackBookmark? = null,
    val prayerHistory: PrayerHistorySummary = PrayerHistorySummary(),
    val qiblaBearing: Double = 0.0,
    val kaabaDistanceKm: Int = 0,
    val altitudeMeters: Double = 0.0,
    val isLocating: Boolean = false,
    val locationError: String? = null
) {
    val completedPrayersCount: Int get() = prayerChecked.values.count { it }
    val prayerProgressFraction: Float get() = completedPrayersCount / 5f
}

class SabrZenViewModel(application: Application) : AndroidViewModel(application) {
    private data class PrayerDayCacheKey(
        val dateKey: String,
        val settings: UserSettings,
        val altitudeMeters: Double,
        val cacheVersion: Int
    )

    private val repo = PreferencesRepository(application)
    private val prayerTimesRepo = PrayerTimesRepository(application)
    private val quranRepo = QuranRepository(application)
    private val tafsirRepo = TafsirRepository()
    private val prayerCacheLock = Any()
    private var prayerCacheVersion: Int = 0
    private var cachedTodayEntry: Pair<PrayerDayCacheKey, Pair<PrayerTimeData, HijriDateInfo>>? = null
    private var cachedTomorrowEntry: Pair<PrayerDayCacheKey, String>? = null
    private var lastStreakDate: String = repo.loadStreakDate()
    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<SabrZenUiState> = _uiState.asStateFlow()

    private val _scheduleDayState = MutableStateFlow(
        PrayerScheduleDayState(
            dayOffset = 0,
            prayerTimes = _uiState.value.prayerTimes,
            hijriDate = _uiState.value.hijriDate
        )
    )
    val scheduleDayState: StateFlow<PrayerScheduleDayState> = _scheduleDayState.asStateFlow()

    private val _surahs = MutableStateFlow(IslamicData.sampleSurahs)
    val surahs: StateFlow<List<Surah>> = _surahs.asStateFlow()

    private val downloader = QuranAudioDownloader(application, viewModelScope)
    val downloadStates: StateFlow<Map<Int, SurahDownloadState>> = downloader.downloadStates

    internal val playbackManager = QuranPlaybackManager(
        context = application,
        scope = viewModelScope,
        downloader = downloader,
        initialReciter = ReciterCatalog.findById(_uiState.value.settings.selectedReciterId),
        initialRepeatMode = _uiState.value.settings.recitationRepeatMode,
        initialAutoPlayNextSurah = _uiState.value.settings.autoPlayNextSurah,
        initialTranslationKey = _uiState.value.settings.selectedTranslationKey,
        onRepeatModeChangedFromPlayer = { mode ->
            if (_uiState.value.settings.recitationRepeatMode != mode) {
                repo.saveRecitationRepeatMode(mode)
                _uiState.update { state ->
                    state.copy(settings = state.settings.copy(recitationRepeatMode = mode))
                }
            }
        }
    )
    val recitationState: StateFlow<RecitationState> = playbackManager.recitationState
    val recitationMetaState: StateFlow<RecitationState> = playbackManager.recitationState
        .map { it.copy(positionMs = 0L, durationMs = 0L) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = playbackManager.recitationState.value.copy(positionMs = 0L, durationMs = 0L)
        )
    val reciters: List<Reciter> = ReciterCatalog.reciters

    private val _tafsirState = MutableStateFlow(
        AyahTafsirState(
            selectedSource = TafsirCatalog.findById(_uiState.value.settings.selectedTafsirSourceId)
        )
    )
    val tafsirState: StateFlow<AyahTafsirState> = _tafsirState.asStateFlow()

    private val _multiAyahTafsirMap = MutableStateFlow<Map<String, AyahTafsirState>>(emptyMap())
    val multiAyahTafsirMap: StateFlow<Map<String, AyahTafsirState>> = _multiAyahTafsirMap.asStateFlow()

    private val _translationsState = MutableStateFlow(
        AyahTranslationsState(
            selectedKey = _uiState.value.settings.selectedTranslationKey
        )
    )
    val translationsState: StateFlow<AyahTranslationsState> = _translationsState.asStateFlow()

    val tafsirSources: List<TafsirSource> = TafsirCatalog.sources
    val translationEditions: List<TranslationEdition> = TranslationCatalog.editions

    private var lastNotifiedKey: String? = null
    private var locationListener: LocationListener? = null
    private var timeChangeReceiver: BroadcastReceiver? = null
    private var currentAyahTranslationsJob: Job? = null
    private var readingTafsirJob: Job? = null
    private var readingTafsirKey: String? = null
    private var playSurahJob: Job? = null
    private var prayerSyncJob: Job? = null
    private var scheduleDayJob: Job? = null
    private var lastSyncedSignature: String? = null
    private var lastTickerDateKey: String = ""
    private var catalogLoadDeferred: Deferred<List<Surah>>? = null
    private val inFlightTranslitSurahs = mutableSetOf<Int>()

    init {
        playbackManager.updateCatalog(_surahs.value)
        playbackManager.reattachActiveSessionIfRunning()
        viewModelScope.launch(Dispatchers.IO) {
            ensureNotificationChannel(application)
        }
        registerSystemTimeReceiver(application)
        refreshLocationIfPermitted()
        registerLocationUpdatesIfPermitted()
        syncPrayerTimes(force = false)
        startClockTicker()
        loadFullQuranCatalog()
        observeRecitationAyahForTranslations()
    }

    private fun observeRecitationAyahForTranslations() {
        viewModelScope.launch {
            var lastSurah: Int? = null
            var lastAyah: Int = -1
            var lastReciterId: String = ""
            recitationState.collect { state ->
                val surah = state.currentSurahNumber
                val ayah = state.currentAyahInSurah
                val reciterId = state.selectedReciter.id
                if (surah != null && (surah != lastSurah || ayah != lastAyah || reciterId != lastReciterId)) {
                    val ayahChanged = surah != lastSurah || ayah != lastAyah
                    lastSurah = surah
                    lastAyah = ayah
                    lastReciterId = reciterId
                    if (ayahChanged) {
                        loadTranslationsForCurrentAyah(surah, ayah)
                    }
                    val bookmark = PlaybackBookmark(
                        surahNumber = surah,
                        ayahInSurah = ayah.coerceAtLeast(1),
                        reciterId = reciterId,
                        positionMs = state.positionMs.coerceAtLeast(0L)
                    )
                    repo.savePlaybackBookmark(
                        surahNumber = bookmark.surahNumber,
                        ayahInSurah = bookmark.ayahInSurah,
                        reciterId = bookmark.reciterId,
                        positionMs = bookmark.positionMs
                    )
                    _uiState.update { current ->
                        if (current.lastPlayedBookmark == bookmark) current
                        else current.copy(lastPlayedBookmark = bookmark)
                    }
                }
            }
        }
    }

    private fun cachedTafsirState(
        surahNumber: Int,
        ayahInSurah: Int,
        source: TafsirSource
    ): AyahTafsirState? {
        val cached = tafsirRepo.getCachedTafsir(surahNumber, ayahInSurah, source)
        if (cached != null) {
            return AyahTafsirState(
                surahNumber = surahNumber,
                ayahNumberInSurah = ayahInSurah,
                selectedSource = source,
                tafsirText = cached,
                isLoading = false,
                isOffline = false,
                isUnavailable = false
            )
        }
        if (tafsirRepo.isTafsirMarkedUnavailable(surahNumber, ayahInSurah, source)) {
            return AyahTafsirState(
                surahNumber = surahNumber,
                ayahNumberInSurah = ayahInSurah,
                selectedSource = source,
                tafsirText = "",
                isLoading = false,
                isOffline = false,
                isUnavailable = true
            )
        }
        return null
    }

    fun selectTafsirSource(sourceId: Int) {
        val newSource = TafsirCatalog.findById(sourceId)

        // Remember user's preferred Tafsir source (used exclusively by the Quran reading view)
        val updatedSettings = _uiState.value.settings.copy(selectedTafsirSourceId = sourceId)
        updateSettings(updatedSettings)

        // Cancel in-flight reading tafsir loads and clear previous scholar entry so explanations are never mixed
        readingTafsirJob?.cancel()
        readingTafsirKey = null
        _multiAyahTafsirMap.value = emptyMap()
        _tafsirState.update {
            it.copy(
                selectedSource = newSource,
                tafsirText = "",
                isLoading = false,
                isUnavailable = false,
                errorMessage = null
            )
        }
    }

    fun loadAyahTafsirForReading(surahNumber: Int, ayahInSurah: Int) {
        val currentSource = _tafsirState.value.selectedSource
        val key = "$surahNumber:$ayahInSurah"
        val existing = _multiAyahTafsirMap.value[key]
        if (existing != null &&
            existing.selectedSource.id == currentSource.id &&
            ((existing.isLoading && readingTafsirJob?.isActive == true) ||
                existing.tafsirText.isNotBlank() ||
                existing.isUnavailable)
        ) {
            return
        }

        readingTafsirJob?.cancel()
        readingTafsirKey = key

        val cached = cachedTafsirState(surahNumber, ayahInSurah, currentSource)
        if (cached != null) {
            _multiAyahTafsirMap.value = mapOf(key to cached)
            return
        }

        // Keep only the single currently opened reading Ayah in view state
        _multiAyahTafsirMap.value = mapOf(
            key to AyahTafsirState(
                surahNumber = surahNumber,
                ayahNumberInSurah = ayahInSurah,
                selectedSource = currentSource,
                isLoading = true
            )
        )

        readingTafsirJob = viewModelScope.launch {
            val result = tafsirRepo.getTafsir(surahNumber, ayahInSurah, currentSource)
            if (_tafsirState.value.selectedSource.id == currentSource.id &&
                readingTafsirKey == key
            ) {
                _multiAyahTafsirMap.value = mapOf(key to result)
            }
        }
    }

    fun selectTranslationEdition(key: String) {
        val edition = TranslationCatalog.findByKey(key) ?: return
        if (_uiState.value.settings.selectedTranslationKey == edition.key) return
        updateSettings(
            _uiState.value.settings.copy(
                selectedTranslationKey = edition.key,
                selectedTranslationKeys = setOf(edition.key),
                translationLanguage = TranslationCatalog.displayLabel(edition)
            )
        )
    }

    fun loadTranslationsForCurrentAyah(surahNumber: Int, ayahInSurah: Int) {
        val selectedEdition = TranslationCatalog.resolveSingle(_uiState.value.settings.selectedTranslationKey)
        val singleEditionList = listOf(selectedEdition)
        val bundledAyah = findAyah(surahNumber, ayahInSurah)

        // Seed instantaneously with the bundled or already-cached single translation
        val instantItems = tafsirRepo.getBundledAndCachedTranslations(
            surahNumber = surahNumber,
            ayahInSurah = ayahInSurah,
            bundledAyah = bundledAyah,
            selectedEditions = singleEditionList
        ).filter { it.key == selectedEdition.key }.take(1)
        val isMissing = instantItems.isEmpty()

        currentAyahTranslationsJob?.cancel()
        _translationsState.value = AyahTranslationsState(
            surahNumber = surahNumber,
            ayahNumberInSurah = ayahInSurah,
            selectedKey = selectedEdition.key,
            items = instantItems,
            isLoading = isMissing,
            unavailableKeys = emptySet()
        )

        if (!isMissing) return

        currentAyahTranslationsJob = viewModelScope.launch {
            val (fetchedItems, unavailableKeys) = tafsirRepo.getTranslations(
                surahNumber = surahNumber,
                ayahInSurah = ayahInSurah,
                bundledAyah = bundledAyah,
                selectedEditions = singleEditionList
            )
            val activeState = recitationState.value
            val latestKey = TranslationCatalog.resolveSingle(
                _uiState.value.settings.selectedTranslationKey
            ).key
            if (activeState.currentSurahNumber == surahNumber &&
                activeState.currentAyahInSurah == ayahInSurah &&
                latestKey == selectedEdition.key
            ) {
                _translationsState.value = AyahTranslationsState(
                    surahNumber = surahNumber,
                    ayahNumberInSurah = ayahInSurah,
                    selectedKey = selectedEdition.key,
                    items = fetchedItems.filter { it.key == selectedEdition.key }.take(1),
                    isLoading = false,
                    unavailableKeys = unavailableKeys.filterTo(linkedSetOf()) { it == selectedEdition.key }
                )
            }
        }
    }

    private fun findAyah(surahNumber: Int, ayahInSurah: Int): Ayah? {
        val surah = _surahs.value.firstOrNull { it.number == surahNumber }
            ?: IslamicData.sampleSurahs.firstOrNull { it.number == surahNumber }
        return surah?.ayahs?.firstOrNull { it.numberInSurah == ayahInSurah }
    }

    private fun ensureFullCatalogDeferred(): Deferred<List<Surah>> {
        val existing = catalogLoadDeferred
        if (existing != null) return existing
        val created = viewModelScope.async {
            val loaded = quranRepo.loadAllSurahs()
            _surahs.value = loaded
            playbackManager.updateCatalog(loaded)
            downloader.refreshStatesForReciter(_uiState.value.settings.selectedReciterId, loaded)
            val active = recitationState.value
            if (active.currentSurahNumber != null) {
                loadTranslationsForCurrentAyah(active.currentSurahNumber, active.currentAyahInSurah)
            }
            loaded
        }
        catalogLoadDeferred = created
        return created
    }

    private fun loadFullQuranCatalog() {
        viewModelScope.launch {
            delay(180L)
            ensureFullCatalogDeferred()
        }
    }

    fun playSurah(surahNumber: Int, startAyahInSurah: Int = 1) {
        playSurahJob?.cancel()
        val hasSurahAlready = _surahs.value.any { it.number == surahNumber }
        if (hasSurahAlready) {
            playbackManager.playSurah(surahNumber, startAyahInSurah)
            if (_surahs.value.size < 114) {
                ensureFullCatalogDeferred()
            }
        } else {
            playSurahJob = viewModelScope.launch {
                ensureFullCatalogDeferred().await()
                playbackManager.playSurah(surahNumber, startAyahInSurah)
            }
        }
    }

    fun resumeLastPlayed() {
        val bookmark = _uiState.value.lastPlayedBookmark ?: repo.loadPlaybackBookmark() ?: return
        playSurah(bookmark.surahNumber, bookmark.ayahInSurah)
    }

    fun toggleRecitationPlayPause() = playbackManager.togglePlayPause()

    fun stopRecitation() {
        playSurahJob?.cancel()
        playbackManager.stop()
    }

    fun skipNextAyahOrSurah() = playbackManager.skipNext()

    fun skipPreviousAyahOrSurah() = playbackManager.skipPrevious()

    fun skipNextSurah() {
        val current = recitationState.value.currentSurahNumber ?: return
        val maxSurah = _surahs.value.lastOrNull()?.number?.coerceAtLeast(114) ?: 114
        if (current >= maxSurah) return
        val nextSurah = current + 1
        if (_surahs.value.any { it.number == nextSurah }) {
            playbackManager.skipNextSurah()
        } else {
            playSurah(nextSurah, startAyahInSurah = 1)
        }
    }

    fun skipPreviousSurah() {
        val current = recitationState.value.currentSurahNumber ?: return
        if (current <= 1) return
        val prevSurah = current - 1
        if (_surahs.value.any { it.number == prevSurah }) {
            playbackManager.skipPreviousSurah()
        } else {
            playSurah(prevSurah, startAyahInSurah = 1)
        }
    }

    fun selectRecitationAyah(ayahInSurah: Int) = playbackManager.selectAyah(ayahInSurah)

    fun seekRecitationTo(positionMs: Long) = playbackManager.seekTo(positionMs)

    fun cycleRecitationRepeatMode() {
        val next = playbackManager.cycleRepeatMode()
        updateSettings(_uiState.value.settings.copy(recitationRepeatMode = next))
    }

    fun toggleAutoPlayNextSurah() {
        val next = !_uiState.value.settings.autoPlayNextSurah
        updateSettings(_uiState.value.settings.copy(autoPlayNextSurah = next))
    }

    fun selectReciter(reciterId: String) {
        updateSettings(_uiState.value.settings.copy(selectedReciterId = reciterId))
        playbackManager.selectReciter(reciterId)
        downloader.refreshStatesForReciter(reciterId, _surahs.value)
    }

    fun downloadSurahForOffline(surahNumber: Int) {
        val surah = _surahs.value.firstOrNull { it.number == surahNumber } ?: return
        val reciter = ReciterCatalog.findById(_uiState.value.settings.selectedReciterId)
        downloader.downloadSurah(reciter, surah)
    }

    fun cancelSurahDownload(surahNumber: Int) {
        val surah = _surahs.value.firstOrNull { it.number == surahNumber } ?: return
        downloader.cancelDownload(_uiState.value.settings.selectedReciterId, surahNumber, surah.numberOfAyahs)
    }

    fun deleteOfflineSurah(surahNumber: Int) {
        val surah = _surahs.value.firstOrNull { it.number == surahNumber } ?: return
        downloader.deleteDownloadedSurah(_uiState.value.settings.selectedReciterId, surahNumber, surah.numberOfAyahs)
    }

    fun loadSurahTransliterationIfNeeded(surahNumber: Int) {
        val target = _surahs.value.firstOrNull { it.number == surahNumber } ?: return
        if (target.ayahs.all { !it.transliteration.isNullOrBlank() }) return
        if (!inFlightTranslitSurahs.add(surahNumber)) return
        viewModelScope.launch {
            try {
                val map = quranRepo.fetchTransliterationForSurah(surahNumber)
                if (map.isNotEmpty()) {
                    _surahs.update { list ->
                        list.map { s ->
                            if (s.number != surahNumber) s
                            else s.copy(
                                ayahs = s.ayahs.map { a ->
                                    if (!a.transliteration.isNullOrBlank()) a
                                    else a.copy(transliteration = map[a.numberInSurah])
                                }
                            )
                        }
                    }
                    playbackManager.updateCatalog(_surahs.value)
                }
            } finally {
                inFlightTranslitSurahs.remove(surahNumber)
            }
        }
    }

    private fun resolveEffectiveSettings(settings: UserSettings, deviceTz: TimeZone): UserSettings {
        return if (settings.locationSource == LocationSource.AUTO_GPS || settings.timezone.isBlank()) {
            settings.copy(timezone = deviceTz.id)
        } else {
            settings
        }
    }

    private fun resolvePrayerData(
        settings: UserSettings,
        date: Date,
        altitudeMeters: Double
    ): Pair<PrayerTimeData, HijriDateInfo> {
        val tzId = settings.timezone.ifBlank { TimeZone.getDefault().id }
        if (settings.hasCoordinates) {
            val cached = prayerTimesRepo.getCachedDay(settings, date)
            if (cached != null) {
                val mapped = AladhanMapper.toPrayerTimeData(
                    cached = cached,
                    settings = settings,
                    date = date,
                    displayTimezoneOverride = tzId
                )
                if (mapped != null) return mapped
            }
        }
        val tz = TimeZone.getTimeZone(tzId)
        return PrayerCalculator.getPrayerTimes(settings, date, altitudeMeters) to
            PrayerCalculator.gregorianToHijri(date, timeZone = tz)
    }

    private fun prayerSyncSignature(settings: UserSettings, date: Date): String? {
        if (!settings.hasCoordinates) return null
        return AladhanMapper.buildQueryParams(settings, date).cacheKey
    }

    private fun resolvePrayerDataMemoized(
        settings: UserSettings,
        date: Date,
        altitudeMeters: Double
    ): Pair<PrayerTimeData, HijriDateInfo> {
        val tzId = settings.timezone.ifBlank { TimeZone.getDefault().id }
        val tz = TimeZone.getTimeZone(tzId)
        val key = PrayerDayCacheKey(
            dateKey = AladhanMapper.formatDatePath(date, tz),
            settings = settings,
            altitudeMeters = altitudeMeters,
            cacheVersion = synchronized(prayerCacheLock) { prayerCacheVersion }
        )
        synchronized(prayerCacheLock) {
            cachedTodayEntry?.takeIf { it.first == key }?.let { return it.second }
        }
        val computed = resolvePrayerData(settings, date, altitudeMeters)
        synchronized(prayerCacheLock) {
            cachedTodayEntry = key to computed
        }
        return computed
    }

    private fun invalidatePrayerDayCache() {
        synchronized(prayerCacheLock) {
            prayerCacheVersion++
            cachedTodayEntry = null
            cachedTomorrowEntry = null
        }
    }

    private fun computeNextPrayer(
        settings: UserSettings,
        prayerTimes: PrayerTimeData,
        now: Date,
        altitudeMeters: Double
    ): NextPrayerInfo {
        val tomorrowFajr = if (PrayerCalculator.hasPrayerPassed(prayerTimes.isha, prayerTimes.timezone, now)) {
            val tz = if (prayerTimes.timezone.isNotBlank()) {
                TimeZone.getTimeZone(prayerTimes.timezone)
            } else {
                TimeZone.getDefault()
            }
            val tomorrow = Calendar.getInstance(tz).apply {
                time = now
                add(Calendar.DAY_OF_YEAR, 1)
            }.time
            val key = PrayerDayCacheKey(
                dateKey = AladhanMapper.formatDatePath(tomorrow, tz),
                settings = settings,
                altitudeMeters = altitudeMeters,
                cacheVersion = synchronized(prayerCacheLock) { prayerCacheVersion }
            )
            synchronized(prayerCacheLock) {
                cachedTomorrowEntry?.takeIf { it.first == key }?.second
            } ?: resolvePrayerData(settings, tomorrow, altitudeMeters).first.fajr.also { fajr ->
                synchronized(prayerCacheLock) {
                    cachedTomorrowEntry = key to fajr
                }
            }
        } else {
            null
        }
        return PrayerCalculator.getNextPrayer(prayerTimes, now, tomorrowFajr)
    }

    private fun createInitialState(): SabrZenUiState {
        val deviceTz = TimeZone.getDefault()
        val settings = resolveEffectiveSettings(repo.loadSettings(), deviceTz)
        val now = Date()
        val (prayerTimes, resolvedHijri) = resolvePrayerData(settings, now, 0.0)
        val nextPrayer = computeNextPrayer(settings, prayerTimes, now, 0.0)
        val currentPrayer = PrayerCalculator.getCurrentPrayerName(prayerTimes, now)
        val clockParts = formatClock(now, deviceTz, settings.use24HourFormat)
        val dateText = formatGregorianDate(now, deviceTz)

        val initialChecked = repo.loadPrayerTrackerForToday()
        return SabrZenUiState(
            settings = settings,
            currentTimeText = clockParts.first,
            currentSecondsText = clockParts.second,
            currentPeriodText = clockParts.third,
            gregorianDateText = dateText,
            hijriDate = resolvedHijri,
            prayerTimes = prayerTimes,
            nextPrayer = nextPrayer,
            currentPrayerName = currentPrayer,
            prayerChecked = initialChecked,
            streakDays = repo.loadStreak(),
            tasbeehCount = repo.loadTasbeehCount(),
            tasbeehTarget = repo.loadTasbeehTarget(),
            tasbeehPhraseIndex = repo.loadTasbeehPhraseIndex(),
            tasbeehLifetime = repo.loadTasbeehLifetime(),
            bookmarkedAyahKeys = repo.loadBookmarks(),
            lastPlayedBookmark = repo.loadPlaybackBookmark(),
            prayerHistory = repo.loadPrayerHistorySummary(todayChecked = initialChecked),
            qiblaBearing = if (settings.hasCoordinates) {
                PrayerCalculator.calculateQiblaDirection(settings.latitude, settings.longitude)
            } else 0.0,
            kaabaDistanceKm = if (settings.hasCoordinates) {
                PrayerCalculator.calculateDistanceToKaaba(settings.latitude, settings.longitude)
            } else 0,
            altitudeMeters = 0.0
        )
    }

    private fun startClockTicker() {
        val initialTz = TimeZone.getTimeZone(
            _uiState.value.prayerTimes.timezone.ifBlank { TimeZone.getDefault().id }
        )
        lastTickerDateKey = AladhanMapper.formatDatePath(Date(), initialTz)
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val now = Date()
                refreshTimeAndPrayerData(now)
                val activeTz = TimeZone.getTimeZone(
                    _uiState.value.prayerTimes.timezone.ifBlank { TimeZone.getDefault().id }
                )
                val todayKey = AladhanMapper.formatDatePath(now, activeTz)
                if (lastTickerDateKey.isNotEmpty() && lastTickerDateKey != todayKey) {
                    reloadPrayerTrackerForToday()
                    syncPrayerTimes(force = false)
                }
                lastTickerDateKey = todayKey
            }
        }
    }

    private fun reloadPrayerTrackerForToday() {
        val checked = repo.loadPrayerTrackerForToday()
        val streak = repo.loadStreak()
        val history = repo.loadPrayerHistorySummary(todayChecked = checked)
        lastStreakDate = repo.loadStreakDate()
        _uiState.update { state ->
            if (state.prayerChecked == checked &&
                state.streakDays == streak &&
                state.prayerHistory == history
            ) state
            else state.copy(prayerChecked = checked, streakDays = streak, prayerHistory = history)
        }
    }

    fun refreshTimeAndPrayerData(now: Date = Date()) {
        val deviceTz = TimeZone.getDefault()
        val updated = _uiState.updateAndGet { state ->
            val effectiveSettings = resolveEffectiveSettings(state.settings, deviceTz)
            val (prayerTimes, hijri) = resolvePrayerDataMemoized(effectiveSettings, now, state.altitudeMeters)
            val next = computeNextPrayer(effectiveSettings, prayerTimes, now, state.altitudeMeters)
            val currentPrayer = PrayerCalculator.getCurrentPrayerName(prayerTimes, now)
            val clockParts = formatClock(now, deviceTz, effectiveSettings.use24HourFormat)
            val dateText = formatGregorianDate(now, deviceTz)
            state.copy(
                settings = effectiveSettings,
                currentTimeText = clockParts.first,
                currentSecondsText = clockParts.second,
                currentPeriodText = clockParts.third,
                gregorianDateText = dateText,
                hijriDate = hijri,
                prayerTimes = prayerTimes,
                nextPrayer = next,
                currentPrayerName = currentPrayer
            )
        }
        checkBackgroundPrayerAlert(now, updated.settings, updated.prayerTimes)
    }

    fun syncPrayerTimes(force: Boolean = false) {
        val deviceTz = TimeZone.getDefault()
        val effectiveSettings = resolveEffectiveSettings(_uiState.value.settings, deviceTz)
        if (!effectiveSettings.hasCoordinates) {
            prayerSyncJob?.cancel()
            lastSyncedSignature = null
            _uiState.update { it.copy(isSyncingPrayerTimes = false, prayerSyncStatusNote = null) }
            return
        }
        val now = Date()
        val params = AladhanMapper.buildQueryParams(effectiveSettings, now)
        val signature = params.cacheKey
        if (!force && signature == lastSyncedSignature && prayerSyncJob?.isActive == true) {
            return
        }
        val cachedToday = prayerTimesRepo.getCachedDay(signature)
        if (!force &&
            signature == lastSyncedSignature &&
            cachedToday != null &&
            cachedToday.isFromLiveSession &&
            _uiState.value.prayerSyncStatusNote == null
        ) {
            return
        }

        val tz = TimeZone.getTimeZone(effectiveSettings.timezone.ifBlank { deviceTz.id })
        val tomorrow = Calendar.getInstance(tz).apply {
            time = now
            add(Calendar.DAY_OF_YEAR, 1)
        }.time

        prayerSyncJob?.cancel()
        lastSyncedSignature = signature
        _uiState.update { it.copy(isSyncingPrayerTimes = true, prayerSyncStatusNote = null) }

        prayerSyncJob = viewModelScope.launch {
            val todayDeferred = async {
                prayerTimesRepo.fetchTimings(effectiveSettings, now, forceRefresh = force)
            }
            val tomorrowDeferred = async {
                prayerTimesRepo.fetchTimings(effectiveSettings, tomorrow, forceRefresh = force)
            }
            val todayResult = todayDeferred.await()
            val tomorrowResult = tomorrowDeferred.await()
            if (todayResult.isSuccess || tomorrowResult.isSuccess) {
                invalidatePrayerDayCache()
            }

            val currentEffective = resolveEffectiveSettings(_uiState.value.settings, TimeZone.getDefault())
            val currentSig = prayerSyncSignature(currentEffective, now)
            if (currentSig != signature) return@launch

            if (todayResult.isSuccess) {
                _uiState.update { it.copy(isSyncingPrayerTimes = false, prayerSyncStatusNote = null) }
                refreshTimeAndPrayerData(Date())
                val openOffset = _scheduleDayState.value.dayOffset
                if (openOffset == 0 || openOffset == 1) {
                    refreshScheduleDayFromCache(openOffset)
                }
            } else {
                lastSyncedSignature = null
                val hasCached = prayerTimesRepo.getCachedDay(signature) != null
                val app = getApplication<Application>()
                val note = app.getString(
                    if (hasCached) R.string.prayer_sync_offline_cached
                    else R.string.prayer_sync_offline_fallback
                )
                _uiState.update { it.copy(isSyncingPrayerTimes = false, prayerSyncStatusNote = note) }
            }
        }
    }

    fun refreshPrayerTimesAndLocation() {
        refreshLocationIfPermitted()
        syncPrayerTimes(force = true)
    }

    fun loadScheduleDay(dayOffset: Int, forceRefresh: Boolean = false) {
        val clampedOffset = dayOffset.coerceIn(-30, 30)
        val deviceTz = TimeZone.getDefault()
        val effectiveSettings = resolveEffectiveSettings(_uiState.value.settings, deviceTz)
        val tz = TimeZone.getTimeZone(effectiveSettings.timezone.ifBlank { deviceTz.id })
        val targetDate = Calendar.getInstance(tz).apply {
            time = Date()
            add(Calendar.DAY_OF_YEAR, clampedOffset)
        }.time
        val (resolvedTimes, resolvedHijri) = resolvePrayerData(
            effectiveSettings,
            targetDate,
            _uiState.value.altitudeMeters
        )

        scheduleDayJob?.cancel()
        if (!effectiveSettings.hasCoordinates) {
            _scheduleDayState.value = PrayerScheduleDayState(
                dayOffset = clampedOffset,
                prayerTimes = resolvedTimes,
                hijriDate = resolvedHijri,
                isLoading = false,
                statusNote = null
            )
            return
        }

        val params = AladhanMapper.buildQueryParams(effectiveSettings, targetDate)
        val cached = prayerTimesRepo.getCachedDay(params.cacheKey)
        val needsFetch = forceRefresh || cached == null || !cached.isFromLiveSession
        _scheduleDayState.value = PrayerScheduleDayState(
            dayOffset = clampedOffset,
            prayerTimes = resolvedTimes,
            hijriDate = resolvedHijri,
            isLoading = needsFetch,
            statusNote = null
        )
        if (!needsFetch) return

        scheduleDayJob = viewModelScope.launch {
            val result = prayerTimesRepo.fetchTimings(
                settings = effectiveSettings,
                date = targetDate,
                forceRefresh = forceRefresh
            )
            if (_scheduleDayState.value.dayOffset != clampedOffset) return@launch
            val latestSettings = resolveEffectiveSettings(_uiState.value.settings, TimeZone.getDefault())
            val latestSig = prayerSyncSignature(latestSettings, targetDate)
            if (latestSig != params.cacheKey) return@launch

            val (updatedTimes, updatedHijri) = resolvePrayerData(
                latestSettings,
                targetDate,
                _uiState.value.altitudeMeters
            )
            if (result.isSuccess) {
                invalidatePrayerDayCache()
                _scheduleDayState.value = PrayerScheduleDayState(
                    dayOffset = clampedOffset,
                    prayerTimes = updatedTimes,
                    hijriDate = updatedHijri,
                    isLoading = false,
                    statusNote = null
                )
                if (clampedOffset == 0 || clampedOffset == 1) {
                    refreshTimeAndPrayerData(Date())
                }
            } else {
                val hasCached = prayerTimesRepo.getCachedDay(params.cacheKey) != null
                val note = getApplication<Application>().getString(
                    if (hasCached) R.string.prayer_sync_offline_cached
                    else R.string.prayer_sync_offline_fallback
                )
                _scheduleDayState.value = PrayerScheduleDayState(
                    dayOffset = clampedOffset,
                    prayerTimes = updatedTimes,
                    hijriDate = updatedHijri,
                    isLoading = false,
                    statusNote = note
                )
            }
        }
    }

    private fun refreshScheduleDayFromCache(dayOffset: Int) {
        val deviceTz = TimeZone.getDefault()
        val effectiveSettings = resolveEffectiveSettings(_uiState.value.settings, deviceTz)
        val tz = TimeZone.getTimeZone(effectiveSettings.timezone.ifBlank { deviceTz.id })
        val targetDate = Calendar.getInstance(tz).apply {
            time = Date()
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }.time
        val (resolvedTimes, resolvedHijri) = resolvePrayerData(
            effectiveSettings,
            targetDate,
            _uiState.value.altitudeMeters
        )
        _scheduleDayState.update { current ->
            if (current.dayOffset != dayOffset) current
            else current.copy(
                prayerTimes = resolvedTimes,
                hijriDate = resolvedHijri,
                isLoading = false,
                statusNote = null
            )
        }
    }

    fun onHostStarted() {
        playbackManager.reattachActiveSessionIfRunning()
    }

    fun refreshOnForeground() {
        playbackManager.reattachActiveSessionIfRunning()
        reloadPrayerTrackerForToday()
        refreshTimeAndPrayerData()
        refreshLocationIfPermitted()
        syncPrayerTimes(force = false)
        if (locationListener == null) {
            registerLocationUpdatesIfPermitted()
        }
    }

    fun applyGpsLocation(result: GeoLocationResult) {
        val latest = _uiState.value.settings
        val updated = latest.copy(
            location = result.label,
            latitude = result.latitude,
            longitude = result.longitude,
            hasCoordinates = true,
            locationSource = LocationSource.AUTO_GPS,
            timezone = TimeZone.getDefault().id
        )
        _uiState.update { it.copy(isLocating = false, locationError = null) }
        updateSettingsInternal(updated, altitudeOverride = result.altitudeMeters)
    }

    fun requestLocationAndRefresh() {
        val app = getApplication<Application>()
        if (!LocationHelper.hasLocationPermission(app)) {
            onLocationPermissionDenied()
            return
        }
        if (_uiState.value.settings.locationSource != LocationSource.AUTO_GPS) {
            val switched = _uiState.value.settings.copy(locationSource = LocationSource.AUTO_GPS)
            repo.saveSettings(switched)
            _uiState.update { it.copy(settings = switched) }
        }
        _uiState.update { it.copy(isLocating = true, locationError = null) }
        if (locationListener == null) {
            registerLocationUpdatesIfPermitted()
        }
        LocationHelper.fetchDeviceLocation(app) { result ->
            if (result != null) {
                applyGpsLocation(result)
                syncPrayerTimes(force = true)
            } else {
                val hasCoords = _uiState.value.settings.hasCoordinates
                _uiState.update {
                    it.copy(
                        isLocating = false,
                        locationError = if (hasCoords) null else app.getString(R.string.location_unavailable_retry)
                    )
                }
            }
        }
    }

    fun onLocationPermissionDenied() {
        val app = getApplication<Application>()
        _uiState.update {
            it.copy(
                isLocating = false,
                locationError = if (it.settings.hasCoordinates) null else app.getString(R.string.location_permission_needed)
            )
        }
    }

    fun refreshLocationIfPermitted() {
        val app = getApplication<Application>()
        val current = _uiState.value.settings
        if (current.locationSource != LocationSource.AUTO_GPS ||
            !LocationHelper.hasLocationPermission(app)
        ) {
            return
        }
        LocationHelper.fetchDeviceLocation(app) { result ->
            if (result != null && _uiState.value.settings.locationSource == LocationSource.AUTO_GPS) {
                applyGpsLocation(result)
            }
        }
    }

    private fun registerLocationUpdatesIfPermitted() {
        val app = getApplication<Application>()
        if (_uiState.value.settings.locationSource != LocationSource.AUTO_GPS ||
            !LocationHelper.hasLocationPermission(app)
        ) {
            return
        }
        locationListener = LocationHelper.registerLocationUpdates(app) { result ->
            if (_uiState.value.settings.locationSource == LocationSource.AUTO_GPS) {
                applyGpsLocation(result)
            }
        }
    }

    private fun registerSystemTimeReceiver(context: Context) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshTimeAndPrayerData()
                if (intent?.action == Intent.ACTION_TIMEZONE_CHANGED) {
                    refreshLocationIfPermitted()
                    syncPrayerTimes(force = false)
                } else if (intent?.action == Intent.ACTION_DATE_CHANGED) {
                    reloadPrayerTrackerForToday()
                    syncPrayerTimes(force = false)
                }
            }
        }
        timeChangeReceiver = receiver
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        val app = getApplication<Application>()
        timeChangeReceiver?.let { receiver ->
            runCatching { app.unregisterReceiver(receiver) }
        }
        timeChangeReceiver = null
        LocationHelper.unregisterLocationUpdates(app, locationListener)
        locationListener = null
        playbackManager.release()
    }

    private fun formatGregorianDate(date: Date, timeZone: TimeZone): String =
        date.toInstant().atZone(timeZone.toZoneId()).format(GREGORIAN_DATE_FORMATTER)

    private fun formatClock(
        date: Date,
        timeZone: TimeZone,
        use24Hour: Boolean
    ): Triple<String, String, String> {
        val zoned = date.toInstant().atZone(timeZone.toZoneId())
        val hm = zoned.format(if (use24Hour) CLOCK_24_FORMATTER else CLOCK_12_FORMATTER)
        val sec = zoned.format(SECONDS_FORMATTER)
        val period = if (use24Hour) "24H" else zoned.format(PERIOD_FORMATTER)
        return Triple(hm, sec, period)
    }

    fun updateSettings(newSettings: UserSettings) {
        updateSettingsInternal(newSettings, altitudeOverride = null)
    }

    private fun updateSettingsInternal(newSettings: UserSettings, altitudeOverride: Double?) {
        val app = getApplication<Application>()
        val deviceTz = TimeZone.getDefault()
        val resolvedEdition = TranslationCatalog.resolveSingle(newSettings.selectedTranslationKey)
        val effectiveSettings = resolveEffectiveSettings(newSettings, deviceTz).copy(
            selectedTranslationKey = resolvedEdition.key,
            selectedTranslationKeys = setOf(resolvedEdition.key),
            translationLanguage = TranslationCatalog.displayLabel(resolvedEdition)
        )
        repo.saveSettings(effectiveSettings)
        playbackManager.setAutoPlayNextSurah(effectiveSettings.autoPlayNextSurah)
        val now = Date()
        val prevState = _uiState.value
        val nextAltitude = when {
            altitudeOverride != null -> altitudeOverride
            effectiveSettings.locationSource == LocationSource.MANUAL -> 0.0
            else -> prevState.altitudeMeters
        }
        val (prayerTimes, hijri) = resolvePrayerData(effectiveSettings, now, nextAltitude)
        val next = computeNextPrayer(effectiveSettings, prayerTimes, now, nextAltitude)
        val currentPrayer = PrayerCalculator.getCurrentPrayerName(prayerTimes, now)
        val clockParts = formatClock(now, deviceTz, effectiveSettings.use24HourFormat)
        val dateText = formatGregorianDate(now, deviceTz)
        val prevSignature = prayerSyncSignature(prevState.settings, now)
        val newSignature = prayerSyncSignature(effectiveSettings, now)
        _uiState.update {
            it.copy(
                settings = effectiveSettings,
                currentTimeText = clockParts.first,
                currentSecondsText = clockParts.second,
                currentPeriodText = clockParts.third,
                gregorianDateText = dateText,
                hijriDate = hijri,
                prayerTimes = prayerTimes,
                nextPrayer = next,
                currentPrayerName = currentPrayer,
                prayerSyncStatusNote = if (newSignature != prevSignature) null else it.prayerSyncStatusNote,
                qiblaBearing = if (effectiveSettings.hasCoordinates) {
                    PrayerCalculator.calculateQiblaDirection(effectiveSettings.latitude, effectiveSettings.longitude)
                } else 0.0,
                kaabaDistanceKm = if (effectiveSettings.hasCoordinates) {
                    PrayerCalculator.calculateDistanceToKaaba(effectiveSettings.latitude, effectiveSettings.longitude)
                } else 0,
                altitudeMeters = nextAltitude
            )
        }
        if (prevState.settings.selectedTranslationKey != effectiveSettings.selectedTranslationKey) {
            playbackManager.setSelectedTranslationKey(effectiveSettings.selectedTranslationKey)
            val active = recitationState.value
            val activeSurah = active.currentSurahNumber
            if (activeSurah != null) {
                loadTranslationsForCurrentAyah(activeSurah, active.currentAyahInSurah)
            } else {
                _translationsState.value = AyahTranslationsState(
                    selectedKey = effectiveSettings.selectedTranslationKey
                )
            }
        }
        if (newSignature != prevSignature) {
            syncPrayerTimes(force = false)
        }
        if (prevState.settings.use24HourFormat != effectiveSettings.use24HourFormat ||
            newSignature != prevSignature
        ) {
            refreshScheduleDayFromCache(_scheduleDayState.value.dayOffset)
        }
        if (effectiveSettings.locationSource == LocationSource.MANUAL) {
            LocationHelper.unregisterLocationUpdates(app, locationListener)
            locationListener = null
        } else if (locationListener == null) {
            registerLocationUpdatesIfPermitted()
        }
    }

    fun completeOnboarding() {
        updateSettings(_uiState.value.settings.copy(onboardingCompleted = true))
        refreshLocationIfPermitted()
    }

    fun replayOnboarding() {
        updateSettings(_uiState.value.settings.copy(onboardingCompleted = false))
    }

    fun togglePrayerChecked(prayer: String) {
        val todayKey = LocalDate.now(TimeZone.getDefault().toZoneId()).toString()
        val canIncrementStreak = lastStreakDate != todayKey
        val nextState = _uiState.updateAndGet { state ->
            val updated = state.prayerChecked.toMutableMap().apply {
                put(prayer, !(this[prayer] ?: false))
            }
            val completedNow = updated.values.all { it } && !state.prayerChecked.values.all { it }
            val newStreak = if (completedNow && canIncrementStreak) {
                state.streakDays + 1
            } else {
                state.streakDays
            }
            state.copy(prayerChecked = updated, streakDays = newStreak)
        }
        val persistedStreakDate = if (nextState.prayerChecked.values.all { it } && canIncrementStreak) {
            lastStreakDate = todayKey
            todayKey
        } else {
            null
        }
        repo.savePrayerTracker(nextState.prayerChecked, nextState.streakDays, persistedStreakDate)
        val updatedHistory = repo.loadPrayerHistorySummary(todayChecked = nextState.prayerChecked)
        _uiState.update { it.copy(prayerHistory = updatedHistory) }
    }

    fun incrementTasbeeh() {
        val next = _uiState.updateAndGet { state ->
            state.copy(
                tasbeehCount = state.tasbeehCount + 1,
                tasbeehLifetime = state.tasbeehLifetime + 1
            )
        }
        repo.saveTasbeeh(next.tasbeehCount, next.tasbeehTarget, next.tasbeehPhraseIndex, next.tasbeehLifetime)
    }

    fun resetTasbeeh() {
        val next = _uiState.updateAndGet { it.copy(tasbeehCount = 0) }
        repo.saveTasbeeh(0, next.tasbeehTarget, next.tasbeehPhraseIndex, next.tasbeehLifetime)
    }

    fun setTasbeehTarget(target: Int) {
        val next = _uiState.updateAndGet { it.copy(tasbeehTarget = target) }
        repo.saveTasbeeh(next.tasbeehCount, target, next.tasbeehPhraseIndex, next.tasbeehLifetime)
    }

    fun setTasbeehPhrase(index: Int) {
        val next = _uiState.updateAndGet { it.copy(tasbeehCount = 0, tasbeehPhraseIndex = index) }
        repo.saveTasbeeh(0, next.tasbeehTarget, index, next.tasbeehLifetime)
    }

    fun toggleAyahBookmark(surahNumber: Int, ayahNumberInSurah: Int) {
        val key = "$surahNumber:$ayahNumberInSurah"
        val next = _uiState.updateAndGet { state ->
            val updated = state.bookmarkedAyahKeys.toMutableSet().apply {
                if (contains(key)) remove(key) else add(key)
            }
            state.copy(bookmarkedAyahKeys = updated)
        }
        repo.saveBookmarks(next.bookmarkedAyahKeys)
    }

    private fun checkBackgroundPrayerAlert(
        now: Date,
        settings: UserSettings,
        prayerTimes: PrayerTimeData
    ) {
        if (!settings.prayerAlertsEnabled) return
        val context = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val tz = TimeZone.getTimeZone(prayerTimes.timezone.ifBlank { TimeZone.getDefault().id })
        val zoned = now.toInstant().atZone(tz.toZoneId())
        val nowMinuteOfDay = zoned.hour * 60 + zoned.minute
        val dayKey = zoned.format(ISO_DATE_FORMATTER)

        val prayers = listOf(
            "Fajr" to prayerTimes.fajr,
            "Dhuhr" to prayerTimes.dhuhr,
            "Asr" to prayerTimes.asr,
            "Maghrib" to prayerTimes.maghrib,
            "Isha" to prayerTimes.isha
        )

        for ((name, timeStr) in prayers) {
            val targetSeconds = PrayerCalculator.parseTimeToSeconds(timeStr) ?: continue
            val alertMinuteOfDay = ((targetSeconds / 60 - settings.reminderLeadMinutes) % 1440 + 1440) % 1440
            if (nowMinuteOfDay == alertMinuteOfDay) {
                val key = "$dayKey:$name:$alertMinuteOfDay"
                if (lastNotifiedKey != key) {
                    lastNotifiedKey = key
                    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    val builder = NotificationCompat.Builder(context, "sabrzen_prayer_alerts")
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle("SabrZen • $name")
                        .setContentText("$name at $timeStr (${settings.location})")
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setAutoCancel(true)
                    if (settings.adhanAlertStyle == "Silent") {
                        builder.setSilent(true)
                    }
                    manager?.notify(1001 + name.hashCode(), builder.build())
                }
                break
            }
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val channel = NotificationChannel(
            "sabrzen_prayer_alerts",
            context.getString(R.string.notification_channel_prayer_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_prayer_desc)
        }
        manager?.createNotificationChannel(channel)
    }

    companion object {
        private val GREGORIAN_DATE_FORMATTER = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)
        private val CLOCK_24_FORMATTER = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        private val CLOCK_12_FORMATTER = DateTimeFormatter.ofPattern("hh:mm", Locale.US)
        private val SECONDS_FORMATTER = DateTimeFormatter.ofPattern("ss", Locale.US)
        private val PERIOD_FORMATTER = DateTimeFormatter.ofPattern("a", Locale.US)
        private val ISO_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    }
}
