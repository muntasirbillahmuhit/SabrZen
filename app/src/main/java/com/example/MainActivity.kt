package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.QuranAudioService
import com.example.data.LocationHelper
import com.example.data.SabrZenUiState
import com.example.data.SabrZenViewModel
import com.example.data.Surah
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.ui.designsystem.*
import com.example.ui.screens.*
import com.example.ui.theme.SabrZenTheme

class MainActivity : ComponentActivity() {
    private var openPlayerSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        if (consumeOpenPlayerExtra(intent)) {
            openPlayerSignal++
        }
        enableEdgeToEdge()
        setContent {
            val viewModel: SabrZenViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner, viewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> viewModel.onHostStarted()
                        Lifecycle.Event.ON_RESUME -> viewModel.refreshOnForeground()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            SabrZenTheme(
                themeMode = uiState.settings.themeMode
            ) {
                SabrZenAppRoot(
                    viewModel = viewModel,
                    uiState = uiState,
                    openPlayerSignal = openPlayerSignal
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (consumeOpenPlayerExtra(intent)) {
            openPlayerSignal++
        }
    }

    private fun consumeOpenPlayerExtra(intent: Intent?): Boolean {
        val shouldOpen = intent?.getBooleanExtra(QuranAudioService.EXTRA_OPEN_PLAYER, false) == true
        if (shouldOpen) {
            intent?.removeExtra(QuranAudioService.EXTRA_OPEN_PLAYER)
        }
        return shouldOpen
    }
}

@Composable
fun SabrZenAppRoot(
    viewModel: SabrZenViewModel,
    uiState: SabrZenUiState,
    skipSplashForTest: Boolean = false,
    openPlayerSignal: Int = 0
) {
    var showSplash by rememberSaveable { mutableStateOf(!skipSplashForTest && openPlayerSignal == 0) }

    LaunchedEffect(openPlayerSignal) {
        if (openPlayerSignal > 0) {
            showSplash = false
        }
    }

    when {
        showSplash -> {
            SplashScreen(onFinished = { showSplash = false })
        }
        !uiState.settings.onboardingCompleted -> {
            OnboardingScreen(onComplete = { viewModel.completeOnboarding() })
        }
        else -> {
            MainNavigationShell(
                viewModel = viewModel,
                uiState = uiState,
                openPlayerSignal = openPlayerSignal
            )
        }
    }
}

@Composable
private fun MainNavigationShell(
    viewModel: SabrZenViewModel,
    uiState: SabrZenUiState,
    openPlayerSignal: Int = 0
) {
    var currentTab by rememberSaveable { mutableStateOf("home") }
    var pendingSettingsCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }
    var lastHandledOpenPlayerSignal by rememberSaveable { mutableIntStateOf(0) }
    var pendingOpenPlayer by rememberSaveable { mutableStateOf(false) }

    val surahs by viewModel.surahs.collectAsStateWithLifecycle()
    val recitationMeta by viewModel.recitationMetaState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var hasRequestedPostNotifications by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { permissions ->
            val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) {
                viewModel.requestLocationAndRefresh()
            } else {
                viewModel.onLocationPermissionDenied()
            }
        }
    )
    val requestDeviceLocation: () -> Unit = {
        if (LocationHelper.hasLocationPermission(context)) {
            viewModel.requestLocationAndRefresh()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(openPlayerSignal) {
        if (openPlayerSignal > lastHandledOpenPlayerSignal) {
            lastHandledOpenPlayerSignal = openPlayerSignal
            pendingOpenPlayer = recitationMeta.hasActiveTrack ||
                QuranAudioService.hasLoadedMedia ||
                QuranAudioService.hasActiveSession
        }
    }

    LaunchedEffect(pendingOpenPlayer, recitationMeta.hasActiveTrack) {
        if (pendingOpenPlayer && recitationMeta.hasActiveTrack) {
            showFullPlayer = true
            pendingOpenPlayer = false
        }
    }

    LaunchedEffect(recitationMeta.hasActiveTrack) {
        if (!recitationMeta.hasActiveTrack) {
            showFullPlayer = false
            if (!QuranAudioService.hasLoadedMedia && !QuranAudioService.hasActiveSession) {
                pendingOpenPlayer = false
            }
        } else if (!hasRequestedPostNotifications &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            hasRequestedPostNotifications = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val tafsirState by viewModel.tafsirState.collectAsStateWithLifecycle()
    val multiAyahTafsirMap by viewModel.multiAyahTafsirMap.collectAsStateWithLifecycle()
    val translationsState by viewModel.translationsState.collectAsStateWithLifecycle()
    val scheduleDayState by viewModel.scheduleDayState.collectAsStateWithLifecycle()

    val homeLabel = stringResource(R.string.nav_home)
    val quranLabel = stringResource(R.string.nav_quran)
    val qiblaLabel = stringResource(R.string.nav_qibla)
    val toolsLabel = stringResource(R.string.nav_tools)
    val settingsLabel = stringResource(R.string.nav_settings)
    val navItems = remember(homeLabel, quranLabel, qiblaLabel, toolsLabel, settingsLabel) {
        listOf(
            SabrZenNavItem("home", homeLabel, SabrZenIcons.Home, "nav_home"),
            SabrZenNavItem("quran", quranLabel, SabrZenIcons.Quran, "nav_quran"),
            SabrZenNavItem("qibla", qiblaLabel, SabrZenIcons.Qibla, "nav_qibla"),
            SabrZenNavItem("tools", toolsLabel, SabrZenIcons.Tools, "nav_tools"),
            SabrZenNavItem("settings", settingsLabel, SabrZenIcons.Settings, "nav_settings")
        )
    }

    val selectedNavRoute = when (currentTab) {
        "tracker", "duas", "tasbeeh", "names", "hadith", "calculator" -> "tools"
        else -> currentTab
    }

    if (currentTab != "home" && !showFullPlayer) {
        BackHandler { currentTab = "home" }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isExpandedWidth = maxWidth >= 600.dp

        val screenContent: @Composable (Modifier) -> Unit = { contentModifier ->
            Box(
                modifier = contentModifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) {
                    Crossfade(
                        targetState = currentTab,
                        animationSpec = tween(220),
                        label = "tabCrossfade"
                    ) { tab ->
                        when (tab) {
                            "home" -> HomeScreen(
                                uiState = uiState,
                                onNavigateTab = { currentTab = it },
                                onTogglePrayer = { viewModel.togglePrayerChecked(it) },
                                onToggleTheme = {
                                    val next = if (uiState.settings.themeMode == ThemeMode.LIGHT) {
                                        ThemeMode.DARK
                                    } else {
                                        ThemeMode.LIGHT
                                    }
                                    viewModel.updateSettings(uiState.settings.copy(themeMode = next))
                                },
                                onOpenPrayerSettings = {
                                    pendingSettingsCategory = SettingsCategory.PRAYER_CALCULATION
                                    currentTab = "settings"
                                },
                                onRefreshPrayerTimes = {
                                    if (!uiState.settings.hasCoordinates || !LocationHelper.hasLocationPermission(context)) {
                                        requestDeviceLocation()
                                    } else {
                                        viewModel.refreshPrayerTimesAndLocation()
                                    }
                                },
                                scheduleDayState = scheduleDayState,
                                onSelectScheduleDayOffset = { viewModel.loadScheduleDay(it) },
                                onRefreshScheduleDay = { viewModel.loadScheduleDay(it, forceRefresh = true) },
                                surahCount = surahs.size
                            )
                            "quran" -> QuranScreen(
                                surahs = surahs,
                                settings = uiState.settings,
                                bookmarkedAyahKeys = uiState.bookmarkedAyahKeys,
                                recitationState = recitationMeta,
                                reciters = viewModel.reciters,
                                downloadStates = downloadStates,
                                tafsirState = tafsirState,
                                multiAyahTafsirMap = multiAyahTafsirMap,
                                translationsState = translationsState,
                                tafsirSources = viewModel.tafsirSources,
                                onSelectTafsirSource = { viewModel.selectTafsirSource(it) },
                                onLoadAyahTafsir = { surahNum, ayahNum ->
                                    viewModel.loadAyahTafsirForReading(surahNum, ayahNum)
                                },
                                onToggleBookmark = { s, a -> viewModel.toggleAyahBookmark(s, a) },
                                onPlaySurah = { surahNum, ayahNum ->
                                    viewModel.playSurah(surahNum, ayahNum)
                                },
                                onSelectRecitationAyah = { viewModel.selectRecitationAyah(it) },
                                onTogglePlayPause = { viewModel.toggleRecitationPlayPause() },
                                onSelectReciter = { viewModel.selectReciter(it) },
                                onDownloadSurah = { viewModel.downloadSurahForOffline(it) },
                                onCancelDownload = { viewModel.cancelSurahDownload(it) },
                                onDeleteOfflineSurah = { viewModel.deleteOfflineSurah(it) },
                                onOpenSurah = { viewModel.loadSurahTransliterationIfNeeded(it) },
                                onOpenFullPlayer = { showFullPlayer = true },
                                lastPlayedBookmark = uiState.lastPlayedBookmark,
                                onResumeLastPlayed = { viewModel.resumeLastPlayed() }
                            )
                            "qibla" -> QiblaScreen(
                                uiState = uiState,
                                onRequestLocation = requestDeviceLocation
                            )
                            "tools", "tracker", "duas", "tasbeeh", "names", "hadith", "calculator" -> {
                                ToolsScreen(
                                    uiState = uiState,
                                    initialTool = if (tab == "tools") "hub" else tab,
                                    onTogglePrayer = { viewModel.togglePrayerChecked(it) },
                                    onIncrementTasbeeh = { viewModel.incrementTasbeeh() },
                                    onResetTasbeeh = { viewModel.resetTasbeeh() },
                                    onSelectTasbeehTarget = { viewModel.setTasbeehTarget(it) },
                                    onSelectTasbeehPhrase = { viewModel.setTasbeehPhrase(it) },
                                    onExitToHome = { currentTab = "home" }
                                )
                            }
                            "settings" -> SettingsScreen(
                                uiState = uiState,
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onReplayOnboarding = { viewModel.replayOnboarding() },
                                initialCategory = pendingSettingsCategory,
                                onConsumeInitialCategory = { pendingSettingsCategory = null }
                            )
                        }
                    }
                }
            }
        }

        if (isExpandedWidth) {
            Row(modifier = Modifier.fillMaxSize()) {
                SabrZenNavigationRail(
                    items = navItems,
                    selectedRoute = selectedNavRoute,
                    onSelect = {
                        if (it == "settings") pendingSettingsCategory = null
                        currentTab = it
                    }
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom))
                ) {
                    screenContent(Modifier.weight(1f))
                    QuranMiniPlayerSlot(
                        viewModel = viewModel,
                        onExpand = { showFullPlayer = true },
                        onClose = {
                            showFullPlayer = false
                            viewModel.stopRecitation()
                        }
                    )
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top),
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        QuranMiniPlayerSlot(
                            viewModel = viewModel,
                            onExpand = { showFullPlayer = true },
                            onClose = {
                                showFullPlayer = false
                                viewModel.stopRecitation()
                            }
                        )
                        SabrZenBottomBar(
                            items = navItems,
                            selectedRoute = selectedNavRoute,
                            onSelect = {
                                if (it == "settings") pendingSettingsCategory = null
                                currentTab = it
                            }
                        )
                    }
                }
            ) { innerPadding ->
                screenContent(Modifier.padding(innerPadding))
            }
        }

        QuranFullPlayerSlot(
            visible = showFullPlayer,
            viewModel = viewModel,
            surahs = surahs,
            settings = uiState.settings,
            onDismiss = { showFullPlayer = false }
        )
    }
}

