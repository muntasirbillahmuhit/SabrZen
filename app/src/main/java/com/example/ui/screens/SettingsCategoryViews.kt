package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.alerts.AdhanAlertStyle
import com.example.alerts.PrayerAlarmScheduler
import com.example.data.*
import com.example.ui.designsystem.*
import com.example.ui.theme.SabrZenThemeTokens
import com.example.ui.theme.SabrZenTypography

enum class SettingsCategory(
    val id: String,
    val indexLabel: String,
    val title: String,
    val description: String,
    val icon: ImageVector
) {
    APPEARANCE(
        id = "appearance",
        indexLabel = "01",
        title = "Appearance",
        description = "Theme mode & greeting display",
        icon = SabrZenIcons.Palette
    ),
    PRAYER_CALCULATION(
        id = "prayer_calculation",
        indexLabel = "02",
        title = "Prayer Calculation",
        description = "Calculation method, madhab, exact alarms & Adhan styles",
        icon = SabrZenIcons.Clock
    ),
    QURAN(
        id = "quran",
        indexLabel = "03",
        title = "Quran Preferences",
        description = "Script style, Arabic size, translation & tajweed",
        icon = SabrZenIcons.Quran
    ),
    LANGUAGE_REGION(
        id = "language",
        indexLabel = "04",
        title = "Language & Region",
        description = "App language, Arabic labels, date & time format",
        icon = SabrZenIcons.Language
    ),
    ABOUT(
        id = "about",
        indexLabel = "05",
        title = "About SabrZen",
        description = "Version, app info, terms & onboarding",
        icon = SabrZenIcons.Info
    )
}

private val MADHAB_OPTIONS = listOf("Shafi'i", "Hanafi")
private val APP_LANGUAGES = listOf("English", "Bilingual (EN/AR)")

private fun applyTranslationSelection(settings: UserSettings, key: String): UserSettings {
    val edition = TranslationCatalog.resolveSingle(key)
    return settings.copy(
        selectedTranslationKey = edition.key,
        selectedTranslationKeys = setOf(edition.key),
        translationLanguage = TranslationCatalog.displayLabel(edition)
    )
}

@Composable
internal fun CategoryIntroHeader(category: SettingsCategory) {
    val tokens = SabrZenThemeTokens.colors
    SabrZenCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(
            text = "SECTION // ${category.indexLabel}",
            style = SabrZenTypography.dotLabel,
            color = tokens.signalRed
        )
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.dp, color = tokens.borderSubtle)
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.signalRedContainer)
                    .border(1.dp, tokens.signalRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = tokens.signalRed,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = category.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            }
        }
    }
}

