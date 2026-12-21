package com.example.ui.screens

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.designsystem.*
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.SabrZenThemeTokens
import com.example.ui.theme.SabrZenTypography
import com.example.ui.theme.findActivity
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private val ARABIC_DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")

private enum class QuranFilterTab {
    ALL, BOOKMARKED, OFFLINE
}

@Composable
fun QuranScreen(
    surahs: List<Surah>,
    settings: UserSettings,
    bookmarkedAyahKeys: Set<String>,
    recitationState: RecitationState,
    reciters: List<Reciter>,
    downloadStates: Map<Int, SurahDownloadState>,
    tafsirState: AyahTafsirState = AyahTafsirState(),
    multiAyahTafsirMap: Map<String, AyahTafsirState> = emptyMap(),
    translationsState: AyahTranslationsState = AyahTranslationsState(),
    tafsirSources: List<TafsirSource> = TafsirCatalog.sources,
    onSelectTafsirSource: (Int) -> Unit = {},
    onLoadAyahTafsir: (Int, Int) -> Unit = { _, _ -> },
    onToggleBookmark: (surahNumber: Int, ayahNumberInSurah: Int) -> Unit,
    onPlaySurah: (surahNumber: Int, ayahInSurah: Int) -> Unit,
    onSelectRecitationAyah: (Int) -> Unit = {},
    onTogglePlayPause: () -> Unit,
    onSelectReciter: (String) -> Unit,
    onDownloadSurah: (Int) -> Unit,
    onCancelDownload: (Int) -> Unit,
    onDeleteOfflineSurah: (Int) -> Unit,
    onOpenSurah: (Int) -> Unit = {},
    onOpenFullPlayer: () -> Unit = {},
    lastPlayedBookmark: PlaybackBookmark? = null,
    onResumeLastPlayed: () -> Unit = {}
) {
    val tokens = SabrZenThemeTokens.colors
    var searchQuery by remember { mutableStateOf("") }
    var selectedSurahNumber by remember { mutableStateOf<Int?>(null) }
    var pendingJumpAyah by remember { mutableStateOf<Int?>(null) }
    var filterTab by remember { mutableStateOf(QuranFilterTab.ALL) }
    var showReciterDialog by remember { mutableStateOf(false) }

    val selectedSurah = remember(surahs, selectedSurahNumber) {
        selectedSurahNumber?.let { num -> surahs.firstOrNull { it.number == num } }
    }

    val totalAyahCount = remember(surahs) { surahs.sumOf { it.numberOfAyahs } }
    val formattedAyahCount = remember(totalAyahCount) {
        NumberFormat.getIntegerInstance(Locale.US).format(totalAyahCount)
    }

    val offlineSurahCount = remember(downloadStates) {
        downloadStates.values.count { it.status == SurahDownloadStatus.DOWNLOADED }
    }

    val filteredSurahs = remember(searchQuery, filterTab, bookmarkedAyahKeys, surahs, downloadStates) {
        surahs.filter { surah ->
            val q = searchQuery.trim()
            val matchesSearch = q.isBlank() ||
                surah.englishName.contains(q, ignoreCase = true) ||
                surah.englishNameTranslation.contains(q, ignoreCase = true) ||
                surah.name.contains(q) ||
                surah.number.toString() == q
            val matchesFilter = when (filterTab) {
                QuranFilterTab.ALL -> true
                QuranFilterTab.BOOKMARKED -> surah.ayahs.any {
                    bookmarkedAyahKeys.contains("${surah.number}:${it.numberInSurah}")
                }
                QuranFilterTab.OFFLINE -> downloadStates[surah.number]?.status == SurahDownloadStatus.DOWNLOADED
            }
            matchesSearch && matchesFilter
        }
    }

    if (selectedSurah != null) {
        val surah = selectedSurah
        val context = LocalContext.current
        val latestOnOpenSurah by rememberUpdatedState(onOpenSurah)
        val latestOnLoadAyahTafsir by rememberUpdatedState(onLoadAyahTafsir)
        BackHandler { selectedSurahNumber = null }

        LaunchedEffect(surah.number) {
            latestOnOpenSurah(surah.number)
        }

        DisposableEffect(context, settings.keepScreenOnReading) {
            val window = context.findActivity()?.window
            if (settings.keepScreenOnReading) {
                window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            onDispose {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        var showTranslit by remember(settings.showTransliteration) {
            mutableStateOf(settings.showTransliteration)
        }
        var expandedTafsirKey by remember(surah.number) { mutableStateOf<String?>(null) }
        var showJumpAyahDialog by remember { mutableStateOf(false) }
        var showTafsirDialog by remember { mutableStateOf(false) }

        val listState = rememberLazyListState()
        val coroutineScope = rememberCoroutineScope()
        val isThisSurahLoaded = recitationState.currentSurahNumber == surah.number
        val surahDownloadState = downloadStates[surah.number]
        val selectedEdition = remember(settings.selectedTranslationKey) {
            TranslationCatalog.resolveSingle(settings.selectedTranslationKey)
        }

        LaunchedEffect(surah.number, pendingJumpAyah) {
            val target = pendingJumpAyah ?: return@LaunchedEffect
            val ayahIndex = surah.ayahs.indexOfFirst { it.numberInSurah == target }
            if (ayahIndex >= 0) {
                listState.scrollToItem(ayahIndex + 1)
                pendingJumpAyah = null
            }
        }

        LaunchedEffect(isThisSurahLoaded, recitationState.currentAyahInSurah) {
            if (pendingJumpAyah == null && isThisSurahLoaded && (recitationState.isPlaying || recitationState.isBuffering)) {
                val ayahIndex = surah.ayahs.indexOfFirst { it.numberInSurah == recitationState.currentAyahInSurah }
                if (ayahIndex >= 0) {
                    listState.animateScrollToItem(ayahIndex + 1)
                }
            }
        }

        LaunchedEffect(expandedTafsirKey, tafsirState.selectedSource.id) {
            val openKey = expandedTafsirKey ?: return@LaunchedEffect
            val parts = openKey.split(":")
            if (parts.size == 2) {
                val sNum = parts[0].toIntOrNull()
                val aNum = parts[1].toIntOrNull()
                if (sNum == surah.number && aNum != null) {
                    latestOnLoadAyahTafsir(sNum, aNum)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("surah_detail_screen")
        ) {
            SabrZenTopBar(
                title = surah.englishName,
                subtitle = "SURAH ${surah.number} // ${surah.revelationType}",
                onBackClick = { selectedSurahNumber = null },
                trailingAction = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, tokens.borderSubtle, RoundedCornerShape(12.dp))
                                .clickable { showJumpAyahDialog = true }
                                .testTag("surah_jump_ayah_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SabrZenIcons.Search,
                                contentDescription = "Jump to Ayah",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, tokens.borderSubtle, RoundedCornerShape(12.dp))
                                .clickable { showTranslit = !showTranslit },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SabrZenIcons.Tune,
                                contentDescription = "Toggle transliteration",
                                tint = if (showTranslit) tokens.signalRed else tokens.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("surah_detail_lazy_list"),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SabrZenCard(
                        highlighted = true,
                        cornerRadius = 20.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = surah.name,
                                style = SabrZenTypography.arabicAyahStyle(34, settings.quranScript),
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${surah.englishNameTranslation.uppercase()} • ${surah.numberOfAyahs} AYAHS",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textMuted
                            )
                            if (surah.number != 9 && surah.number != 1) {
                                Spacer(modifier = Modifier.height(4.dp))
                                DotMatrixDivider()
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                                    style = SabrZenTypography.arabicAyahStyle(24, settings.quranScript),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            DotMatrixDivider()
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SabrZenButton(
                                    text = when {
                                        isThisSurahLoaded && recitationState.isPlaying -> "Pause Surah"
                                        isThisSurahLoaded -> "Resume"
                                        else -> "Play Surah"
                                    },
                                    onClick = {
                                        if (isThisSurahLoaded) onTogglePlayPause()
                                        else onPlaySurah(surah.number, 1)
                                    },
                                    style = SabrZenButtonStyle.ACCENT_RED,
                                    leadingIcon = if (isThisSurahLoaded && recitationState.isPlaying) {
                                        SabrZenIcons.Pause
                                    } else {
                                        SabrZenIcons.Play
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "surah_detail_play_button"
                                )

                                Surface(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showReciterDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, tokens.borderSubtle)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = SabrZenIcons.Reciter,
                                            contentDescription = "Select Reciter",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Surface(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, tokens.borderSubtle)
                                ) {
                                    SurahDownloadIconControl(
                                        downloadState = surahDownloadState,
                                        onDownload = { onDownloadSurah(surah.number) },
                                        onCancel = { onCancelDownload(surah.number) },
                                        onDelete = { onDeleteOfflineSurah(surah.number) },
                                        testTag = "surah_detail_download_button"
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showTafsirDialog = true }
                                    .testTag("quran_select_tafsir_button"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, tokens.borderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = SabrZenIcons.Description,
                                            contentDescription = null,
                                            tint = tokens.signalRed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "TAFSIR SOURCE",
                                                    style = SabrZenTypography.dotLabel.copy(fontSize = 9.sp),
                                                    color = tokens.textMuted
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(tokens.signalRedContainer)
                                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = tafsirState.selectedSource.language.uppercase(),
                                                        style = SabrZenTypography.dotLabel.copy(fontSize = 7.sp),
                                                        color = tokens.signalRed
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${tafsirState.selectedSource.name} • ${tafsirState.selectedSource.author}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "CHANGE",
                                            style = SabrZenTypography.dotLabel.copy(fontSize = 9.sp),
                                            color = tokens.signalRed
                                        )
                                        Icon(
                                            imageVector = SabrZenIcons.ChevronDown,
                                            contentDescription = "Change Tafsir Source",
                                            tint = tokens.signalRed,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            if (isThisSurahLoaded) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (recitationState.isPlaying) {
                                            "RECITING AYAH ${recitationState.currentAyahInSurah} OF ${surah.numberOfAyahs}"
                                        } else {
                                            "PAUSED • AYAH ${recitationState.currentAyahInSurah}/${surah.numberOfAyahs}"
                                        },
                                        style = SabrZenTypography.dotLabel,
                                        color = if (recitationState.isPlaying) tokens.signalRed else tokens.textMuted
                                    )
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(onClick = onOpenFullPlayer)
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "OPEN FULL PLAYER ▲",
                                            style = SabrZenTypography.dotLabel,
                                            color = tokens.signalRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(surah.ayahs, key = { it.number }) { ayah ->
                    val bookmarkKey = "${surah.number}:${ayah.numberInSurah}"
                    val isBookmarked = bookmarkedAyahKeys.contains(bookmarkKey)
                    val isTafsirOpen = expandedTafsirKey == bookmarkKey
                    val isPlayingThisAyah = isThisSurahLoaded &&
                        recitationState.currentAyahInSurah == ayah.numberInSurah

                    SabrZenCard(
                        accentBorder = isPlayingThisAyah || isBookmarked,
                        containerColor = if (isPlayingThisAyah) {
                            tokens.signalRedContainer.copy(alpha = 0.42f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        cornerRadius = 18.dp,
                        onClick = if (isThisSurahLoaded) {
                            { onSelectRecitationAyah(ayah.numberInSurah) }
                        } else {
                            null
                        },
                        modifier = Modifier.testTag("ayah_card_${ayah.numberInSurah}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DotMatrixBadge(
                                    text = "${surah.number}:${ayah.numberInSurah}",
                                    accentRed = isPlayingThisAyah || isBookmarked
                                )
                                Text(
                                    text = "JUZ ${ayah.juz}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textMuted
                                )
                                if (isPlayingThisAyah) {
                                    Box(modifier = Modifier.testTag("ayah_reciting_badge_${ayah.numberInSurah}")) {
                                        DotMatrixBadge(
                                            text = if (recitationState.isPlaying) "NOW RECITING" else "PAUSED",
                                            accentRed = true
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { onToggleBookmark(surah.number, ayah.numberInSurah) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("bookmark_ayah_${ayah.numberInSurah}")
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) SabrZenIcons.BookmarkFilled else SabrZenIcons.BookmarkOutline,
                                    contentDescription = "Bookmark Ayah",
                                    tint = if (isBookmarked) tokens.signalRed else tokens.textMuted
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val displayArabic = remember(ayah.text, settings.quranScript) {
                            when (settings.quranScript) {
                                QuranScriptStyle.SIMPLE -> ayah.text.replace(ARABIC_DIACRITICS_REGEX, "")
                                else -> ayah.text
                            }
                        }
                        val styledArabic = remember(displayArabic, settings.showTajweed, tokens.signalRed) {
                            buildAnnotatedString {
                                if (!settings.showTajweed) {
                                    append(displayArabic)
                                } else {
                                    displayArabic.forEach { ch ->
                                        val isTajweedMark = ch in '\u0651'..'\u0656' || ch in '\u06D6'..'\u06ED'
                                        if (isTajweedMark) {
                                            withStyle(SpanStyle(color = tokens.signalRed)) {
                                                append(ch)
                                            }
                                        } else {
                                            append(ch)
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = styledArabic,
                            style = SabrZenTypography.arabicAyahStyle(
                                fontSizeSp = settings.fontSize,
                                scriptStyle = settings.quranScript
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (showTranslit && !ayah.transliteration.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = ayah.transliteration,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.signalRed
                            )
                        }

                        if (settings.showTranslation) {
                            val isSynced = translationsState.surahNumber == surah.number &&
                                translationsState.ayahNumberInSurah == ayah.numberInSurah &&
                                translationsState.selectedKey == selectedEdition.key
                            val bundledText = when (selectedEdition.key) {
                                "muhiuddin" -> ayah.bengaliTranslation.takeIf { it.isNotBlank() }
                                "sahih" -> ayah.translation.takeIf { it.isNotBlank() }
                                else -> null
                            }
                            val resolvedItem = (if (isSynced) translationsState.activeItem else null)
                                ?: bundledText?.let {
                                    AyahTranslationItem(
                                        key = selectedEdition.key,
                                        author = selectedEdition.author,
                                        language = selectedEdition.language,
                                        text = it,
                                        languageName = selectedEdition.languageName
                                    )
                                }

                            Spacer(modifier = Modifier.height(10.dp))
                            if (isPlayingThisAyah) {
                                val isEditionLoading = resolvedItem == null &&
                                    (!isSynced || translationsState.isLoading)
                                TranslationEditionCard(
                                    edition = selectedEdition,
                                    item = resolvedItem,
                                    isLoading = isEditionLoading
                                )
                            } else if (resolvedItem != null) {
                                Text(
                                    text = resolvedItem.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        lineHeight = 23.sp,
                                        textDirection = TextDirection.Ltr
                                    ),
                                    textAlign = TextAlign.Start,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                val fallbackNote = if (selectedEdition.isBundled) {
                                    "Translation is not currently available for this Ayah."
                                } else {
                                    "${selectedEdition.author} (${selectedEdition.languageName}) loads when reciting this Surah, or choose an offline translation in Settings."
                                }
                                Text(
                                    text = fallbackNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                            }
                        }

                        val ayahTafsir = multiAyahTafsirMap[bookmarkKey]
                            ?.takeIf {
                                it.selectedSource.id == tafsirState.selectedSource.id &&
                                    it.surahNumber == surah.number &&
                                    it.ayahNumberInSurah == ayah.numberInSurah
                            }
                        val sourceName = tafsirState.selectedSource.name
                        val shortSourceName = if (sourceName.length > 22) "${sourceName.take(22)}…" else sourceName

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        expandedTafsirKey = if (isTafsirOpen) null else bookmarkKey
                                    }
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                                    .testTag("ayah_tafsir_button_${ayah.numberInSurah}"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = if (isTafsirOpen) "HIDE TAFSIR ▲" else "READ TAFSIR ($shortSourceName) ▼",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isTafsirOpen) tokens.signalRed else MaterialTheme.colorScheme.onBackground
                                )
                            }
                            if (isTafsirOpen) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showTafsirDialog = true }
                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                        .testTag("ayah_switch_tafsir_button_${ayah.numberInSurah}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "SWITCH BOOK",
                                        style = SabrZenTypography.dotLabel.copy(fontSize = 9.sp),
                                        color = tokens.signalRed
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isTafsirOpen) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .border(1.dp, tokens.borderSubtle, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                                    .testTag("ayah_tafsir_expanded_${ayah.numberInSurah}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tafsirState.selectedSource.name,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "AUTHOR: ${tafsirState.selectedSource.author.uppercase()}",
                                            style = SabrZenTypography.dotLabel.copy(fontSize = 8.sp),
                                            color = tokens.textMuted
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(tokens.signalRedContainer)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = tafsirState.selectedSource.language.uppercase(),
                                            style = SabrZenTypography.dotLabel.copy(fontSize = 7.sp),
                                            color = tokens.signalRed
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                DotMatrixDivider()
                                Spacer(modifier = Modifier.height(8.dp))

                                if (ayahTafsir == null || ayahTafsir.isLoading) {
                                    SabrZenLoadingIndicator(label = "LOADING ${tafsirState.selectedSource.name.uppercase()}...")
                                } else if (ayahTafsir.isUnavailable || ayahTafsir.tafsirText.isBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = SabrZenIcons.Info,
                                            contentDescription = null,
                                            tint = tokens.textMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Tafsir explanation is not currently available for this Ayah in ${tafsirState.selectedSource.name}.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textMuted
                                        )
                                    }
                                } else {
                                    Text(
                                        text = ayahTafsir.tafsirText,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 21.sp),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showJumpAyahDialog) {
            AyahQuickPickerDialog(
                surah = surah,
                currentAyahInSurah = if (isThisSurahLoaded) recitationState.currentAyahInSurah else 1,
                onSelect = { ayahNum ->
                    showJumpAyahDialog = false
                    val ayahIndex = surah.ayahs.indexOfFirst { it.numberInSurah == ayahNum }
                    if (ayahIndex >= 0) {
                        coroutineScope.launch { listState.animateScrollToItem(ayahIndex + 1) }
                    }
                    if (isThisSurahLoaded) {
                        onSelectRecitationAyah(ayahNum)
                    }
                },
                onDismiss = { showJumpAyahDialog = false }
            )
        }

        if (showTafsirDialog) {
            TafsirPickerDialog(
                sources = tafsirSources,
                selectedSourceId = tafsirState.selectedSource.id,
                onSelect = { sourceId ->
                    onSelectTafsirSource(sourceId)
                    showTafsirDialog = false
                },
                onDismiss = { showTafsirDialog = false }
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("quran_screen")
        ) {
            SabrZenTopBar(
                title = "Al-Quran",
                subtitle = "${surahs.size} SURAHS • $formattedAyahCount AYAHS",
                trailingAction = {
                    if (recitationState.hasActiveTrack) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, tokens.signalRed.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenFullPlayer)
                                .testTag("quran_open_player_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SabrZenIcons.Headphones,
                                contentDescription = "Open Audio Player",
                                tint = tokens.signalRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showReciterDialog = true }
                        .testTag("quran_reciter_selector"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tokens.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = SabrZenIcons.Reciter,
                                contentDescription = null,
                                tint = tokens.signalRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "QARI // ${recitationState.selectedReciter.name.uppercase()}",
                                    style = SabrZenTypography.dotLabel,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${recitationState.selectedReciter.arabicName} • ${recitationState.selectedReciter.style}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textMuted
                                )
                            }
                        }
                        Text(
                            text = "CHANGE",
                            style = SabrZenTypography.dotLabel,
                            color = tokens.signalRed
                        )
                    }
                }

                SabrZenTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search 114 Surahs by name or number...",
                    leadingIcon = SabrZenIcons.Search,
                    testTag = "quran_search_input"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipItem(
                        label = "ALL (${surahs.size})",
                        selected = filterTab == QuranFilterTab.ALL,
                        onClick = { filterTab = QuranFilterTab.ALL }
                    )
                    FilterChipItem(
                        label = "SAVED (${bookmarkedAyahKeys.size})",
                        selected = filterTab == QuranFilterTab.BOOKMARKED,
                        onClick = { filterTab = QuranFilterTab.BOOKMARKED }
                    )
                    FilterChipItem(
                        label = "OFFLINE ($offlineSurahCount)",
                        selected = filterTab == QuranFilterTab.OFFLINE,
                        onClick = { filterTab = QuranFilterTab.OFFLINE }
                    )
                }

                val resumeSurah = remember(lastPlayedBookmark, surahs) {
                    lastPlayedBookmark?.let { bm -> surahs.firstOrNull { it.number == bm.surahNumber } }
                }

                if (filterTab == QuranFilterTab.BOOKMARKED) {
                    val bookmarkedEntries = remember(bookmarkedAyahKeys, surahs, searchQuery) {
                        val surahsByNum = surahs.associateBy { it.number }
                        val q = searchQuery.trim()
                        bookmarkedAyahKeys.mapNotNull { key ->
                            val parts = key.split(":")
                            if (parts.size != 2) return@mapNotNull null
                            val sNum = parts[0].toIntOrNull() ?: return@mapNotNull null
                            val aNum = parts[1].toIntOrNull() ?: return@mapNotNull null
                            val surah = surahsByNum[sNum] ?: return@mapNotNull null
                            val ayah = surah.ayahs.firstOrNull { it.numberInSurah == aNum } ?: return@mapNotNull null
                            val matches = q.isBlank() ||
                                surah.englishName.contains(q, ignoreCase = true) ||
                                surah.number.toString() == q ||
                                ayah.translation.contains(q, ignoreCase = true) ||
                                ayah.bengaliTranslation.contains(q, ignoreCase = true) ||
                                ayah.text.contains(q)
                            if (matches) Triple(key, surah, ayah) else null
                        }.sortedWith(compareBy({ it.second.number }, { it.third.numberInSurah }))
                    }

                    if (bookmarkedEntries.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = SabrZenIcons.BookmarkOutline,
                                    contentDescription = null,
                                    tint = tokens.textMuted,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (bookmarkedAyahKeys.isEmpty()) "NO SAVED AYAHS YET" else "NO BOOKMARKS MATCH SEARCH",
                                    style = SabrZenTypography.dotLabel,
                                    color = tokens.textMuted
                                )
                            }
                        }
                    } else {
                        val activeEdition = remember(settings.selectedTranslationKey) {
                            TranslationCatalog.resolveSingle(settings.selectedTranslationKey)
                        }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("quran_bookmarks_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(bookmarkedEntries, key = { it.first }) { (bookmarkKey, surah, ayah) ->
                                val previewTranslation = if (activeEdition.language == "bn") {
                                    ayah.bengaliTranslation.ifBlank { ayah.translation }
                                } else {
                                    ayah.translation.ifBlank { ayah.bengaliTranslation }
                                }
                                SabrZenCard(
                                    onClick = {
                                        pendingJumpAyah = ayah.numberInSurah
                                        selectedSurahNumber = surah.number
                                    },
                                    cornerRadius = 16.dp,
                                    contentPadding = PaddingValues(14.dp),
                                    modifier = Modifier.testTag("bookmark_item_${surah.number}_${ayah.numberInSurah}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            DotMatrixBadge(
                                                text = bookmarkKey,
                                                accentRed = true
                                            )
                                            Text(
                                                text = surah.englishName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onPlaySurah(surah.number, ayah.numberInSurah) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("bookmark_play_${surah.number}_${ayah.numberInSurah}")
                                            ) {
                                                Icon(
                                                    imageVector = SabrZenIcons.Play,
                                                    contentDescription = "Play ${surah.englishName} Ayah ${ayah.numberInSurah}",
                                                    tint = MaterialTheme.colorScheme.onBackground,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onToggleBookmark(surah.number, ayah.numberInSurah) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("bookmark_remove_${surah.number}_${ayah.numberInSurah}")
                                            ) {
                                                Icon(
                                                    imageVector = SabrZenIcons.BookmarkFilled,
                                                    contentDescription = "Remove bookmark",
                                                    tint = tokens.signalRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = ayah.text,
                                        style = SabrZenTypography.arabicAyahStyle(
                                            fontSizeSp = settings.fontSize.coerceIn(20, 28),
                                            scriptStyle = settings.quranScript
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        textAlign = TextAlign.End,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (previewTranslation.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = previewTranslation,
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                            color = tokens.textMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (filteredSurahs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = SabrZenIcons.Quran,
                                contentDescription = null,
                                tint = tokens.textMuted,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "NO SURAHS MATCH FILTER",
                                style = SabrZenTypography.dotLabel,
                                color = tokens.textMuted
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("quran_surah_list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filterTab == QuranFilterTab.ALL && searchQuery.isBlank() && resumeSurah != null && lastPlayedBookmark != null) {
                            item(key = "resume_card") {
                                val isResumeActivePlaying = recitationState.currentSurahNumber == resumeSurah.number &&
                                    recitationState.currentAyahInSurah == lastPlayedBookmark.ayahInSurah &&
                                    recitationState.isPlaying
                                SabrZenCard(
                                    highlighted = true,
                                    accentBorder = true,
                                    onClick = {
                                        pendingJumpAyah = lastPlayedBookmark.ayahInSurah
                                        selectedSurahNumber = resumeSurah.number
                                    },
                                    cornerRadius = 16.dp,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier.testTag("quran_resume_card")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(tokens.signalRed)
                                                )
                                                Text(
                                                    text = "RESUME // LAST PLAYED",
                                                    style = SabrZenTypography.dotLabel.copy(fontSize = 9.sp),
                                                    color = tokens.signalRed
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = resumeSurah.englishName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = resumeSurah.name,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = AmiriFontFamily,
                                                        fontSize = 18.sp
                                                    ),
                                                    color = tokens.textMuted
                                                )
                                            }
                                            Text(
                                                text = "AYAH ${lastPlayedBookmark.ayahInSurah} OF ${resumeSurah.numberOfAyahs}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textMuted
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    if (isResumeActivePlaying) onTogglePlayPause()
                                                    else onResumeLastPlayed()
                                                }
                                                .testTag("quran_resume_play_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(tokens.signalRed),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (isResumeActivePlaying) SabrZenIcons.Pause else SabrZenIcons.Play,
                                                    contentDescription = if (isResumeActivePlaying) "Pause recitation" else "Resume recitation",
                                                    tint = MaterialTheme.colorScheme.onSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        items(filteredSurahs, key = { it.number }) { surah ->
                            val isActiveSurah = recitationState.currentSurahNumber == surah.number
                            val dlState = downloadStates[surah.number]

                            SabrZenCard(
                                onClick = { selectedSurahNumber = surah.number },
                                accentBorder = isActiveSurah,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier.testTag("surah_item_${surah.number}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isActiveSurah) tokens.signalRedContainer
                                                    else MaterialTheme.colorScheme.surfaceVariant
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isActiveSurah) tokens.signalRed else tokens.borderSubtle,
                                                    RoundedCornerShape(10.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = surah.number.toString().padStart(2, '0'),
                                                style = SabrZenTypography.monoTabular.copy(fontWeight = FontWeight.Bold),
                                                color = if (isActiveSurah) tokens.signalRed else MaterialTheme.colorScheme.onBackground
                                            )
                                        }
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = surah.englishName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = surah.name,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = AmiriFontFamily,
                                                        fontSize = 18.sp
                                                    ),
                                                    color = tokens.textMuted
                                                )
                                            }
                                            Text(
                                                text = "${surah.englishNameTranslation} • ${surah.revelationType.uppercase()} • ${surah.numberOfAyahs}V",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        SurahDownloadIconControl(
                                            downloadState = dlState,
                                            onDownload = { onDownloadSurah(surah.number) },
                                            onCancel = { onCancelDownload(surah.number) },
                                            onDelete = { onDeleteOfflineSurah(surah.number) },
                                            testTag = "download_surah_${surah.number}",
                                            showLabel = false
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    if (isActiveSurah) onTogglePlayPause()
                                                    else onPlaySurah(surah.number, 1)
                                                }
                                                .testTag("play_surah_${surah.number}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isActiveSurah) tokens.signalRed
                                                        else MaterialTheme.colorScheme.surfaceVariant
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (isActiveSurah && recitationState.isPlaying) {
                                                        SabrZenIcons.Pause
                                                    } else {
                                                        SabrZenIcons.Play
                                                    },
                                                    contentDescription = "Play ${surah.englishName}",
                                                    tint = if (isActiveSurah) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onBackground,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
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
}

@Composable
fun FilterChipItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = SabrZenThemeTokens.colors
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface
                )
                .border(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else tokens.borderSubtle,
                    RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
