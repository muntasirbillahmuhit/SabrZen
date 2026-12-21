package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SabrZenUiState
import com.example.data.DateFormatOption
import com.example.data.IslamicData
import com.example.data.PrayerCalculator
import com.example.data.PrayerScheduleDayState
import com.example.data.PrayerTimeSource
import com.example.ui.designsystem.*
import com.example.ui.theme.SabrZenThemeTokens
import com.example.ui.theme.SabrZenTypography
import java.util.Calendar
import kotlin.math.roundToInt

private val PRAYER_ARABIC_NAMES = mapOf(
    "Fajr" to "الفجر",
    "Dhuhr" to "الظهر",
    "Asr" to "العصر",
    "Maghrib" to "المغرب",
    "Isha" to "العشاء"
)

@Composable
fun HomeScreen(
    uiState: SabrZenUiState,
    onNavigateTab: (String) -> Unit,
    onTogglePrayer: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenPrayerSettings: () -> Unit = { onNavigateTab("settings") },
    onRefreshPrayerTimes: () -> Unit = {},
    scheduleDayState: PrayerScheduleDayState? = null,
    onSelectScheduleDayOffset: (Int) -> Unit = {},
    onRefreshScheduleDay: (Int) -> Unit = {},
    surahCount: Int = IslamicData.sampleSurahs.size
) {
    val tokens = SabrZenThemeTokens.colors
    var showFullScheduleDialog by remember { mutableStateOf(false) }

    val dayOfYear = remember(uiState.gregorianDateText) {
        Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    }
    val featuredAyah = remember(dayOfYear) {
        val fatihah = IslamicData.sampleSurahs.first()
        val ayahs = fatihah.ayahs
        ayahs[dayOfYear % ayahs.size] to fatihah
    }
    val featuredHadith = remember(dayOfYear) {
        IslamicData.sampleHadiths[dayOfYear % IslamicData.sampleHadiths.size]
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SabrZenLogoMark(modifier = Modifier.size(28.dp), strokeWidthDp = 1.8f)
                    Column {
                        Text(
                            text = if (uiState.settings.arabicLabelsEnabled || uiState.settings.appLanguage.contains("Bilingual")) {
                                "SABRZEN • صبر زين"
                            } else {
                                "SABRZEN"
                            },
                            style = SabrZenTypography.dotLabel.copy(
                                fontSize = 14.sp,
                                letterSpacing = 2.sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val greetingPrefix = if (uiState.settings.arabicLabelsEnabled || uiState.settings.appLanguage.contains("Bilingual")) {
                            "السَّلَامُ عَلَيْكُمْ • "
                        } else {
                            "ASSALAMU ALAIKUM, "
                        }
                        Text(
                            text = "$greetingPrefix${uiState.settings.userName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, tokens.borderSubtle, RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleTheme)
                            .testTag("home_theme_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (tokens.isDark) SabrZenIcons.Light else SabrZenIcons.Dark,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        item {
            SabrZenCard(
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = uiState.currentTimeText,
                        style = SabrZenTypography.dotClockLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Column(modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(
                            text = ":${uiState.currentSecondsText}",
                            style = SabrZenTypography.monoLarge.copy(fontSize = 18.sp),
                            color = tokens.signalRed
                        )
                        Text(
                            text = uiState.currentPeriodText,
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                DotMatrixDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val primaryDate = when (uiState.settings.dateFormat) {
                        DateFormatOption.GREGORIAN_FIRST -> uiState.gregorianDateText.uppercase()
                        DateFormatOption.HIJRI_FIRST, DateFormatOption.DUAL -> uiState.hijriDate.formatted.uppercase()
                    }
                    val secondaryDate = when (uiState.settings.dateFormat) {
                        DateFormatOption.GREGORIAN_FIRST -> uiState.hijriDate.formatted
                        DateFormatOption.HIJRI_FIRST -> "${uiState.hijriDate.monthNameArabic} • ${uiState.gregorianDateText}"
                        DateFormatOption.DUAL -> uiState.gregorianDateText
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = primaryDate,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (uiState.settings.arabicLabelsEnabled && uiState.settings.dateFormat == DateFormatOption.DUAL) {
                                "${uiState.hijriDate.monthNameArabic} • $secondaryDate"
                            } else {
                                secondaryDate
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted
                        )
                    }
                    if (uiState.hijriDate.isSacred || uiState.hijriDate.isBlessed) {
                        DotMatrixBadge(
                            text = if (uiState.hijriDate.isBlessed) "RAMADAN" else "SACRED MONTH",
                            accentRed = true
                        )
                    }
                }
            }
        }

        item {
            SabrZenCard(
                highlighted = true,
                onClick = { showFullScheduleDialog = true },
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(20.dp),
                modifier = Modifier.testTag("home_next_prayer_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(tokens.signalRed)
                        )
                        val nextHeader = buildString {
                            append("NEXT // ${uiState.nextPrayer.name.uppercase()}")
                            if (uiState.currentPrayerName.isNotBlank() &&
                                !uiState.currentPrayerName.equals(uiState.nextPrayer.name, ignoreCase = true)
                            ) {
                                append(" • NOW ${uiState.currentPrayerName.uppercase()}")
                            }
                        }
                        Text(
                            text = nextHeader,
                            style = SabrZenTypography.dotLabel,
                            color = tokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = uiState.nextPrayer.time,
                        style = SabrZenTypography.monoTabular.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "-${uiState.nextPrayer.countdown}",
                        style = SabrZenTypography.dotDisplayMedium.copy(fontSize = 36.sp),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "ALL TIMES →",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.signalRed
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                DotMatrixProgressBar(progress = uiState.nextPrayer.progressFraction, segments = 22)
            }
        }

        item {
            SabrZenCard(
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "01 // PRAYER MATRIX",
                        style = SabrZenTypography.dotLabel,
                        color = tokens.textMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SUNRISE ${uiState.prayerTimes.sunrise}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                val prayers = listOf(
                    "Fajr" to uiState.prayerTimes.fajr,
                    "Dhuhr" to uiState.prayerTimes.dhuhr,
                    "Asr" to uiState.prayerTimes.asr,
                    "Maghrib" to uiState.prayerTimes.maghrib,
                    "Isha" to uiState.prayerTimes.isha
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    prayers.forEach { (name, time) ->
                        val isNext = uiState.nextPrayer.name.equals(name, ignoreCase = true)
                        val isCurrent = !isNext && uiState.currentPrayerName.equals(name, ignoreCase = true)
                        val isCompleted = uiState.prayerChecked[name] == true
                        PrayerMatrixCell(
                            name = name,
                            arabicLabel = if (uiState.settings.arabicLabelsEnabled) PRAYER_ARABIC_NAMES[name] else null,
                            time = time,
                            isNext = isNext,
                            isCurrent = isCurrent,
                            isCompleted = isCompleted,
                            modifier = Modifier.weight(1f),
                            onClick = { onTogglePrayer(name) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val methodLabel = uiState.prayerTimes.calculationMethod.ifBlank {
                    uiState.settings.calculationMethod
                }
                val sourceText = if (uiState.isSyncingPrayerTimes) {
                    stringResource(R.string.prayer_source_syncing)
                } else {
                    prayerSourceLabel(uiState.prayerTimes.source)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${methodLabel.uppercase()} • ${uiState.settings.madhab.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = sourceText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (uiState.prayerTimes.source == PrayerTimeSource.API_LIVE && !uiState.isSyncingPrayerTimes) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    tokens.textMuted
                                },
                                maxLines = 1,
                                modifier = Modifier.testTag("home_prayer_source_label")
                            )
                            if (uiState.prayerTimes.isHighLatitudeAdjusted) {
                                Text(
                                    text = "• HIGH LATITUDE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.signalRed,
                                    maxLines = 1
                                )
                            }
                        }
                        if (!uiState.prayerSyncStatusNote.isNullOrBlank()) {
                            Text(
                                text = uiState.prayerSyncStatusNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (!uiState.settings.hasCoordinates) {
                            Text(
                                text = if (uiState.isLocating) {
                                    stringResource(R.string.location_finding_status)
                                } else {
                                    stringResource(R.string.prayer_location_needed)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.signalRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("home_prayer_location_hint")
                            )
                        }
                    }
                    val isBusy = uiState.isSyncingPrayerTimes || uiState.isLocating
                    IconButton(
                        onClick = onRefreshPrayerTimes,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("home_refresh_prayers_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = tokens.signalRed
                            )
                        } else {
                            Icon(
                                imageVector = SabrZenIcons.Refresh,
                                contentDescription = stringResource(R.string.prayer_refresh_desc),
                                tint = if (uiState.settings.hasCoordinates) tokens.textMuted else tokens.signalRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            SabrZenCard(
                onClick = { onNavigateTab("tracker") },
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.testTag("home_worship_progress_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "02 // WORSHIP LOG",
                            style = SabrZenTypography.dotLabel,
                            color = tokens.textMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${uiState.completedPrayersCount} of 5 Daily Prayers",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    DotMatrixBadge(
                        text = "${uiState.streakDays}D STREAK",
                        accentRed = uiState.completedPrayersCount == 5
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                DotMatrixProgressBar(progress = uiState.prayerProgressFraction, segments = 5)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "03 // QUICK ACCESS",
                    style = SabrZenTypography.dotLabel,
                    color = tokens.textMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoToolTile(
                        index = "01",
                        title = "Al-Quran",
                        subtitle = "$surahCount Surahs",
                        icon = SabrZenIcons.Quran,
                        modifier = Modifier.weight(1.15f),
                        testTag = "tile_quran",
                        onClick = { onNavigateTab("quran") }
                    )
                    BentoToolTile(
                        index = "02",
                        title = "Qibla",
                        subtitle = if (uiState.settings.hasCoordinates) {
                            if (uiState.kaabaDistanceKm == 0) "At Kaaba"
                            else "${uiState.qiblaBearing.roundToInt()}° ${PrayerCalculator.getCompassCardinal(uiState.qiblaBearing)}"
                        } else {
                            "Compass"
                        },
                        icon = SabrZenIcons.Qibla,
                        accentDot = true,
                        modifier = Modifier.weight(0.85f),
                        testTag = "tile_qibla",
                        onClick = { onNavigateTab("qibla") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoToolTile(
                        index = "03",
                        title = "Tasbeeh",
                        subtitle = "${uiState.tasbeehCount}/${uiState.tasbeehTarget}",
                        icon = SabrZenIcons.Tasbeeh,
                        modifier = Modifier.weight(0.9f),
                        testTag = "tile_tasbeeh",
                        onClick = { onNavigateTab("tasbeeh") }
                    )
                    BentoToolTile(
                        index = "04",
                        title = "Daily Duas",
                        subtitle = "${IslamicData.sampleDuas.size} Supplications",
                        icon = SabrZenIcons.Dua,
                        modifier = Modifier.weight(1.1f),
                        testTag = "tile_duas",
                        onClick = { onNavigateTab("duas") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoToolTile(
                        index = "05",
                        title = "Hadith",
                        subtitle = "6 Books",
                        icon = SabrZenIcons.Hadith,
                        modifier = Modifier.weight(1f),
                        testTag = "tile_hadith",
                        onClick = { onNavigateTab("hadith") }
                    )
                    BentoToolTile(
                        index = "06",
                        title = "99 Names",
                        subtitle = "Asma ul Husna",
                        icon = SabrZenIcons.Names,
                        modifier = Modifier.weight(1f),
                        testTag = "tile_names",
                        onClick = { onNavigateTab("names") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoToolTile(
                        index = "07",
                        title = "Tracker",
                        subtitle = "5 Daily",
                        icon = SabrZenIcons.Tracker,
                        modifier = Modifier.weight(1f),
                        testTag = "tile_tracker",
                        onClick = { onNavigateTab("tracker") }
                    )
                    BentoToolTile(
                        index = "08",
                        title = "Zakat",
                        subtitle = "2.5% Calc",
                        icon = SabrZenIcons.Zakat,
                        modifier = Modifier.weight(1f),
                        testTag = "tile_zakat",
                        onClick = { onNavigateTab("calculator") }
                    )
                }
            }
        }

        item {
            val (ayah, surah) = featuredAyah
            SabrZenCard(
                onClick = { onNavigateTab("quran") },
                cornerRadius = 18.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "04 // AYAH OF THE DAY",
                        style = SabrZenTypography.dotLabel,
                        color = tokens.textMuted
                    )
                    DotMatrixBadge(text = "${surah.englishName} ${surah.number}:${ayah.numberInSurah}")
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = ayah.text,
                    style = SabrZenTypography.arabicAyahStyle(24),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "\"${ayah.translation}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textMuted
                )
            }
        }

        item {
            SabrZenCard(
                onClick = { onNavigateTab("hadith") },
                cornerRadius = 18.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "05 // DAILY HADITH",
                        style = SabrZenTypography.dotLabel,
                        color = tokens.textMuted
                    )
                    DotMatrixBadge(text = featuredHadith.collection)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = featuredHadith.arabic,
                    style = MaterialTheme.typography.titleMedium.copy(lineHeight = 28.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "\"${featuredHadith.english}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "NARRATED BY ${featuredHadith.narrator.uppercase()} • ${featuredHadith.grade.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textMuted
                )
            }
        }
    }

    LaunchedEffect(showFullScheduleDialog) {
        if (showFullScheduleDialog) {
            onSelectScheduleDayOffset(0)
        }
    }

    if (showFullScheduleDialog) {
        val activeSchedule = scheduleDayState ?: PrayerScheduleDayState(
            dayOffset = 0,
            prayerTimes = uiState.prayerTimes,
            hijriDate = uiState.hijriDate
        )
        DailyPrayerScheduleDialog(
            scheduleDay = activeSchedule,
            settings = uiState.settings,
            nextPrayerName = uiState.nextPrayer.name,
            currentPrayerName = uiState.currentPrayerName,
            onSelectDayOffset = onSelectScheduleDayOffset,
            onRefresh = { onRefreshScheduleDay(activeSchedule.dayOffset) },
            onOpenPrayerSettings = {
                showFullScheduleDialog = false
                onOpenPrayerSettings()
            },
            onOpenTracker = {
                showFullScheduleDialog = false
                onNavigateTab("tracker")
            },
            onDismiss = { showFullScheduleDialog = false }
        )
    }
}

@Composable
private fun PrayerMatrixCell(
    name: String,
    arabicLabel: String?,
    time: String,
    isNext: Boolean,
    isCompleted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false
) {
    val tokens = SabrZenThemeTokens.colors
    val compactTime = time.replace(" AM", "a").replace(" PM", "p")
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 68.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    isNext -> tokens.signalRedContainer
                    isCompleted -> MaterialTheme.colorScheme.surfaceVariant
                    else -> MaterialTheme.colorScheme.background
                }
            )
            .border(
                width = 1.dp,
                color = when {
                    isNext -> tokens.signalRed
                    isCurrent -> tokens.borderStrong
                    else -> tokens.borderSubtle
                },
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isNext -> tokens.signalRed
                        isCompleted || isCurrent -> MaterialTheme.colorScheme.onBackground
                        else -> tokens.borderStrong
                    }
                )
        )
        Text(
            text = arabicLabel ?: name.take(3).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (isNext) tokens.signalRed else tokens.textMuted,
            maxLines = 1
        )
        Text(
            text = compactTime,
            style = SabrZenTypography.monoTabular.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
    }
}

@Composable
private fun BentoToolTile(
    index: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentDot: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val tokens = SabrZenThemeTokens.colors
    SabrZenCard(
        modifier = modifier.let { if (testTag != null) it.testTag(testTag) else it },
        onClick = onClick,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = index,
                style = SabrZenTypography.monoTabular.copy(fontSize = 11.sp),
                color = if (accentDot) tokens.signalRed else tokens.textMuted
            )
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
