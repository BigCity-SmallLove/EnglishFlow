package com.englishflow.feature.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.ReadingProgress
import com.englishflow.core.model.UiState
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.domain.feature.ReadingEngineContract
import com.englishflow.domain.usecase.ObserveContentProvidersUseCase
import com.englishflow.domain.usecase.ObserveReadingCatalogUseCase
import com.englishflow.domain.usecase.SyncReadingCatalogUseCase
import com.englishflow.domain.usecase.ToggleContentFavoriteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ReadingSourceFilter(val providerId: String?) {
    ALL(null),
    GUTENBERG("project_gutenberg"),
    WIKIMEDIA("wikimedia_english"),
    FAVORITES(null),
    RECENT(null),
}

data class ReadingUiModel(
    val selectedLevel: CefrLevel?,
    val providers: List<ContentProviderConfig>,
    val items: List<UnifiedContentItem>,
    val searchQuery: String = "",
    val sourceFilter: ReadingSourceFilter = ReadingSourceFilter.ALL,
    val progressByContentId: Map<String, ReadingProgress> = emptyMap(),
    val isSyncing: Boolean = false,
    val currentPage: Int = 1,
    val canLoadNextPage: Boolean = false,
    val syncStatusMessage: String? = null,
    val syncErrorMessage: String? = null,
)

@HiltViewModel
class ReadingViewModel @Inject constructor(
    private val observeContentProvidersUseCase: ObserveContentProvidersUseCase,
    private val observeReadingCatalogUseCase: ObserveReadingCatalogUseCase,
    private val readingEngine: ReadingEngineContract,
    private val syncReadingCatalogUseCase: SyncReadingCatalogUseCase,
    private val toggleContentFavoriteUseCase: ToggleContentFavoriteUseCase,
) : ViewModel() {

    private val selectedLevel = MutableStateFlow<CefrLevel?>(null)
    private val searchQuery = MutableStateFlow("")
    private val sourceFilter = MutableStateFlow(ReadingSourceFilter.ALL)
    private val isSyncing = MutableStateFlow(false)
    private val currentPage = MutableStateFlow(1)
    private val canLoadNextPage = MutableStateFlow(false)
    private val syncStatusMessage = MutableStateFlow<String?>(null)
    private val syncErrorMessage = MutableStateFlow<String?>(null)
    private val retryTrigger = MutableStateFlow(0)

    private data class FilterParams(
        val level: CefrLevel?,
        val query: String,
        val source: ReadingSourceFilter,
    )

    private data class SyncMeta(
        val syncing: Boolean,
        val page: Int,
        val hasNext: Boolean,
        val status: String?,
        val error: String?,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<ReadingUiModel>> = combine(
        selectedLevel,
        searchQuery,
        sourceFilter,
        retryTrigger,
    ) { level, query, source, _ ->
        FilterParams(level, query, source)
    }.flatMapLatest { filter ->
        val baseFlow = combine(
            observeContentProvidersUseCase(ContentType.READING),
            observeReadingCatalogUseCase(
                providerId = filter.source.providerId,
                level = filter.level,
                query = filter.query,
                favoritesOnly = filter.source == ReadingSourceFilter.FAVORITES,
                recentOnly = filter.source == ReadingSourceFilter.RECENT,
            ),
            readingEngine.observeAllProgress(),
        ) { providers, items, progressMap ->
            Triple(providers, items, progressMap)
        }
        val syncMetaFlow = combine(
            isSyncing,
            currentPage,
            canLoadNextPage,
            syncStatusMessage,
            syncErrorMessage,
        ) { syncing, page, hasNext, status, error ->
            SyncMeta(syncing, page, hasNext, status, error)
        }
        combine(baseFlow, syncMetaFlow) { (providers, items, progressMap), syncMeta ->
            UiState.Success(
                ReadingUiModel(
                    selectedLevel = filter.level,
                    providers = providers,
                    items = items,
                    searchQuery = filter.query,
                    sourceFilter = filter.source,
                    progressByContentId = progressMap,
                    isSyncing = syncMeta.syncing,
                    currentPage = syncMeta.page,
                    canLoadNextPage = syncMeta.hasNext,
                    syncStatusMessage = syncMeta.status,
                    syncErrorMessage = syncMeta.error,
                ),
            ) as UiState<ReadingUiModel>
        }.catch { throwable ->
            emit(UiState.Error(SecretRedactor.redact(throwable.message ?: "Failed to load reading catalog.")))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState.Loading,
    )

    fun selectLevel(level: CefrLevel?) {
        selectedLevel.value = level
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectSourceFilter(filter: ReadingSourceFilter) {
        sourceFilter.value = filter
    }

    fun syncCatalog(nextPage: Boolean = false) {
        if (isSyncing.value) return
        val targetPage = if (nextPage) currentPage.value + 1 else 1
        viewModelScope.launch {
            isSyncing.value = true
            syncErrorMessage.value = null
            syncStatusMessage.value = null
            val providerFilter = sourceFilter.value.providerId
            val res = syncReadingCatalogUseCase(
                providerIdFilter = providerFilter,
                query = searchQuery.value.takeIf { it.isNotBlank() },
                page = targetPage,
            )
            isSyncing.value = false
            when (res) {
                is AppResult.Success -> {
                    currentPage.value = targetPage
                    canLoadNextPage.value = res.value.hasNextPageByProvider.values.any { it }
                    val warnText = if (res.value.warnings.isNotEmpty()) {
                        "（部分源异常：${res.value.warnings.joinToString("; ")}）"
                    } else ""
                    syncStatusMessage.value = "已同步 ${res.value.syncedItemsCount} 篇真实内容（第 $targetPage 页）$warnText"
                }
                is AppResult.Error -> {
                    syncErrorMessage.value = "${res.error.userMessage}（已保留本地缓存）"
                }
            }
        }
    }

    fun toggleFavorite(item: UnifiedContentItem) {
        viewModelScope.launch {
            toggleContentFavoriteUseCase(item)
        }
    }

    fun dismissSyncMessages() {
        syncStatusMessage.value = null
        syncErrorMessage.value = null
    }

    fun retry() {
        retryTrigger.value += 1
    }
}
