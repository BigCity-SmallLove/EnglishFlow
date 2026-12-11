package com.englishflow.feature.reading

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.AiReadingNote
import com.englishflow.core.model.DictionaryEntry
import com.englishflow.core.model.LearningModule
import com.englishflow.core.model.ParsedArticleBody
import com.englishflow.core.model.ReaderPreferences
import com.englishflow.core.model.ReaderTheme
import com.englishflow.core.model.ReadingProgress
import com.englishflow.core.model.UiState
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.domain.repository.DictionaryRepository
import com.englishflow.domain.session.LearningSessionTracker
import com.englishflow.domain.usecase.AiReadingAssistantUseCase
import com.englishflow.domain.usecase.LoadArticleForReaderUseCase
import com.englishflow.domain.usecase.LookupWordUseCase
import com.englishflow.domain.usecase.ObserveReaderPreferencesUseCase
import com.englishflow.domain.usecase.ObserveReadingProgressUseCase
import com.englishflow.domain.usecase.SaveReadingProgressUseCase
import com.englishflow.domain.usecase.SaveWordToVocabularyUseCase
import com.englishflow.domain.usecase.ToggleContentFavoriteUseCase
import com.englishflow.domain.usecase.UpdateReaderPreferencesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReaderUiModel(
    val content: UnifiedContentItem,
    val body: ParsedArticleBody,
    val initialParagraphIndex: Int = 0,
    val initialScrollOffset: Int = 0,
)

data class WordLookupSheetState(
    val surfaceWord: String,
    val contextSentence: String?,
    val isLoading: Boolean = true,
    val entry: DictionaryEntry? = null,
    val errorMessage: String? = null,
    val savedToVocabulary: Boolean = false,
    val chineseTranslation: String? = null,
    val isTranslatingZh: Boolean = false,
)