@Composable
internal fun AppearanceCategoryContent(
    settings: UserSettings,
    onUpdateSettings: (UserSettings) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_detail_appearance"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { CategoryIntroHeader(SettingsCategory.APPEARANCE) }

        item {
            SabrZenCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                SectionMicroLabel("THEME MODE")
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val label = if (mode == ThemeMode.SYSTEM) "SYSTEM DEFAULT" else "${mode.label.uppercase()} MODE"
                        SettingsPillButton(
                            label = label,
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings(settings.copy(themeMode = mode)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        item {
            SabrZenCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                SectionMicroLabel("APP DISPLAY PREFERENCES")
                Spacer(modifier = Modifier.height(10.dp))
                SettingsInlineInputRow(
                    label = "GREETING NAME",
                    value = settings.userName,
                    onValueChange = { onUpdateSettings(settings.copy(userName = it)) },
                    placeholder = "Traveler",
                    testTag = "settings_name_input"
                )
            }
        }
    }
}

@Composable
internal fun PrayerCalculationCategoryContent(
    settings: UserSettings,
    onUpdateSettings: (UserSettings) -> Unit
) {
    val tokens = SabrZenThemeTokens.colors
    var showMethodPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_detail_prayer_calculation"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "prayer_calculation_intro") { CategoryIntroHeader(SettingsCategory.PRAYER_CALCULATION) }

        item(key = "prayer_calculation_card") {
            val methodSpec = PrayerCalculator.resolveCalculationMethod(settings.calculationMethod)
            SabrZenCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                SettingsActionRow(
                    label = "PRAYER CALCULATION METHOD",
                    value = methodSpec.displayName,
                    onClick = { showMethodPicker = true },
                    modifier = Modifier.testTag("settings_calculation_method_button")
                )
                Text(
                    text = "${methodSpec.summary} • ${methodSpec.region}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )

                Spacer(modifier = Modifier.height(10.dp))
                DotMatrixDivider()
                Spacer(modifier = Modifier.height(12.dp))

                SectionMicroLabel("ASR MADHAB (JURISTIC SCHOOL)")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MADHAB_OPTIONS.forEach { option ->
                        SettingsPillButton(
                            label = option.uppercase(),
                            selected = settings.madhab.equals(option, ignoreCase = true),
                            onClick = { onUpdateSettings(settings.copy(madhab = option)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                DotMatrixDivider()
                Spacer(modifier = Modifier.height(12.dp))

                SectionMicroLabel("HIGH LATITUDE ADJUSTMENT")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Applies automatically above 48° latitude when twilight is absent or exceeds the selected night portion.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HighLatitudeRule.entries.forEach { rule ->
                        SettingsPillButton(
                            label = rule.label.uppercase(),
                            selected = settings.highLatitudeRule == rule,
                            onClick = { onUpdateSettings(settings.copy(highLatitudeRule = rule)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Prayer times follow your selected method, madhab, and high-latitude rule, and stay available offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            }
        }

        item(key = "prayer_alerts_card") {
            PrayerAlertsSettingsCard(
                settings = settings,
                onUpdateSettings = onUpdateSettings
            )
        }
    }

    if (showMethodPicker) {
        val currentSpec = PrayerCalculator.resolveCalculationMethod(settings.calculationMethod)
        SabrZenDialog(
            title = "Calculation Method",
            subtitle = "FAJR & ISHA ANGLES",
            onDismissRequest = { showMethodPicker = false }
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .testTag("calculation_method_picker_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(IslamicData.calculationMethods, key = { it }) { method ->
                    val spec = PrayerCalculator.resolveCalculationMethod(method)
                    val isSelected = currentSpec.displayName == spec.displayName
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) tokens.signalRedContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                onUpdateSettings(settings.copy(calculationMethod = method))
                                showMethodPicker = false
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.displayName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (isSelected) tokens.signalRed else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${spec.summary} • ${spec.region}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = SabrZenIcons.Check,
                                contentDescription = "Selected",
                                tint = tokens.signalRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuranCategoryContent(
    settings: UserSettings,
    onUpdateSettings: (UserSettings) -> Unit
) {
    val tokens = SabrZenThemeTokens.colors
    var showTranslationPicker by remember { mutableStateOf(false) }
    val selectedEdition = remember(settings.selectedTranslationKey) {
        TranslationCatalog.resolveSingle(settings.selectedTranslationKey)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_detail_quran"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { CategoryIntroHeader(SettingsCategory.QURAN) }

        item {
            SabrZenCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                SectionMicroLabel("QURAN SCRIPT SELECTION")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuranScriptStyle.entries.forEach { style ->
                        SettingsPillButton(
                            label = style.label.uppercase(),
                            selected = settings.quranScript == style,
                            onClick = { onUpdateSettings(settings.copy(quranScript = style)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                DotMatrixDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionMicroLabel("ARABIC FONT SIZE")
                    DotMatrixBadge(text = "${settings.fontSize}", accentRed = true)
                }
                Slider(
                    value = settings.fontSize.toFloat().coerceIn(20f, 38f),
                    onValueChange = { value ->
                        onUpdateSettings(settings.copy(fontSize = (value / 2f).toInt() * 2))
                    },
                    valueRange = 20f..38f,
                    steps = 8,
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.signalRed,
                        activeTrackColor = tokens.signalRed,
                        inactiveTrackColor = tokens.borderSubtle
                    )
                )

                val sampleText = if (settings.quranScript == QuranScriptStyle.SIMPLE) {
                    "بسم الله الرحمن الرحيم"
                } else {
                    "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = sampleText,
                        style = SabrZenTypography.arabicAyahStyle(
                            fontSizeSp = settings.fontSize,
                            scriptStyle = settings.quranScript
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            SabrZenCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                SettingsActionRow(
                    label = "TRANSLATION SOURCE",
                    value = selectedEdition.author,
                    subtitle = "${selectedEdition.languageName} • ${if (selectedEdition.isBundled) "Offline ready" else "Online"} • Player & reader",
                    onClick = { showTranslationPicker = true },
                    modifier = Modifier.testTag("settings_translation_source_button")
                )
                DotMatrixDivider()
                SettingsSwitchRow(
                    title = "Show Translation",
                    subtitle = "Display verse translation beneath Arabic text",
                    checked = settings.showTranslation,
                    onCheckedChange = { onUpdateSettings(settings.copy(showTranslation = it)) }
                )
                DotMatrixDivider()
                SettingsSwitchRow(
                    title = "Transliteration",
                    subtitle = "Latin pronunciation guide for each Ayah",
                    checked = settings.showTransliteration,
                    onCheckedChange = { onUpdateSettings(settings.copy(showTransliteration = it)) }
                )
                DotMatrixDivider()
                SettingsSwitchRow(
                    title = "Tajweed Display",
                    subtitle = "Highlight elongation & pause marks in accent color",
                    checked = settings.showTajweed,
                    onCheckedChange = { onUpdateSettings(settings.copy(showTajweed = it)) }
                )
                DotMatrixDivider()
                SettingsSwitchRow(
                    title = "Keep Screen On",
                    subtitle = "Prevent sleep while reading inside a Surah",
                    checked = settings.keepScreenOnReading,
                    onCheckedChange = { onUpdateSettings(settings.copy(keepScreenOnReading = it)) }
                )
                DotMatrixDivider()
                SettingsSwitchRow(
                    title = "Auto-Play Next Surah",
                    subtitle = "Automatically start the next Surah when recitation completes",
                    checked = settings.autoPlayNextSurah,
                    onCheckedChange = { onUpdateSettings(settings.copy(autoPlayNextSurah = it)) }
                )
            }
        }
    }

    if (showTranslationPicker) {
        TranslatorPickerDialog(
            editions = TranslationCatalog.editions,
            selectedKey = selectedEdition.key,
            onSelectEdition = { key ->
                onUpdateSettings(applyTranslationSelection(settings, key))
                showTranslationPicker = false
            },
            onDismiss = { showTranslationPicker = false }
        )
    }
}


@Composable
internal fun LanguageRegionCategoryContent(
    settings: UserSettings,
    onUpdateSettings: (UserSettings) -> Unit
) {
    var showTranslationPicker by remember { mutableStateOf(false) }
    val selectedEdition = remember(settings.selectedTranslationKey) {
        TranslationCatalog.resolveSingle(settings.selectedTranslationKey)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_detail_language"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { CategoryIntroHeader(SettingsCategory.LANGUAGE_REGION) }

        item {
            SabrZenCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                SectionMicroLabel("APP LANGUAGE")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    APP_LANGUAGES.forEach { lang ->
                        SettingsPillButton(
                            label = lang.uppercase(),
                            selected = settings.appLanguage == lang,
                            onClick = { onUpdateSettings(settings.copy(appLanguage = lang)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                DotMatrixDivider()
                SettingsSwitchRow(
                    title = "Arabic Script Labels",
                    subtitle = "Show Arabic prayer & greeting headers on Home",
                    checked = settings.arabicLabelsEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(arabicLabelsEnabled = it)) }
                )
                DotMatrixDivider()
                SettingsActionRow(
                    label = "TRANSLATION SOURCE",
                    value = selectedEdition.author,
                    subtitle = "${selectedEdition.languageName} • ${if (selectedEdition.isBundled) "Offline ready" else "Online"}",
                    onClick = { showTranslationPicker = true },
                    modifier = Modifier.testTag("settings_language_translation_source_button")
                )
            }
        }

        item {
            SabrZenCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                SectionMicroLabel("DATE FORMAT")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateFormatOption.entries.forEach { option ->
                        SettingsPillButton(
                            label = option.label.uppercase(),
                            selected = settings.dateFormat == option,
                            onClick = { onUpdateSettings(settings.copy(dateFormat = option)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                DotMatrixDivider()
                Spacer(modifier = Modifier.height(12.dp))

                SectionMicroLabel("TIME FORMAT")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsPillButton(
                        label = "12-HOUR (AM/PM)",
                        selected = !settings.use24HourFormat,
                        onClick = { onUpdateSettings(settings.copy(use24HourFormat = false)) },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsPillButton(
                        label = "24-HOUR (HH:MM)",
                        selected = settings.use24HourFormat,
                        onClick = { onUpdateSettings(settings.copy(use24HourFormat = true)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showTranslationPicker) {
        TranslatorPickerDialog(
            editions = TranslationCatalog.editions,
            selectedKey = selectedEdition.key,
            onSelectEdition = { key ->
                onUpdateSettings(applyTranslationSelection(settings, key))
                showTranslationPicker = false
            },
            onDismiss = { showTranslationPicker = false }
        )
    }
}

@Composable
internal fun AboutCategoryContent(
    onReplayOnboarding: () -> Unit
) {
    val tokens = SabrZenThemeTokens.colors
    var showTermsDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_detail_about"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "about_intro") { CategoryIntroHeader(SettingsCategory.ABOUT) }

        item(key = "about_info") {
            SabrZenCard(
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SabrZenLogoMark(modifier = Modifier.size(44.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SabrZen",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Find Peace. Live Islam.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.signalRed
                        )
                    }
                    DotMatrixBadge(
                        text = "v${BuildConfig.VERSION_NAME}",
                        accentRed = false
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                DotMatrixDivider()
                Spacer(modifier = Modifier.height(12.dp))
                AboutMetaRow("APP VERSION", BuildConfig.VERSION_NAME)
                Spacer(modifier = Modifier.height(8.dp))
                AboutMetaRow("CREATED BY", "SabrZen Studio")
            }
        }

        item(key = "about_actions") {
            SabrZenCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                SettingsActionRow(
                    label = "TERMS & CONDITIONS",
                    value = "View",
                    onClick = { showTermsDialog = true }
                )
                DotMatrixDivider()
                Spacer(modifier = Modifier.height(10.dp))
                SabrZenButton(
                    text = "Replay Onboarding",
                    onClick = onReplayOnboarding,
                    style = SabrZenButtonStyle.OUTLINED,
                    leadingIcon = SabrZenIcons.Restart,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "replay_onboarding_button"
                )
            }
        }
    }

    if (showTermsDialog) {
        SabrZenDialog(
            title = "Terms & Conditions",
            subtitle = "SABRZEN // USAGE NOTICE",
            onDismissRequest = { showTermsDialog = false }
        ) {
            Text(
                text = "Prayer times and Qibla directions follow established calculation methods. Please verify exact times with your local mosque and move your phone in a figure-8 motion if the compass needs calibration.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AboutMetaRow(label: String, value: String) {
    val tokens = SabrZenThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = SabrZenTypography.dotLabel,
            color = tokens.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SectionMicroLabel(text: String) {
    Text(
        text = text,
        style = SabrZenTypography.dotLabel,
        color = SabrZenThemeTokens.colors.textMuted
    )
}

@Composable
private fun SettingsPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = SabrZenThemeTokens.colors
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else tokens.borderSubtle,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingsActionRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val tokens = SabrZenThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = SabrZenTypography.dotLabel,
                color = tokens.textMuted
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 8.dp).widthIn(max = 200.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = SabrZenIcons.ChevronRight,
                contentDescription = "Open selector",
                tint = tokens.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    val tokens = SabrZenThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = tokens.signalRed,
                uncheckedThumbColor = tokens.textMuted,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrayerAlertsSettingsCard(
    settings: UserSettings,
    onUpdateSettings: (UserSettings) -> Unit
) {
    val tokens = SabrZenThemeTokens.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var exactAlarmGranted by remember {
        mutableStateOf(PrayerAlarmScheduler.canScheduleExactAlarms(context))
    }
    var notificationGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var previewFeedback by remember { mutableStateOf<String?>(null) }
    var pendingPreviewAfterPermission by remember { mutableStateOf(false) }

    val selectedStyle = remember(settings.adhanAlertStyle) {
        AdhanAlertStyle.fromStoredValue(settings.adhanAlertStyle)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAlarmGranted = PrayerAlarmScheduler.canScheduleExactAlarms(context)
                notificationGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationGranted = granted
        if (granted && pendingPreviewAfterPermission) {
            pendingPreviewAfterPermission = false
            val sent = PrayerAlarmScheduler.sendTestNotification(context, selectedStyle)
            previewFeedback = if (sent) "Preview sent (${selectedStyle.label})"
            else "Allow notifications to preview alerts"
        } else if (!granted && pendingPreviewAfterPermission) {
            pendingPreviewAfterPermission = false
            previewFeedback = "Notification permission is required for alerts"
        }
    }

    SabrZenCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("prayer_alerts_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionMicroLabel("PRAYER ALARMS & ADHAN")
            DotMatrixBadge(
                text = if (settings.prayerAlertsEnabled) {
                    if (exactAlarmGranted) "EXACT ON" else "FLEXIBLE"
                } else "OFF",
                accentRed = settings.prayerAlertsEnabled
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        SettingsSwitchRow(
            title = "Exact Prayer Alarms",
            subtitle = "Background reminders at each enabled prayer time, even when the app is closed.",
            checked = settings.prayerAlertsEnabled,
            switchTestTag = "prayer_alerts_toggle",
            onCheckedChange = { enabled ->
                previewFeedback = null
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                onUpdateSettings(settings.copy(prayerAlertsEnabled = enabled))
            }
        )

        if (settings.prayerAlertsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmGranted) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.signalRedContainer)
                    .border(1.dp, tokens.signalRed.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .clickable {
                        runCatching {
                            context.startActivity(PrayerAlarmScheduler.exactAlarmSettingsIntent(context))
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("exact_alarm_permission_button"),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "ALLOW EXACT ALARMS",
                            style = SabrZenTypography.dotLabel,
                            color = tokens.signalRed
                        )
                        Text(
                            text = "Turn on exact timing in device settings for on-the-minute alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Icon(
                        imageVector = SabrZenIcons.ChevronRight,
                        contentDescription = "Open exact alarm permission",
                        tint = tokens.signalRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (settings.prayerAlertsEnabled && !notificationGranted) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Notifications are currently off on this device. Allow notifications to receive prayer alerts.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.signalRed
            )
        }

        if (settings.prayerAlertsEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            DotMatrixDivider()
            Spacer(modifier = Modifier.height(12.dp))

            SectionMicroLabel("ALERTED PRAYERS")
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrayerAlarmScheduler.PRAYER_NAMES.forEach { prayer ->
                    val isEnabled = settings.enabledPrayerAlerts.contains(prayer)
                    SettingsPillButton(
                        label = prayer.uppercase(),
                        selected = isEnabled,
                        onClick = {
                            val updated = settings.enabledPrayerAlerts.toMutableSet().apply {
                                if (isEnabled) remove(prayer) else add(prayer)
                            }
                            onUpdateSettings(settings.copy(enabledPrayerAlerts = updated))
                        },
                        modifier = Modifier.testTag("prayer_alert_chip_${prayer.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            DotMatrixDivider()
            Spacer(modifier = Modifier.height(12.dp))

            SectionMicroLabel("ADHAN ALERT STYLE")
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AdhanAlertStyle.entries.forEach { style ->
                    val isSelected = selectedStyle == style
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) tokens.signalRedContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                1.dp,
                                if (isSelected) tokens.signalRed else tokens.borderSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                previewFeedback = null
                                onUpdateSettings(settings.copy(adhanAlertStyle = style.label))
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("adhan_style_option_${style.key}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (isSelected) tokens.signalRed else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = style.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textMuted
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = SabrZenIcons.Check,
                                contentDescription = "Selected",
                                tint = tokens.signalRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            DotMatrixDivider()
            Spacer(modifier = Modifier.height(12.dp))

            SectionMicroLabel("ADVANCE REMINDER")
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Optionally send a gentle reminder before each prayer begins.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrayerAlarmScheduler.LEAD_MINUTE_OPTIONS.forEach { mins ->
                    val label = if (mins == 0) "AT TIME" else "${mins}M"
                    SettingsPillButton(
                        label = label,
                        selected = settings.reminderLeadMinutes == mins,
                        onClick = { onUpdateSettings(settings.copy(reminderLeadMinutes = mins)) },
                        modifier = Modifier.testTag("lead_time_option_${mins}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            DotMatrixDivider()
            Spacer(modifier = Modifier.height(12.dp))

            SabrZenButton(
                text = "Preview Alert (${selectedStyle.label})",
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
                        pendingPreviewAfterPermission = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val sent = PrayerAlarmScheduler.sendTestNotification(context, selectedStyle)
                        previewFeedback = if (sent) "Preview sent (${selectedStyle.label})"
                        else "Allow notifications to preview alerts"
                    }
                },
                style = SabrZenButtonStyle.OUTLINED,
                leadingIcon = SabrZenIcons.Clock,
                modifier = Modifier.fillMaxWidth(),
                testTag = "preview_adhan_alert_button"
            )
            if (!previewFeedback.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = previewFeedback.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            }
        }
    }
}

@Composable
private fun SettingsInlineInputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String
) {
    val tokens = SabrZenThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = SabrZenTypography.dotLabel,
            color = tokens.textMuted,
            modifier = Modifier.padding(end = 12.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, tokens.borderSubtle, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textMuted
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(tokens.signalRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
    }
}
