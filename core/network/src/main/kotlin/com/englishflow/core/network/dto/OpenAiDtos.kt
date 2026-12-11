package com.englishflow.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpenAiModelsResponseDto(
    @SerialName("object") val objectType: String? = null,
    val data: List<OpenAiModelDto> = emptyList(),
)

@Serializable
data class OpenAiModelDto(
    val id: String,
    @SerialName("object") val objectType: String? = null,
    @SerialName("owned_by") val ownedBy: String? = null,
    @SerialName("context_length") val contextLength: Int? = null,
)

@Serializable
data class OpenAiChatMessageDto(
    val role: String,
    val content: String,
)

@Serializable
data class OpenAiChatCompletionRequestDto(
    val model: String,
    val messages: List<OpenAiChatMessageDto>,
    val temperature: Double? = null,
    @SerialName("max_tokens") val maxTokens: Int? = null,
    val stream: Boolean = false,
)

@Serializable
data class OpenAiChatCompletionResponseDto(
    val id: String? = null,
    val model: String? = null,
    val choices: List<OpenAiChoiceDto> = emptyList(),
    val usage: OpenAiUsageDto? = null,
)

@Serializable
data class OpenAiChoiceDto(
    val index: Int = 0,
    val message: OpenAiChatMessageDto? = null,
    @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
data class OpenAiUsageDto(
    @SerialName("prompt_tokens") val promptTokens: Int? = null,
    @SerialName("completion_tokens") val completionTokens: Int? = null,
    @SerialName("total_tokens") val totalTokens: Int? = null,
)

@Serializable
data class OpenAiErrorEnvelopeDto(
    val error: OpenAiErrorDetailDto? = null,
)

@Serializable
data class OpenAiErrorDetailDto(
    val message: String? = null,
    val type: String? = null,
    val code: String? = null,
)

@Serializable
data class OpenAiTranscriptionResponseDto(
    val text: String,
    val language: String? = null,
    val duration: Double? = null,
)

@Serializable
data class OpenAiSpeechRequestDto(
    val model: String,
    val input: String,
    val voice: String = "alloy",
    val speed: Double = 1.0,
)
