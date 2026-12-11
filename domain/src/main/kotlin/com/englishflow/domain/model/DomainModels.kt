package com.englishflow.domain.model

import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.UnifiedContentItem

/** Single chat turn used by LLM requests. */
data class AiChatMessage(
    val role: String,
    val content: String,
)

/** Unified LLM completion request decoupled from vendor-specific wire formats. */
data class LlmCompletionRequest(
    val providerId: String,
    val modelId: String? = null,
    val messages: List<AiChatMessage>,
    val temperature: Double? = null,
    val maxTokens: Int? = null,
    val systemPrompt: String? = null,
    val extraParamsJson: String? = null,
)

/** Unified LLM completion response. */
data class LlmCompletionResponse(
    val providerId: String,
    val modelId: String,
    val content: String,
    val promptTokens: Int? = null,
    val completionTokens: Int? = null,
    val finishReason: String? = null,
)

/** Speech-to-text transcription request contract. */
data class SttTranscriptionRequest(
    val providerId: String,
    val audioFilePath: String,
    val language: String = "en",
    val prompt: String? = null,
)

/** Speech-to-text transcription response contract. */
data class SttTranscriptionResponse(
    val providerId: String,
    val modelId: String,
    val text: String,
    val language: String? = null,
    val durationSeconds: Double? = null,
)

/** Text-to-speech synthesis request contract. */
data class TtsSynthesisRequest(
    val providerId: String,
    val text: String,
    val voice: String = "alloy",
    val speed: Double = 1.0,
)

/** Text-to-speech synthesis audio payload response contract. */
data class TtsSynthesisResponse(
    val providerId: String,
    val modelId: String,
    val audioBytes: ByteArray,
    val mimeType: String = "audio/mpeg",
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TtsSynthesisResponse) return false
        return providerId == other.providerId &&
            modelId == other.modelId &&
            mimeType == other.mimeType &&
            audioBytes.contentEquals(other.audioBytes)
    }

    override fun hashCode(): Int {
        var result = providerId.hashCode()
        result = 31 * result + modelId.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + audioBytes.contentHashCode()
        return result
    }
}

/** Result returned when probing an AI provider configuration. */
data class AiConnectionTestResult(
    val providerId: String,
    val providerName: String,
    val reachable: Boolean,
    val latencyMs: Long,
    val discoveredModelsCount: Int,
    val supportsModelListing: Boolean,
    val statusMessage: String,
)

/**
 * Transient input request for creating or updating an AI provider.
 * [apiKeyInput] is routed directly to secure storage and never persisted in config models.
 */
data class AiProviderSaveRequest(
    val id: String? = null,
    val providerName: String,
    val baseUrl: String,
    val capability: AiCapability,
    val defaultModelId: String,
    val apiKeyInput: String? = null,
    val clearApiKey: Boolean = false,
    val timeoutSeconds: Int = 30,
    val maxTokens: Int = 1024,
    val temperature: Double = 0.7,
    val customHeadersJson: String = "{}",
    val customParamsJson: String = "{}",
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val supportsModelListing: Boolean = true,
)

/** Search and filter query passed to ContentProvider adapters. */
data class ContentQuery(
    val contentType: ContentType? = null,
    val level: CefrLevel? = null,
    val query: String? = null,
    val page: Int = 1,
    val pageSize: Int = 20,
)

/** Paginated content response returned by a ContentProvider adapter. */
data class ContentPage(
    val items: List<UnifiedContentItem>,
    val page: Int,
    val hasNextPage: Boolean,
    val providerId: String,
)

/** Operational status of a content provider adapter. */
sealed interface ProviderAvailability {
    data object Available : ProviderAvailability
    data class RequiresConfiguration(val reason: String) : ProviderAvailability
    data class WebEntryOnly(val entryUrl: String, val reason: String) : ProviderAvailability
    data class Unavailable(val reason: String) : ProviderAvailability
}
