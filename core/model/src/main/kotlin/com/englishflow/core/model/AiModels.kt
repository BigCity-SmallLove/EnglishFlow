package com.englishflow.core.model

import kotlinx.serialization.Serializable

/**
 * Persisted configuration metadata for a user-configured AI provider.
 *
 * Security invariant: Raw API keys are NEVER stored in this model; they are kept
 * exclusively in Android Keystore-backed [com.englishflow.core.security.SecretStorage].
 */
@Serializable
data class AiProviderConfig(
    val id: String,
    val providerName: String,
    val baseUrl: String,
    val capability: AiCapability,
    val defaultModelId: String,
    val timeoutSeconds: Int = 30,
    val maxTokens: Int = 1024,
    val temperature: Double = 0.7,
    val customHeadersJson: String = "{}",
    val customParamsJson: String = "{}",
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val supportsModelListing: Boolean = true,
    val hasApiKey: Boolean = false,
    val apiKeyMaskedPreview: String? = null,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

/** Model descriptor discovered from an AI provider endpoint or manually entered. */
@Serializable
data class AiModelInfo(
    val id: String,
    val displayName: String = id,
    val ownedBy: String? = null,
    val contextWindow: Int? = null,
)

/** Per-feature AI slot override pointing to a provider and optional specific model ID. */
@Serializable
data class AiSlotAssignment(
    val slot: AiFeatureSlot,
    val providerId: String?,
    val modelIdOverride: String? = null,
)
