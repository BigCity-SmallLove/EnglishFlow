package com.englishflow.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiModelInfo
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.UiState
import com.englishflow.core.model.UserSettings
import com.englishflow.domain.model.AiProviderSaveRequest
import com.englishflow.domain.usecase.DeleteAiProviderUseCase
import com.englishflow.domain.usecase.FetchAiProviderModelsUseCase
import com.englishflow.domain.usecase.GetAiProviderUseCase
import com.englishflow.domain.usecase.ObserveAiProvidersUseCase
import com.englishflow.domain.usecase.ObserveAiSlotAssignmentsUseCase
import com.englishflow.domain.usecase.ObserveContentProvidersUseCase
import com.englishflow.domain.usecase.ObserveUserSettingsUseCase
import com.englishflow.domain.usecase.SaveAiProviderUseCase
import com.englishflow.domain.usecase.SetDefaultAiProviderUseCase
import com.englishflow.domain.usecase.TestAiProviderConnectionUseCase
import com.englishflow.domain.usecase.ToggleAiProviderUseCase
import com.englishflow.domain.usecase.ToggleContentProviderUseCase
import com.englishflow.domain.usecase.UpdateAiSlotAssignmentUseCase
import com.englishflow.domain.usecase.UpdateDailyGoalUseCase
import com.englishflow.domain.usecase.UpdateDailyReviewTargetUseCase
import com.englishflow.domain.usecase.UpdateLanguageUseCase
import com.englishflow.domain.usecase.UpdateThemeModeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GeneralSettingsViewModel @Inject constructor(
    observeUserSettingsUseCase: ObserveUserSettingsUseCase,
    private val updateDailyGoalUseCase: UpdateDailyGoalUseCase,
    private val updateDailyReviewTargetUseCase: UpdateDailyReviewTargetUseCase,
    private val updateThemeModeUseCase: UpdateThemeModeUseCase,
    private val updateLanguageUseCase: UpdateLanguageUseCase,
) : ViewModel() {

    val uiState: StateFlow<UiState<UserSettings>> = observeUserSettingsUseCase()
        .map<UserSettings, UiState<UserSettings>> { UiState.Success(it) }
        .catch { e -> emit(UiState.Error(SecretRedactor.redact(e.message ?: "Failed to load settings."))) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun updateDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            when (val res = updateDailyGoalUseCase(minutes)) {
                is AppResult.Success -> _feedbackMessage.value = "每日学习目标已更新为 ${minutes} 分钟"
                is AppResult.Error -> _feedbackMessage.value = res.error.userMessage
            }
        }
    }

    fun updateDailyReviewTarget(target: Int) {
        viewModelScope.launch {
            when (val res = updateDailyReviewTargetUseCase(target)) {
                is AppResult.Success -> _feedbackMessage.value = "每日复习目标已更新为 ${target} 词"
                is AppResult.Error -> _feedbackMessage.value = res.error.userMessage
            }
        }
    }

    fun updateThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch {
            when (val res = updateThemeModeUseCase(themeMode)) {
                is AppResult.Success -> _feedbackMessage.value = "主题设置已保存"
                is AppResult.Error -> _feedbackMessage.value = res.error.userMessage
            }
        }
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch {
            when (val res = updateLanguageUseCase(language)) {
                is AppResult.Success -> _feedbackMessage.value = "语言偏好已保存"
                is AppResult.Error -> _feedbackMessage.value = res.error.userMessage
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}

data class AiProvidersListModel(
    val providers: List<AiProviderConfig>,
    val slotAssignments: List<AiSlotAssignment>,
)

data class AiProviderEditorState(
    val editingId: String? = null,
    val providerName: String = "",
    val baseUrl: String = "https://api.openai.com/v1/",
    val capability: AiCapability = AiCapability.LLM,
    val defaultModelId: String = "gpt-4o-mini",
    val apiKeyInput: String = "",
    val clearApiKey: Boolean = false,
    val hasExistingApiKey: Boolean = false,
    val existingMaskedPreview: String? = null,
    val timeoutSecondsText: String = "30",
    val maxTokensText: String = "1024",
    val temperatureText: String = "0.7",
    val customHeadersJson: String = "{}",
    val customParamsJson: String = "{}",
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val supportsModelListing: Boolean = true,
    val discoveredModels: List<AiModelInfo> = emptyList(),
    val isSaving: Boolean = false,
    val isTesting: Boolean = false,
    val isFetchingModels: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val savedSuccessfully: Boolean = false,
)

@HiltViewModel
class AiProviderSettingsViewModel @Inject constructor(
    private val observeAiProvidersUseCase: ObserveAiProvidersUseCase,
    private val observeAiSlotAssignmentsUseCase: ObserveAiSlotAssignmentsUseCase,
    private val getAiProviderUseCase: GetAiProviderUseCase,
    private val saveAiProviderUseCase: SaveAiProviderUseCase,
    private val deleteAiProviderUseCase: DeleteAiProviderUseCase,
    private val toggleAiProviderUseCase: ToggleAiProviderUseCase,
    private val setDefaultAiProviderUseCase: SetDefaultAiProviderUseCase,
    private val testAiProviderConnectionUseCase: TestAiProviderConnectionUseCase,
    private val fetchAiProviderModelsUseCase: FetchAiProviderModelsUseCase,
    private val updateAiSlotAssignmentUseCase: UpdateAiSlotAssignmentUseCase,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val listUiState: StateFlow<UiState<AiProvidersListModel>> = retryTrigger
        .flatMapLatest {
            combine(
                observeAiProvidersUseCase(),
                observeAiSlotAssignmentsUseCase(),
            ) { providers, slots ->
                UiState.Success(AiProvidersListModel(providers = providers, slotAssignments = slots)) as UiState<AiProvidersListModel>
            }.catch { e ->
                emit(UiState.Error(SecretRedactor.redact(e.message ?: "Failed to load AI providers.")))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    private val _listStatusMessage = MutableStateFlow<String?>(null)
    val listStatusMessage: StateFlow<String?> = _listStatusMessage.asStateFlow()

    private val _editorState = MutableStateFlow(AiProviderEditorState())
    val editorState: StateFlow<AiProviderEditorState> = _editorState.asStateFlow()

    fun retry() {
        retryTrigger.value += 1
    }

    fun toggleEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            when (val res = toggleAiProviderUseCase(id, enabled)) {
                is AppResult.Success -> _listStatusMessage.value = if (enabled) "服务商已启用" else "服务商已禁用"
                is AppResult.Error -> _listStatusMessage.value = res.error.userMessage
            }
        }
    }

    fun setDefault(id: String) {
        viewModelScope.launch {
            when (val res = setDefaultAiProviderUseCase(id)) {
                is AppResult.Success -> _listStatusMessage.value = "已设为默认服务商"
                is AppResult.Error -> _listStatusMessage.value = res.error.userMessage
            }
        }
    }

    fun deleteProvider(id: String) {
        viewModelScope.launch {
            when (val res = deleteAiProviderUseCase(id)) {
                is AppResult.Success -> _listStatusMessage.value = "服务商已删除（关联密钥已同步清除）"
                is AppResult.Error -> _listStatusMessage.value = res.error.userMessage
            }
        }
    }

    fun testConnectionFromList(providerId: String) {
        viewModelScope.launch {
            _listStatusMessage.value = "正在测试连接…"
            when (val res = testAiProviderConnectionUseCase(providerId)) {
                is AppResult.Success -> {
                    val info = res.value
                    _listStatusMessage.value = "${info.providerName}: ${info.statusMessage} (${info.latencyMs}ms)"
                }
                is AppResult.Error -> _listStatusMessage.value = "连接失败：${res.error.userMessage}"
            }
        }
    }

    fun updateSlotAssignment(slot: AiFeatureSlot, providerId: String?, modelIdOverride: String? = null) {
        viewModelScope.launch {
            when (val res = updateAiSlotAssignmentUseCase(slot, providerId, modelIdOverride)) {
                is AppResult.Success -> _listStatusMessage.value = "功能路由已更新：${slot.name}"
                is AppResult.Error -> _listStatusMessage.value = res.error.userMessage
            }
        }
    }

    fun clearListStatus() {
        _listStatusMessage.value = null
    }

    fun loadEditor(providerId: String?) {
        if (providerId.isNullOrBlank()) {
            _editorState.value = AiProviderEditorState()
            return
        }
        viewModelScope.launch {
            val existing = getAiProviderUseCase(providerId)
            if (existing == null) {
                _editorState.value = AiProviderEditorState(errorMessage = "未找到对应 AI 服务商配置。")
            } else {
                _editorState.value = AiProviderEditorState(
                    editingId = existing.id,
                    providerName = existing.providerName,
                    baseUrl = existing.baseUrl,
                    capability = existing.capability,
                    defaultModelId = existing.defaultModelId,
                    apiKeyInput = "",
                    clearApiKey = false,
                    hasExistingApiKey = existing.hasApiKey,
                    existingMaskedPreview = existing.apiKeyMaskedPreview,
                    timeoutSecondsText = existing.timeoutSeconds.toString(),
                    maxTokensText = existing.maxTokens.toString(),
                    temperatureText = existing.temperature.toString(),
                    customHeadersJson = existing.customHeadersJson,
                    customParamsJson = existing.customParamsJson,
                    isEnabled = existing.isEnabled,
                    isDefault = existing.isDefault,
                    supportsModelListing = existing.supportsModelListing,
                )
            }
        }
    }

    fun updateEditor(transform: (AiProviderEditorState) -> AiProviderEditorState) {
        _editorState.update { current ->
            transform(current).copy(errorMessage = null, savedSuccessfully = false)
        }
    }

    fun saveEditor(onSaved: (AiProviderConfig) -> Unit = {}) {
        val state = _editorState.value
        val timeout = state.timeoutSecondsText.toIntOrNull()
        val maxTokens = state.maxTokensText.toIntOrNull()
        val temp = state.temperatureText.toDoubleOrNull()
        if (timeout == null || maxTokens == null || temp == null) {
            _editorState.update { it.copy(errorMessage = "请填写合法的数字参数（Timeout / Max Tokens / Temperature）。") }
            return
        }
        viewModelScope.launch {
            _editorState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
            val request = AiProviderSaveRequest(
                id = state.editingId,
                providerName = state.providerName,
                baseUrl = state.baseUrl,
                capability = state.capability,
                defaultModelId = state.defaultModelId,
                apiKeyInput = state.apiKeyInput.takeIf { it.isNotBlank() },
                clearApiKey = state.clearApiKey,
                timeoutSeconds = timeout,
                maxTokens = maxTokens,
                temperature = temp,
                customHeadersJson = state.customHeadersJson,
                customParamsJson = state.customParamsJson,
                isEnabled = state.isEnabled,
                isDefault = state.isDefault,
                supportsModelListing = state.supportsModelListing,
            )
            when (val res = saveAiProviderUseCase(request)) {
                is AppResult.Success -> {
                    val saved = res.value
                    _editorState.update {
                        it.copy(
                            editingId = saved.id,
                            baseUrl = saved.baseUrl,
                            apiKeyInput = "",
                            clearApiKey = false,
                            hasExistingApiKey = saved.hasApiKey,
                            existingMaskedPreview = saved.apiKeyMaskedPreview,
                            isSaving = false,
                            statusMessage = "已安全保存配置。",
                            savedSuccessfully = true,
                        )
                    }
                    onSaved(saved)
                }
                is AppResult.Error -> {
                    _editorState.update {
                        it.copy(isSaving = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun testEditorConnection() {
        val id = _editorState.value.editingId
        if (id == null || _editorState.value.apiKeyInput.isNotBlank()) {
            saveEditor { saved -> runTestForId(saved.id) }
        } else {
            runTestForId(id)
        }
    }

    fun fetchEditorModels() {
        val id = _editorState.value.editingId
        if (id == null || _editorState.value.apiKeyInput.isNotBlank()) {
            saveEditor { saved -> runFetchModelsForId(saved.id) }
        } else {
            runFetchModelsForId(id)
        }
    }

    private fun runTestForId(id: String) {
        viewModelScope.launch {
            _editorState.update { it.copy(isTesting = true, errorMessage = null, statusMessage = null) }
            when (val res = testAiProviderConnectionUseCase(id)) {
                is AppResult.Success -> {
                    _editorState.update {
                        it.copy(
                            isTesting = false,
                            statusMessage = "${res.value.statusMessage} (${res.value.latencyMs}ms)",
                        )
                    }
                }
                is AppResult.Error -> {
                    _editorState.update {
                        it.copy(isTesting = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    private fun runFetchModelsForId(id: String) {
        viewModelScope.launch {
            _editorState.update { it.copy(isFetchingModels = true, errorMessage = null, statusMessage = null) }
            when (val res = fetchAiProviderModelsUseCase(id)) {
                is AppResult.Success -> {
                    _editorState.update {
                        it.copy(
                            isFetchingModels = false,
                            discoveredModels = res.value,
                            statusMessage = "获取到 ${res.value.size} 个模型，点击下方标签或手动填写 Model ID。",
                        )
                    }
                }
                is AppResult.Error -> {
                    _editorState.update {
                        it.copy(isFetchingModels = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }
}

@HiltViewModel
class ContentSourcesViewModel @Inject constructor(
    observeContentProvidersUseCase: ObserveContentProvidersUseCase,
    private val toggleContentProviderUseCase: ToggleContentProviderUseCase,
) : ViewModel() {

    val uiState: StateFlow<UiState<List<ContentProviderConfig>>> = observeContentProvidersUseCase()
        .map<List<ContentProviderConfig>, UiState<List<ContentProviderConfig>>> { items ->
            if (items.isEmpty()) UiState.Empty else UiState.Success(items)
        }
        .catch { e -> emit(UiState.Error(SecretRedactor.redact(e.message ?: "Failed to load content sources."))) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    fun toggleEnabled(providerId: String, enabled: Boolean) {
        viewModelScope.launch {
            toggleContentProviderUseCase(providerId, enabled)
        }
    }
}
