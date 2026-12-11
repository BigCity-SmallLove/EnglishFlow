package com.englishflow.feature.reading

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishflow.core.common.EnglishTextTokenizer
import com.englishflow.core.model.AudioSourceType
import com.englishflow.core.model.ReaderPreferences
import com.englishflow.core.model.ReaderTheme
import com.englishflow.core.model.UiState
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.audio.PronunciationPlaybackState
import com.englishflow.core.ui.audio.rememberPronunciationPlayer
import com.englishflow.core.ui.components.EnglishFlowTopBar
import com.englishflow.core.ui.components.ErrorStateView
import com.englishflow.core.ui.components.LoadingStateView
import com.englishflow.core.ui.components.StatusPill
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun ReaderRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.readerPreferences.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val wordLookup by viewModel.wordLookupSheet.collectAsStateWithLifecycle()
    val aiSheet by viewModel.aiSheet.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
    val phraseDialogParagraph by viewModel.phraseDialogParagraph.collectAsStateWithLifecycle()

    val pronunciationPlayer = rememberPronunciationPlayer()
    val audioState by pronunciationPlayer.state.collectAsStateWithLifecycle()

    DisposableEffect(viewModel) {
        onDispose { viewModel.finishReadingSession() }
    }

    ReaderScreen(
        uiState = uiState,
        preferences = prefs,
        isFavorite = isFavorite,
        wordLookupSheet = wordLookup,
        aiSheet = aiSheet,
        audioState = audioState,
        showSettingsSheet = showSettings,
        phraseDialogParagraph = phraseDialogParagraph,
        onNavigateBack = {
            viewModel.finishReadingSession()
            onNavigateBack()
        },
        onRetry = viewModel::loadArticle,
        onViewportChanged = viewModel::onViewportChanged,
        onPersistProgress = viewModel::persistProgressSnapshot,
        onToggleFavorite = viewModel::toggleFavorite,
        onToggleSettingsSheet = viewModel::openSettingsSheet,
        onUpdatePreferences = viewModel::updateReaderPreferences,
        onWordTapped = viewModel::onWordTapped,
        onDismissWordLookup = viewModel::dismissWordLookup,
        onPlayWordPronunciation = { word, remoteUrl ->
            pronunciationPlayer.play(
                word = word,
                localFilePath = null,
                remoteUrl = remoteUrl,
                cacheAudioAsync = { url -> viewModel.cacheWordAudio(url) },
            )
        },
        onToggleAudioPause = pronunciationPlayer::togglePlayPause,
        onReplayAudio = pronunciationPlayer::replay,
        onSaveWordToVocabulary = viewModel::saveLookedUpWordToVocabulary,
        onTranslateWordWithAi = viewModel::translateLookedUpWordToChineseWithAi,
        onRequestAiWordExplain = viewModel::requestAiWordExplanation,
        onRequestAiSentenceAnalysis = viewModel::requestAiSentenceAnalysis,
        onRequestAiParagraphExplain = viewModel::requestAiParagraphExplanation,
        onOpenPhraseDialog = viewModel::openPhraseDialog,
        onRequestAiPhraseExplain = viewModel::requestAiPhraseExplanation,
        onRequestFullTranslation = viewModel::requestFullArticleTranslation,
        onCancelAiRequest = viewModel::cancelActiveAiRequest,
        onSaveAiNote = viewModel::saveCurrentAiNote,
        onDismissAiSheet = viewModel::dismissAiSheet,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderScreen(
    uiState: UiState<ReaderUiModel>,
    preferences: ReaderPreferences,
    isFavorite: Boolean,
    wordLookupSheet: WordLookupSheetState?,
    aiSheet: AiAssistantSheetState?,
    audioState: PronunciationPlaybackState,
    showSettingsSheet: Boolean,
    phraseDialogParagraph: String?,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    onViewportChanged: (Int, Int) -> Unit,
    onPersistProgress: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleSettingsSheet: (Boolean) -> Unit,
    onUpdatePreferences: (Float?, Float?, ReaderTheme?) -> Unit,
    onWordTapped: (String, String?) -> Unit,
    onDismissWordLookup: () -> Unit,
    onPlayWordPronunciation: (String, String?) -> Unit,
    onToggleAudioPause: () -> Unit,
    onReplayAudio: () -> Unit,
    onSaveWordToVocabulary: () -> Unit,
    onTranslateWordWithAi: () -> Unit,
    onRequestAiWordExplain: (String, String?) -> Unit,
    onRequestAiSentenceAnalysis: (String) -> Unit,
    onRequestAiParagraphExplain: (String) -> Unit,
    onOpenPhraseDialog: (String?) -> Unit,
    onRequestAiPhraseExplain: (String, String?) -> Unit,
    onRequestFullTranslation: () -> Unit,
    onCancelAiRequest: () -> Unit,
    onSaveAiNote: () -> Unit,
    onDismissAiSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (bgColor, textColor) = when (preferences.readerTheme) {
        ReaderTheme.SYSTEM -> MaterialTheme.colorScheme.background to MaterialTheme.colorScheme.onBackground
        ReaderTheme.SEPIA -> Color(0xFFF6EFDE) to Color(0xFF3E3022)
        ReaderTheme.PAPER_GRAY -> Color(0xFFECEFF1) to Color(0xFF1E293B)
        ReaderTheme.DARK -> Color(0xFF121615) to Color(0xFFE2E8F0)
    }

    val title = (uiState as? UiState.Success)?.data?.content?.title
        ?: stringResource(UiR.string.reader_title_fallback)

    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(
                title = title,
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = onRequestFullTranslation) {
                        Icon(Icons.Outlined.Translate, contentDescription = stringResource(UiR.string.reader_translate_full))
                    }
                    IconButton(onClick = { onToggleSettingsSheet(true) }) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(UiR.string.reader_settings))
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when (uiState) {
            is UiState.Loading -> LoadingStateView(
                message = "正在加载正文与本地缓存…",
                modifier = Modifier.padding(innerPadding),
            )
            is UiState.Error -> ErrorStateView(
                message = uiState.message,
                onRetry = onRetry,
                modifier = Modifier.padding(innerPadding),
            )
            is UiState.Empty -> Unit
            is UiState.Success -> {
                val model = uiState.data
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = model.initialParagraphIndex.coerceAtLeast(0),
                    initialFirstVisibleItemScrollOffset = model.initialScrollOffset.coerceAtLeast(0),
                )

                LaunchedEffect(listState) {
                    snapshotFlow {
                        listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
                    }
                        .distinctUntilChanged()
                        .collect { (idx, offset) ->
                            onViewportChanged(idx, offset)
                        }
                }

                LaunchedEffect(listState.isScrollInProgress) {
                    if (!listState.isScrollInProgress) {
                        onPersistProgress()
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(bgColor),
                ) {
                    val total = model.body.paragraphs.size.coerceAtLeast(1)
                    val progressFraction = ((listState.firstVisibleItemIndex + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                    )

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = model.content.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = textColor,
                                )
                                Text(
                                    text = listOfNotNull(
                                        model.content.author,
                                        model.content.license,
                                        if (model.body.fromCache) "离线缓存" else "在线获取已缓存",
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = textColor.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = "提示：点击文中任意英文单词即可查词、听发音或加入生词本",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(top = 10.dp))
                        }

                        itemsIndexed(
                            items = model.body.paragraphs,
                            key = { idx, _ -> "para_$idx" },
                        ) { _, paragraph ->
                            InteractiveEnglishParagraph(
                                paragraph = paragraph,
                                fontSizeSp = preferences.fontSizeSp,
                                lineSpacingMultiplier = preferences.lineSpacingMultiplier,
                                textColor = textColor,
                                onWordTapped = onWordTapped,
                                onAnalyzeSentence = onRequestAiSentenceAnalysis,
                                onExplainParagraph = onRequestAiParagraphExplain,
                                onExplainPhrase = { onOpenPhraseDialog(paragraph) },
                            )
                        }
                    }
                }
            }
        }
    }

    // Tap-to-lookup Word BottomSheet
    if (wordLookupSheet != null) {
        ModalBottomSheet(onDismissRequest = onDismissWordLookup) {
            WordLookupSheetContent(
                state = wordLookupSheet,
                audioState = audioState,
                onPlay = onPlayWordPronunciation,
                onTogglePause = onToggleAudioPause,
                onReplay = onReplayAudio,
                onSaveToVocab = onSaveWordToVocabulary,
                onTranslateZh = onTranslateWordWithAi,
                onAiExplain = {
                    onRequestAiWordExplain(wordLookupSheet.entry?.word ?: wordLookupSheet.surfaceWord, wordLookupSheet.contextSentence)
                },
            )
        }
    }

    // AI Assistant BottomSheet
    if (aiSheet != null) {
        ModalBottomSheet(onDismissRequest = onDismissAiSheet) {
            AiAssistantSheetContent(
                state = aiSheet,
                onCancel = onCancelAiRequest,
                onSaveNote = onSaveAiNote,
            )
        }
    }

    // Reader Settings BottomSheet
    if (showSettingsSheet) {
        ModalBottomSheet(onDismissRequest = { onToggleSettingsSheet(false) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(text = stringResource(UiR.string.reader_settings), style = MaterialTheme.typography.titleLarge)
                Text(
                    text = stringResource(UiR.string.reader_font_size, preferences.fontSizeSp.toInt()),
                    style = MaterialTheme.typography.titleMedium,
                )
                Slider(
                    value = preferences.fontSizeSp,
                    onValueChange = { onUpdatePreferences(it, null, null) },
                    valueRange = 14f..26f,
                )
                Text(
                    text = stringResource(UiR.string.reader_line_spacing, preferences.lineSpacingMultiplier),
                    style = MaterialTheme.typography.titleMedium,
                )
                Slider(
                    value = preferences.lineSpacingMultiplier,
                    onValueChange = { onUpdatePreferences(null, it, null) },
                    valueRange = 1.2f..2.2f,
                )
                Text(text = "阅读背景", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderTheme.entries.forEach { theme ->
                        val label = when (theme) {
                            ReaderTheme.SYSTEM -> "跟随系统"
                            ReaderTheme.SEPIA -> "护眼米黄"
                            ReaderTheme.PAPER_GRAY -> "纸质浅灰"
                            ReaderTheme.DARK -> "夜间深色"
                        }
                        FilterChip(
                            selected = preferences.readerTheme == theme,
                            onClick = { onUpdatePreferences(null, null, theme) },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Phrase Explanation Input Dialog
    if (phraseDialogParagraph != null) {
        var phraseInput by remember(phraseDialogParagraph) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { onOpenPhraseDialog(null) },
            title = { Text("输入要解析的英文词组") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = phraseDialogParagraph.take(180),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = phraseInput,
                        onValueChange = { phraseInput = it },
                        label = { Text("例如：take into account") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (phraseInput.isNotBlank()) {
                            onRequestAiPhraseExplain(phraseInput.trim(), phraseDialogParagraph)
                        }
                    },
                ) {
                    Text("AI 解析词组")
                }
            },
            dismissButton = {
                TextButton(onClick = { onOpenPhraseDialog(null) }) {
                    Text(stringResource(UiR.string.action_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveEnglishParagraph(
    paragraph: String,
    fontSizeSp: Float,
    lineSpacingMultiplier: Float,
    textColor: Color,
    onWordTapped: (String, String?) -> Unit,
    onAnalyzeSentence: (String) -> Unit,
    onExplainParagraph: (String) -> Unit,
    onExplainPhrase: () -> Unit,
) {
    val tokens = remember(paragraph) { EnglishTextTokenizer.tokenizeParagraph(paragraph) }
    var layoutResult by remember(paragraph) { mutableStateOf<TextLayoutResult?>(null) }

    val annotated = remember(paragraph, tokens) {
        buildAnnotatedString {
            var cursor = 0
            for (token in tokens) {
                if (token.startIndex > cursor) {
                    append(paragraph.substring(cursor, token.startIndex))
                }
                pushStringAnnotation(tag = "WORD", annotation = token.surface)
                withStyle(SpanStyle(textDecoration = TextDecoration.None)) {
                    append(paragraph.substring(token.startIndex, token.endIndex))
                }
                pop()
                cursor = token.endIndex
            }
            if (cursor < paragraph.length) {
                append(paragraph.substring(cursor))
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = annotated,
            color = textColor,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * lineSpacingMultiplier).sp,
            onTextLayout = { layoutResult = it },
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(paragraph) {
                    detectTapGestures { pos ->
                        val offset = layoutResult?.getOffsetForPosition(pos) ?: return@detectTapGestures
                        val hit = EnglishTextTokenizer.tokenAtOffset(paragraph, offset) ?: return@detectTapGestures
                        onWordTapped(hit.surface, hit.sentenceContext)
                    }
                },
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val firstSentence = remember(paragraph) {
                EnglishTextTokenizer.extractSentenceAround(paragraph, 0, minOf(paragraph.length, 10))
            }
            AssistChip(
                onClick = { onAnalyzeSentence(firstSentence) },
                label = { Text("句法分析") },
                leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            AssistChip(
                onClick = onExplainPhrase,
                label = { Text("词组解释") },
            )
            AssistChip(
                onClick = { onExplainParagraph(paragraph) },
                label = { Text("段落讲解") },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordLookupSheetContent(
    state: WordLookupSheetState,
    audioState: PronunciationPlaybackState,
    onPlay: (String, String?) -> Unit,
    onTogglePause: () -> Unit,
    onReplay: () -> Unit,
    onSaveToVocab: () -> Unit,
    onTranslateZh: () -> Unit,
    onAiExplain: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = state.surfaceWord,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        when {
            state.isLoading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("正在查询本地词库与 Free Dictionary…")
                }
            }
            state.entry != null -> {
                val entry = state.entry
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!entry.word.equals(state.surfaceWord, ignoreCase = true)) {
                        StatusPill(
                            text = "原形: ${entry.word}",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    entry.primaryPhonetic()?.let { phonetic ->
                        Text(
                            text = phonetic,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    StatusPill(
                        text = if (entry.fromCache) "离线缓存" else "在线词典",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Pronunciation controls with clear provenance badge
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val isPlayingThis = audioState.activeWord == entry.word && audioState.isPlaying
                    Button(
                        onClick = {
                            if (audioState.activeWord == entry.word && audioState.isPlaying) {
                                onTogglePause()
                            } else {
                                onPlay(entry.word, entry.primaryAudioUrl())
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (isPlayingThis) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isPlayingThis) "暂停发音" else "播放发音")
                    }
                    OutlinedButton(onClick = onReplay) {
                        Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("重播")
                    }
                    val sourceLabel = when (audioState.sourceType) {
                        AudioSourceType.HUMAN_RECORDING -> stringResource(UiR.string.audio_source_human)
                        AudioSourceType.HUMAN_CACHED -> stringResource(UiR.string.audio_source_human_cached)
                        AudioSourceType.SYSTEM_TTS -> stringResource(UiR.string.audio_source_tts)
                        AudioSourceType.UNAVAILABLE -> if (entry.primaryAudioUrl() != null) {
                            stringResource(UiR.string.audio_source_human)
                        } else {
                            stringResource(UiR.string.audio_source_tts)
                        }
                    }
                    StatusPill(
                        text = sourceLabel,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                val audioError = audioState.errorMessage
                if (!audioError.isNullOrBlank()) {
                    Text(
                        text = audioError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                // Chinese explanation section
                if (!state.chineseTranslation.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        ),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(
                                text = stringResource(UiR.string.reader_ai_generated_badge),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(text = state.chineseTranslation, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onTranslateZh,
                        enabled = !state.isTranslatingZh,
                    ) {
                        Text(if (state.isTranslatingZh) "正在获取中文释义…" else "获取 AI 中文释义")
                    }
                }

                // Meanings, examples, synonyms & antonyms
                entry.meanings.forEach { meaning ->
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = meaning.partOfSpeech,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            meaning.definitions.take(3).forEachIndexed { i, def ->
                                Text(text = "${i + 1}. ${def.definition}", style = MaterialTheme.typography.bodyLarge)
                                if (!def.example.isNullOrBlank()) {
                                    Text(
                                        text = "Ex: ${def.example}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (meaning.synonyms.isNotEmpty()) {
                                Text(
                                    text = "同义词: ${meaning.synonyms.take(5).joinToString(", ")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (meaning.antonyms.isNotEmpty()) {
                                Text(
                                    text = "反义词: ${meaning.antonyms.take(5).joinToString(", ")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onSaveToVocab,
                        enabled = !state.savedToVocabulary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.BookmarkAdded, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            stringResource(
                                if (state.savedToVocabulary) UiR.string.reader_word_saved_vocab else UiR.string.reader_word_add_vocab,
                            ),
                        )
                    }
                    OutlinedButton(
                        onClick = onAiExplain,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(UiR.string.reader_word_ai_explain))
                    }
                }
            }
            else -> {
                Text(
                    text = state.errorMessage ?: "未找到词典释义",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedButton(onClick = onAiExplain) {
                    Text("使用 AI 解释该词")
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AiAssistantSheetContent(
    state: AiAssistantSheetState,
    onCancel: () -> Unit,
    onSaveNote: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = state.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            StatusPill(
                text = stringResource(UiR.string.reader_ai_generated_badge),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }

        if (state.isLoading) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    val progressMsg = if (state.totalSegments > 1) {
                        "正在分段生成（${state.completedSegments}/${state.totalSegments}）…"
                    } else {
                        "正在请求配置的默认 LLM…"
                    }
                    Text(progressMsg)
                }
                OutlinedButton(onClick = onCancel) {
                    Text(stringResource(UiR.string.reader_ai_cancel))
                }
            }
        }

        if (!state.errorMessage.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = state.errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    state.retryAction?.let { retry ->
                        OutlinedButton(onClick = retry) {
                            Text(stringResource(UiR.string.action_retry))
                        }
                    }
                }
            }
        }

        val displayBody = state.note?.resultText ?: state.partialProgressText
        if (!displayBody.isNullOrBlank()) {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = displayBody, style = MaterialTheme.typography.bodyLarge)
                    state.note?.let { note ->
                        Text(
                            text = "模型：${note.modelId}（AI 生成，仅供参考）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (state.note != null) {
                Button(
                    onClick = onSaveNote,
                    enabled = !state.isSaved,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.isSaved) "已保存到本地笔记" else stringResource(UiR.string.reader_ai_save_note))
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
