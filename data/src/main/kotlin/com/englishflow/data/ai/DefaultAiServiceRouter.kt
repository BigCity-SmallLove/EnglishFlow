package com.englishflow.data.ai

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiModelInfo
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.domain.ai.AiAssistantPort
import com.englishflow.domain.ai.AiServiceRouter
import com.englishflow.domain.ai.LlmProvider
import com.englishflow.domain.ai.SttProvider
import com.englishflow.domain.ai.TtsProvider
import com.englishflow.domain.model.AiChatMessage
import com.englishflow.domain.model.AiConnectionTestResult
import com.englishflow.domain.model.LlmCompletionRequest
import com.englishflow.domain.model.LlmCompletionResponse
import com.englishflow.domain.repository.AiProviderRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultAiServiceRouter @Inject constructor(
    private val aiProviderRepository: AiProviderRepository,
    private val llmProvider: LlmProvider,
    private val sttProvider: SttProvider,
    private val ttsProvider: TtsProvider,
) : AiServiceRouter {

    override suspend fun resolveProviderForSlot(
        slot: AiFeatureSlot,
        capability: AiCapability,
    ): AppResult<Pair<AiProviderConfig, String>> {
        val slotAssignment = aiProviderRepository.getSlotAssignment(slot)
            ?: aiProviderRepository.getSlotAssignment(AiFeatureSlot.DEFAULT)

        val assignedProviderId = slotAssignment?.providerId
        if (assignedProviderId != null) {
            val assigned = aiProviderRepository.getProviderById(assignedProviderId)
            if (assigned != null && assigned.isEnabled && assigned.capability == capability) {
                val modelId = slotAssignment.modelIdOverride?.takeIf { it.isNotBlank() } ?: assigned.defaultModelId
                return AppResult.Success(assigned to modelId)
            }
        }

        val fallback = aiProviderRepository.getDefaultProvider(capability)
            ?: return AppResult.Error(
                AppError.ProviderUnavailable("No enabled $capability provider is configured. Add one in Settings -> AI Providers."),
            )
        return AppResult.Success(fallback to fallback.defaultModelId)
    }

    override suspend fun completeForSlot(
        slot: AiFeatureSlot,
        messages: List<AiChatMessage>,
        systemPrompt: String?,
    ): AppResult<LlmCompletionResponse> {
        val (config, modelId) = when (val resolved = resolveProviderForSlot(slot, AiCapability.LLM)) {
            is AppResult.Success -> resolved.value
            is AppResult.Error -> return resolved
        }
        return llmProvider.complete(
            config = config,
            request = LlmCompletionRequest(
                providerId = config.id,
                modelId = modelId,
                messages = messages,
                systemPrompt = systemPrompt,
            ),
        )
    }

    override suspend fun testProviderConnection(config: AiProviderConfig): AppResult<AiConnectionTestResult> =
        when (config.capability) {
            AiCapability.LLM -> llmProvider.testConnection(config)
            AiCapability.STT -> sttProvider.testConnection(config)
            AiCapability.TTS -> ttsProvider.testConnection(config)
        }

    override suspend fun fetchModelsForProvider(config: AiProviderConfig): AppResult<List<AiModelInfo>> =
        llmProvider.listModels(config)
}

