package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.*
import com.example.ui.designsystem.SabrZenIcons
import com.example.ui.theme.SabrZenThemeTokens
import com.example.ui.theme.SabrZenTypography
import java.util.Locale

@Composable
fun QuranMiniPlayer(
    recitationState: RecitationState,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit = {},
    onSkipNext: () -> Unit,
    onClose: () -> Unit = {},
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = SabrZenThemeTokens.colors
    val progress = recitationState.continuousSurahProgressFraction.coerceIn(0f, 1f)
    val surahNum = recitationState.currentSurahNumber ?: 1

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand)
            .testTag("quran_mini_player"),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(tokens.borderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(tokens.signalRed)
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val showPreviousAction = maxWidth >= 420.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (recitationState.isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(11.dp),
                                    color = tokens.signalRed,
                                    strokeWidth = 1.5.dp
                                )
                            } else if (recitationState.isPlaying) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(tokens.signalRed)
                                )
                            }
                            Text(
                                text = recitationState.currentSurahName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = "$surahNum:${recitationState.currentAyahInSurah}",
                                style = SabrZenTypography.monoTabular.copy(fontSize = 11.sp),
                                color = tokens.textMuted,
                                maxLines = 1
                            )
                        }
                        val subtitle = if (recitationState.isCurrentOffline) {
                            "${recitationState.selectedReciter.name} · Offline"
                        } else {
                            recitationState.selectedReciter.name
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (showPreviousAction) {
                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier.testTag("mini_player_prev_button")
                        ) {
                            Icon(
                                imageVector = SabrZenIcons.SkipPrevious,
                                contentDescription = stringResource(R.string.recitation_action_previous),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onTogglePlayPause)
                            .testTag("mini_player_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(tokens.signalRed),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (recitationState.isPlaying) SabrZenIcons.Pause else SabrZenIcons.Play,
                                contentDescription = stringResource(
                                    if (recitationState.isPlaying) {
                                        R.string.recitation_action_pause
                                    } else {
                                        R.string.recitation_action_play
                                    }
                                ),
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier.testTag("mini_player_next_button")
                    ) {
                        Icon(
                            imageVector = SabrZenIcons.SkipNext,
                            contentDescription = stringResource(R.string.recitation_action_next),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("mini_player_close_button")
                    ) {
                        Icon(
                            imageVector = SabrZenIcons.Close,
                            contentDescription = stringResource(R.string.recitation_action_close),
                            tint = tokens.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QuranFullPlayerOverlay(
    visible: Boolean,
    recitationState: RecitationState,
    surahs: List<Surah>,
    reciters: List<Reciter>,
    downloadStates: Map<Int, SurahDownloadState>,
    translationsState: AyahTranslationsState,
    settings: UserSettings,
    translationEditions: List<TranslationEdition> = TranslationCatalog.editions,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNextSurah: () -> Unit = {},
    onSkipPreviousSurah: () -> Unit = {},
    onSeekTo: (Long) -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleAutoPlayNextSurah: () -> Unit = {},
    onSelectReciter: (String) -> Unit,
    onSelectSurahAyah: (Int, Int) -> Unit,
    onSelectTranslationEdition: (String) -> Unit = {},
    onDownloadSurah: (Int) -> Unit,
    onCancelDownload: (Int) -> Unit,
    onDeleteOfflineSurah: (Int) -> Unit
) {
    AnimatedVisibility(
        visible = visible && recitationState.hasActiveTrack,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        BackHandler(onBack = onDismiss)

        val tokens = SabrZenThemeTokens.colors
        var showReciterDialog by remember { mutableStateOf(false) }
        var showSurahPicker by remember { mutableStateOf(false) }
        var showAyahPicker by remember { mutableStateOf(false) }
        var showTranslatorDialog by remember { mutableStateOf(false) }

        val currentSurahNum = recitationState.currentSurahNumber ?: 1
        val currentAyahNum = recitationState.currentAyahInSurah
        val totalAyahs = recitationState.totalAyahsInSurah.coerceAtLeast(1)
        val totalSurahs = surahs.lastOrNull()?.number?.coerceAtLeast(114) ?: 114
        val currentSurahObj = remember(surahs, currentSurahNum) {
            surahs.firstOrNull { it.number == currentSurahNum }
        }
        val currentAyahObj = remember(currentSurahObj, currentAyahNum) {
            currentSurahObj?.ayahs?.firstOrNull { it.numberInSurah == currentAyahNum }
        }
        val downloadState = downloadStates[currentSurahNum]

        val selectedEdition = remember(settings.selectedTranslationKey, translationEditions) {
            TranslationCatalog.resolveSingle(settings.selectedTranslationKey)
        }

        val readingScrollState = rememberScrollState()
        LaunchedEffect(currentSurahNum, currentAyahNum) {
            if (readingScrollState.value > 0) {
                readingScrollState.animateScrollTo(0)
            }
        }

        var isScrubbing by remember { mutableStateOf(false) }
        var scrubPositionMs by remember { mutableLongStateOf(0L) }
        val displayedPositionMs = if (isScrubbing) scrubPositionMs else recitationState.positionMs
        val durationMs = recitationState.durationMs.coerceAtLeast(1L)

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("quran_full_player"),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("full_player_collapse_button")
                        ) {
                            Icon(
                                imageVector = SabrZenIcons.ChevronDown,
                                contentDescription = "Minimize player",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button) { showSurahPicker = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("player_surah_picker_button"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = recitationState.currentSurahName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = SabrZenIcons.ChevronDown,
                                    contentDescription = "Choose Surah",
                                    tint = tokens.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            val headerSubtitle = if (recitationState.isCurrentOffline) {
                                "${recitationState.selectedReciter.name} · Offline"
                            } else {
                                recitationState.selectedReciter.name
                            }
                            Text(
                                text = headerSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { showReciterDialog = true },
                            modifier = Modifier.testTag("player_reciter_button")
                        ) {
                            Icon(
                                imageVector = SabrZenIcons.Reciter,
                                contentDescription = "Select Reciter",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(readingScrollState)
                            .padding(top = 12.dp, bottom = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("player_active_ayah_card")
                        ) {
                            Crossfade(
                                targetState = currentSurahNum to currentAyahNum,
                                animationSpec = tween(durationMillis = 180),
                                label = "activeAyahTransition"
                            ) { (targetSurah, targetAyah) ->
                                val ayahRecord = remember(surahs, targetSurah, targetAyah) {
                                    surahs.firstOrNull { it.number == targetSurah }
                                        ?.ayahs?.firstOrNull { it.numberInSurah == targetAyah }
                                }
                                val arabicText = ayahRecord?.text?.takeIf { it.isNotBlank() }
                                    ?: if (targetSurah == currentSurahNum && targetAyah == currentAyahNum) {
                                        recitationState.currentAyahArabicText
                                    } else ""
                                val translitText = ayahRecord?.transliteration
                                    ?: if (targetSurah == currentSurahNum && targetAyah == currentAyahNum) {
                                        currentAyahObj?.transliteration
                                    } else null
                                val targetTotal = surahs.firstOrNull { it.number == targetSurah }
                                    ?.numberOfAyahs?.coerceAtLeast(1) ?: totalAyahs

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(role = Role.Button) { showAyahPicker = true }
                                                .padding(end = 8.dp)
                                                .testTag("player_ayah_picker_button"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "AYAH $targetSurah:$targetAyah",
                                                style = SabrZenTypography.dotLabel,
                                                color = tokens.signalRed
                                            )
                                            Icon(
                                                imageVector = SabrZenIcons.ChevronDown,
                                                contentDescription = "Choose Ayah",
                                                tint = tokens.signalRed,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Text(
                                            text = if (recitationState.isBuffering) "LOADING" else "$targetAyah / $targetTotal",
                                            style = SabrZenTypography.monoTabular.copy(fontSize = 11.sp),
                                            color = if (recitationState.isBuffering) tokens.signalRed else tokens.textMuted
                                        )
                                    }

                                    if (arabicText.isNotBlank()) {
                                        val arabicSize = settings.fontSize.coerceIn(22, 38)
                                        Text(
                                            text = arabicText,
                                            style = SabrZenTypography.arabicAyahStyle(
                                                fontSizeSp = arabicSize,
                                                scriptStyle = settings.quranScript
                                            ),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 6.dp, bottom = 14.dp)
                                        )
                                    }

                                    if (settings.showTransliteration && !translitText.isNullOrBlank()) {
                                        Text(
                                            text = translitText,
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                            color = tokens.textMuted,
                                            modifier = Modifier.padding(bottom = 10.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .testTag("player_translations_card")
                        ) {
                            val isStateSynced = translationsState.surahNumber == currentSurahNum &&
                                translationsState.ayahNumberInSurah == currentAyahNum &&
                                translationsState.selectedKey == selectedEdition.key
                            val syncedItem = if (isStateSynced) {
                                translationsState.activeItem
                            } else {
                                null
                            } ?: fallbackBundledTranslation(selectedEdition, recitationState)
                            val isEditionLoading = settings.showTranslation &&
                                syncedItem == null &&
                                (!isStateSynced || translationsState.isLoading)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "TRANSLATION",
                                        style = SabrZenTypography.dotLabel,
                                        color = tokens.textMuted
                                    )
                                    if (isEditionLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(11.dp),
                                            strokeWidth = 1.5.dp,
                                            color = tokens.signalRed
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(role = Role.Button) { showTranslatorDialog = true }
                                        .padding(horizontal = 6.dp)
                                        .testTag("player_select_translators_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Change",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.signalRed
                                    )
                                }
                            }

                            if (!settings.showTranslation) {
                                Text(
                                    text = "Translation is hidden in Settings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                PlayerTranslationRow(
                                    edition = selectedEdition,
                                    item = syncedItem,
                                    isLoading = isEditionLoading,
                                    showLanguage = true,
                                    modifier = Modifier.testTag("player_translation_item_${selectedEdition.key}")
                                )
                            }
                        }

                        if (!recitationState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = friendlyPlaybackError(recitationState.errorMessage),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.signalRed,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 4.dp)
                    ) {
                        HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(4.dp))

                        Slider(
                            value = displayedPositionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                            onValueChange = {
                                isScrubbing = true
                                scrubPositionMs = it.toLong()
                            },
                            onValueChangeFinished = {
                                isScrubbing = false
                                onSeekTo(scrubPositionMs)
                            },
                            valueRange = 0f..durationMs.toFloat(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("player_seek_bar"),
                            colors = SliderDefaults.colors(
                                thumbColor = tokens.signalRed,
                                activeTrackColor = tokens.signalRed,
                                inactiveTrackColor = tokens.borderSubtle
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatAudioMillis(displayedPositionMs),
                                style = SabrZenTypography.monoTabular.copy(fontSize = 11.sp),
                                color = tokens.textMuted
                            )
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        enabled = recitationState.repeatMode == RecitationRepeatMode.OFF,
                                        role = Role.Button,
                                        onClick = onToggleAutoPlayNextSurah
                                    )
                                    .padding(horizontal = 8.dp)
                                    .testTag("player_auto_next_toggle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (recitationState.repeatMode) {
                                        RecitationRepeatMode.OFF -> if (recitationState.autoPlayNextSurah) {
                                            "Auto-next on"
                                        } else {
                                            "Auto-next off"
                                        }
                                        RecitationRepeatMode.REPEAT_AYAH -> "Repeat Ayah"
                                        RecitationRepeatMode.REPEAT_SURAH -> "Repeat Surah"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (recitationState.repeatMode != RecitationRepeatMode.OFF || recitationState.autoPlayNextSurah) {
                                        tokens.signalRed
                                    } else {
                                        tokens.textMuted
                                    }
                                )
                            }
                            Text(
                                text = formatAudioMillis(recitationState.durationMs),
                                style = SabrZenTypography.monoTabular.copy(fontSize = 11.sp),
                                color = tokens.textMuted
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val repeatDesc = when (recitationState.repeatMode) {
                                RecitationRepeatMode.OFF -> "Repeat off"
                                RecitationRepeatMode.REPEAT_AYAH -> "Repeat Ayah"
                                RecitationRepeatMode.REPEAT_SURAH -> "Repeat Surah"
                            }
                            IconButton(
                                onClick = onCycleRepeatMode,
                                modifier = Modifier.testTag("player_repeat_button")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = if (recitationState.repeatMode == RecitationRepeatMode.REPEAT_AYAH) {
                                            SabrZenIcons.RepeatOne
                                        } else {
                                            SabrZenIcons.Repeat
                                        },
                                        contentDescription = repeatDesc,
                                        tint = if (recitationState.repeatMode != RecitationRepeatMode.OFF) {
                                            tokens.signalRed
                                        } else {
                                            tokens.textMuted
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                    if (recitationState.repeatMode == RecitationRepeatMode.REPEAT_SURAH) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(tokens.signalRed)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onSkipPrevious,
                                modifier = Modifier.testTag("player_prev_button")
                            ) {
                                Icon(
                                    imageVector = SabrZenIcons.SkipPrevious,
                                    contentDescription = "Previous Ayah",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(tokens.signalRed)
                                    .clickable(role = Role.Button, onClick = onTogglePlayPause)
                                    .testTag("player_play_pause_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (recitationState.isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = MaterialTheme.colorScheme.onSecondary,
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (recitationState.isPlaying) SabrZenIcons.Pause else SabrZenIcons.Play,
                                        contentDescription = if (recitationState.isPlaying) "Pause" else "Play",
                                        tint = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onSkipNext,
                                modifier = Modifier.testTag("player_next_button")
                            ) {
                                Icon(
                                    imageVector = SabrZenIcons.SkipNext,
                                    contentDescription = "Next Ayah",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            SurahDownloadIconControl(
                                downloadState = downloadState,
                                onDownload = { onDownloadSurah(currentSurahNum) },
                                onCancel = { onCancelDownload(currentSurahNum) },
                                onDelete = { onDeleteOfflineSurah(currentSurahNum) },
                                testTag = "player_download_button",
                                showLabel = false
                            )
                        }

                        val hasPrevSurah = currentSurahNum > 1
                        val hasNextSurah = currentSurahNum < totalSurahs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        enabled = hasPrevSurah,
                                        role = Role.Button,
                                        onClick = onSkipPreviousSurah
                                    )
                                    .padding(end = 8.dp)
                                    .testTag("player_prev_surah_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = SabrZenIcons.ChevronLeft,
                                    contentDescription = "Previous Surah",
                                    tint = if (hasPrevSurah) tokens.textMuted else tokens.textMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Prev Surah",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (hasPrevSurah) MaterialTheme.colorScheme.onSurface else tokens.textMuted.copy(alpha = 0.35f)
                                )
                            }

                            Text(
                                text = "SURAH $currentSurahNum / $totalSurahs",
                                style = SabrZenTypography.monoTabular.copy(fontSize = 10.sp),
                                color = tokens.textMuted
                            )

                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        enabled = hasNextSurah,
                                        role = Role.Button,
                                        onClick = onSkipNextSurah
                                    )
                                    .padding(start = 8.dp)
                                    .testTag("player_next_surah_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Next Surah",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (hasNextSurah) MaterialTheme.colorScheme.onSurface else tokens.textMuted.copy(alpha = 0.35f)
                                )
                                Icon(
                                    imageVector = SabrZenIcons.ChevronRight,
                                    contentDescription = "Next Surah",
                                    tint = if (hasNextSurah) tokens.textMuted else tokens.textMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showTranslatorDialog) {
            TranslatorPickerDialog(
                editions = translationEditions,
                selectedKey = selectedEdition.key,
                onSelectEdition = { key ->
                    onSelectTranslationEdition(key)
                    showTranslatorDialog = false
                },
                onDismiss = { showTranslatorDialog = false }
            )
        }

        if (showReciterDialog) {
            ReciterPickerDialog(
                reciters = reciters,
                selectedReciterId = recitationState.selectedReciter.id,
                onSelect = {
                    onSelectReciter(it)
                    showReciterDialog = false
                },
                onDismiss = { showReciterDialog = false }
            )
        }

        if (showSurahPicker) {
            SurahQuickPickerDialog(
                surahs = surahs,
                currentSurahNumber = currentSurahNum,
                onSelect = { surahNum ->
                    onSelectSurahAyah(surahNum, 1)
                    showSurahPicker = false
                },
                onDismiss = { showSurahPicker = false }
            )
        }

        if (showAyahPicker && currentSurahObj != null) {
            AyahQuickPickerDialog(
                surah = currentSurahObj,
                currentAyahInSurah = currentAyahNum,
                onSelect = { ayahNum ->
                    onSelectSurahAyah(currentSurahNum, ayahNum)
                    showAyahPicker = false
                },
                onDismiss = { showAyahPicker = false }
            )
        }
    }
}

private fun fallbackBundledTranslation(
    edition: TranslationEdition,
    recitationState: RecitationState
): AyahTranslationItem? {
    val text = when (edition.key) {
        "muhiuddin" -> recitationState.currentAyahBengaliText
        "sahih" -> recitationState.currentAyahEnglishText
        else -> ""
    }.takeIf { it.isNotBlank() } ?: return null
    return AyahTranslationItem(
        key = edition.key,
        author = edition.author,
        language = edition.language,
        text = text,
        languageName = edition.languageName
    )
}

@Composable
private fun PlayerTranslationRow(
    edition: TranslationEdition,
    item: AyahTranslationItem?,
    isLoading: Boolean,
    showLanguage: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = SabrZenThemeTokens.colors
    val header = if (showLanguage) "${edition.author} · ${edition.languageName}" else edition.author

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 14.dp)
    ) {
        Text(
            text = header,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        when {
            item != null -> {
                Text(
                    text = item.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        textDirection = TextDirection.Ltr
                    ),
                    textAlign = TextAlign.Start,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            isLoading -> {
                Text(
                    text = "Loading...",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            }
            else -> {
                Text(
                    text = "Translation unavailable right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            }
        }
    }
}

@Composable
internal fun TranslationEditionCard(
    edition: TranslationEdition,
    item: AyahTranslationItem?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = SabrZenThemeTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, tokens.borderSubtle)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "${edition.author} · ${edition.languageName.uppercase(Locale.US)}",
                style = SabrZenTypography.dotLabel,
                color = if (edition.language == "bn") tokens.signalRed else tokens.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            when {
                item != null -> {
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 22.sp,
                            textDirection = TextDirection.Ltr
                        ),
                        textAlign = TextAlign.Start,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                isLoading -> {
                    Text(
                        text = "Loading ${edition.languageName} translation...",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textMuted
                    )
                }
                else -> {
                    Text(
                        text = "Translation unavailable right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textMuted
                    )
                }
            }
        }
    }
}

private fun friendlyPlaybackError(raw: String): String {
    return if (raw.contains("download", ignoreCase = true) || raw.contains("stream", ignoreCase = true)) {
        "Unable to play recitation. Check your connection or save the Surah for offline listening."
    } else {
        "Unable to play audio right now. Please try again."
    }
}

@Composable
fun SurahDownloadIconControl(
    downloadState: SurahDownloadState?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    testTag: String,
    showLabel: Boolean = true
) {
    val tokens = SabrZenThemeTokens.colors
    val status = downloadState?.status ?: SurahDownloadStatus.NOT_DOWNLOADED
    val onClick = when (status) {
        SurahDownloadStatus.DOWNLOADING -> onCancel
        SurahDownloadStatus.DOWNLOADED -> onDelete
        SurahDownloadStatus.NOT_DOWNLOADED, SurahDownloadStatus.ERROR -> onDownload
    }
    val label = when (status) {
        SurahDownloadStatus.DOWNLOADING -> "${((downloadState?.progressFraction ?: 0f) * 100).toInt()}%"
        SurahDownloadStatus.DOWNLOADED -> "SAVED"
        SurahDownloadStatus.ERROR -> "RETRY"
        SurahDownloadStatus.NOT_DOWNLOADED -> "SAVE"
    }

    val iconContent: @Composable () -> Unit = {
        when (status) {
            SurahDownloadStatus.DOWNLOADING -> {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { downloadState?.progressFraction ?: 0f },
                        modifier = Modifier.size(22.dp),
                        color = tokens.signalRed,
                        trackColor = tokens.borderSubtle,
                        strokeWidth = 2.dp
                    )
                    Icon(
                        imageVector = SabrZenIcons.Close,
                        contentDescription = "Cancel download",
                        tint = tokens.signalRed,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            SurahDownloadStatus.DOWNLOADED -> {
                Icon(
                    imageVector = SabrZenIcons.DownloadDone,
                    contentDescription = "Offline ready (tap to remove)",
                    tint = tokens.signalRed,
                    modifier = Modifier.size(22.dp)
                )
            }
            SurahDownloadStatus.NOT_DOWNLOADED, SurahDownloadStatus.ERROR -> {
                Icon(
                    imageVector = SabrZenIcons.Download,
                    contentDescription = "Download Surah for offline listening",
                    tint = if (status == SurahDownloadStatus.ERROR) tokens.signalRed else tokens.textMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }

    if (!showLabel) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            iconContent()
        }
        return
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(6.dp)
            .testTag(testTag)
    ) {
        iconContent()
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = SabrZenTypography.dotLabel.copy(fontSize = 9.sp),
            color = if (status == SurahDownloadStatus.NOT_DOWNLOADED) tokens.textMuted else tokens.signalRed
        )
    }
}

fun formatAudioMillis(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}
