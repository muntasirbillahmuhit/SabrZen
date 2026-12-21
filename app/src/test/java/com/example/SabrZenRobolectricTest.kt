package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToKey
import android.media.AudioManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.data.SabrZenViewModel
import com.example.data.LocationHelper
import com.example.ui.theme.SabrZenTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SabrZenRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app branding strings match SabrZen`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SabrZen", context.getString(R.string.app_name))
        assertEquals("Find Peace. Live Islam.", context.getString(R.string.app_tagline))
    }

    @Test
    fun `onboarding to home navigation and core tools work end to end`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = SabrZenViewModel(app)

        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            SabrZenTheme(themeMode = state.settings.themeMode) {
                SabrZenAppRoot(
                    viewModel = viewModel,
                    uiState = state,
                    skipSplashForTest = true
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Onboarding screen is shown initially and Skip enters Home
        composeRule.onNodeWithTag("onboarding_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeRule.waitForIdle()

        // 2. Home Dashboard is visible
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()

        // 3. Navigate to Quran tab and open Al-Fatihah
        composeRule.onNodeWithTag("nav_quran").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("surah_item_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("surah_detail_screen").assertIsDisplayed()

        // Back to Surah list
        composeRule.onNodeWithTag("topbar_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_screen").assertIsDisplayed()

        // 4. Navigate to Qibla Compass
        composeRule.onNodeWithTag("nav_qibla").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qibla_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("qibla_compass_dial").assertIsDisplayed()
        composeRule.onNodeWithTag("qibla_status_text").assertExists()
        composeRule.onNodeWithTag("qibla_direction_value").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("qibla_heading_value").assertExists()
        composeRule.onNodeWithTag("qibla_distance_value").assertExists()
        composeRule.onNodeWithTag("qibla_sync_gps_button").assertDoesNotExist()
        composeRule.onNodeWithTag("qibla_location_prompt_card").assertDoesNotExist()
        composeRule.onNodeWithTag("qibla_location_setup_button").assertDoesNotExist()
        composeRule.onNodeWithTag("qibla_calibrate_button").assertDoesNotExist()
        composeRule.onNodeWithText("MAG DECLINATION", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("MAGNETOMETER", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Qibla Radar", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("SENSOR", substring = true, ignoreCase = true).assertDoesNotExist()

        // 5. Navigate to Tools -> Digital Tasbeeh and increment counter
        composeRule.onNodeWithTag("nav_tools").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tools_hub_list").performScrollToKey("tasbeeh")
        composeRule.onNodeWithTag("hub_tool_tasbeeh").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tool_tasbeeh_view").assertIsDisplayed()
        composeRule.onNodeWithTag("tasbeeh_tap_ring").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tasbeeh_count_text", useUnmergedTree = true).assertTextEquals("1")

        // Back to Tools Hub -> Prayer Tracker
        composeRule.onNodeWithTag("topbar_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tools_hub_list").performScrollToKey("tracker")
        composeRule.onNodeWithTag("hub_tool_tracker").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tool_tracker_view").assertIsDisplayed()
        composeRule.onNodeWithTag("tracker_row_fajr").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 / 5 PRAYED").assertIsDisplayed()

        // Back to Tools Hub -> Zakat Calculator
        composeRule.onNodeWithTag("topbar_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tools_hub_list").performScrollToKey("calculator")
        composeRule.onNodeWithTag("hub_tool_calculator").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tool_zakat_view").assertIsDisplayed()

        // 6. Navigate to Category-Based Settings -> Appearance -> Light Mode -> Back -> About -> Replay Onboarding
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_list").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_appearance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_appearance").assertIsDisplayed()
        composeRule.onNodeWithTag("accent_option_signal_red").assertDoesNotExist()
        composeRule.onNodeWithText("ACCENT COLOR").assertDoesNotExist()
        composeRule.onNodeWithText("INTERFACE FONT SIZE").assertDoesNotExist()
        composeRule.onNodeWithText("Dot-Matrix Card Accents").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_option_light").performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.ThemeMode.LIGHT, viewModel.uiState.value.settings.themeMode)

        // Back to category list -> verify Location & Notifications are removed and Prayer Calculation remains
        composeRule.onNodeWithTag("topbar_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_list").assertIsDisplayed()
        composeRule.onNodeWithText("05 // CATEGORIES").assertExists()
        composeRule.onNodeWithText("SYSTEM MODULES", substring = true).assertDoesNotExist()
        assertEquals(5, com.example.ui.screens.SettingsCategory.entries.size)
        composeRule.onNodeWithTag("settings_category_location").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_detail_location").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_category_notifications").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_detail_notifications").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_category_prayer_calculation").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_prayer_calculation").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_prayer_calculation").performScrollToKey("prayer_calculation_card")
        composeRule.onNodeWithTag("settings_calculation_method_button").assertIsDisplayed()
        composeRule.onNodeWithText("Aladhan", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("API", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("settings_gps_button").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_manual_location_button").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_city_picker_button").assertDoesNotExist()

        // Verify Privacy & Permissions category is hidden
        composeRule.onNodeWithTag("settings_category_privacy").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_detail_privacy").assertDoesNotExist()

        // Back to category list -> scroll to About SabrZen category, verify no Privacy Policy or stack details, and test Replay Onboarding
        composeRule.onNodeWithTag("topbar_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_list").performScrollToKey("about")
        composeRule.onNodeWithTag("settings_category_about").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_about").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_about").performScrollToKey("about_info")
        composeRule.onNodeWithText("ARCHITECTURE").assertDoesNotExist()
        composeRule.onNodeWithText("Kotlin", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Jetpack Compose", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("PRIVACY POLICY").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_detail_about").performScrollToKey("about_actions")
        composeRule.onNodeWithTag("replay_onboarding_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_screen").assertIsDisplayed()
    }

    @Test
    fun `qibla vibration respects silent ringer mode and system haptic setting`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        // Disabled system haptics should suppress vibration
        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0)
        assertFalse(LocationHelper.triggerSubtleQiblaVibration(context))

        // Silent ringer mode should suppress vibration even when haptics enabled
        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
        assertFalse(LocationHelper.triggerSubtleQiblaVibration(context))
    }

    @Test
    fun `dhaka local time is displayed using device Asia Dhaka timezone instead of Mecca`() {
        val originalTz = java.util.TimeZone.getDefault()
        try {
            val dhakaTz = java.util.TimeZone.getTimeZone("Asia/Dhaka")
            val riyadhTz = java.util.TimeZone.getTimeZone("Asia/Riyadh")
            java.util.TimeZone.setDefault(dhakaTz)

            val app = ApplicationProvider.getApplicationContext<Application>()
            // Ensure fresh preferences have no hardcoded Mecca defaults
            app.getSharedPreferences("sabrzen_prefs", Context.MODE_PRIVATE).edit().clear().commit()

            val viewModel = SabrZenViewModel(app)

            // Fixed instant: 2026-12-15 08:30:45 UTC -> 14:30:45 (02:30:45 PM) in Dhaka (UTC+6), 11:30:45 AM in Mecca (UTC+3)
            val fixedInstant = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(2026, java.util.Calendar.DECEMBER, 15, 8, 30, 45)
                set(java.util.Calendar.MILLISECOND, 0)
            }.time

            viewModel.refreshTimeAndPrayerData(fixedInstant)
            val initialState = viewModel.uiState.value

            // Graceful fallback when location permission is denied: no Mecca location/timezone
            assertFalse(initialState.settings.hasCoordinates)
            assertFalse(initialState.settings.location.contains("Mecca", ignoreCase = true))
            assertEquals("Asia/Dhaka", initialState.settings.timezone)
            assertEquals("Asia/Dhaka", initialState.prayerTimes.timezone)
            assertFalse(initialState.prayerTimes.isLocationAvailable)

            // Clock displays exact Dhaka time (02:30:45 PM), NOT Mecca time (11:30:45 AM)
            val expectedDhakaTime = java.text.SimpleDateFormat("hh:mm", java.util.Locale.US).apply {
                timeZone = dhakaTz
            }.format(fixedInstant)
            val expectedRiyadhTime = java.text.SimpleDateFormat("hh:mm", java.util.Locale.US).apply {
                timeZone = riyadhTz
            }.format(fixedInstant)

            assertEquals("02:30", expectedDhakaTime)
            assertEquals("11:30", expectedRiyadhTime)
            assertEquals(expectedDhakaTime, initialState.currentTimeText)
            assertEquals("45", initialState.currentSecondsText)
            assertEquals("PM", initialState.currentPeriodText)

            // Now set Dhaka geographic coordinates and verify prayer times reflect Dhaka, Bangladesh
            viewModel.updateSettings(
                initialState.settings.copy(
                    location = "Dhaka, Bangladesh",
                    latitude = 23.8103,
                    longitude = 90.4125,
                    hasCoordinates = true,
                    locationSource = com.example.data.LocationSource.AUTO_GPS
                )
            )
            viewModel.refreshTimeAndPrayerData(fixedInstant)
            val dhakaState = viewModel.uiState.value
            assertEquals("Dhaka, Bangladesh", dhakaState.prayerTimes.location)
            assertEquals("Asia/Dhaka", dhakaState.prayerTimes.timezone)
            assertEquals(expectedDhakaTime, dhakaState.currentTimeText)

            // Changing device timezone from America/New_York to Asia/Dhaka automatically refreshes time on foreground
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/New_York"))
            viewModel.refreshOnForeground()
            assertEquals("America/New_York", viewModel.uiState.value.prayerTimes.timezone)

            java.util.TimeZone.setDefault(dhakaTz)
            viewModel.refreshOnForeground()
            assertEquals("Asia/Dhaka", viewModel.uiState.value.prayerTimes.timezone)
            assertEquals("Asia/Dhaka", viewModel.uiState.value.settings.timezone)
        } finally {
            java.util.TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun `full quran has 114 surahs and 6236 ayahs with bengali meaning and recitation players work`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val quranRepo = com.example.data.QuranRepository(app)
        val surahs = quranRepo.loadAllSurahsSync()

        assertEquals(114, surahs.size)
        assertEquals(6236, surahs.sumOf { it.ayahs.size })
        assertEquals(6236, surahs.sumOf { it.numberOfAyahs })

        // Verify Bengali meaning and Arabic text are populated on Surah 1 and Surah 114
        val fatihah = surahs.first()
        assertEquals(1, fatihah.number)
        assertEquals(7, fatihah.ayahs.size)
        org.junit.Assert.assertTrue(fatihah.ayahs.first().bengaliTranslation.isNotBlank())
        org.junit.Assert.assertTrue(fatihah.ayahs.first().text.isNotBlank())

        val nas = surahs.last()
        assertEquals(114, nas.number)
        assertEquals(6, nas.ayahs.size)
        assertEquals(6236, nas.ayahs.last().number)
        org.junit.Assert.assertTrue(nas.ayahs.last().bengaliTranslation.isNotBlank())

        // Verify ViewModel + UI recitation flow (Mini Player -> Full Player -> Repeat -> Reciter)
        val viewModel = SabrZenViewModel(app)
        viewModel.completeOnboarding()

        val openPlayerSignal = androidx.compose.runtime.mutableIntStateOf(0)
        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            SabrZenTheme(themeMode = state.settings.themeMode) {
                SabrZenAppRoot(
                    viewModel = viewModel,
                    uiState = state,
                    skipSplashForTest = true,
                    openPlayerSignal = openPlayerSignal.intValue
                )
            }
        }
        composeRule.waitForIdle()

        // Navigate to Quran tab and trigger playback of Surah 1, Ayah 2
        composeRule.onNodeWithTag("nav_quran").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_screen").assertIsDisplayed()

        composeRule.runOnIdle {
            viewModel.playSurah(1, 2)
        }
        composeRule.waitForIdle()

        // Mini player should appear with Surah 1 Ayah 2 and transport/close controls
        composeRule.onNodeWithTag("quran_mini_player").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_player_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_player_next_button").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_player_close_button").assertIsDisplayed()
        assertEquals(1, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(2, viewModel.recitationState.value.currentAyahInSurah)

        // Expand Mini Player -> Full-Screen Player appears with SeekBar, Repeat, Reciter, Download & Multi-Translations (NO Tafsir)
        composeRule.onNodeWithTag("quran_mini_player").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_full_player").assertIsDisplayed()
        composeRule.onNodeWithTag("player_seek_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("player_repeat_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_download_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_active_ayah_card").assertExists()
        composeRule.onNodeWithTag("player_translations_card").assertExists()

        // Tafsir, multi-translation tabs, and redundant Ayah chip strip are absent in the simplified audio player
        composeRule.onNodeWithTag("player_tafsir_card").assertDoesNotExist()
        composeRule.onNodeWithTag("player_select_tafsir_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_ayah_strip").assertDoesNotExist()
        composeRule.onNodeWithTag("player_translation_tabs_row").assertDoesNotExist()
        composeRule.onNodeWithTag("player_surah_picker_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_ayah_picker_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_prev_surah_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_next_surah_button").assertIsDisplayed()

        // Only the single selected translation (default: Saheeh International) is rendered
        composeRule.onNodeWithTag("player_translation_item_sahih").performScrollTo().assertExists()
        composeRule.onNodeWithTag("player_translation_item_muhiuddin").assertDoesNotExist()
        assertEquals("sahih", viewModel.uiState.value.settings.selectedTranslationKey)

        // Cycle repeat mode: OFF -> REPEAT_AYAH -> REPEAT_SURAH
        composeRule.onNodeWithTag("player_repeat_button").performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.RecitationRepeatMode.REPEAT_AYAH, viewModel.recitationState.value.repeatMode)

        composeRule.onNodeWithTag("player_repeat_button").performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.RecitationRepeatMode.REPEAT_SURAH, viewModel.recitationState.value.repeatMode)

        // Select another Qari (Al-Husary)
        composeRule.onNodeWithTag("player_reciter_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reciter_option_ar.husary").performClick()
        composeRule.waitForIdle()
        assertEquals("ar.husary", viewModel.recitationState.value.selectedReciter.id)

        // Collapse full player back to Quran screen
        composeRule.onNodeWithTag("full_player_collapse_button").performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_mini_player").assertIsDisplayed()
        composeRule.onNodeWithTag("quran_full_player").assertDoesNotExist()

        // Notification tap signal reopens full player when a track is active
        composeRule.runOnIdle { openPlayerSignal.intValue += 1 }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_full_player").assertIsDisplayed()

        // Collapse again and tap close button to stop playback and dismiss mini player
        composeRule.onNodeWithTag("full_player_collapse_button").performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mini_player_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_mini_player").assertDoesNotExist()
        org.junit.Assert.assertFalse(viewModel.recitationState.value.hasActiveTrack)

        // Test auto-navigation to next Surah when repeat mode is OFF
        val nextSurah = com.example.audio.RecitationNavigator.nextSurahOnCompletion(
            currentSurahNumber = 1,
            repeatMode = com.example.data.RecitationRepeatMode.OFF,
            autoPlayNextSurah = true,
            totalSurahs = 114
        )
        assertEquals(2, nextSurah)
    }

    @Test
    fun `reader tafsir stays separate while surah player displays one translation configured in settings`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefsRepo = com.example.data.PreferencesRepository(app)
        val viewModel = SabrZenViewModel(app)

        // 1. Verify TafsirCatalog contains all requested authentic sources
        val sourceIds = com.example.data.TafsirCatalog.sources.map { it.id }
        org.junit.Assert.assertTrue("Must include Tafsir Ibn Kathir (169)", sourceIds.contains(169))
        org.junit.Assert.assertTrue("Must include Tafsir Al-Jalalayn (2001)", sourceIds.contains(2001))
        org.junit.Assert.assertTrue("Must include Tafsir As-Sa'di (91)", sourceIds.contains(91))
        org.junit.Assert.assertTrue("Must include Ma'arif al-Qur'an (168)", sourceIds.contains(168))
        org.junit.Assert.assertTrue("Must include Tafsir At-Tabari (15)", sourceIds.contains(15))

        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            SabrZenTheme(themeMode = state.settings.themeMode) {
                SabrZenAppRoot(
                    viewModel = viewModel,
                    uiState = state,
                    skipSplashForTest = true
                )
            }
        }
        composeRule.waitForIdle()

        // Skip onboarding if needed
        if (!viewModel.uiState.value.settings.onboardingCompleted) {
            composeRule.onNodeWithTag("onboarding_skip_button").performClick()
            composeRule.waitForIdle()
        }

        // Navigate to Quran tab
        composeRule.onNodeWithTag("nav_quran").performClick()
        composeRule.waitForIdle()

        // Open Surah Al-Fatihah (Surah 1)
        composeRule.onNodeWithTag("surah_item_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("surah_detail_screen").assertIsDisplayed()

        // 2. Tafsir Source selector bar is displayed in the reading view
        composeRule.onNodeWithTag("quran_select_tafsir_button").assertIsDisplayed()
        composeRule.onNodeWithTag("quran_select_tafsir_button").performClick()
        composeRule.waitForIdle()

        // Verify authentic sources appear in the selection dialog and switch to Tafsir As-Sa'di (91)
        composeRule.onNodeWithTag("tafsir_picker_list").performScrollToKey(91)
        composeRule.onNodeWithTag("tafsir_option_91").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(91, viewModel.tafsirState.value.selectedSource.id)
        assertEquals("Shaykh Abd ar-Rahman as-Sa'di", viewModel.tafsirState.value.selectedSource.author)

        // 3. Verify user's preferred Tafsir source was persisted to preferences
        val savedSettings = prefsRepo.loadSettings()
        assertEquals(91, savedSettings.selectedTafsirSourceId)

        // 4. Open Ayah 1 Tafsir accordion in Quran Reader, then open Ayah 2 and verify Ayah 1 collapses
        composeRule.onNodeWithTag("surah_detail_lazy_list").performScrollToKey(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ayah_tafsir_button_1").performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ayah_tafsir_expanded_1", useUnmergedTree = true).assertExists()

        composeRule.onNodeWithTag("surah_detail_lazy_list").performScrollToKey(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ayah_tafsir_button_2").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ayah_tafsir_expanded_2", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("surah_detail_lazy_list").performScrollToKey(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ayah_tafsir_expanded_1", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(1, viewModel.multiAyahTafsirMap.value.size)

        // 5. Tapping an Ayah card before starting the Surah does NOT start an individual Ayah player
        composeRule.onNodeWithTag("surah_detail_lazy_list").performScrollToKey(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ayah_card_2").performClick()
        composeRule.waitForIdle()
        assertFalse(viewModel.recitationState.value.hasActiveTrack)
        composeRule.onNodeWithTag("quran_mini_player").assertDoesNotExist()

        // 6. Playing the Surah via its single Play button starts continuously from Ayah 1 and highlights Ayah 1
        composeRule.onNodeWithTag("surah_detail_lazy_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("surah_detail_play_button").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(1, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(1, viewModel.recitationState.value.currentAyahInSurah)
        org.junit.Assert.assertTrue(viewModel.recitationState.value.isPlaying)
        composeRule.onNodeWithTag("quran_mini_player").assertIsDisplayed()
        composeRule.onNodeWithTag("surah_detail_lazy_list").performScrollToKey(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ayah_reciting_badge_1", useUnmergedTree = true).assertExists()

        // 7. Open the unified Full Player -> verify Tafsir is completely absent
        composeRule.onNodeWithTag("quran_mini_player").performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_full_player").assertIsDisplayed()
        composeRule.onNodeWithTag("player_tafsir_card").assertDoesNotExist()
        composeRule.onNodeWithTag("player_select_tafsir_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_single_tafsir_content").assertDoesNotExist()
        composeRule.onNodeWithTag("player_continuous_tafsir_list").assertDoesNotExist()

        // 8. Verify strictly ONE default translation is shown and switching replaces it without interrupting playback
        composeRule.onNodeWithTag("player_translation_tabs_row").assertDoesNotExist()
        composeRule.onNodeWithTag("player_translation_item_sahih").performScrollTo().assertExists()
        composeRule.onNodeWithTag("player_translation_item_muhiuddin").assertDoesNotExist()
        composeRule.onNodeWithTag("player_translation_item_abdel_haleem").assertDoesNotExist()
        org.junit.Assert.assertTrue(viewModel.translationsState.value.items.size <= 1)

        val surahBeforeSwitch = viewModel.recitationState.value.currentSurahNumber
        val ayahBeforeSwitch = viewModel.recitationState.value.currentAyahInSurah
        val playingBeforeSwitch = viewModel.recitationState.value.isPlaying

        composeRule.onNodeWithTag("player_select_translators_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SINGLE TRANSLATION • 8 SOURCES").assertExists()
        composeRule.onNodeWithTag("translator_lang_filter_all").assertExists()
        composeRule.onNodeWithTag("translator_lang_filter_bn").assertExists()
        composeRule.onNodeWithTag("translator_lang_filter_en").assertExists()
        listOf("ur", "id", "tr", "fr", "es", "hi", "ms", "ru").forEach { code ->
            composeRule.onNodeWithTag("translator_lang_filter_$code").assertDoesNotExist()
        }
        listOf("Urdu", "Indonesian", "Turkish", "French", "Spanish", "Hindi", "Malay", "Russian").forEach { lang ->
            composeRule.onNodeWithText(lang, substring = true, ignoreCase = true).assertDoesNotExist()
        }
        // Filter to English -> shows English translators and hides Bangla
        composeRule.onNodeWithTag("translator_lang_filter_en").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("translator_picker_list").performScrollToKey("sahih")
        composeRule.onNodeWithTag("translator_option_sahih").assertExists()
        composeRule.onNodeWithTag("translator_option_muhiuddin").assertDoesNotExist()
        // Filter to Bangla -> shows all Bangla translators and hides English
        composeRule.onNodeWithTag("translator_lang_filter_bn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("translator_option_sahih").assertDoesNotExist()
        composeRule.onNodeWithTag("translator_picker_list").performScrollToKey("taisirul")
        composeRule.onNodeWithTag("translator_option_taisirul").assertExists()
        composeRule.onNodeWithTag("translator_picker_list").performScrollToKey("zakaria")
        composeRule.onNodeWithTag("translator_option_zakaria").assertExists()
        composeRule.onNodeWithTag("translator_picker_list").performScrollToKey("muhiuddin")
        composeRule.onNodeWithTag("translator_option_muhiuddin").performClick()
        composeRule.waitForIdle()

        // Single-select picker closes automatically, persists one key, and keeps playback uninterrupted
        val updatedAfterPlayerPick = prefsRepo.loadSettings()
        assertEquals("muhiuddin", updatedAfterPlayerPick.selectedTranslationKey)
        assertEquals(setOf("muhiuddin"), updatedAfterPlayerPick.selectedTranslationKeys)
        assertEquals(surahBeforeSwitch, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(ayahBeforeSwitch, viewModel.recitationState.value.currentAyahInSurah)
        assertEquals(playingBeforeSwitch, viewModel.recitationState.value.isPlaying)
        composeRule.onNodeWithTag("translator_picker_list").assertDoesNotExist()
        composeRule.onNodeWithTag("player_translation_item_muhiuddin").performScrollTo().assertExists()
        composeRule.onNodeWithTag("player_translation_item_sahih").assertDoesNotExist()

        // 9. Advance to Ayah 2 and Ayah 3 via fixed Next button -> Ayah and single translation stay synchronized
        composeRule.onNodeWithTag("player_next_button").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(2, viewModel.recitationState.value.currentAyahInSurah)
        assertEquals(2, viewModel.translationsState.value.ayahNumberInSurah)
        assertEquals("muhiuddin", viewModel.translationsState.value.selectedKey)
        org.junit.Assert.assertTrue(viewModel.translationsState.value.items.size <= 1)
        composeRule.onNodeWithText("AYAH 1:2").assertExists()

        composeRule.onNodeWithTag("player_next_button").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(3, viewModel.recitationState.value.currentAyahInSurah)
        assertEquals(3, viewModel.translationsState.value.ayahNumberInSurah)
        composeRule.onNodeWithText("AYAH 1:3").assertExists()

        // 10. Switch translation source from Settings -> Quran Preferences while audio keeps playing
        composeRule.onNodeWithTag("full_player_collapse_button").performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_list").performScrollToKey("quran")
        composeRule.onNodeWithTag("settings_category_quran").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_quran").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_translation_source_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SINGLE TRANSLATION • 8 SOURCES").assertExists()
        composeRule.onNodeWithTag("translator_lang_filter_ur").assertDoesNotExist()
        composeRule.onNodeWithTag("translator_option_ur_jalandhry").assertDoesNotExist()
        composeRule.onNodeWithTag("translator_picker_list").performScrollToKey("clear_quran")
        composeRule.onNodeWithTag("translator_option_clear_quran").performClick()
        composeRule.waitForIdle()

        assertEquals("clear_quran", prefsRepo.loadSettings().selectedTranslationKey)
        assertEquals(setOf("clear_quran"), prefsRepo.loadSettings().selectedTranslationKeys)
        assertEquals(1, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(3, viewModel.recitationState.value.currentAyahInSurah)
        org.junit.Assert.assertTrue(viewModel.recitationState.value.isPlaying)

        // Reopen player via mini player -> displays only the new Settings-selected translation
        composeRule.onNodeWithTag("quran_mini_player").performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_translation_item_clear_quran").performScrollTo().assertExists()
        composeRule.onNodeWithTag("player_translation_item_muhiuddin").assertDoesNotExist()
        composeRule.onNodeWithTag("player_translation_item_sahih").assertDoesNotExist()

        // 11. Next Surah and Prev Surah controls navigate across Surahs starting from Ayah 1
        composeRule.onNodeWithTag("player_next_surah_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            viewModel.recitationState.value.currentSurahNumber == 2
        }
        composeRule.waitForIdle()
        assertEquals(2, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(1, viewModel.recitationState.value.currentAyahInSurah)

        composeRule.onNodeWithTag("player_prev_surah_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            viewModel.recitationState.value.currentSurahNumber == 1
        }
        composeRule.waitForIdle()
        assertEquals(1, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(1, viewModel.recitationState.value.currentAyahInSurah)
    }

    @Test
    fun `single global surah audio player supports sequential ayah navigation repeat wrap and auto-next toggle`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefsRepo = com.example.data.PreferencesRepository(app)
        val viewModel = SabrZenViewModel(app)
        viewModel.completeOnboarding()

        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            SabrZenTheme(themeMode = state.settings.themeMode) {
                SabrZenAppRoot(
                    viewModel = viewModel,
                    uiState = state,
                    skipSplashForTest = true
                )
            }
        }
        composeRule.waitForIdle()

        // Start Surah 1 (Al-Fatihah, 7 Ayahs) using the single global player
        composeRule.runOnIdle {
            viewModel.playSurah(1, 1)
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            viewModel.recitationState.value.hasActiveTrack
        }
        composeRule.waitForIdle()

        // Single mini player appears and tracks Surah 1, Ayah 1/7
        composeRule.onNodeWithTag("quran_mini_player").assertIsDisplayed()
        assertEquals(1, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(1, viewModel.recitationState.value.currentAyahInSurah)
        assertEquals(7, viewModel.recitationState.value.totalAyahsInSurah)

        // Expand global full player and verify single consistent seek bar + controls
        composeRule.onNodeWithTag("quran_mini_player").performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quran_full_player").assertIsDisplayed()
        composeRule.onNodeWithTag("player_seek_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("player_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_next_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_prev_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_repeat_button").assertIsDisplayed()

        // Toggle Auto-Next Surah OFF -> persisted and reflected in RecitationState
        composeRule.onNodeWithTag("player_auto_next_toggle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertFalse(viewModel.recitationState.value.autoPlayNextSurah)
        assertFalse(prefsRepo.loadSettings().autoPlayNextSurah)
        assertEquals(
            null,
            com.example.audio.RecitationNavigator.nextSurahOnCompletion(
                currentSurahNumber = 1,
                repeatMode = com.example.data.RecitationRepeatMode.OFF,
                autoPlayNextSurah = viewModel.recitationState.value.autoPlayNextSurah,
                totalSurahs = 114
            )
        )

        // Toggle Auto-Next Surah back ON -> moves to Surah 2 on completion
        composeRule.onNodeWithTag("player_auto_next_toggle").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(viewModel.recitationState.value.autoPlayNextSurah)
        assertEquals(
            2,
            com.example.audio.RecitationNavigator.nextSurahOnCompletion(
                currentSurahNumber = 1,
                repeatMode = com.example.data.RecitationRepeatMode.OFF,
                autoPlayNextSurah = viewModel.recitationState.value.autoPlayNextSurah,
                totalSurahs = 114
            )
        )

        // Cycle repeat mode to REPEAT_SURAH and verify Ayah wrap-around on Next/Previous within the same Surah
        composeRule.onNodeWithTag("player_repeat_button").performClick() // REPEAT_AYAH
        composeRule.onNodeWithTag("player_repeat_button").performClick() // REPEAT_SURAH
        composeRule.waitForIdle()
        assertEquals(com.example.data.RecitationRepeatMode.REPEAT_SURAH, viewModel.recitationState.value.repeatMode)

        // Previous from Ayah 1 in REPEAT_SURAH wraps to Ayah 7 of Surah 1
        composeRule.onNodeWithTag("player_prev_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(7, viewModel.recitationState.value.currentAyahInSurah)

        // Next from Ayah 7 in REPEAT_SURAH wraps back to Ayah 1 of Surah 1
        composeRule.onNodeWithTag("player_next_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(1, viewModel.recitationState.value.currentAyahInSurah)

        // Next sequentially advances to Ayah 2
        composeRule.onNodeWithTag("player_next_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(2, viewModel.recitationState.value.currentAyahInSurah)

        // Switching to Surah 114 uses the same global player
        composeRule.runOnIdle {
            viewModel.playSurah(114, 1)
        }
        composeRule.waitForIdle()
        assertEquals(114, viewModel.recitationState.value.currentSurahNumber)
        assertEquals(1, viewModel.recitationState.value.currentAyahInSurah)
        assertEquals(6, viewModel.recitationState.value.totalAyahsInSurah)
    }

    @Test
    fun `location ui is hidden while schedule deep-links to prayer calculation and backend coordinates persist`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("sabrzen_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val originalTz = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
            val viewModel = SabrZenViewModel(app)
            viewModel.completeOnboarding()

            composeRule.setContent {
                val state by viewModel.uiState.collectAsState()
                SabrZenTheme(themeMode = state.settings.themeMode) {
                    SabrZenAppRoot(
                        viewModel = viewModel,
                        uiState = state,
                        skipSplashForTest = true
                    )
                }
            }
            composeRule.waitForIdle()

            // Home hides location chip and GPS button
            composeRule.onNodeWithTag("home_use_gps_button").assertDoesNotExist()
            composeRule.onNodeWithTag("home_location_chip").assertDoesNotExist()

            // Qibla hides GPS action and location prompt card while keeping the compass dial
            composeRule.onNodeWithTag("nav_qibla").performClick()
            composeRule.mainClock.advanceTimeBy(350L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("qibla_compass_dial").assertIsDisplayed()
            composeRule.onNodeWithTag("qibla_sync_gps_button").assertDoesNotExist()
            composeRule.onNodeWithTag("qibla_location_prompt_card").assertDoesNotExist()
            composeRule.onNodeWithTag("qibla_location_setup_button").assertDoesNotExist()

            // Backend coordinates & custom timezone remain functional and persisted
            composeRule.runOnIdle {
                viewModel.updateSettings(
                    viewModel.uiState.value.settings.copy(
                        location = "New York, USA",
                        latitude = 40.7128,
                        longitude = -74.0060,
                        hasCoordinates = true,
                        locationSource = com.example.data.LocationSource.MANUAL,
                        timezone = "America/New_York",
                        calculationMethod = "ISNA"
                    )
                )
            }
            composeRule.waitForIdle()
            assertEquals("America/New_York", viewModel.uiState.value.prayerTimes.timezone)
            assertEquals("America/New_York", com.example.data.PreferencesRepository(app).loadSettings().timezone)
            org.junit.Assert.assertTrue(viewModel.uiState.value.qiblaBearing in 57.0..60.0)

            // ICU-based country timezone lookup resolves Japan & India accurately
            assertEquals("Asia/Tokyo", LocationHelper.suggestTimeZone(139.6917, "JP", "UTC"))
            assertEquals("Asia/Kolkata", LocationHelper.suggestTimeZone(77.2090, "IN", "UTC"))

            // Qibla updates bearing and distance from backend without rendering location or calibration clutter
            composeRule.onNodeWithText("58° NE").assertExists()
            composeRule.onNodeWithTag("qibla_distance_value").assertExists()
            composeRule.onNodeWithTag("qibla_calibrate_button").assertDoesNotExist()
            composeRule.onNodeWithText("New York, USA", substring = true).assertDoesNotExist()

            // Return to Home -> open schedule dialog and deep-link to Prayer Calculation settings
            composeRule.onNodeWithTag("nav_home").performClick()
            composeRule.mainClock.advanceTimeBy(350L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_use_gps_button").assertDoesNotExist()
            composeRule.onNodeWithTag("home_location_chip").assertDoesNotExist()
            composeRule.onNodeWithTag("home_screen").performScrollToIndex(2)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_next_prayer_card").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Daily Prayer Schedule").assertIsDisplayed()
            composeRule.onNodeWithText("IMSAK", ignoreCase = true).assertExists()
            composeRule.onNodeWithText("New York, USA", substring = true).assertDoesNotExist()
            composeRule.onNodeWithTag("schedule_location_settings_button").assertDoesNotExist()
            composeRule.onNodeWithTag("schedule_prayer_settings_button").performScrollTo().performClick()
            composeRule.mainClock.advanceTimeBy(350L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_detail_prayer_calculation").assertIsDisplayed()
        } finally {
            java.util.TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun `prayer times repository persists api cache across instances and preserves cache on failure`() =
        kotlinx.coroutines.runBlocking {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val settings = com.example.data.UserSettings(
                location = "Dhaka, Bangladesh",
                latitude = 23.8103,
                longitude = 90.4125,
                hasCoordinates = true,
                locationSource = com.example.data.LocationSource.MANUAL,
                timezone = "Asia/Dhaka",
                calculationMethod = "Karachi",
                madhab = "Hanafi"
            )
            val targetDate = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Dhaka")).apply {
                set(2026, java.util.Calendar.DECEMBER, 15, 12, 0, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.time
            var shouldFail = false
            var callCount = 0
            val fakeApi = object : com.example.data.AladhanApi {
                override suspend fun getTimings(
                    dateDdMmYyyy: String,
                    latitude: Double,
                    longitude: Double,
                    method: Int,
                    school: Int,
                    latitudeAdjustmentMethod: Int,
                    midnightMode: Int,
                    timezone: String?
                ): com.example.data.AladhanTimingsResponse {
                    callCount++
                    if (shouldFail) throw java.io.IOException("Simulated offline")
                    assertEquals("15-12-2026", dateDdMmYyyy)
                    assertEquals(1, method)
                    assertEquals(1, school)
                    return com.example.data.AladhanTimingsResponse(
                        code = 200,
                        status = "OK",
                        data = com.example.data.AladhanTimingsData(
                            timings = com.example.data.AladhanTimingsDto(
                                fajr = "05:11 (+06)",
                                sunrise = "06:33 (+06)",
                                dhuhr = "11:54 (+06)",
                                asr = "15:38 (+06)",
                                maghrib = "17:14 (+06)",
                                isha = "18:36 (+06)",
                                imsak = "05:01 (+06)",
                                firstThird = "21:40 (+06)",
                                midnight = "23:53 (+06)",
                                lastThird = "02:07 (+06)"
                            ),
                            meta = com.example.data.AladhanMetaDto(timezone = "Asia/Dhaka")
                        )
                    )
                }
            }

            val repo = com.example.data.PrayerTimesRepository(app, fakeApi)
            try {
                repo.clearCache()
                val now = 1_700_000_000_000L
                val first = repo.fetchTimings(settings, targetDate, forceRefresh = false, nowMillis = now)
                org.junit.Assert.assertTrue(first.isSuccess)
                assertEquals(1, callCount)
                org.junit.Assert.assertTrue(first.getOrThrow().isFromLiveSession)
                assertEquals("05:11", first.getOrThrow().fajr24)

                // Fresh hit skips network
                val cachedHit = repo.fetchTimings(settings, targetDate, forceRefresh = false, nowMillis = now + 60_000L)
                org.junit.Assert.assertTrue(cachedHit.isSuccess)
                assertEquals(1, callCount)

                // Fresh repository instance hydrates from disk as non-live cached
                val restartedRepo = com.example.data.PrayerTimesRepository(app, fakeApi)
                val hydrated = restartedRepo.getCachedDay(settings, targetDate)
                org.junit.Assert.assertNotNull(hydrated)
                assertFalse(hydrated!!.isFromLiveSession)
                assertEquals("05:11", hydrated.fajr24)

                // Force refresh failure preserves existing cached entry
                shouldFail = true
                val failed = restartedRepo.fetchTimings(settings, targetDate, forceRefresh = true, nowMillis = now + 120_000L)
                org.junit.Assert.assertTrue(failed.isFailure)
                assertEquals("05:11", restartedRepo.getCachedDay(settings, targetDate)?.fajr24)
            } finally {
                repo.clearCache()
            }
        }

    @Test
    fun `cached api prayer times hydrate home screen reformat 12h 24h and browse schedule days`() {
        val originalTz = java.util.TimeZone.getDefault()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefsRepo = com.example.data.PreferencesRepository(app)
        val prayerRepo = com.example.data.PrayerTimesRepository(app)
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Dhaka"))
            prefsRepo.clearAllData()
            prayerRepo.clearCache()

            val settings = com.example.data.UserSettings(
                userName = "Ayesha",
                onboardingCompleted = true,
                location = "Dhaka, Bangladesh",
                latitude = 23.8103,
                longitude = 90.4125,
                hasCoordinates = true,
                locationSource = com.example.data.LocationSource.MANUAL,
                timezone = "Asia/Dhaka",
                calculationMethod = "Karachi",
                madhab = "Hanafi",
                use24HourFormat = false
            )
            prefsRepo.saveSettings(settings)

            val tz = java.util.TimeZone.getTimeZone("Asia/Dhaka")
            val today = java.util.Date()
            val tomorrow = java.util.Calendar.getInstance(tz).apply {
                time = today
                add(java.util.Calendar.DAY_OF_YEAR, 1)
            }.time
            val todayParams = com.example.data.AladhanMapper.buildQueryParams(settings, today)
            val tomorrowParams = com.example.data.AladhanMapper.buildQueryParams(settings, tomorrow)
            val nowMs = System.currentTimeMillis()
            prayerRepo.putCachedDayForTestOrSync(
                todayParams.cacheKey,
                com.example.data.CachedPrayerDay(
                    dateKey = todayParams.dateDdMmYyyy,
                    fajr24 = "05:17",
                    sunrise24 = "06:35",
                    dhuhr24 = "11:59",
                    asr24 = "15:41",
                    maghrib24 = "17:19",
                    isha24 = "18:41",
                    imsak24 = "05:07",
                    firstThird24 = "21:44",
                    midnight24 = "23:57",
                    lastThird24 = "02:11",
                    timezone = "Asia/Dhaka",
                    methodName = "Karachi",
                    fetchedAtMillis = nowMs,
                    isFromLiveSession = false
                )
            )
            prayerRepo.putCachedDayForTestOrSync(
                tomorrowParams.cacheKey,
                com.example.data.CachedPrayerDay(
                    dateKey = tomorrowParams.dateDdMmYyyy,
                    fajr24 = "05:18",
                    sunrise24 = "06:36",
                    dhuhr24 = "12:00",
                    asr24 = "15:42",
                    maghrib24 = "17:20",
                    isha24 = "18:42",
                    imsak24 = "05:08",
                    firstThird24 = "21:45",
                    midnight24 = "23:58",
                    lastThird24 = "02:12",
                    timezone = "Asia/Dhaka",
                    methodName = "Karachi",
                    fetchedAtMillis = nowMs,
                    isFromLiveSession = false
                )
            )

            val viewModel = SabrZenViewModel(app)
            assertEquals("05:17 AM", viewModel.uiState.value.prayerTimes.fajr)
            assertEquals("05:19 PM", viewModel.uiState.value.prayerTimes.maghrib)
            assertEquals(com.example.data.PrayerTimeSource.API_CACHED, viewModel.uiState.value.prayerTimes.source)

            // Toggling 24H reformats cached API timings immediately without dropping API source
            viewModel.updateSettings(viewModel.uiState.value.settings.copy(use24HourFormat = true))
            assertEquals("05:17", viewModel.uiState.value.prayerTimes.fajr)
            assertEquals("17:19", viewModel.uiState.value.prayerTimes.maghrib)
            assertEquals(com.example.data.PrayerTimeSource.API_CACHED, viewModel.uiState.value.prayerTimes.source)

            composeRule.setContent {
                val uiState by viewModel.uiState.collectAsState()
                SabrZenTheme {
                    SabrZenAppRoot(viewModel = viewModel, uiState = uiState, skipSplashForTest = true)
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_screen").performScrollToIndex(2)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_refresh_prayers_button").assertExists()
            composeRule.onNodeWithTag("home_prayer_source_label").assertTextEquals("SAVED")
            composeRule.onNodeWithText("API", substring = true).assertDoesNotExist()
            composeRule.onNodeWithText("Aladhan", substring = true, ignoreCase = true).assertDoesNotExist()
            composeRule.onNodeWithTag("home_next_prayer_card").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("schedule_source_badge").assertExists()
            composeRule.onNode(hasText("SAVED") and hasAnyAncestor(isDialog())).assertExists()
            composeRule.onNode(hasText("API", substring = true) and hasAnyAncestor(isDialog())).assertDoesNotExist()
            composeRule.onNodeWithText("TODAY").assertIsDisplayed()
            composeRule.onNode(hasText("05:17") and hasAnyAncestor(isDialog())).assertExists()
            composeRule.onNodeWithText("FIRST THIRD OF NIGHT").assertExists()

            // Navigate to tomorrow and verify cached tomorrow Fajr (05:18)
            composeRule.onNodeWithTag("schedule_next_day_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("TOMORROW").assertIsDisplayed()
            composeRule.onNode(hasText("05:18") and hasAnyAncestor(isDialog())).assertExists()
            assertEquals("05:18", viewModel.scheduleDayState.value.prayerTimes.fajr)

            // Navigate back to today
            composeRule.onNodeWithTag("schedule_prev_day_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("TODAY").assertIsDisplayed()
            assertEquals("05:17", viewModel.scheduleDayState.value.prayerTimes.fajr)
        } finally {
            prayerRepo.clearCache()
            prefsRepo.clearAllData()
            java.util.TimeZone.setDefault(originalTz)
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h915dp-mdpi")
    fun `resume last played card bookmarks view and arabic typography defaults work`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefsRepo = com.example.data.PreferencesRepository(app)
        try {
            prefsRepo.clearAllData()
            prefsRepo.saveSettings(
                com.example.data.UserSettings(
                    onboardingCompleted = true
                )
            )
            // Verify improved Arabic default font size & Amiri RTL helper clamping
            assertEquals(26, com.example.data.UserSettings().fontSize)
            assertEquals(26, prefsRepo.loadSettings().fontSize)
            val clampedLow = com.example.ui.theme.SabrZenTypography.arabicAyahStyle(10, com.example.data.QuranScriptStyle.UTHMANI)
            val clampedHigh = com.example.ui.theme.SabrZenTypography.arabicAyahStyle(60, com.example.data.QuranScriptStyle.INDOPAK)
            assertEquals(18f, clampedLow.fontSize.value, 0.01f)
            assertEquals(40f, clampedHigh.fontSize.value, 0.01f)
            assertEquals(com.example.ui.theme.AmiriFontFamily, clampedLow.fontFamily)

            // Seed a saved playback bookmark and two bookmarked ayahs
            prefsRepo.savePlaybackBookmark(
                surahNumber = 2,
                ayahInSurah = 5,
                reciterId = "ar.alafasy",
                positionMs = 0L
            )
            prefsRepo.saveBookmarks(setOf("1:2", "2:255"))

            val viewModel = SabrZenViewModel(app)
            composeRule.setContent {
                val state by viewModel.uiState.collectAsState()
                SabrZenTheme(themeMode = state.settings.themeMode) {
                    SabrZenAppRoot(
                        viewModel = viewModel,
                        uiState = state,
                        skipSplashForTest = true
                    )
                }
            }
            composeRule.waitForIdle()

            // Navigate to Quran tab -> Resume Last Played card appears
            composeRule.onNodeWithTag("nav_quran").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("quran_resume_card").assertIsDisplayed()
            composeRule.onNodeWithTag("quran_resume_play_button").assertIsDisplayed()

            // Switch to SAVED tab -> dedicated Bookmarks list displays individual saved ayahs
            composeRule.onNodeWithText("SAVED (2)").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("quran_bookmarks_list").assertIsDisplayed()
            composeRule.onNodeWithTag("bookmark_item_1_2").assertIsDisplayed()
            composeRule.onNodeWithTag("bookmark_item_2_255").assertIsDisplayed()

            // Remove bookmark 1:2 -> list updates immediately to 1 saved ayah
            composeRule.onNodeWithTag("bookmark_remove_1_2").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("bookmark_item_1_2").assertDoesNotExist()
            composeRule.onNodeWithText("SAVED (1)").assertExists()

            // Tap remaining bookmark 2:255 -> opens Surah 2 detail view
            composeRule.onNodeWithTag("bookmark_item_2_255").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("surah_detail_screen").assertIsDisplayed()
        } finally {
            prefsRepo.clearAllData()
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h915dp-mdpi")
    fun `prayer tracker 30 day calendar persists counts and displays stats card`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefsRepo = com.example.data.PreferencesRepository(app)
        try {
            prefsRepo.clearAllData()
            val todayChecked = mapOf(
                "Fajr" to true,
                "Dhuhr" to true,
                "Asr" to true,
                "Maghrib" to true,
                "Isha" to true
            )
            prefsRepo.savePrayerTracker(todayChecked, streak = 1)
            val summary = prefsRepo.loadPrayerHistorySummary(todayChecked)
            assertEquals(30, summary.days.size)
            assertEquals(5, summary.days.last().completedCount)
            org.junit.Assert.assertTrue(summary.days.last().isToday)
            assertEquals(1, summary.perfectDays)
            assertEquals(5, summary.totalCompleted)
            assertEquals(1, summary.longestStreak)
            assertEquals(1, summary.currentStreak)

            prefsRepo.saveSettings(com.example.data.UserSettings(onboardingCompleted = true))
            val viewModel = SabrZenViewModel(app)
            composeRule.setContent {
                val state by viewModel.uiState.collectAsState()
                SabrZenTheme(themeMode = state.settings.themeMode) {
                    SabrZenAppRoot(
                        viewModel = viewModel,
                        uiState = state,
                        skipSplashForTest = true
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("nav_tools").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("tools_hub_list").performScrollToKey("tracker")
            composeRule.onNodeWithTag("hub_tool_tracker").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("tracker_30_day_calendar").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("tracker_selected_day_label").assertIsDisplayed()
            composeRule.onNodeWithText("30-DAY STREAK // STATS").assertIsDisplayed()
        } finally {
            prefsRepo.clearAllData()
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h915dp-mdpi")
    fun `geolocation prayer times accuracy and minimalist qibla enable location flow work`() {
        val originalTz = java.util.TimeZone.getDefault()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefsRepo = com.example.data.PreferencesRepository(app)
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Dhaka"))
            prefsRepo.clearAllData()
            prefsRepo.saveSettings(com.example.data.UserSettings(onboardingCompleted = true))

            // Verify accurate Qibla great-circle bearing & Haversine distance
            val dhakaBearing = com.example.data.PrayerCalculator.calculateQiblaDirection(23.8103, 90.4125)
            val dhakaDist = com.example.data.PrayerCalculator.calculateDistanceToKaaba(23.8103, 90.4125)
            org.junit.Assert.assertTrue("Dhaka Qibla bearing ~277° W: $dhakaBearing", dhakaBearing in 275.0..280.0)
            org.junit.Assert.assertTrue("Dhaka distance ~5176 km: $dhakaDist", dhakaDist in 5100..5250)

            val nyBearing = com.example.data.PrayerCalculator.calculateQiblaDirection(40.7128, -74.0060)
            org.junit.Assert.assertTrue("New York Qibla bearing ~58.5° NE: $nyBearing", nyBearing in 57.0..60.0)

            val kaabaDist = com.example.data.PrayerCalculator.calculateDistanceToKaaba(21.422487, 39.826206)
            assertEquals(0, kaabaDist)

            // Verify chronological astronomical prayer times order & Hanafi Asr later than Shafi'i
            val shafiSettings = com.example.data.UserSettings(
                location = "Dhaka, Bangladesh",
                latitude = 23.8103,
                longitude = 90.4125,
                hasCoordinates = true,
                timezone = "Asia/Dhaka",
                calculationMethod = "Karachi",
                madhab = "Shafi",
                use24HourFormat = true
            )
            val hanafiSettings = shafiSettings.copy(madhab = "Hanafi")
            val fixedDate = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Dhaka")).apply {
                set(2026, java.util.Calendar.JUNE, 15, 12, 0, 0)
            }.time
            val shafiTimes = com.example.data.PrayerCalculator.getPrayerTimes(shafiSettings, fixedDate)
            val hanafiTimes = com.example.data.PrayerCalculator.getPrayerTimes(hanafiSettings, fixedDate)

            val fajrSec = com.example.data.PrayerCalculator.parseTimeToSeconds(shafiTimes.fajr)!!
            val sunriseSec = com.example.data.PrayerCalculator.parseTimeToSeconds(shafiTimes.sunrise)!!
            val dhuhrSec = com.example.data.PrayerCalculator.parseTimeToSeconds(shafiTimes.dhuhr)!!
            val asrShafiSec = com.example.data.PrayerCalculator.parseTimeToSeconds(shafiTimes.asr)!!
            val asrHanafiSec = com.example.data.PrayerCalculator.parseTimeToSeconds(hanafiTimes.asr)!!
            val maghribSec = com.example.data.PrayerCalculator.parseTimeToSeconds(shafiTimes.maghrib)!!
            val ishaSec = com.example.data.PrayerCalculator.parseTimeToSeconds(shafiTimes.isha)!!
            org.junit.Assert.assertTrue(fajrSec < sunriseSec && sunriseSec < dhuhrSec && dhuhrSec < asrShafiSec && asrShafiSec < maghribSec && maghribSec < ishaSec)
            org.junit.Assert.assertTrue("Hanafi Asr must be later than Shafi'i Asr", asrHanafiSec > asrShafiSec)

            // Verify UI shows minimal Enable Location cue when coordinates are missing, then hides it once GPS resolves
            val viewModel = SabrZenViewModel(app)
            composeRule.setContent {
                val state by viewModel.uiState.collectAsState()
                SabrZenTheme(themeMode = state.settings.themeMode) {
                    SabrZenAppRoot(
                        viewModel = viewModel,
                        uiState = state,
                        skipSplashForTest = true
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("home_refresh_prayers_button").assertExists()
            composeRule.onNodeWithTag("home_prayer_location_hint").assertExists()

            composeRule.onNodeWithTag("nav_qibla").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("qibla_enable_location_button").assertIsDisplayed()

            // Simulate GPS fix arriving -> button hides and accurate Qibla direction/distance appear
            composeRule.runOnIdle {
                viewModel.applyGpsLocation(
                    com.example.data.GeoLocationResult(
                        latitude = 23.8103,
                        longitude = 90.4125,
                        altitudeMeters = 8.0,
                        accuracyMeters = 12f,
                        label = "Dhaka, Bangladesh",
                        countryCode = "BD"
                    )
                )
            }
            composeRule.waitForIdle()
            val expectedDhakaLabel = "${kotlin.math.round(dhakaBearing).toInt()}° ${com.example.data.PrayerCalculator.getCompassCardinal(dhakaBearing)}"
            composeRule.onNodeWithTag("qibla_enable_location_button").assertDoesNotExist()
            composeRule.onNodeWithText(expectedDhakaLabel).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("qibla_distance_value").performScrollTo().assertIsDisplayed()

            // Back to Home -> location hint is gone now that accurate GPS coordinates are set
            composeRule.onNodeWithTag("nav_home").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_prayer_location_hint").assertDoesNotExist()
        } finally {
            prefsRepo.clearAllData()
            java.util.TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun `adhan alert styles and upcoming alarm computation work accurately`() {
        assertEquals(
            com.example.alerts.AdhanAlertStyle.CHIME_VIBRATE,
            com.example.alerts.AdhanAlertStyle.fromStoredValue("Chime & Vibrate")
        )
        assertEquals(
            com.example.alerts.AdhanAlertStyle.SILENT,
            com.example.alerts.AdhanAlertStyle.fromStoredValue("Silent")
        )
        assertEquals(
            com.example.alerts.AdhanAlertStyle.FULL_ALARM,
            com.example.alerts.AdhanAlertStyle.fromStoredValue("full_alarm")
        )
        assertEquals(
            com.example.alerts.AdhanAlertStyle.VIBRATE_ONLY,
            com.example.alerts.AdhanAlertStyle.fromStoredValue("Vibrate Only")
        )
        assertEquals(
            com.example.alerts.AdhanAlertStyle.CHIME_VIBRATE,
            com.example.alerts.AdhanAlertStyle.fromStoredValue("unknown_style")
        )

        val dhakaTz = java.util.TimeZone.getTimeZone("Asia/Dhaka")
        val nowMillis = java.util.Calendar.getInstance(dhakaTz).apply {
            set(2026, java.util.Calendar.JUNE, 15, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val baseSettings = com.example.data.UserSettings(
            location = "Dhaka, Bangladesh",
            latitude = 23.8103,
            longitude = 90.4125,
            hasCoordinates = true,
            timezone = "Asia/Dhaka",
            prayerAlertsEnabled = false,
            enabledPrayerAlerts = setOf("Fajr", "Maghrib"),
            reminderLeadMinutes = 10
        )

        // Disabled -> no alarms scheduled
        assertEquals(0, com.example.alerts.PrayerAlarmScheduler.computeUpcomingAlarms(baseSettings, nowMillis).size)

        // Enabled subset with 10m advance reminder -> 2 exact + 2 pre-reminders = 4 alarms
        val enabled = baseSettings.copy(prayerAlertsEnabled = true)
        val alarms = com.example.alerts.PrayerAlarmScheduler.computeUpcomingAlarms(enabled, nowMillis)
        assertEquals(4, alarms.size)
        org.junit.Assert.assertTrue(alarms.all { it.triggerAtMillis > nowMillis })
        org.junit.Assert.assertTrue(alarms.all { it.prayerName in setOf("Fajr", "Maghrib") })

        val maghribExact = alarms.first { it.prayerName == "Maghrib" && !it.isPreReminder }
        val maghribPre = alarms.first { it.prayerName == "Maghrib" && it.isPreReminder }
        assertEquals(10 * 60_000L, maghribExact.triggerAtMillis - maghribPre.triggerAtMillis)

        // Fajr has already passed at 10:00 AM, so it must roll forward to tomorrow (> 12h away)
        val fajrExact = alarms.first { it.prayerName == "Fajr" && !it.isPreReminder }
        org.junit.Assert.assertTrue(
            "Passed Fajr should roll to tomorrow",
            fajrExact.triggerAtMillis - nowMillis > 12L * 3600_000L
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h915dp-mdpi")
    fun `prayer alerts settings persist and expose zero api terminology`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefsRepo = com.example.data.PreferencesRepository(app)
        prefsRepo.clearAllData()
        try {
            val saved = com.example.data.UserSettings(
                onboardingCompleted = true,
                prayerAlertsEnabled = true,
                enabledPrayerAlerts = setOf("Fajr", "Dhuhr", "Isha"),
                adhanAlertStyle = com.example.alerts.AdhanAlertStyle.GENTLE_BELL.label,
                reminderLeadMinutes = 15
            )
            prefsRepo.saveSettings(saved)
            val loaded = prefsRepo.loadSettings()
            assertEquals(setOf("Fajr", "Dhuhr", "Isha"), loaded.enabledPrayerAlerts)
            assertEquals(com.example.alerts.AdhanAlertStyle.GENTLE_BELL.label, loaded.adhanAlertStyle)
            assertEquals(15, loaded.reminderLeadMinutes)

            val viewModel = SabrZenViewModel(app)
            composeRule.setContent {
                val state by viewModel.uiState.collectAsState()
                SabrZenTheme(themeMode = state.settings.themeMode) {
                    SabrZenAppRoot(
                        viewModel = viewModel,
                        uiState = state,
                        skipSplashForTest = true
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("nav_settings").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_category_prayer_calculation").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("settings_detail_prayer_calculation").performScrollToKey("prayer_alerts_card")
            composeRule.onNodeWithTag("prayer_alerts_card").assertIsDisplayed()
            composeRule.onNodeWithTag("prayer_alerts_toggle").assertExists()

            // Toggle Fajr off and select Full Alarm + 10m advance reminder
            composeRule.onNodeWithTag("prayer_alert_chip_fajr").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertFalse(viewModel.uiState.value.settings.enabledPrayerAlerts.contains("Fajr"))

            composeRule.onNodeWithTag("adhan_style_option_full_alarm").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals(
                com.example.alerts.AdhanAlertStyle.FULL_ALARM.label,
                viewModel.uiState.value.settings.adhanAlertStyle
            )

            composeRule.onNodeWithTag("lead_time_option_10").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals(10, viewModel.uiState.value.settings.reminderLeadMinutes)

            composeRule.onNodeWithTag("preview_adhan_alert_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Aladhan", substring = true, ignoreCase = true).assertDoesNotExist()
            composeRule.onNodeWithText("API", substring = true).assertDoesNotExist()
        } finally {
            prefsRepo.clearAllData()
        }
    }
}
