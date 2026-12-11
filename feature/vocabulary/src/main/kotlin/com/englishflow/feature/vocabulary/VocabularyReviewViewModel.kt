package com.englishflow.feature.vocabulary

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.DailyReviewQueueSummary
import com.englishflow.core.model.LearningModule
import com.englishflow.core.model.ReviewFeedback
import com.englishflow.core.model.VocabularyWord
import com.englishflow.domain.feature.ReviewFeedbackMapper
import com.englishflow.domain.feature.SpacedRepetitionScheduler
import com.englishflow.domain.repository.DictionaryRepository
import com.englishflow.domain.repository.VocabularyRepository
import com.englishflow.domain.session.LearningSessionTracker
import com.englishflow.domain.usecase.AiReadingAssistantUseCase
import com.englishflow.domain.usecase.BuildDailyReviewQueueUseCase
import com.englishflow.domain.usecase.SubmitVocabularyReviewUseCase
import com.englishflow.domain.usecase.ToggleVocabularyFavoriteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VocabularyReviewUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val queueSummary: DailyReviewQueueSummary? = null,
    val sessionWords: List<VocabularyWord> = emptyList(),
    val currentIndex: Int = 0,
    val reviewedInSession: Int = 0,
    val correctInSession: Int = 0,
    val reviewedWordIds: Set<String> = emptySet(),
    val isCardFlipped: Boolean = false,
    val showPhoneticOnFront: Boolean = true,
    val isSubmitting: Boolean = false,
    val intervalPreviews: Map<ReviewFeedback, Int> = emptyMap(),
    val sessionCompleted: Boolean = false,
    val isGeneratingMnemonic: Boolean = false,
    val mnemonicError: String? = null,
    val includeExtraPractice: Boolean = false,
    val lastSavedIntervalDays: Int? = null,
    val sessionElapsedSeconds: Long = 0L,
) {
    val currentWord: VocabularyWord?
        get() = sessionWords.getOrNull(currentIndex)
}

