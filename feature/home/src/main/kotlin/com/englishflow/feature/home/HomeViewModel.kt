package com.englishflow.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.DashboardSummary
import com.englishflow.core.model.UiState
import com.englishflow.domain.usecase.ObserveDashboardSummaryUseCase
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
class HomeViewModel @Inject constructor(
    private val observeDashboardSummaryUseCase: ObserveDashboardSummaryUseCase,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<DashboardSummary>> = retryTrigger
        .flatMapLatest {
            observeDashboardSummaryUseCase()
                .map<DashboardSummary, UiState<DashboardSummary>> { summary ->
                    UiState.Success(summary)
                }
                .catch { throwable ->
                    emit(
                        UiState.Error(
                            message = SecretRedactor.redact(throwable.message ?: "Failed to load dashboard."),
                        ),
                    )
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
