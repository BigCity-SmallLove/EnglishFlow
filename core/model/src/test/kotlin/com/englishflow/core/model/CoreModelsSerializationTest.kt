package com.englishflow.core.model

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Test

class CoreModelsSerializationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `unifiedContentItem serializes and deserializes all 15 required fields`() {
        val item = UnifiedContentItem(
            contentId = "pg_1342",
            providerId = "project_gutenberg",
            title = "Pride and Prejudice",
            description = "Classic English novel",
            language = "en",
            level = CefrLevel.B2,
            contentType = ContentType.READING,
            sourceUrl = "https://www.gutenberg.org/ebooks/1342",
            thumbnailUrl = "https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg",
            publishedAt = 1_700_000_000_000L,
            license = "Public Domain",
            attribution = "Project Gutenberg",
            author = "Jane Austen",
            duration = null,
            availableFeatures = setOf(ContentFeature.READING_TEXT, ContentFeature.DICTIONARY_LOOKUP),
        )

        val encoded = json.encodeToString(item)
        val decoded = json.decodeFromString<UnifiedContentItem>(encoded)

        assertThat(decoded).isEqualTo(item)
        assertThat(decoded.availableFeatures).containsExactly(
            ContentFeature.READING_TEXT,
            ContentFeature.DICTIONARY_LOOKUP,
        )
    }

    @Test
    fun `aiProviderConfig serializes metadata without storing raw api key`() {
        val config = AiProviderConfig(
            id = "ai-1",
            providerName = "Custom LLM",
            baseUrl = "https://api.example.com/v1/",
            capability = AiCapability.LLM,
            defaultModelId = "gpt-4o-mini",
            hasApiKey = true,
            apiKeyMaskedPreview = "sk-****1234",
            createdAtUtc = 1000L,
            updatedAtUtc = 2000L,
        )

        val encoded = json.encodeToString(config)
        val decoded = json.decodeFromString<AiProviderConfig>(encoded)

        assertThat(decoded).isEqualTo(config)
        assertThat(encoded).doesNotContain("secretKey")
        assertThat(decoded.apiKeyMaskedPreview).isEqualTo("sk-****1234")
    }
}