@HiltViewModel
class VocabularyReviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val buildDailyReviewQueueUseCase: BuildDailyReviewQueueUseCase,
    private val submitVocabularyReviewUseCase: SubmitVocabularyReviewUseCase,
    private val toggleVocabularyFavoriteUseCase: ToggleVocabularyFavoriteUseCase,
    private val aiReadingAssistantUseCase: AiReadingAssistantUseCase,
    private val dictionaryRepository: DictionaryRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val scheduler: SpacedRepetitionScheduler,
    private val sessionTracker: LearningSessionTracker,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val initialExtraPractice: Boolean =
        savedStateHandle.get<Boolean>("extraPractice")
            ?: (savedStateHandle.get<String>("extraPractice")?.toBooleanStrictOrNull() == true)

    private val _uiState = MutableStateFlow(
        VocabularyReviewUiState(includeExtraPractice = initialExtraPractice),
    )
    val uiState: StateFlow<VocabularyReviewUiState> = _uiState.asStateFlow()

    private var cardShownAtElapsedMs: Long = clockProvider.elapsedRealtimeMillis()
    private var heartbeatJob: Job? = null
    private var sessionStarted = false

    init {
        loadQueue(includeExtraPractice = initialExtraPractice, restartSession = false)
    }

    fun loadQueue(includeExtraPractice: Boolean = _uiState.value.includeExtraPractice, restartSession: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    includeExtraPractice = includeExtraPractice,
                )
            }
            try {
                val summary = buildDailyReviewQueueUseCase(includeExtraPractice = includeExtraPractice).first()
                val alreadySeen = if (restartSession) emptySet() else _uiState.value.reviewedWordIds
                val deduplicated = summary.queue
                    .distinctBy { it.wordId }
                    .filter { it.wordId !in alreadySeen }
                val firstWord = deduplicated.firstOrNull()
                val nowUtc = clockProvider.nowUtcMillis()
                val previews = computeIntervalPreviews(firstWord, nowUtc)
                cardShownAtElapsedMs = clockProvider.elapsedRealtimeMillis()

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = null,
                        queueSummary = summary,
                        sessionWords = deduplicated,
                        currentIndex = 0,
                        reviewedInSession = if (restartSession) 0 else state.reviewedInSession,
                        correctInSession = if (restartSession) 0 else state.correctInSession,
                        reviewedWordIds = alreadySeen,
                        isCardFlipped = false,
                        isSubmitting = false,
                        intervalPreviews = previews,
                        sessionCompleted = deduplicated.isEmpty(),
                        mnemonicError = null,
                        lastSavedIntervalDays = null,
                    )
                }

                if (deduplicated.isNotEmpty()) {
                    startTrackingIfNeeded()
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = SecretRedactor.redact(t.message ?: "无法加载复习队列。"),
                    )
                }
            }
        }
    }

    fun restartWithExtraPractice() {
        loadQueue(includeExtraPractice = true, restartSession = true)
    }

    fun flipCard() {
        _uiState.update { it.copy(isCardFlipped = !it.isCardFlipped) }
    }

    fun toggleShowPhoneticOnFront() {
        _uiState.update { it.copy(showPhoneticOnFront = !it.showPhoneticOnFront) }
    }

    fun submitFeedback(feedback: ReviewFeedback) {
        val state = _uiState.value
        val word = state.currentWord ?: return
        if (state.isSubmitting || word.wordId in state.reviewedWordIds) return

        val responseDurationMs = (clockProvider.elapsedRealtimeMillis() - cardShownAtElapsedMs).coerceAtLeast(0L)
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = submitVocabularyReviewUseCase(word, feedback, responseDurationMs)) {
                is AppResult.Success -> {
                    val (_, savedReview) = res.value
                    val updatedSeen = state.reviewedWordIds + word.wordId
                    val nextIndex = state.currentIndex + 1
                    val completed = nextIndex >= state.sessionWords.size
                    val nextWord = state.sessionWords.getOrNull(nextIndex)
                    val isCorrect = ReviewFeedbackMapper.isCorrectFeedback(feedback)
                    val nextPreviews = computeIntervalPreviews(nextWord, clockProvider.nowUtcMillis())
                    cardShownAtElapsedMs = clockProvider.elapsedRealtimeMillis()

                    _uiState.update { current ->
                        current.copy(
                            currentIndex = nextIndex,
                            reviewedInSession = current.reviewedInSession + 1,
                            correctInSession = current.correctInSession + if (isCorrect) 1 else 0,
                            reviewedWordIds = updatedSeen,
                            isCardFlipped = false,
                            isSubmitting = false,
                            intervalPreviews = nextPreviews,
                            sessionCompleted = completed,
                            mnemonicError = null,
                            lastSavedIntervalDays = savedReview.nextIntervalDays,
                        )
                    }

                    if (completed) {
                        finishSessionInternal(completed = true)
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = res.error.userMessage,
                        )
                    }
                }
            }
        }
    }

    fun toggleFavoriteCurrentWord() {
        val word = _uiState.value.currentWord ?: return
        val newFav = !word.isFavorite
        viewModelScope.launch {
            when (val res = toggleVocabularyFavoriteUseCase(word.wordId, newFav)) {
                is AppResult.Success -> {
                    updateWordInSession(word.wordId) { it.copy(isFavorite = newFav) }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(errorMessage = res.error.userMessage) }
                }
            }
        }
    }

    fun generateAiMnemonic() {
        val word = _uiState.value.currentWord ?: return
        if (_uiState.value.isGeneratingMnemonic) return
        val exampleSnippet = VocabularyTextParsers.parseStringList(word.examplesJson).firstOrNull()
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingMnemonic = true, mnemonicError = null) }
            when (val res = aiReadingAssistantUseCase.generateAndSaveMnemonic(word, exampleSnippet)) {
                is AppResult.Success -> {
                    updateWordInSession(word.wordId) { it.copy(aiMnemonicJson = res.value) }
                    _uiState.update { it.copy(isGeneratingMnemonic = false, mnemonicError = null) }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isGeneratingMnemonic = false,
                            mnemonicError = res.error.userMessage,
                        )
                    }
                }
            }
        }
    }

    suspend fun cacheAudioForCurrentWord(wordId: String, remoteUrl: String): String? {
        return when (val cached = dictionaryRepository.cachePronunciationAudio(remoteUrl)) {
            is AppResult.Success -> {
                vocabularyRepository.saveAudioCachePath(wordId, cached.value)
                updateWordInSession(wordId) { it.copy(audioCachePath = cached.value) }
                cached.value
            }
            is AppResult.Error -> null
        }
    }

    fun finishReviewSession(completed: Boolean = _uiState.value.sessionCompleted) {
        viewModelScope.launch {
            finishSessionInternal(completed = completed)
        }
    }

    override fun onCleared() {
        super.onCleared()
        heartbeatJob?.cancel()
        val isCompleted = _uiState.value.sessionCompleted
        if (sessionStarted) {
            sessionStarted = false
            CoroutineScope(Dispatchers.IO).launch {
                sessionTracker.finishSession(
                    module = LearningModule.VOCABULARY,
                    contentId = null,
                    completed = isCompleted,
                )
            }
        }
    }

    private suspend fun startTrackingIfNeeded() {
        if (!sessionStarted) {
            sessionStarted = true
            sessionTracker.startOrResume(
                module = LearningModule.VOCABULARY,
                contentId = null,
                contentTitle = "每日智能复习",
            )
            startHeartbeatLoop()
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            var tick = 0
            while (isActive && sessionStarted) {
                val elapsed = sessionTracker.currentElapsedSeconds()
                _uiState.update { it.copy(sessionElapsedSeconds = elapsed) }
                tick += 1
                if (tick % 5 == 0) {
                    sessionTracker.heartbeat()
                }
                delay(1_000L)
            }
        }
    }

    private suspend fun finishSessionInternal(completed: Boolean) {
        heartbeatJob?.cancel()
        if (!sessionStarted) return
        sessionStarted = false
        val total = sessionTracker.finishSession(
            module = LearningModule.VOCABULARY,
            contentId = null,
            completed = completed,
        )
        if (total > 0L) {
            _uiState.update { it.copy(sessionElapsedSeconds = total) }
        }
    }

    private fun updateWordInSession(wordId: String, transform: (VocabularyWord) -> VocabularyWord) {
        _uiState.update { current ->
            current.copy(
                sessionWords = current.sessionWords.map { item ->
                    if (item.wordId == wordId) transform(item) else item
                },
            )
        }
    }

    private fun computeIntervalPreviews(
        word: VocabularyWord?,
        nowUtcMillis: Long,
    ): Map<ReviewFeedback, Int> {
        if (word == null) return emptyMap()
        return ReviewFeedback.entries.associateWith { feedback ->
            ReviewFeedbackMapper.previewNextIntervalDays(
                word = word,
                feedback = feedback,
                nowUtcMillis = nowUtcMillis,
                scheduler = scheduler,
            )
        }
    }
}
