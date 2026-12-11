package com.englishflow.domain.ai

import com.englishflow.core.common.AppResult
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiModelInfo
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.domain.model.AiConnectionTestResult
import com.englishflow.domain.model.LlmCompletionRequest
import com.englishflow.domain.model.LlmCompletionResponse
import com.englishflow.domain.model.SttTranscriptionRequest
import com.englishflow.domain.model.SttTranscriptionResponse
import com.englishflow.domain.model.TtsSynthesisRequest
import com.englishflow.domain.model.TtsSynthesisResponse

/** Vendor-neutral Large Language Model provider port. */
interface LlmProvider {
    val capability: AiCapability get() = AiCapability.LLM
    suspend fun testConnection(config: AiProviderConfig): AppResult<AiConnectionTestResult>
    suspend fun listModels(config: AiProviderConfig): AppResult<List<AiModelInfo>>
    suspend fun complete(config: AiProviderConfig, request: LlmCompletionRequest): AppResult<LlmCompletionResponse>
}

/** Vendor-neutral Speech-To-Text provider port. */
interface SttProvider {
    val capability: AiCapability get() = AiCapability.STT
    suspend fun testConnection(config: AiProviderConfig): AppResult<AiConnectionTestResult>
    suspend fun transcribe(config: AiProviderConfig, request: SttTranscriptionRequest): AppResult<SttTranscriptionResponse>
}

/** Vendor-neutral Text-To-Speech provider port. */
interface TtsProvider {
    val capability: AiCapability get() = AiCapability.TTS
    suspend fun testConnection(config: AiProviderConfig): AppResult<AiConnectionTestResult>
    suspend fun synthesize(config: AiProviderConfig, request: TtsSynthesisRequest): AppResult<TtsSynthesisResponse>
}

/** Routes feature-level AI requests to the assigned or default enabled provider. */
interface AiServiceRouter {
    suspend fun resolveProviderForSlot(
        slot: AiFeatureSlot,
        capability: AiCapability = AiCapability.LLM,
    ): AppResult<Pair<AiProviderConfig, String>>

    suspend fun completeForSlot(
        slot: AiFeatureSlot,
        messages: List<com.englishflow.domain.model.AiChatMessage>,
        systemPrompt: String? = null,
    ): AppResult<LlmCompletionResponse>

    suspend fun testProviderConnection(config: AiProviderConfig): AppResult<AiConnectionTestResult>
    suspend fun fetchModelsForProvider(config: AiProviderConfig): AppResult<List<AiModelInfo>>
}

/** High-level learning AI port preventing learning features from coupling to vendor APIs. */
interface AiAssistantPort {
    suspend fun explainText(text: String, contextSnippet: String? = null): AppResult<LlmCompletionResponse>
    suspend fun translateText(text: String, targetLanguage: String = "zh-CN"): AppResult<LlmCompletionResponse>
    suspend fun tutorReply(history: List<com.englishflow.domain.model.AiChatMessage>, learnerLevel: String): AppResult<LlmCompletionResponse>

    suspend fun explainWord(
        word: String,
        contextSnippet: String? = null,
        targetLanguage: String = "zh-CN",
        learnerLevel: String = "B1",
    ): AppResult<LlmCompletionResponse> = explainText(word, contextSnippet)

    suspend fun explainPhrase(
        phrase: String,
        contextSnippet: String? = null,
        targetLanguage: String = "zh-CN",
        learnerLevel: String = "B1",
    ): AppResult<LlmCompletionResponse> = explainText(phrase, contextSnippet)

    suspend fun analyzeSentence(
        sentence: String,
        targetLanguage: String = "zh-CN",
        learnerLevel: String = "B1",
    ): AppResult<LlmCompletionResponse> = explainText(sentence, null)

    suspend fun explainParagraph(
        paragraph: String,
        targetLanguage: String = "zh-CN",
        learnerLevel: String = "B1",
    ): AppResult<LlmCompletionResponse> = explainText(paragraph, null)

    suspend fun translateSegment(
        segment: String,
        targetLanguage: String = "zh-CN",
    ): AppResult<LlmCompletionResponse> = translateText(segment, targetLanguage)

    suspend fun generateVocabularyMnemonic(
        word: String,
        meaningEn: String? = null,
        contextSnippet: String? = null,
    ): AppResult<LlmCompletionResponse> = explainText(word, meaningEn ?: contextSnippet)
}
