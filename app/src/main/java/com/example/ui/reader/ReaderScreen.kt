package com.example.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.ReaderTheme
import com.example.services.tts.SpeechEngineState
import com.example.services.tts.SpeechSettingsRepository
import com.example.ui.components.EmptyStudioCard
import com.example.ui.theme.DarkReaderPalette
import com.example.ui.theme.DisplaySerifFamily
import com.example.ui.theme.LightReaderPalette
import com.example.ui.theme.ReaderSerifFamily
import com.example.ui.theme.SepiaReaderPalette
import com.example.utils.GermanTextUtils
import com.example.utils.SentenceSegment
import com.example.viewmodel.LookupSheetState
import com.example.viewmodel.ReaderUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    uiState: ReaderUiState,
    onBack: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenVoiceSetup: () -> Unit,
    onNextChapter: () -> Unit,
    onPreviousChapter: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onToggleBookmark: () -> Unit,
    onJumpToBookmark: (com.example.data.entities.BookmarkEntity) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onScrollProgress: (Float, Int) -> Unit,
    onLookupText: (String, String, Boolean) -> Unit,
    onDownloadTranslationModels: () -> Unit,
    onSaveVocab: (String, String) -> Unit,
    onDismissLookup: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlaySentence: (Int) -> Unit,
    onPronounceWord: (String) -> Unit,
    onNextSentence: () -> Unit,
    onPreviousSentence: () -> Unit,
    onSetReaderTheme: (ReaderTheme) -> Unit,
    onSetFontSize: (Float) -> Unit,
    onSetLineSpacing: (Float) -> Unit,
    onSetParagraphSpacing: (Float) -> Unit,
    onSetTtsSpeed: (Float) -> Unit,
    onSetSentenceHighlighting: (Boolean) -> Unit,
    onSetContinuousReading: (Boolean) -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onClearSnack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = when (uiState.preferences.readerTheme) {
        ReaderTheme.LIGHT -> LightReaderPalette
        ReaderTheme.SEPIA -> SepiaReaderPalette
        ReaderTheme.DARK -> DarkReaderPalette
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    DisposableEffect(Unit) {
        onResumeTimer()
        onDispose { onPauseTimer() }
    }

    LaunchedEffect(uiState.snackMessage) {
        uiState.snackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearSnack()
        }
    }

    val isBookmarked = remember(uiState.bookmarks, uiState.currentChapterIndex) {
        uiState.bookmarks.any { it.chapterIndex == uiState.currentChapterIndex }
    }
    val bookmarkScale by animateFloatAsState(
        targetValue = if (isBookmarked) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
        label = "bookmark_scale",
    )

    val paragraphs = remember(uiState.currentChapter?.content) {
        GermanTextUtils.splitIntoParagraphs(uiState.currentChapter?.content.orEmpty())
    }
    val sentencesByParagraph = remember(uiState.sentences) {
        uiState.sentences.groupBy { it.paragraphIndex }
    }

    // Track scroll progress & persist automatically
    val scrollFraction by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount.coerceAtLeast(1)
            val firstIdx = listState.firstVisibleItemIndex
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: firstIdx
            when {
                totalItems <= 1 -> 1f
                lastVisible >= totalItems - 1 -> 1f
                else -> (firstIdx.toFloat() / (totalItems - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
            }
        }
    }

    LaunchedEffect(scrollFraction, listState.firstVisibleItemIndex, uiState.currentChapterIndex) {
        if (uiState.book != null && uiState.chapters.isNotEmpty()) {
            onScrollProgress(scrollFraction, listState.firstVisibleItemIndex)
        }
    }

    // Reset scroll when switching chapter
    LaunchedEffect(uiState.currentChapterIndex, uiState.book?.id) {
        val target = if (uiState.book?.currentChapter == uiState.currentChapterIndex) {
            uiState.book.currentPosition.coerceIn(0, (paragraphs.size).coerceAtLeast(0))
        } else 0
        listState.scrollToItem(target)
    }

    // Auto-scroll to active sentence during TTS playback
    LaunchedEffect(uiState.activeSentenceIndex) {
        val seg = uiState.sentences.firstOrNull { it.index == uiState.activeSentenceIndex }
        if (seg != null && uiState.speechStatus.engineState in setOf(SpeechEngineState.PLAYING, SpeechEngineState.SYNTHESIZING)) {
            listState.animateScrollToItem((seg.paragraphIndex + 1).coerceAtLeast(0))
        }
    }

    if (uiState.book == null || uiState.currentChapter == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyStudioCard(
                title = "No book open",
                body = "Choose a German book from your Library to open the reading studio.",
                icon = Icons.Rounded.MenuBook,
                action = {
                    Button(onClick = onOpenLibrary, shape = RoundedCornerShape(14.dp)) {
                        Text("Open Library")
                    }
                },
            )
        }
        return
    }

    val book = uiState.book
    val chapter = uiState.currentChapter

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                color = palette.background.copy(alpha = 0.96f),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth().statusBarsPadding(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("reader_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.text)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = book.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${chapter.title} · ${book.progressPercentage.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = bookmarkScale
                                    scaleY = bookmarkScale
                                }
                                .testTag("reader_bookmark_button"),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (isBookmarked) "Remove bookmark" else "Add bookmark",
                                tint = if (isBookmarked) palette.accent else palette.text,
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("reader_more_button"),
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = palette.text)
                            }
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Chapters (${uiState.chapters.size})") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showChaptersSheet = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Bookmarks (${uiState.bookmarks.size})") },
                                    leadingIcon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                                    onClick = { showMoreMenu = false; showBookmarksSheet = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("German Neural Voice") },
                                    leadingIcon = { Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null) },
                                    onClick = { showMoreMenu = false; onOpenVoiceSetup() },
                                )
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (book.progressPercentage / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(2.5.dp),
                        color = palette.accent,
                        trackColor = palette.divider,
                        strokeCap = StrokeCap.Square,
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.divider),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    AnimatedVisibility(visible = uiState.speechStatus.engineState == SpeechEngineState.PLAYING || uiState.speechStatus.engineState == SpeechEngineState.SYNTHESIZING) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (uiState.speechStatus.engineState == SpeechEngineState.SYNTHESIZING) {
                                    "Synthesizing locally…"
                                } else {
                                    "Sentence ${uiState.activeSentenceIndex + 1} of ${uiState.sentences.size}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                            )
                            Row {
                                TextButton(onClick = onPreviousSentence) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous sentence", tint = palette.text, modifier = Modifier.size(18.dp))
                                }
                                TextButton(onClick = onNextSentence) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next sentence", tint = palette.text, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onPreviousChapter,
                            enabled = uiState.currentChapterIndex > 0,
                            modifier = Modifier.testTag("reader_prev_chapter"),
                        ) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = "Previous chapter",
                                tint = if (uiState.currentChapterIndex > 0) palette.text else palette.secondaryText.copy(alpha = 0.4f),
                            )
                        }

                        // Central NeuTTS Play/Pause pill
                        Surface(
                            onClick = onTogglePlayPause,
                            shape = CircleShape,
                            color = palette.accent,
                            modifier = Modifier.size(48.dp).testTag("reader_play_pause_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                when (uiState.speechStatus.engineState) {
                                    SpeechEngineState.SYNTHESIZING, SpeechEngineState.INITIALIZING -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = palette.background,
                                            strokeWidth = 2.dp,
                                        )
                                    }
                                    SpeechEngineState.PLAYING -> {
                                        Icon(Icons.Rounded.Pause, contentDescription = "Pause narration", tint = palette.background)
                                    }
                                    else -> {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play narration", tint = palette.background)
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = onNextChapter,
                            enabled = uiState.currentChapterIndex < uiState.chapters.lastIndex,
                            modifier = Modifier.testTag("reader_next_chapter"),
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Next chapter",
                                tint = if (uiState.currentChapterIndex < uiState.chapters.lastIndex) palette.text else palette.secondaryText.copy(alpha = 0.4f),
                            )
                        }

                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("reader_settings_button"),
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Reading settings", tint = palette.text)
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 26.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(uiState.preferences.paragraphSpacingDp.dp),
            ) {
                item(key = "chapter_header") {
                    Column(modifier = Modifier.padding(bottom = 12.dp)) {
                        Text(
                            text = "CHAPTER ${uiState.currentChapterIndex + 1} OF ${uiState.chapters.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            letterSpacing = 1.4.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = chapter.title,
                            style = TextStyle(
                                fontFamily = DisplaySerifFamily,
                                fontSize = (uiState.preferences.fontSizeSp + 7f).sp,
                                lineHeight = (uiState.preferences.fontSizeSp + 14f).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.text,
                            ),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tap any word to translate · Long-press a paragraph to translate & listen",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText,
                        )
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = palette.divider)
                    }
                }

                itemsIndexed(paragraphs, key = { idx, _ -> "p_${uiState.currentChapterIndex}_$idx" }) { pIdx, paragraph ->
                    val paraSentences = sentencesByParagraph[pIdx].orEmpty()
                    ReaderParagraphBlock(
                        paragraph = paragraph,
                        sentences = paraSentences,
                        activeSentenceIndex = if (uiState.preferences.sentenceHighlighting) uiState.activeSentenceIndex else -1,
                        fontSizeSp = uiState.preferences.fontSizeSp,
                        lineSpacingMultiplier = uiState.preferences.lineSpacingMultiplier,
                        textColor = palette.text,
                        highlightColor = palette.highlightBackground,
                        onWordTapped = { word, contextSentence ->
                            onLookupText(word, contextSentence, false)
                        },
                        onParagraphLongPressed = {
                            onLookupText(paragraph, paragraph, true)
                        },
                        onListenParagraph = {
                            val firstSeg = paraSentences.firstOrNull()
                            if (firstSeg != null) onPlaySentence(firstSeg.index)
                        },
                    )
                }

                item(key = "chapter_footer") {
                    Spacer(Modifier.height(18.dp))
                    HorizontalDivider(color = palette.divider)
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        OutlinedButton(
                            onClick = onPreviousChapter,
                            enabled = uiState.currentChapterIndex > 0,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Previous")
                        }
                        Button(
                            onClick = onNextChapter,
                            enabled = uiState.currentChapterIndex < uiState.chapters.lastIndex,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(if (uiState.currentChapterIndex < uiState.chapters.lastIndex) "Next Chapter" else "Finished")
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    // Word / Sentence / Paragraph Translation Lookup Sheet
    uiState.lookupSheet?.let { lookup ->
        LookupBottomSheet(
            state = lookup,
            onDismiss = onDismissLookup,
            onCopy = { text -> clipboard.setText(AnnotatedString(text)) },
            onPronounce = { onPronounceWord(lookup.sourceText) },
            onDownloadModels = onDownloadTranslationModels,
            onSave = { note, meaning -> onSaveVocab(note, meaning) },
        )
    }

    // Reading Studio Settings Sheet
    if (showSettingsSheet) {
        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Reading Studio", style = MaterialTheme.typography.headlineMedium)

                Text("Theme", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderTheme.entries.forEach { t ->
                        FilterChip(
                            selected = uiState.preferences.readerTheme == t,
                            onClick = { onSetReaderTheme(t) },
                            label = { Text(t.label) },
                            modifier = Modifier.testTag("reader_theme_${t.name.lowercase()}"),
                        )
                    }
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Font Size", style = MaterialTheme.typography.titleSmall)
                        Text("${uiState.preferences.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                    }
                    Slider(
                        value = uiState.preferences.fontSizeSp,
                        onValueChange = onSetFontSize,
                        valueRange = 14f..28f,
                    )
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Line Spacing", style = MaterialTheme.typography.titleSmall)
                        Text(String.format("%.2fx", uiState.preferences.lineSpacingMultiplier), style = MaterialTheme.typography.labelLarge)
                    }
                    Slider(
                        value = uiState.preferences.lineSpacingMultiplier,
                        onValueChange = onSetLineSpacing,
                        valueRange = 1.25f..2.2f,
                    )
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Paragraph Spacing", style = MaterialTheme.typography.titleSmall)
                        Text("${uiState.preferences.paragraphSpacingDp.toInt()} dp", style = MaterialTheme.typography.labelLarge)
                    }
                    Slider(
                        value = uiState.preferences.paragraphSpacingDp,
                        onValueChange = onSetParagraphSpacing,
                        valueRange = 6f..28f,
                    )
                }

                Text("Narration Speed (NeuTTS)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SpeechSettingsRepository.SUPPORTED_SPEEDS) { spd ->
                        FilterChip(
                            selected = kotlin.math.abs(uiState.preferences.ttsSpeed - spd) < 0.05f,
                            onClick = { onSetTtsSpeed(spd) },
                            label = { Text("${spd}x") },
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Sentence Highlighting", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = uiState.preferences.sentenceHighlighting, onCheckedChange = onSetSentenceHighlighting)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Continuous Reading", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = uiState.preferences.continuousReading, onCheckedChange = onSetContinuousReading)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Chapters Sheet
    if (showChaptersSheet) {
        ModalBottomSheet(onDismissRequest = { showChaptersSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    "Chapters",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                    itemsIndexed(uiState.chapters) { idx, ch ->
                        val isCurrent = idx == uiState.currentChapterIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectChapter(idx)
                                    showChaptersSheet = false
                                }
                                .background(if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${ch.wordCount} words", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isCurrent) {
                                Text("Reading", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    // Bookmarks Sheet
    if (showBookmarksSheet) {
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    "Bookmarks",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
                if (uiState.bookmarks.isEmpty()) {
                    Text(
                        "No bookmarks yet. Tap the bookmark icon in the top bar to save your spot.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(300.dp)) {
                        items(uiState.bookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onJumpToBookmark(bm)
                                        showBookmarksSheet = false
                                    }
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Chapter ${bm.chapterIndex + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text(bm.selectedText, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove bookmark")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderParagraphBlock(
    paragraph: String,
    sentences: List<SentenceSegment>,
    activeSentenceIndex: Int,
    fontSizeSp: Float,
    lineSpacingMultiplier: Float,
    textColor: Color,
    highlightColor: Color,
    onWordTapped: (String, String) -> Unit,
    onParagraphLongPressed: () -> Unit,
    onListenParagraph: () -> Unit,
) {
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val annotated = remember(paragraph, sentences, activeSentenceIndex, highlightColor) {
        buildAnnotatedString {
            append(paragraph)
            if (activeSentenceIndex >= 0) {
                val activeSeg = sentences.firstOrNull { it.index == activeSentenceIndex }
                if (activeSeg != null) {
                    val start = paragraph.indexOf(activeSeg.text)
                    if (start >= 0) {
                        addStyle(
                            SpanStyle(background = highlightColor),
                            start,
                            (start + activeSeg.text.length).coerceAtMost(paragraph.length),
                        )
                    }
                }
            }
        }
    }

    Text(
        text = annotated,
        style = TextStyle(
            fontFamily = ReaderSerifFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * lineSpacingMultiplier).sp,
            color = textColor,
        ),
        onTextLayout = { layoutResult = it },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(paragraph, sentences) {
                detectTapGestures(
                    onTap = { pos ->
                        val layout = layoutResult ?: return@detectTapGestures
                        val offset = layout.getOffsetForPosition(pos).coerceIn(0, (paragraph.length - 1).coerceAtLeast(0))
                        val word = extractWordAtOffset(paragraph, offset)
                        val contextSentence = sentences.firstOrNull {
                            val idx = paragraph.indexOf(it.text)
                            idx >= 0 && offset in idx..(idx + it.text.length)
                        }?.text ?: paragraph
                        if (word.isNotBlank()) {
                            onWordTapped(word, contextSentence)
                        }
                    },
                    onLongPress = {
                        onParagraphLongPressed()
                    },
                    onDoubleTap = {
                        onListenParagraph()
                    },
                )
            },
    )
}

private fun extractWordAtOffset(text: String, offset: Int): String {
    if (text.isEmpty()) return ""
    val safeOffset = offset.coerceIn(0, text.lastIndex)
    var start = safeOffset
    var end = safeOffset
    while (start > 0 && (text[start - 1].isLetter() || text[start - 1] == '-')) start--
    while (end < text.length && (text[end].isLetter() || text[end] == '-')) end++
    return text.substring(start, end).trim()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LookupBottomSheet(
    state: LookupSheetState,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onPronounce: () -> Unit,
    onDownloadModels: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var note by remember(state.sourceText) { mutableStateOf("") }
    var manualMeaning by remember(state.sourceText) { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (state.isParagraph) "Passage Translation" else "Word Lookup",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                IconButton(onClick = onPronounce, modifier = Modifier.testTag("lookup_pronounce_button")) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Pronounce German text")
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = state.sourceText,
                    style = if (state.isParagraph) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp),
                )
            }

            when {
                state.isLoading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Translating offline (DE → EN)…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                state.modelMissingMessage != null -> {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = state.modelMissingMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Button(
                                onClick = onDownloadModels,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("download_translation_model_button"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download DE → EN Model")
                            }
                        }
                    }
                    OutlinedTextField(
                        value = manualMeaning,
                        onValueChange = { manualMeaning = it },
                        label = { Text("Or enter English meaning manually") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                state.errorMessage != null -> {
                    Text(state.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                state.translatedText != null -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = state.translatedText,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onCopy(state.translatedText) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy translation", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (!state.isParagraph) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Personal note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            state.savedStatusMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                    Text("Close")
                }
                Button(
                    onClick = { onSave(note, manualMeaning) },
                    enabled = state.savedStatusMessage == null && (!state.translatedText.isNullOrBlank() || manualMeaning.isNotBlank()),
                    modifier = Modifier.weight(1f).testTag("save_vocab_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Save Word")
                }
            }
        }
    }
}