@Composable
private fun QuranMiniPlayerSlot(
    viewModel: SabrZenViewModel,
    onExpand: () -> Unit,
    onClose: () -> Unit
) {
    val recitationState by viewModel.recitationState.collectAsStateWithLifecycle()
    if (recitationState.hasActiveTrack) {
        QuranMiniPlayer(
            recitationState = recitationState,
            onTogglePlayPause = { viewModel.toggleRecitationPlayPause() },
            onSkipPrevious = { viewModel.skipPreviousAyahOrSurah() },
            onSkipNext = { viewModel.skipNextAyahOrSurah() },
            onClose = onClose,
            onExpand = onExpand
        )
    }
}

@Composable
private fun QuranFullPlayerSlot(
    visible: Boolean,
    viewModel: SabrZenViewModel,
    surahs: List<Surah>,
    settings: UserSettings,
    onDismiss: () -> Unit
) {
    val recitationState by viewModel.recitationState.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val translationsState by viewModel.translationsState.collectAsStateWithLifecycle()

    QuranFullPlayerOverlay(
        visible = visible,
        recitationState = recitationState,
        surahs = surahs,
        reciters = viewModel.reciters,
        downloadStates = downloadStates,
        translationsState = translationsState,
        settings = settings,
        translationEditions = viewModel.translationEditions,
        onDismiss = onDismiss,
        onTogglePlayPause = { viewModel.toggleRecitationPlayPause() },
        onSkipNext = { viewModel.skipNextAyahOrSurah() },
        onSkipPrevious = { viewModel.skipPreviousAyahOrSurah() },
        onSkipNextSurah = { viewModel.skipNextSurah() },
        onSkipPreviousSurah = { viewModel.skipPreviousSurah() },
        onSeekTo = { viewModel.seekRecitationTo(it) },
        onCycleRepeatMode = { viewModel.cycleRecitationRepeatMode() },
        onToggleAutoPlayNextSurah = { viewModel.toggleAutoPlayNextSurah() },
        onSelectReciter = { viewModel.selectReciter(it) },
        onSelectSurahAyah = { surahNum, ayahNum ->
            if (surahNum == recitationState.currentSurahNumber) {
                viewModel.selectRecitationAyah(ayahNum)
            } else {
                viewModel.playSurah(surahNum, ayahNum)
            }
        },
        onSelectTranslationEdition = { viewModel.selectTranslationEdition(it) },
        onDownloadSurah = { viewModel.downloadSurahForOffline(it) },
        onCancelDownload = { viewModel.cancelSurahDownload(it) },
        onDeleteOfflineSurah = { viewModel.deleteOfflineSurah(it) }
    )
}
