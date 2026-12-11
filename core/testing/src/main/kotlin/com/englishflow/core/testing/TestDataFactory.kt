package com.englishflow.core.testing

import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentFeature
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.DailyStatistic
import com.englishflow.core.model.LearningModule
import com.englishflow.core.model.LearningSession
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.model.VocabularyWord

/** Test fixture builders used exclusively in automated tests. */
object TestDataFactory {
    fun aiProviderConfig(
        id: String = "provider-1",
        name: String = "Test OpenAI-Compatible",
        baseUrl: String = "https://api.example.com/v1/",
        capability: AiCapability = AiCapability.LLM,
        modelId: String = "gpt-4o-mini",
        isEnabled: Boolean = true,
        isDefault: Boolean = true,
        hasApiKey: Boolean = true,
    ) = AiProviderConfig(
        id = id,
        providerName = name,
        baseUrl = baseUrl,
        capability = capability,
        defaultModelId = modelId,
        isEnabled = isEnabled,
        isDefault = isDefault,
        hasApiKey = hasApiKey,
        apiKeyMaskedPreview = if (hasApiKey) "sk-****test" else null,
        createdAtUtc = 1_765_440_000_000L,
        updatedAtUtc = 1_765_440_000_000L,
    )

    fun unifiedContent(
        contentId: String = "content-1",
        providerId: String = "wikimedia_english",
        title: String = "Sample English Article",
        type: ContentType = ContentType.READING,
        level: CefrLevel = CefrLevel.B1,
    ) = UnifiedContentItem(
        contentId = contentId,
        providerId = providerId,
        title = title,
        description = "An educational English reading passage.",
        language = "en",
        level = level,
        contentType = type,
        sourceUrl = "https://en.wikipedia.org/wiki/Sample",
        license = "CC BY-SA 4.0",
        attribution = "Wikimedia Contributors",
        availableFeatures = setOf(ContentFeature.READING_TEXT, ContentFeature.DICTIONARY_LOOKUP),
    )

    fun learningSession(
        sessionId: String = "session-1",
        module: LearningModule = LearningModule.READING,
        durationSeconds: Long = 600L,
        startedAtUtc: Long = 1_765_440_000_000L,
    ) = LearningSession(
        sessionId = sessionId,
        module = module,
        contentId = null,
        contentTitle = "Test Session",
        startedAtUtc = startedAtUtc,
        endedAtUtc = startedAtUtc + durationSeconds * 1000L,
        durationSeconds = durationSeconds,
        completed = true,
    )

    fun dailyStatistic(
        dateUtc: String,
        epochDay: Long,
        studySeconds: Long,
    ) = DailyStatistic(
        dateUtc = dateUtc,
        dateEpochDayUtc = epochDay,
        totalStudySeconds = studySeconds,
        goalMinutesSnapshot = 20,
        goalAchieved = studySeconds >= 20 * 60L,
        updatedAtUtc = 1_765_440_000_000L,
    )

    fun vocabularyWord(
        wordId: String = "word-1",
        word: String = "resilient",
        nextReviewAtUtc: Long = 1_765_440_000_000L,
    ) = VocabularyWord(
        wordId = wordId,
        word = word,
        normalizedWord = word.lowercase(),
        phoneticUk = "/rɪˈzɪliənt/",
        phoneticUs = "/rɪˈzɪliənt/",
        meaningZh = "有弹性的；能迅速恢复的",
        meaningEn = "able to withstand or recover quickly from difficult conditions",
        nextReviewAtUtc = nextReviewAtUtc,
        createdAtUtc = 1_765_400_000_000L,
    )
}