data class AiAssistantSheetState(
    val title: String,
    val sourceSnippet: String,
    val isLoading: Boolean = false,
    val note: AiReadingNote? = null,
    val partialProgressText: String? = null,
    val completedSegments: Int = 0,
    val totalSegments: Int = 0,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
    val retryAction: (() -> Unit)? = null,
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val loadArticleForReaderUseCase: LoadArticleForReaderUseCase,
    private val observeReadingProgressUseCase: ObserveReadingProgressUseCase,
    private val saveReadingProgressUseCase: SaveReadingProgressUseCase,
    private val observeReaderPreferencesUseCase: ObserveReaderPreferencesUseCase,
    private val updateReaderPreferencesUseCase: UpdateReaderPreferencesUseCase,
    private val toggleContentFavoriteUseCase: ToggleContentFavoriteUseCase,
    private val lookupWordUseCase: LookupWordUseCase,
    private val saveWordToVocabularyUseCase: SaveWordToVocabularyUseCase,
    private val dictionaryRepository: DictionaryRepository,
    private val aiReadingAssistantUseCase: AiReadingAssistantUseCase,
    private val sessionTracker: LearningSessionTracker,
) : ViewModel() {

    val contentId: String = savedStateHandle.get<String>("contentId").orEmpty()

    private val _uiState = MutableStateFlow<UiState<ReaderUiModel>>(UiState.Loading)
    val uiState: StateFlow<UiState<ReaderUiModel>> = _uiState.asStateFlow()

    val readerPreferences: StateFlow<ReaderPreferences> = observeReaderPreferencesUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderPreferences())

    val isFavorite: StateFlow<Boolean> = toggleContentFavoriteUseCase.observeIsFavorite(contentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val readingProgress: StateFlow<ReadingProgress?> = observeReadingProgressUseCase(contentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val savedAiNotes: StateFlow<List<AiReadingNote>> = aiReadingAssistantUseCase.observeNotesForContent(contentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _wordLookupSheet = MutableStateFlow<WordLookupSheetState?>(null)
    val wordLookupSheet: StateFlow<WordLookupSheetState?> = _wordLookupSheet.asStateFlow()

    private val _aiSheet = MutableStateFlow<AiAssistantSheetState?>(null)
    val aiSheet: StateFlow<AiAssistantSheetState?> = _aiSheet.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _phraseDialogParagraph = MutableStateFlow<String?>(null)
    val phraseDialogParagraph: StateFlow<String?> = _phraseDialogParagraph.asStateFlow()

    private var activeAiJob: Job? = null
    private var latestParagraphIndex = 0
    private var latestScrollOffset = 0
    private var lastSavedSessionElapsedSec = 0L

    init {
        loadArticle()
    }

    fun loadArticle() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            var initialProgress: ReadingProgress? = null
            // Read snapshot if already present
            val currentProgressJob = launch {
                observeReadingProgressUseCase(contentId).collectLatest { initialProgress = it }
            }
            when (val res = loadArticleForReaderUseCase(contentId)) {
                is AppResult.Success -> {
                    val (content, body) = res.value
                    currentProgressJob.cancel()
                    val restoreIdx = initialProgress?.lastReadParagraphIndex ?: 0
                    val restoreOffset = initialProgress?.scrollPosition ?: 0
                    latestParagraphIndex = restoreIdx
                    latestScrollOffset = restoreOffset
                    _uiState.value = UiState.Success(
                        ReaderUiModel(
                            content = content,
                            body = body,
                            initialParagraphIndex = restoreIdx,
                            initialScrollOffset = restoreOffset,
                        ),
                    )
                    sessionTracker.startOrResume(
                        module = LearningModule.READING,
                        contentId = content.contentId,
                        contentTitle = content.title,
                    )
                }
                is AppResult.Error -> {
                    currentProgressJob.cancel()
                    _uiState.value = UiState.Error(res.error.userMessage)
                }
            }
        }
    }

    fun onViewportChanged(firstVisibleParagraphIndex: Int, scrollOffset: Int) {
        latestParagraphIndex = firstVisibleParagraphIndex
        latestScrollOffset = scrollOffset
    }

    fun persistProgressSnapshot() {
        val success = (_uiState.value as? UiState.Success)?.data ?: return
        val totalParagraphs = success.body.paragraphs.size
        if (totalParagraphs <= 0) return
        val chapter = success.body.paragraphs
            .take((latestParagraphIndex + 1).coerceAtMost(totalParagraphs))
            .lastOrNull { it in success.body.chapters }
            ?: readingProgress.value?.currentChapter
        viewModelScope.launch {
            val currentElapsed = sessionTracker.currentElapsedSeconds()
            val delta = (currentElapsed - lastSavedSessionElapsedSec).coerceAtLeast(0L)
            lastSavedSessionElapsedSec = currentElapsed
            saveReadingProgressUseCase(
                contentId = contentId,
                scrollPosition = latestScrollOffset,
                lastReadParagraphIndex = latestParagraphIndex,
                totalParagraphs = totalParagraphs,
                currentChapter = chapter,
                additionalReadSeconds = delta,
                previousTotalReadSeconds = readingProgress.value?.totalReadSeconds ?: 0L,
            )
            sessionTracker.heartbeat()
        }
    }

    fun finishReadingSession() {
        persistProgressSnapshot()
        viewModelScope.launch {
            sessionTracker.finishSession(module = LearningModule.READING, contentId = contentId, completed = true)
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Safeguard when navigating back cleanly
        val success = (_uiState.value as? UiState.Success)?.data
        if (success != null) {
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                val totalParagraphs = success.body.paragraphs.size.coerceAtLeast(1)
                saveReadingProgressUseCase(
                    contentId = contentId,
                    scrollPosition = latestScrollOffset,
                    lastReadParagraphIndex = latestParagraphIndex,
                    totalParagraphs = totalParagraphs,
                    currentChapter = readingProgress.value?.currentChapter,
                )
                sessionTracker.finishSession(module = LearningModule.READING, contentId = contentId, completed = false)
            }
        }
    }

    fun toggleFavorite() {
        val item = (_uiState.value as? UiState.Success)?.data?.content ?: return
        viewModelScope.launch {
            toggleContentFavoriteUseCase(item)
        }
    }

    fun openSettingsSheet(show: Boolean) {
        _showSettingsSheet.value = show
    }

    fun updateReaderPreferences(
        fontSizeSp: Float? = null,
        lineSpacing: Float? = null,
        theme: ReaderTheme? = null,
    ) {
        val current = readerPreferences.value
        val next = current.copy(
            fontSizeSp = (fontSizeSp ?: current.fontSizeSp).coerceIn(13f, 28f),
            lineSpacingMultiplier = (lineSpacing ?: current.lineSpacingMultiplier).coerceIn(1.2f, 2.4f),
            readerTheme = theme ?: current.readerTheme,
        )
        viewModelScope.launch {
            updateReaderPreferencesUseCase(next)
        }
    }

    fun onWordTapped(surfaceWord: String, contextSentence: String?) {
        _wordLookupSheet.value = WordLookupSheetState(
            surfaceWord = surfaceWord,
            contextSentence = contextSentence,
            isLoading = true,
        )
        viewModelScope.launch {
            when (val res = lookupWordUseCase(surfaceWord)) {
                is AppResult.Success -> {
                    val (_, entry) = res.value
                    _wordLookupSheet.update {
                        it?.copy(
                            isLoading = false,
                            entry = entry,
                            chineseTranslation = entry.translationZh,
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _wordLookupSheet.update {
                        it?.copy(
                            isLoading = false,
                            errorMessage = res.error.userMessage,
                        )
                    }
                }
            }
        }
    }

    fun dismissWordLookup() {
        _wordLookupSheet.value = null
    }

    fun saveLookedUpWordToVocabulary() {
        val sheet = _wordLookupSheet.value ?: return
        val entry = sheet.entry ?: return
        val contentTitle = (_uiState.value as? UiState.Success)?.data?.content?.title
        viewModelScope.launch {
            when (
                saveWordToVocabularyUseCase(
                    entry = entry,
                    chineseMeaning = sheet.chineseTranslation,
                    contextExample = sheet.contextSentence,
                    sourceContentId = contentId,
                    sourceTitle = contentTitle,
                    isFavorite = true,
                )
            ) {
                is AppResult.Success -> {
                    _wordLookupSheet.update { it?.copy(savedToVocabulary = true) }
                }
                is AppResult.Error -> {
                    _wordLookupSheet.update { it?.copy(errorMessage = "保存生词失败") }
                }
            }
        }
    }

    suspend fun cacheWordAudio(url: String): String? =
        when (val res = dictionaryRepository.cachePronunciationAudio(url)) {
            is AppResult.Success -> res.value
            is AppResult.Error -> null
        }

    fun translateLookedUpWordToChineseWithAi() {
        val sheet = _wordLookupSheet.value ?: return
        val entry = sheet.entry ?: return
        _wordLookupSheet.update { it?.copy(isTranslatingZh = true) }
        viewModelScope.launch {
            when (val res = aiReadingAssistantUseCase.explainWord(entry.word, sheet.contextSentence, contentId)) {
                is AppResult.Success -> {
                    val text = res.value.resultText
                    dictionaryRepository.updateCachedChineseTranslation(entry.normalizedWord, text)
                    _wordLookupSheet.update {
                        it?.copy(isTranslatingZh = false, chineseTranslation = text)
                    }
                }
                is AppResult.Error -> {
                    _wordLookupSheet.update {
                        it?.copy(isTranslatingZh = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun requestAiWordExplanation(word: String, contextSentence: String?) {
        launchAiJob(
            title = "AI 单词解析：$word",
            snippet = word,
            retry = { requestAiWordExplanation(word, contextSentence) },
        ) {
            aiReadingAssistantUseCase.explainWord(word, contextSentence, contentId)
        }
    }

    fun openPhraseDialog(paragraph: String?) {
        _phraseDialogParagraph.value = paragraph
    }

    fun requestAiPhraseExplanation(phrase: String, contextSnippet: String?) {
        _phraseDialogParagraph.value = null
        launchAiJob(
            title = "AI 词组解释：$phrase",
            snippet = phrase,
            retry = { requestAiPhraseExplanation(phrase, contextSnippet) },
        ) {
            aiReadingAssistantUseCase.explainPhrase(phrase, contextSnippet, contentId)
        }
    }

    fun requestAiSentenceAnalysis(sentence: String) {
        launchAiJob(
            title = "AI 句子分析",
            snippet = sentence,
            retry = { requestAiSentenceAnalysis(sentence) },
        ) {
            aiReadingAssistantUseCase.analyzeSentence(sentence, contentId)
        }
    }

    fun requestAiParagraphExplanation(paragraph: String) {
        launchAiJob(
            title = "AI 段落讲解",
            snippet = paragraph.take(180),
            retry = { requestAiParagraphExplanation(paragraph) },
        ) {
            aiReadingAssistantUseCase.explainParagraph(paragraph, contentId)
        }
    }

    fun requestFullArticleTranslation() {
        val body = (_uiState.value as? UiState.Success)?.data?.body ?: return
        val startIdx = latestParagraphIndex.coerceIn(0, (body.paragraphs.size - 1).coerceAtLeast(0))
        val targetSlice = body.paragraphs.drop(startIdx).take(40)
        activeAiJob?.cancel()
        _aiSheet.value = AiAssistantSheetState(
            title = "AI 全文分段翻译（第 ${startIdx + 1}-${startIdx + targetSlice.size} 段）",
            sourceSnippet = targetSlice.firstOrNull().orEmpty().take(120),
            isLoading = true,
            retryAction = ::requestFullArticleTranslation,
        )
        activeAiJob = viewModelScope.launch {
            val res = aiReadingAssistantUseCase.translateFullArticle(
                contentId = contentId,
                paragraphs = targetSlice,
                onSegmentProgress = { completed, total, partial ->
                    _aiSheet.update {
                        it?.copy(
                            partialProgressText = partial,
                            completedSegments = completed,
                            totalSegments = total,
                        )
                    }
                },
            )
            when (res) {
                is AppResult.Success -> _aiSheet.update {
                    it?.copy(isLoading = false, note = res.value, isSaved = true, errorMessage = null)
                }
                is AppResult.Error -> _aiSheet.update {
                    it?.copy(isLoading = false, errorMessage = res.error.userMessage)
                }
            }
        }
    }

    fun cancelActiveAiRequest() {
        activeAiJob?.cancel()
        activeAiJob = null
        _aiSheet.update {
            it?.copy(isLoading = false, errorMessage = "已取消请求。已完成的翻译段落已自动保留，点击重试可继续。")
        }
    }

    fun saveCurrentAiNote() {
        val note = _aiSheet.value?.note ?: return
        viewModelScope.launch {
            if (aiReadingAssistantUseCase.saveNote(note) is AppResult.Success) {
                _aiSheet.update { it?.copy(isSaved = true) }
            }
        }
    }

    fun dismissAiSheet() {
        activeAiJob?.cancel()
        _aiSheet.value = null
    }

    private fun launchAiJob(
        title: String,
        snippet: String,
        retry: () -> Unit,
        block: suspend () -> AppResult<AiReadingNote>,
    ) {
        activeAiJob?.cancel()
        _aiSheet.value = AiAssistantSheetState(
            title = title,
            sourceSnippet = snippet,
            isLoading = true,
            retryAction = retry,
        )
        activeAiJob = viewModelScope.launch {
            try {
                when (val res = block()) {
                    is AppResult.Success -> _aiSheet.update {
                        it?.copy(isLoading = false, note = res.value, errorMessage = null)
                    }
                    is AppResult.Error -> _aiSheet.update {
                        it?.copy(isLoading = false, errorMessage = res.error.userMessage)
                    }
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                _aiSheet.update {
                    it?.copy(isLoading = false, errorMessage = SecretRedactor.redact(t.message ?: "AI request failed."))
                }
            }
        }
    }
}
