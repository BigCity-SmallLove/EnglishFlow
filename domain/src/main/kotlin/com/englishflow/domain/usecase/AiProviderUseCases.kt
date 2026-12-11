package com.englishflow.domain.usecase

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.BaseUrlValidator
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiModelInfo
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.domain.ai.AiServiceRouter
import com.englishflow.domain.model.AiConnectionTestResult
import com.englishflow.domain.model.AiProviderSaveRequest
import com.englishflow.domain.repository.AiProviderRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveAiProvidersUseCase @Inject constructor(
    private val repository: AiProviderRepository,
) {
    operator fun invoke(): Flow<List<AiProviderConfig>> = repository.observeAllProviders()
}

class GetAiProviderUseCase @Inject constructor(
    private val repository: AiProviderRepository,
) {
    suspend operator fun invoke(id: String): AiProviderConfig? = repository.getProviderById(id)
}

class SaveAiProviderUseCase @Inject constructor(
    private val repository: AiProviderRepository,
) {
    suspend operator fun invoke(request: AiProviderSaveRequest): AppResult<AiProviderConfig> {
        val trimmedName = request.providerName.trim()
        if (trimmedName.isEmpty()) {
            return AppResult.Error(AppError.Validation("Provider name cannot be empty."))
        }
        val normalizedUrlResult = BaseUrlValidator.validateAndNormalize(request.baseUrl)
        val normalizedUrl = when (normalizedUrlResult) {
            is AppResult.Success -> normalizedUrlResult.value
            is AppResult.Error -> return normalizedUrlResult
        }
        val trimmedModelId = request.defaultModelId.trim()
        if (trimmedModelId.isEmpty()) {
            return AppResult.Error(AppError.Validation("Model ID cannot be empty."))
        }
        if (request.timeoutSeconds !in 5..300) {
            return AppResult.Error(AppError.Validation("Timeout must be between 5 and 300 seconds."))
        }
        if (request.maxTokens !in 64..128000) {
            return AppResult.Error(AppError.Validation("Max tokens must be between 64 and 128000."))
        }
        if (request.temperature !in 0.0..2.0) {
            return AppResult.Error(AppError.Validation("Temperature must be between 0.0 and 2.0."))
        }

        val cleanRequest = request.copy(
            providerName = trimmedName,
            baseUrl = normalizedUrl,
            defaultModelId = trimmedModelId,
            customHeadersJson = request.customHeadersJson.ifBlank { "{}" }.trim(),
            customParamsJson = request.customParamsJson.ifBlank { "{}" }.trim(),
        )
        return repository.saveProvider(cleanRequest)
    }
}

class DeleteAiProviderUseCase @Inject constructor(
    private val repository: AiProviderRepository,
) {
    suspend operator fun invoke(id: String): AppResult<Unit> = repository.deleteProvider(id)
}

class ToggleAiProviderUseCase @Inject constructor(
    private val repository: AiProviderRepository,
) {
    suspend operator fun invoke(id: String, enabled: Boolean): AppResult<Unit> =
        repository.setEnabled(id, enabled)
}

class SetDefaultAiProviderUseCase @Inject constructor(
    private val repository: AiProviderRepository,
) {
    suspend operator fun invoke(id: String): AppResult<Unit> = repository.setDefault(id)
}

class TestAiProviderConnectionUseCase @Inject constructor(
    private val repository: AiProviderRepository,
    private val aiServiceRouter: AiServiceRouter,
) {
    suspend operator fun invoke(providerId: String): AppResult<AiConnectionTestResult> {
        val config = repository.getProviderById(providerId)
            ?: return AppResult.Error(AppError.ProviderUnavailable("AI provider configuration not found."))
        return aiServiceRouter.testProviderConnection(config)
    }

    suspend fun testDraft(config: AiProviderConfig): AppResult<AiConnectionTestResult> =
        aiServiceRouter.testProviderConnection(config)
}

class FetchAiProviderModelsUseCase @Inject constructor(
    private val repository: AiProviderRepository,
    private val aiServiceRouter: AiServiceRouter,
) {
    suspend operator fun invoke(providerId: String): AppResult<List<AiModelInfo>> {
        val config = repository.getProviderById(providerId)
            ?: return AppResult.Error(AppError.ProviderUnavailable("AI provider configuration not found."))
        if (!config.supportsModelListing) {
            return AppResult.Error(AppError.UnsupportedFeature("Model listing is disabled for this provider."))
        }
        return aiServiceRouter.fetchModelsForProvider(config)
    }
}

class ObserveAiSlotAssignmentsUseCase @Inject constructor(
    private val repository: AiProviderRepository,
) {
    operator fun invoke(): Flow<List<AiSlotAssignment>> = repository.observeSlotAssignments()
}

class UpdateAiSlotAssignmentUseCase @Inject constructor(
    private val repository: AiProviderRepository,
) {
    suspend operator fun invoke(
        slot: AiFeatureSlot,
        providerId: String?,
        modelIdOverride: String? = null,
    ): AppResult<Unit> = repository.setSlotAssignment(
        AiSlotAssignment(
            slot = slot,
            providerId = providerId,
            modelIdOverride = modelIdOverride?.takeIf { it.isNotBlank() },
        ),
    )
}
