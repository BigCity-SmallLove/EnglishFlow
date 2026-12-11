package com.englishflow.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 1. User preferences & study goal snapshot table. */
@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val dailyGoalMinutes: Int = 20,
    val dailyReviewTarget: Int = 20,
    val themeMode: String = "SYSTEM",
    val appLanguage: String = "SYSTEM",
    val preferredReviewAlgorithm: String = "SM2",
    val onboardingCompleted: Boolean = false,
    val updatedAtUtc: Long,
)

/**
 * 2. AI provider configuration metadata.
 * Stores [secretKeyRef] pointing to Android Keystore-backed SecretStorage — NEVER plaintext API keys.
 */
@Entity(
    tableName = "ai_providers",
    indices = [
        Index(value = ["capability"]),
        Index(value = ["isDefault"]),
    ],
)
data class AiProviderEntity(
    @PrimaryKey val id: String,
    val providerName: String,
    val baseUrl: String,
    val capability: String,
    val defaultModelId: String,
    val timeoutSeconds: Int,
    val maxTokens: Int,
    val temperature: Double,
    val customHeadersJson: String,
    val customParamsJson: String,
    val isEnabled: Boolean,
    val isDefault: Boolean,
    val supportsModelListing: Boolean,
    val secretKeyRef: String,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

/** 3. Registered online content source configurations. */
@Entity(tableName = "content_providers")
data class ContentProviderEntity(
    @PrimaryKey val providerId: String,
    val displayName: String,
    val providerType: String,
    val baseUrl: String,
    val supportedTypesCsv: String,
    val licenseNote: String,
    val accessPolicy: String,
    val requiresWebFallback: Boolean,
    val isEnabled: Boolean,
    val statusNote: String,
    val lastSyncedAtUtc: Long? = null,
)

/** 4. Cached/ingested unified learning contents across reading, video, audio, dictionary, and courses. */
@Entity(
    tableName = "learning_contents",
    foreignKeys = [
        ForeignKey(
            entity = ContentProviderEntity::class,
            parentColumns = ["providerId"],
            childColumns = ["providerId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["providerId"]),
        Index(value = ["contentType"]),
        Index(value = ["level"]),
        Index(value = ["lastAccessedAtUtc"]),
    ],
)
data class LearningContentEntity(
    @PrimaryKey val contentId: String,
    val providerId: String,
    val title: String,
    val description: String,
    val language: String,
    val level: String,
    val contentType: String,
    val sourceUrl: String,
    val thumbnailUrl: String? = null,
    val publishedAt: Long? = null,
    val license: String,
    val attribution: String,
    val author: String? = null,
    val duration: Long? = null,
    val availableFeaturesCsv: String,
    val lastAccessedAtUtc: Long? = null,
    val createdAtUtc: Long,
    @ColumnInfo(defaultValue = "") val externalId: String = "",
    val bodyUrl: String? = null,
    val localBodyPath: String? = null,
    @ColumnInfo(defaultValue = "METADATA_ONLY") val cacheStatus: String = "METADATA_ONLY",
    @ColumnInfo(defaultValue = "0") val isLevelAiEstimated: Boolean = false,
    @ColumnInfo(defaultValue = "0") val updatedAtUtc: Long = 0L,
)

/** 5. Synchronized SRT / WebVTT subtitle segments for video and audio learning items. */
@Entity(
    tableName = "subtitles",
    foreignKeys = [
        ForeignKey(
            entity = LearningContentEntity::class,
            parentColumns = ["contentId"],
            childColumns = ["contentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["contentId", "sequenceIndex"]),
    ],
)
data class SubtitleEntity(
    @PrimaryKey val id: String,
    val contentId: String,
    val sequenceIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val englishText: String,
    val translatedText: String? = null,
    val format: String = "SRT",
)

/** 6. Personal vocabulary deck with SM-2 and FSRS scheduling fields. */
@Entity(
    tableName = "vocabulary",
    foreignKeys = [
        ForeignKey(
            entity = LearningContentEntity::class,
            parentColumns = ["contentId"],
            childColumns = ["sourceContentId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["normalizedWord"], unique = true),
        Index(value = ["nextReviewAtUtc"]),
        Index(value = ["isFavorite"]),
        Index(value = ["sourceContentId"]),
    ],
)
data class VocabularyEntity(
    @PrimaryKey val wordId: String,
    val word: String,
    val normalizedWord: String,
    val phoneticUk: String? = null,
    val phoneticUs: String? = null,
    val meaningZh: String? = null,
    val meaningEn: String? = null,
    val examplesJson: String = "[]",
    val phrasesJson: String = "[]",
    val partOfSpeech: String? = null,
    val audioUrlUk: String? = null,
    val audioUrlUs: String? = null,
    val sourceContentId: String? = null,
    val isFavorite: Boolean = false,
    val reviewAlgorithm: String = "SM2",
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val repetitions: Int = 0,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val nextReviewAtUtc: Long = 0L,
    val lastReviewedAtUtc: Long? = null,
    val createdAtUtc: Long,
    @ColumnInfo(defaultValue = "[]") val synonymsJson: String = "[]",
    @ColumnInfo(defaultValue = "[]") val antonymsJson: String = "[]",
    val sourceTitle: String? = null,
    val aiMnemonicJson: String? = null,
    @ColumnInfo(defaultValue = "0") val totalReviewsCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val correctReviewsCount: Int = 0,
    val audioCachePath: String? = null,
)

/** 7. Historical spaced-repetition review attempts. */
@Entity(
    tableName = "vocabulary_reviews",
    foreignKeys = [
        ForeignKey(
            entity = VocabularyEntity::class,
            parentColumns = ["wordId"],
            childColumns = ["wordId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["wordId"]),
        Index(value = ["reviewedAtUtc"]),
    ],
)
data class VocabularyReviewEntity(
    @PrimaryKey val reviewId: String,
    val wordId: String,
    val rating: Int,
    val reviewedAtUtc: Long,
    val previousIntervalDays: Int,
    val nextIntervalDays: Int,
    val elapsedDays: Int,
    val responseDurationMs: Long = 0L,
)

/** 8. Reading completion and scroll position snapshots. */
@Entity(
    tableName = "reading_progress",
    foreignKeys = [
        ForeignKey(
            entity = LearningContentEntity::class,
            parentColumns = ["contentId"],
            childColumns = ["contentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ReadingProgressEntity(
    @PrimaryKey val contentId: String,
    val scrollPosition: Int = 0,
    val progressPercent: Float = 0f,
    val lastReadParagraphIndex: Int = 0,
    val totalReadSeconds: Long = 0L,
    val isCompleted: Boolean = false,
    val lastReadAtUtc: Long,
    val currentChapter: String? = null,
)

/** 9. Audio and video listening playback progress snapshots. */
@Entity(
    tableName = "listening_progress",
    foreignKeys = [
        ForeignKey(
            entity = LearningContentEntity::class,
            parentColumns = ["contentId"],
            childColumns = ["contentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ListeningProgressEntity(
    @PrimaryKey val contentId: String,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val completedSentences: Int = 0,
    val totalSentences: Int = 0,
    val isCompleted: Boolean = false,
    val lastListenedAtUtc: Long,
)

/** 10. Shadowing / speaking practice records with optional pronunciation evaluation. */
@Entity(
    tableName = "speaking_records",
    foreignKeys = [
        ForeignKey(
            entity = LearningContentEntity::class,
            parentColumns = ["contentId"],
            childColumns = ["contentId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = SubtitleEntity::class,
            parentColumns = ["id"],
            childColumns = ["subtitleId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["contentId"]),
        Index(value = ["subtitleId"]),
        Index(value = ["recordedAtUtc"]),
    ],
)
data class SpeakingRecordEntity(
    @PrimaryKey val recordId: String,
    val contentId: String? = null,
    val subtitleId: String? = null,
    val referenceText: String,
    val recognizedText: String? = null,
    val pronunciationScore: Float? = null,
    val feedbackJson: String? = null,
    val recordedAtUtc: Long,
)

/** 11. Recorded learning sessions across all modules. */
@Entity(
    tableName = "learning_sessions",
    foreignKeys = [
        ForeignKey(
            entity = LearningContentEntity::class,
            parentColumns = ["contentId"],
            childColumns = ["contentId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["contentId"]),
        Index(value = ["startedAtUtc"]),
        Index(value = ["module"]),
    ],
)
data class LearningSessionEntity(
    @PrimaryKey val sessionId: String,
    val module: String,
    val contentId: String? = null,
    val contentTitle: String? = null,
    val startedAtUtc: Long,
    val endedAtUtc: Long? = null,
    val durationSeconds: Long = 0L,
    val completed: Boolean = false,
)

/** 12. Learner mistake log for grammar, spelling, pronunciation, and dictation analysis. */
@Entity(
    tableName = "error_records",
    foreignKeys = [
        ForeignKey(
            entity = LearningContentEntity::class,
            parentColumns = ["contentId"],
            childColumns = ["contentId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["contentId"]),
        Index(value = ["module"]),
        Index(value = ["category"]),
        Index(value = ["recordedAtUtc"]),
    ],
)
data class ErrorRecordEntity(
    @PrimaryKey val errorId: String,
    val module: String,
    val category: String,
    val contentId: String? = null,
    val sourceText: String,
    val correctedText: String? = null,
    val explanation: String? = null,
    val recordedAtUtc: Long,
)

/** 13. Daily aggregated study statistics keyed by date string (YYYY-MM-DD). */
@Entity(
    tableName = "daily_statistics",
    indices = [
        Index(value = ["dateEpochDayUtc"]),
    ],
)
data class DailyStatisticsEntity(
    @PrimaryKey val dateUtc: String,
    val dateEpochDayUtc: Long,
    val totalStudySeconds: Long = 0L,
    val readingSeconds: Long = 0L,
    val listeningSeconds: Long = 0L,
    val moviesSeconds: Long = 0L,
    val vocabularySeconds: Long = 0L,
    val aiTutorSeconds: Long = 0L,
    val wordsReviewed: Int = 0,
    val wordsLearned: Int = 0,
    val articlesRead: Int = 0,
    val listeningMinutes: Int = 0,
    val errorCount: Int = 0,
    val goalMinutesSnapshot: Int = 20,
    val goalAchieved: Boolean = false,
    val updatedAtUtc: Long,
)

/** 14. User bookmarks for content items, vocabulary cards, and sentences. */
@Entity(
    tableName = "favorites",
    foreignKeys = [
        ForeignKey(
            entity = LearningContentEntity::class,
            parentColumns = ["contentId"],
            childColumns = ["contentId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["targetType", "targetId"], unique = true),
        Index(value = ["contentId"]),
        Index(value = ["createdAtUtc"]),
    ],
)
data class FavoriteEntity(
    @PrimaryKey val favoriteId: String,
    val targetType: String,
    val targetId: String,
    val contentId: String? = null,
    val title: String,
    val subtitle: String? = null,
    val note: String? = null,
    val createdAtUtc: Long,
)

/** 15. Offline dictionary lookup cache from Free Dictionary API and AI Chinese translation. */
@Entity(tableName = "dictionary_cache")
data class DictionaryCacheEntity(
    @PrimaryKey val normalizedWord: String,
    val word: String,
    val phoneticUk: String? = null,
    val phoneticUs: String? = null,
    val audioUrlUk: String? = null,
    val audioUrlUs: String? = null,
    val meaningsJson: String,
    val translationZh: String? = null,
    val license: String,
    val attribution: String,
    val sourceUrl: String,
    val fetchedAtUtc: Long,
)

/** 16. Saved AI reading explanations, sentence analyses, and segmented translations. */
@Entity(
    tableName = "ai_reading_notes",
    foreignKeys = [
        ForeignKey(
            entity = LearningContentEntity::class,
            parentColumns = ["contentId"],
            childColumns = ["contentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["contentId"]),
        Index(value = ["noteType", "sourceTextHash"]),
    ],
)
data class AiReadingNoteEntity(
    @PrimaryKey val noteId: String,
    val contentId: String? = null,
    val noteType: String,
    val sourceTextHash: String,
    val sourceText: String,
    val resultText: String,
    val providerName: String,
    val modelId: String,
    val status: String,
    val completedSegments: Int,
    val totalSegments: Int,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

/** 17. Active session checkpoint table preventing infinite timing across process kills. */
@Entity(
    tableName = "active_learning_sessions",
    indices = [
        Index(value = ["module"]),
    ],
)
data class ActiveLearningSessionEntity(
    @PrimaryKey val sessionId: String,
    val module: String,
    val contentId: String? = null,
    val contentTitle: String? = null,
    val startedAtUtc: Long,
    val lastHeartbeatUtc: Long,
    val accumulatedSeconds: Long,
    val isPaused: Boolean,
)
