package com.englishflow.feature.vocabulary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.DictionaryEntry
import com.englishflow.core.model.UiState
import com.englishflow.core.model.VocabularyWord
import com.englishflow.domain.repository.DictionaryRepository
import com.englishflow.domain.repository.VocabularyRepository
import com.englishflow.domain.usecase.BuildDailyReviewQueueUseCase
import com.englishflow.domain.usecase.LookupWordUseCase
import com.englishflow.domain.usecase.ObserveVocabularySummaryUseCase
import com.englishflow.domain.usecase.SaveWordToVocabularyUseCase
import com.englishflow.domain.usecase.ToggleVocabularyFavoriteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class VocabularyFilter {
    ALL,
    DUE,
    FAVORITE,
}

data class VocabularyUiModel(
    val filter: VocabularyFilter,
    val searchQuery: String,
    val totalCount: Int,
    val dueCount: Int,
    val favoriteCount: Int,
    val filteredWords: List<VocabularyWord>,
    val newWordsCount: Int = 0,
    val todayReviewedCount: Int = 0,
    val dailyReviewTarget: Int = 20,
    val estimatedReviewMinutes: Int = 0,
    val hasReviewQueue: Boolean = false,
    val quickLookupQuery: String = "",
    val isLookingUp: Boolean = false,
    val lookedUpEntry: DictionaryEntry? = null,
    val lookupError: String? = null,
    val lookupStatusMessage: String? = null,
)

private data class QuickLookupUiState(
    val query: String = "",
    val isLookingUp: Boolean = false,
    val entry: DictionaryEntry? = null,
    val error: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class VocabularyViewModel @Inject constructor(
    private val observeVocabularySummaryUseCase: ObserveVocabularySummaryUseCase,
    private val buildDailyReviewQueueUseCase: BuildDailyReviewQueueUseCase,
    private val lookupWordUseCase: LookupWordUseCase,
    private val saveWordToVocabularyUseCase: SaveWordToVocabularyUseCase,
    private val toggleVocabularyFavoriteUseCase: ToggleVocabularyFavoriteUseCase,
    private val dictionaryRepository: DictionaryRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val filterState = MutableStateFlow(VocabularyFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val retryTrigger = MutableStateFlow(0)
    private val quickLookupState = MutableStateFlow(QuickLookupUiState())

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<VocabularyUiModel>> = retryTrigger
        .flatMapLatest {
            combine(
                observeVocabularySummaryUseCase(),
                buildDailyReviewQueueUseCase(includeExtraPractice = false),
                filterState,
                searchQuery,
                quickLookupState,
            ) { summary, reviewQueue, filter, query, quickLookup ->
                val now = clockProvider.nowUtcMillis()
                val byFilter = when (filter) {
                    VocabularyFilter.ALL -> summary.words
                    VocabularyFilter.DUE -> summary.words.filter { it.nextReviewAtUtc <= now }
                    VocabularyFilter.FAVORITE -> summary.words.filter { it.isFavorite }
                }
                val cleanQuery = query.trim().lowercase()
                val filtered = if (cleanQuery.isEmpty()) {
                    byFilter
                } else {
                    byFilter.filter {
                        val zh = it.meaningZh
                        val en = it.meaningEn
                        it.normalizedWord.contains(cleanQuery) ||
                            (!zh.isNullOrBlank() && zh.lowercase().contains(cleanQuery)) ||
                            (!en.isNullOrBlank() && en.lowercase().contains(cleanQuery))
                    }
                }
                UiState.Success(
                    VocabularyUiModel(
                        filter = filter,
                        searchQuery = query,
                        totalCount = summary.totalCount,
                        dueCount = summary.dueCount,
                        favoriteCount = summary.favoriteCount,
                        filteredWords = filtered,
                        newWordsCount = reviewQueue.todayNewWordsCount,
                        todayReviewedCount = reviewQueue.todayReviewedCount,
                        dailyReviewTarget = reviewQueue.dailyReviewTarget,
                        estimatedReviewMinutes = reviewQueue.estimatedMinutes,
                        hasReviewQueue = reviewQueue.queue.isNotEmpty(),
                        quickLookupQuery = quickLookup.query,
                        isLookingUp = quickLookup.isLookingUp,
                        lookedUpEntry = quickLookup.entry,
                        lookupError = quickLookup.error,
                        lookupStatusMessage = quickLookup.statusMessage,
                    ),
                ) as UiState<VocabularyUiModel>
            }.catch { throwable ->
                emit(UiState.Error(SecretRedactor.redact(throwable.message ?: "Failed to load vocabulary.")))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    fun setFilter(filter: VocabularyFilter) {
        filterState.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun retry() {
        retryTrigger.value += 1
    }

    fun setQuickLookupQuery(query: String) {
        quickLookupState.update {
            it.copy(query = query, error = null, statusMessage = null)
        }
    }

    fun lookupQuickWord() {
        val raw = quickLookupState.value.query.trim()
        if (raw.isEmpty()) {
            quickLookupState.update { it.copy(error = "请输入要查询的英文单词。") }
            return
        }
        viewModelScope.launch {
            quickLookupState.update {
                it.copy(isLookingUp = true, error = null, statusMessage = null)
            }
            when (val res = lookupWordUseCase(raw)) {
                is AppResult.Success -> quickLookupState.update {
                    it.copy(
                        isLookingUp = false,
                        entry = res.value.second,
                        error = null,
                    )
                }
                is AppResult.Error -> quickLookupState.update {
                    it.copy(
                        isLookingUp = false,
                        entry = null,
                        error = res.error.userMessage,
                    )
                }
            }
        }
    }

    fun saveLookedUpWord() {
        val entry = quickLookupState.value.entry ?: return
        viewModelScope.launch {
            when (val res = saveWordToVocabularyUseCase(entry = entry, isFavorite = true)) {
                is AppResult.Success -> quickLookupState.update {
                    it.copy(
                        statusMessage = "已加入词库：${res.value.word}",
                        error = null,
                    )
                }
                is AppResult.Error -> quickLookupState.update {
                    it.copy(error = res.error.userMessage)
                }
            }
        }
    }

    fun clearLookupResult() {
        quickLookupState.update {
            QuickLookupUiState(query = it.query)
        }
    }

    fun toggleFavorite(word: VocabularyWord) {
        viewModelScope.launch {
            toggleVocabularyFavoriteUseCase(word.wordId, !word.isFavorite)
        }
    }

    suspend fun cacheWordAudio(wordId: String?, remoteUrl: String): String? {
        return when (val cached = dictionaryRepository.cachePronunciationAudio(remoteUrl)) {
            is AppResult.Success -> {
                if (wordId != null) {
                    vocabularyRepository.saveAudioCachePath(wordId, cached.value)
                }
                cached.value
            }
            is AppResult.Error -> null
        }
    }
}
