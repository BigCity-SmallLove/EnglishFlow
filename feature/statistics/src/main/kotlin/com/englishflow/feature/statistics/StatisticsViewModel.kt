package com.englishflow.feature.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.StatisticsOverview
import com.englishflow.core.model.UiState
import com.englishflow.domain.usecase.ObserveStatisticsOverviewUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val observeStatisticsOverviewUseCase: ObserveStatisticsOverviewUseCase,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<StatisticsOverview>> = retryTrigger
        .flatMapLatest {
            observeStatisticsOverviewUseCase()
                .map<StatisticsOverview, UiState<StatisticsOverview>> { UiState.Success(it) }
                .catch { throwable ->
                    emit(UiState.Error(SecretRedactor.redact(throwable.message ?: "Failed to load statistics.")))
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
