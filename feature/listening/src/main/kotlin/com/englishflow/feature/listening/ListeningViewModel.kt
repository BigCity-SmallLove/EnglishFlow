package com.englishflow.feature.listening

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.UiState
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.domain.usecase.ObserveContentProvidersUseCase
import com.englishflow.domain.usecase.ObserveModuleContentsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ListeningUiModel(
    val providers: List<ContentProviderConfig>,
    val items: List<UnifiedContentItem>,
)

@HiltViewModel
class ListeningViewModel @Inject constructor(
    private val observeContentProvidersUseCase: ObserveContentProvidersUseCase,
    private val observeModuleContentsUseCase: ObserveModuleContentsUseCase,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<ListeningUiModel>> = retryTrigger
        .flatMapLatest {
            combine(
                observeContentProvidersUseCase(ContentType.AUDIO),
                observeModuleContentsUseCase(ContentType.AUDIO),
            ) { providers, items ->
                UiState.Success(ListeningUiModel(providers = providers, items = items)) as UiState<ListeningUiModel>
            }.catch { throwable ->
                emit(UiState.Error(SecretRedactor.redact(throwable.message ?: "Failed to load listening module.")))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    fun retry() {
        retryTrigger.value += 1
    }
}