@Singleton
class DefaultAiAssistantPort @Inject constructor(
    private val router: AiServiceRouter,
) : AiAssistantPort {

    override suspend fun explainText(text: String, contextSnippet: String?): AppResult<LlmCompletionResponse> =
        explainWord(text, contextSnippet)

    override suspend fun translateText(text: String, targetLanguage: String): AppResult<LlmCompletionResponse> =
        translateSegment(text, targetLanguage)

    override suspend fun tutorReply(
        history: List<AiChatMessage>,
        learnerLevel: String,
    ): AppResult<LlmCompletionResponse> =
        router.completeForSlot(
            slot = AiFeatureSlot.AI_TUTOR,
            messages = history,
            systemPrompt = "You are an encouraging English tutor adapting to CEFR level $learnerLevel.",
        )

    override suspend fun explainWord(
        word: String,
        contextSnippet: String?,
        targetLanguage: String,
        learnerLevel: String,
    ): AppResult<LlmCompletionResponse> {
        val prompt = buildString {
            appendLine("请针对英语学习者（水平 $learnerLevel）详细解析单词：\"$word\"")
            if (!contextSnippet.isNullOrBlank()) {
                appendLine("所在句子上下文：\"$contextSnippet\"")
            }
            appendLine("请严格按以下结构输出（目标语言：$targetLanguage）：")
            appendLine("1. 中文解释")
            appendLine("2. 英文解释")
            appendLine("3. 当前语境中的词义")
            appendLine("4. 词性")
            appendLine("5. 常见搭配（2-3个）")
            appendLine("6. 实用例句（1-2句，附翻译）")
        }
        return router.completeForSlot(
            slot = AiFeatureSlot.READING_EXPLAIN,
            messages = listOf(AiChatMessage(role = "user", content = prompt)),
            systemPrompt = "You are a precise bilingual English teacher. Never invent facts.",
        )
    }

    override suspend fun explainPhrase(
        phrase: String,
        contextSnippet: String?,
        targetLanguage: String,
        learnerLevel: String,
    ): AppResult<LlmCompletionResponse> {
        val prompt = buildString {
            appendLine("请针对英语学习者（水平 $learnerLevel）解析词组或表达：\"$phrase\"")
            if (!contextSnippet.isNullOrBlank()) {
                appendLine("上下文：\"$contextSnippet\"")
            }
            appendLine("请输出：中文核心释义、英文释义、语境用法说明、同义替换和例句。")
        }
        return router.completeForSlot(
            slot = AiFeatureSlot.READING_EXPLAIN,
            messages = listOf(AiChatMessage(role = "user", content = prompt)),
            systemPrompt = "You are a clear bilingual English phrasing coach.",
        )
    }

    override suspend fun analyzeSentence(
        sentence: String,
        targetLanguage: String,
        learnerLevel: String,
    ): AppResult<LlmCompletionResponse> {
        val prompt = """
            请分析以下英文句子（适合水平 $learnerLevel，输出语言 $targetLanguage）：
            "$sentence"
            请按以下模块清晰输出：
            1. 句子翻译
            2. 核心词汇（3-5个）
            3. 语法结构拆解
            4. 关键短语与固定搭配
            5. 更自然的地道表达方式
        """.trimIndent()
        return router.completeForSlot(
            slot = AiFeatureSlot.READING_EXPLAIN,
            messages = listOf(AiChatMessage(role = "user", content = prompt)),
            systemPrompt = "You are a structured English grammar and reading coach.",
        )
    }

    override suspend fun explainParagraph(
        paragraph: String,
        targetLanguage: String,
        learnerLevel: String,
    ): AppResult<LlmCompletionResponse> {
        val prompt = """
            请精读讲解以下英文段落（适合水平 $learnerLevel，输出语言 $targetLanguage）：
            "$paragraph"
            请按以下结构输出：
            1. 段落中文翻译
            2. 核心主旨概括
            3. 重要词汇讲解
            4. 复杂句结构分析
            5. 值得积累的关键表达
        """.trimIndent()
        return router.completeForSlot(
            slot = AiFeatureSlot.READING_EXPLAIN,
            messages = listOf(AiChatMessage(role = "user", content = prompt)),
            systemPrompt = "You are an insightful English reading instructor.",
        )
    }

    override suspend fun translateSegment(
        segment: String,
        targetLanguage: String,
    ): AppResult<LlmCompletionResponse> {
        val prompt = """
            Translate the following English passage faithfully into $targetLanguage.
            Rules:
            - Preserve the exact paragraph structure.
            - Do not omit sentences or facts.
            - Preserve personal names, place names, and proper nouns accurately.
            - Output only the translated text cleanly.

            Passage:
            $segment
        """.trimIndent()
        return router.completeForSlot(
            slot = AiFeatureSlot.TRANSLATION,
            messages = listOf(AiChatMessage(role = "user", content = prompt)),
            systemPrompt = "You are an accurate literary and informational translator.",
        )
    }

    override suspend fun generateVocabularyMnemonic(
        word: String,
        meaningEn: String?,
        contextSnippet: String?,
    ): AppResult<LlmCompletionResponse> {
        val prompt = buildString {
            appendLine("请为英语单词 \"$word\" 生成实用记忆辅助：")
            if (!meaningEn.isNullOrBlank()) appendLine("英文释义参考：$meaningEn")
            if (!contextSnippet.isNullOrBlank()) appendLine("出现语境：$contextSnippet")
            appendLine("请结构化输出：")
            appendLine("1. 中文助记（词根词缀或画面联想，避免牵强谐音）")
            appendLine("2. 实用英文例句（2句，附中文翻译）")
            appendLine("3. 高频搭配词组（2-3个）")
            appendLine("4. 近义表达与词义辨析")
        }
        return router.completeForSlot(
            slot = AiFeatureSlot.VOCABULARY_ASSISTANT,
            messages = listOf(AiChatMessage(role = "user", content = prompt)),
            systemPrompt = "You are a helpful English vocabulary coach.",
        )
    }
}
