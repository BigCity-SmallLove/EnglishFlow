package com.englishflow.feature.ai_tutor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.model.UiState
import com.englishflow.domain.usecase.ObserveAiProvidersUseCase
import com.englishflow.domain.usecase.ObserveAiSlotAssignmentsUseCase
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

data class AiTutorUiModel(
    val activeProvider: AiProviderConfig?,
    val effectiveModelId: String?,
)

@HiltViewModel
class AiTutorViewModel @Inject constructor(
    private val observeAiProvidersUseCase: ObserveAiProvidersUseCase,
    private val observeAiSlotAssignmentsUseCase: ObserveAiSlotAssignmentsUseCase,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<AiTutorUiModel>> = retryTrigger
        .flatMapLatest {
            combine(
                observeAiProvidersUseCase(),
                observeAiSlotAssignmentsUseCase(),
            ) { providers, slots ->
                val enabledLlms = providers.filter { it.isEnabled && it.capability == AiCapability.LLM }
                val tutorSlot = slots.firstOrNull { it.slot == AiFeatureSlot.AI_TUTOR }
                val defaultSlot = slots.firstOrNull { it.slot == AiFeatureSlot.DEFAULT }
                val selected = tutorSlot?.providerId?.let { id -> enabledLlms.firstOrNull { it.id == id } }
                    ?: defaultSlot?.providerId?.let { id -> enabledLlms.firstOrNull { it.id == id } }
                    ?: enabledLlms.firstOrNull { it.isDefault }
                    ?: enabledLlms.firstOrNull()
                val overrideModel = tutorSlot?.modelIdOverride?.takeIf { it.isNotBlank() }
                val effectiveModel = when {
                    selected == null -> null
                    tutorSlot?.providerId == selected.id && overrideModel != null -> overrideModel
                    else -> selected.defaultModelId
                }
                UiState.Success(AiTutorUiModel(activeProvider = selected, effectiveModelId = effectiveModel)) as UiState<AiTutorUiModel>
            }.catch { throwable ->
                emit(UiState.Error(SecretRedactor.redact(throwable.message ?: "Failed to load AI Tutor state.")))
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
