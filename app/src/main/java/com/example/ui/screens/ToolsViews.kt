package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AsmaName
import com.example.data.SabrZenUiState
import com.example.data.IslamicData
import com.example.data.PrayerCalculator
import com.example.data.PrayerDayEntry
import com.example.data.PrayerHistorySummary
import com.example.ui.designsystem.*
import com.example.ui.theme.SabrZenThemeTokens
import com.example.ui.theme.SabrZenTypography
import java.util.Locale

private val TASBEEH_TARGETS = listOf(33, 99, 100, 1000)

@Composable
fun HadithCollectionView() {
    val tokens = SabrZenThemeTokens.colors
    var search by remember { mutableStateOf("") }
    var selectedCollection by remember { mutableStateOf("All") }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val collections = remember {
        listOf("All") + IslamicData.sampleHadiths.map { it.collection }.distinct()
    }

    val filtered = remember(search, selectedCollection) {
        IslamicData.sampleHadiths.filter { h ->
            val matchCol = selectedCollection == "All" || h.collection == selectedCollection
            val matchText = search.isBlank() ||
                h.english.contains(search, ignoreCase = true) ||
                h.chapter.contains(search, ignoreCase = true) ||
                h.narrator.contains(search, ignoreCase = true)
            matchCol && matchText
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("tool_hadith_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SabrZenTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = "Search Hadith by keyword or narrator...",
            leadingIcon = SabrZenIcons.Search
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(collections) { col ->
                FilterChipItem(
                    label = col.uppercase(),
                    selected = selectedCollection == col,
                    onClick = { selectedCollection = col }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filtered, key = { it.id }) { hadith ->
                val isExpanded = expandedId == hadith.id
                SabrZenCard(
                    onClick = { expandedId = if (isExpanded) null else hadith.id }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DotMatrixBadge(text = hadith.collection)
                        DotMatrixBadge(text = hadith.grade, accentRed = true)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = hadith.chapter.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = hadith.arabic,
                        style = MaterialTheme.typography.titleLarge.copy(lineHeight = 32.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "\"${hadith.english}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "NARRATED BY ${hadith.narrator.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                    AnimatedVisibility(visible = isExpanded && hadith.explanation.isNotBlank()) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            DotMatrixDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = hadith.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textMuted
                            )
                            if (hadith.bookReference.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = hadith.bookReference,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.signalRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DailyDuasView() {
    val tokens = SabrZenThemeTokens.colors
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val categories = remember {
        listOf("All") + IslamicData.sampleDuas.map { it.category }.distinct()
    }

    val filtered = remember(search, selectedCategory) {
        IslamicData.sampleDuas.filter { dua ->
            val matchCat = selectedCategory == "All" || dua.category == selectedCategory
            val matchSearch = search.isBlank() ||
                dua.title.contains(search, ignoreCase = true) ||
                dua.translation.contains(search, ignoreCase = true)
            matchCat && matchSearch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("tool_duas_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SabrZenTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = "Search Duas...",
            leadingIcon = SabrZenIcons.Search
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { category ->
                FilterChipItem(
                    label = category.uppercase(),
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filtered, key = { it.id }) { dua ->
                SabrZenCard {
                    DotMatrixBadge(text = dua.category)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = dua.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = dua.arabic,
                        style = MaterialTheme.typography.titleLarge.copy(lineHeight = 34.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = dua.transliteration,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.signalRed
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = dua.translation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DotMatrixDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = dua.reference.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                    if (dua.virtue.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dua.virtue,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AsmaUlHusnaView() {
    val tokens = SabrZenThemeTokens.colors
    var search by remember { mutableStateOf("") }
    var inspectedName by remember { mutableStateOf<AsmaName?>(null) }

    val filtered = remember(search) {
        if (search.isBlank()) IslamicData.sampleAsma
        else IslamicData.sampleAsma.filter {
            it.transliteration.contains(search, ignoreCase = true) ||
                it.english.contains(search, ignoreCase = true) ||
                it.meaning.contains(search, ignoreCase = true) ||
                it.number.toString() == search.trim()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("tool_names_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SabrZenTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = "Search 99 Names by number or meaning...",
            leadingIcon = SabrZenIcons.Search
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.number }) { item ->
                SabrZenCard(
                    onClick = { inspectedName = item },
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, tokens.borderSubtle, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item.number.toString().padStart(2, '0'),
                                    style = SabrZenTypography.monoTabular.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Column {
                                Text(
                                    text = item.transliteration,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = item.english,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                            }
                        }
                        Text(
                            text = item.arabic,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    }

    inspectedName?.let { name ->
        SabrZenDialog(
            title = name.transliteration,
            subtitle = "NAME ${name.number.toString().padStart(2, '0')} OF 99",
            onDismissRequest = { inspectedName = null }
        ) {
            Text(
                text = name.arabic,
                style = MaterialTheme.typography.displayMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = name.english.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = tokens.signalRed,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = name.meaning,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun DigitalTasbeehView(
    uiState: SabrZenUiState,
    onIncrement: () -> Unit,
    onReset: () -> Unit,
    onSelectTarget: (Int) -> Unit,
    onSelectPhrase: (Int) -> Unit
) {
    val tokens = SabrZenThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    var showResetConfirm by remember { mutableStateOf(false) }

    val phrase = IslamicData.tasbeehPhrases.getOrElse(uiState.tasbeehPhraseIndex) {
        IslamicData.tasbeehPhrases.first()
    }
    val progress = (uiState.tasbeehCount.toFloat() / uiState.tasbeehTarget.coerceAtLeast(1))
        .coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(
        targetValue = progress * 360f,
        animationSpec = tween(220),
        label = "tasbeehSweep"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
            .testTag("tool_tasbeeh_view"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(IslamicData.tasbeehPhrases.size) { index ->
                val p = IslamicData.tasbeehPhrases[index]
                FilterChipItem(
                    label = p.first.uppercase(),
                    selected = uiState.tasbeehPhraseIndex == index,
                    onClick = { onSelectPhrase(index) }
                )
            }
        }

        SabrZenCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = phrase.second,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = phrase.first.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.signalRed
                )
                Text(
                    text = phrase.third,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            }
        }

        val borderCol = tokens.borderSubtle
        val signalRed = tokens.signalRed
        Box(
            modifier = Modifier
                .size(236.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, tokens.borderStrong, CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onIncrement()
                }
                .testTag("tasbeeh_tap_ring"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                drawArc(
                    color = borderCol,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = signalRed,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${uiState.tasbeehCount}",
                    style = SabrZenTypography.dotClockLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("tasbeeh_count_text")
                )
                Text(
                    text = "TARGET // ${uiState.tasbeehTarget}",
                    style = SabrZenTypography.dotLabel,
                    color = tokens.textMuted
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TASBEEH_TARGETS.forEach { targetVal ->
                val isSelected = uiState.tasbeehTarget == targetVal
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface
                        )
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else tokens.borderSubtle,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectTarget(targetVal) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$targetVal",
                        style = SabrZenTypography.monoTabular,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SabrZenButton(
                text = "Reset",
                onClick = { showResetConfirm = true },
                style = SabrZenButtonStyle.OUTLINED,
                leadingIcon = SabrZenIcons.Refresh,
                modifier = Modifier.weight(1f),
                testTag = "tasbeeh_reset_button"
            )
            SabrZenButton(
                text = "Count (+1)",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onIncrement()
                },
                style = SabrZenButtonStyle.ACCENT_RED,
                modifier = Modifier.weight(1.6f),
                testTag = "tasbeeh_increment_button"
            )
        }

        Text(
            text = "LIFETIME DHIKR COUNT: ${uiState.tasbeehLifetime}",
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textMuted
        )
    }

    if (showResetConfirm) {
        SabrZenDialog(
            title = "Reset Counter?",
            subtitle = "TASBEEH SESSION",
            onDismissRequest = { showResetConfirm = false },
            confirmText = "Reset",
            onConfirm = {
                onReset()
                showResetConfirm = false
            }
        ) {
            Text(
                text = "Your current count (${uiState.tasbeehCount}) will reset to zero. Your lifetime total (${uiState.tasbeehLifetime}) remains preserved.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textMuted
            )
        }
    }
}

@Composable
fun PrayerTrackerView(
    uiState: SabrZenUiState,
    onTogglePrayer: (String) -> Unit
) {
    val tokens = SabrZenThemeTokens.colors
    val prayers = listOf(
        "Fajr" to uiState.prayerTimes.fajr,
        "Dhuhr" to uiState.prayerTimes.dhuhr,
        "Asr" to uiState.prayerTimes.asr,
        "Maghrib" to uiState.prayerTimes.maghrib,
        "Isha" to uiState.prayerTimes.isha
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
            .testTag("tool_tracker_view"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SabrZenCard(highlighted = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DAILY COMPLETION",
                        style = SabrZenTypography.dotLabel,
                        color = tokens.textMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${uiState.completedPrayersCount} / 5 PRAYED",
                        style = SabrZenTypography.dotDisplayMedium.copy(fontSize = 28.sp)
                    )
                }
                DotMatrixBadge(
                    text = "${uiState.streakDays}D STREAK",
                    accentRed = uiState.completedPrayersCount == 5
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            DotMatrixProgressBar(progress = uiState.prayerProgressFraction, segments = 5)
        }

        prayers.forEach { (name, time) ->
            val checked = uiState.prayerChecked[name] == true
            val isNext = uiState.nextPrayer.name.equals(name, ignoreCase = true)
            val passed = PrayerCalculator.hasPrayerPassed(time, uiState.prayerTimes.timezone)

            SabrZenCard(
                onClick = { onTogglePrayer(name) },
                accentBorder = checked,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.testTag("tracker_row_${name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (checked) tokens.signalRed
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (checked) tokens.signalRed else tokens.borderStrong,
                                    RoundedCornerShape(8.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checked) {
                                Icon(
                                    imageVector = SabrZenIcons.Check,
                                    contentDescription = "$name completed",
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = when {
                                    checked -> "COMPLETED"
                                    isNext -> "UP NEXT"
                                    passed -> "TIME ELAPSED"
                                    else -> "UPCOMING"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isNext && !checked) tokens.signalRed else tokens.textMuted
                            )
                        }
                    }

                    Text(
                        text = time,
                        style = SabrZenTypography.monoTabular.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        if (uiState.prayerHistory.days.isNotEmpty()) {
            PrayerThirtyDayCalendarCard(history = uiState.prayerHistory)
        }
    }
}

@Composable
private fun PrayerThirtyDayCalendarCard(
    history: PrayerHistorySummary
) {
    val tokens = SabrZenThemeTokens.colors
    var selectedDateKey by remember(history.days) {
        mutableStateOf(history.days.lastOrNull()?.dateKey)
    }
    val selectedDay: PrayerDayEntry? = remember(history.days, selectedDateKey) {
        history.days.firstOrNull { it.dateKey == selectedDateKey } ?: history.days.lastOrNull()
    }
    val rows = remember(history.days) { history.days.chunked(6) }

    SabrZenCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("tracker_30_day_calendar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "30-DAY STREAK // STATS",
                style = SabrZenTypography.dotLabel,
                color = tokens.textMuted
            )
            Text(
                text = "${history.completionRatePercent}%",
                style = SabrZenTypography.monoTabular.copy(fontWeight = FontWeight.Bold),
                color = if (history.completionRatePercent >= 80) tokens.signalRed else MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TrackerStatCell(
                label = "5/5 DAYS",
                value = "${history.perfectDays}",
                accent = history.perfectDays > 0,
                modifier = Modifier.weight(1f)
            )
            TrackerStatCell(
                label = "LOGGED",
                value = "${history.totalCompleted}/150",
                accent = false,
                modifier = Modifier.weight(1f)
            )
            TrackerStatCell(
                label = "BEST RUN",
                value = "${history.longestStreak}D",
                accent = history.longestStreak >= 3,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        DotMatrixDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    week.forEach { day ->
                        val isSelected = selectedDay?.dateKey == day.dateKey
                        val cellColor = when {
                            day.completedCount >= 5 -> tokens.signalRed
                            day.completedCount >= 3 -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                            day.completedCount >= 1 -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val borderColor = when {
                            isSelected -> MaterialTheme.colorScheme.onBackground
                            day.isToday -> tokens.signalRed
                            else -> tokens.borderSubtle
                        }
                        val labelColor = when {
                            day.completedCount >= 5 -> MaterialTheme.colorScheme.onSecondary
                            day.completedCount >= 3 -> MaterialTheme.colorScheme.background
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(cellColor)
                                .border(
                                    width = if (isSelected || day.isToday) 1.5.dp else 1.dp,
                                    color = borderColor,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedDateKey = day.dateKey }
                                .testTag("tracker_day_${day.dateKey}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = day.dayOfMonth.toString(),
                                    style = SabrZenTypography.monoTabular.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (day.isToday || day.completedCount == 5) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = labelColor
                                )
                                Text(
                                    text = "${day.completedCount}/5",
                                    style = SabrZenTypography.monoTabular.copy(fontSize = 8.sp),
                                    color = labelColor.copy(alpha = if (day.completedCount == 0) 0.55f else 0.9f)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedDay?.let {
                    val tag = if (it.isToday) "TODAY • " else ""
                    "$tag${it.monthShort} ${it.dayOfMonth} // ${it.completedCount}/5 PRAYED"
                }.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = if (selectedDay?.completedCount == 5) tokens.signalRed else tokens.textMuted,
                modifier = Modifier.testTag("tracker_selected_day_label")
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "0",
                    style = SabrZenTypography.monoTabular.copy(fontSize = 9.sp),
                    color = tokens.textMuted
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(0.5.dp, tokens.borderSubtle, RoundedCornerShape(2.dp))
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f))
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f))
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(tokens.signalRed)
                )
                Text(
                    text = "5",
                    style = SabrZenTypography.monoTabular.copy(fontSize = 9.sp),
                    color = tokens.textMuted
                )
            }
        }
    }
}

@Composable
private fun TrackerStatCell(
    label: String,
    value: String,
    accent: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = SabrZenThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, if (accent) tokens.signalRed.copy(alpha = 0.45f) else tokens.borderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = SabrZenTypography.monoTabular.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (accent) tokens.signalRed else MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = tokens.textMuted,
            maxLines = 1
        )
    }
}

@Composable
fun ZakatCalculatorView() {
    val tokens = SabrZenThemeTokens.colors
    var cashInput by remember { mutableStateOf("10000") }
    var goldSilverInput by remember { mutableStateOf("0") }
    var investmentsInput by remember { mutableStateOf("0") }
    var liabilitiesInput by remember { mutableStateOf("0") }
    var nisabThreshold by remember { mutableStateOf("5500") }

    val cash = cashInput.toDoubleOrNull() ?: 0.0
    val gold = goldSilverInput.toDoubleOrNull() ?: 0.0
    val invest = investmentsInput.toDoubleOrNull() ?: 0.0
    val debt = liabilitiesInput.toDoubleOrNull() ?: 0.0
    val nisab = nisabThreshold.toDoubleOrNull() ?: 5500.0

    val netWealth = (cash + gold + invest - debt).coerceAtLeast(0.0)
    val eligible = netWealth >= nisab && netWealth > 0.0
    val zakatDue = if (eligible) netWealth * 0.025 else 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
            .testTag("tool_zakat_view"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SabrZenCard(
            highlighted = eligible,
            accentBorder = eligible
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ESTIMATED ZAKAT DUE (2.5%)",
                    style = SabrZenTypography.dotLabel,
                    color = tokens.textMuted
                )
                DotMatrixBadge(
                    text = if (eligible) "ABOVE NISAB" else "BELOW NISAB",
                    accentRed = eligible
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = String.format(Locale.US, "$%,.2f", zakatDue),
                style = SabrZenTypography.dotClockLarge.copy(fontSize = 42.sp),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "NET ZAKATABLE WEALTH: ${String.format(Locale.US, "$%,.2f", netWealth)}",
                style = SabrZenTypography.monoTabular,
                color = tokens.textMuted
            )
        }

        SabrZenCard {
            Text(
                text = "ASSET & LIABILITY INPUTS",
                style = SabrZenTypography.dotLabel,
                color = tokens.textMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            SabrZenTextField(
                value = cashInput,
                onValueChange = { cashInput = it },
                placeholder = "0.00",
                label = "Cash & Bank Balances ($)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                testTag = "zakat_cash_input"
            )
            Spacer(modifier = Modifier.height(10.dp))
            SabrZenTextField(
                value = goldSilverInput,
                onValueChange = { goldSilverInput = it },
                placeholder = "0.00",
                label = "Gold & Silver Value ($)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Spacer(modifier = Modifier.height(10.dp))
            SabrZenTextField(
                value = investmentsInput,
                onValueChange = { investmentsInput = it },
                placeholder = "0.00",
                label = "Investments & Business Inventory ($)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Spacer(modifier = Modifier.height(10.dp))
            SabrZenTextField(
                value = liabilitiesInput,
                onValueChange = { liabilitiesInput = it },
                placeholder = "0.00",
                label = "Immediate Debts / Liabilities ($)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Spacer(modifier = Modifier.height(10.dp))
            SabrZenTextField(
                value = nisabThreshold,
                onValueChange = { nisabThreshold = it },
                placeholder = "5500",
                label = "Nisab Threshold ($)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
    }
}
