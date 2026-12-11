package com.englishflow.core.model

import kotlinx.serialization.Serializable

/** Single definition under a part of speech from Free Dictionary or local cache. */
@Serializable
data class DictionaryDefinition(
    val definition: String,
    val example: String? = null,
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
)

/** Grouped definitions by part of speech. */
@Serializable
data class DictionaryMeaning(
    val partOfSpeech: String,
    val definitions: List<DictionaryDefinition> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
)

/** Complete dictionary lookup entry with phonetics, audio URLs, meanings, and cache provenance. */
@Serializable
data class DictionaryEntry(
    val word: String,
    val normalizedWord: String,
    val phoneticUk: String? = null,
    val phoneticUs: String? = null,
    val audioUrlUk: String? = null,
    val audioUrlUs: String? = null,
    val meanings: List<DictionaryMeaning> = emptyList(),
    val translationZh: String? = null,
    val license: String,
    val attribution: String,
    val sourceUrl: String,
    val fetchedAtUtc: Long = 0L,
    val fromCache: Boolean = false,
) {
    fun primaryAudioUrl(): String? =
        audioUrlUs?.takeIf { it.isNotBlank() } ?: audioUrlUk?.takeIf { it.isNotBlank() }

    fun primaryPhonetic(): String? =
        phoneticUs?.takeIf { it.isNotBlank() } ?: phoneticUk?.takeIf { it.isNotBlank() }
}

/** Saved AI reading explanation, analysis, or segmented translation note. */
@Serializable
data class AiReadingNote(
    val noteId: String,
    val contentId: String? = null,
    val noteType: AiNoteType,
    val sourceTextHash: String,
    val sourceText: String,
    val resultText: String,
    val providerName: String,
    val modelId: String,
    val status: AiNoteStatus = AiNoteStatus.COMPLETED,
    val completedSegments: Int = 1,
    val totalSegments: Int = 1,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

/** Reader visual preferences stored locally. */
@Serializable
data class ReaderPreferences(
    val fontSizeSp: Float = 17f,
    val lineSpacingMultiplier: Float = 1.6f,
    val readerTheme: ReaderTheme = ReaderTheme.SYSTEM,
)

/** Daily vocabulary review queue summary with strict priority & deduplication. */
@Serializable
data class DailyReviewQueueSummary(
    val dueWords: List<VocabularyWord>,
    val newWords: List<VocabularyWord>,
    val queue: List<VocabularyWord>,
    val todayReviewedCount: Int,
    val todayNewWordsCount: Int,
    val dailyReviewTarget: Int,
    val estimatedMinutes: Int,
)

/** AI-generated mnemonic assistance saved optionally to a vocabulary card. */
@Serializable
data class WordMnemonic(
    val chineseMnemonic: String = "",
    val examples: List<String> = emptyList(),
    val phrases: List<String> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val nuanceComparison: String = "",
    val rawAiText: String = "",
)

/** Parsed plain-text article/book structure ready for paginated or continuous reader display. */
@Serializable
data class ParsedArticleBody(
    val contentId: String,
    val paragraphs: List<String>,
    val chapters: List<String> = emptyList(),
    val totalChars: Int,
    val fromCache: Boolean,
)

/** Checkpoint for active study sessions surviving configuration changes and process termination. */
@Serializable
data class ActiveSessionCheckpoint(
    val sessionId: String,
    val module: LearningModule,
    val contentId: String? = null,
    val contentTitle: String? = null,
    val startedAtUtc: Long,
    val lastHeartbeatUtc: Long,
    val accumulatedSeconds: Long = 0L,
    val isPaused: Boolean = false,
)
