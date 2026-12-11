package com.englishflow.core.model

import kotlinx.serialization.Serializable

/** Persisted user preferences and study goal targets. */
@Serializable
data class UserSettings(
    val id: Int = 1,
    val dailyGoalMinutes: Int = 20,
    val dailyReviewTarget: Int = 20,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val preferredReviewAlgorithm: ReviewAlgorithm = ReviewAlgorithm.SM2,
    val onboardingCompleted: Boolean = false,
    val updatedAtUtc: Long = 0L,
)

/** Individual study session tracked with UTC timestamps. */
@Serializable
data class LearningSession(
    val sessionId: String,
    val module: LearningModule,
    val contentId: String? = null,
    val contentTitle: String? = null,
    val startedAtUtc: Long,
    val endedAtUtc: Long? = null,
    val durationSeconds: Long = 0L,
    val completed: Boolean = false,
)

/** Aggregated daily learning metrics keyed by UTC date string (YYYY-MM-DD). */
@Serializable
data class DailyStatistic(
    val dateUtc: String,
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
    val updatedAtUtc: Long = 0L,
)

/** Real-time Dashboard summary derived strictly from local database state. */
@Serializable
data class DashboardSummary(
    val todayStudySeconds: Long,
    val dailyGoalMinutes: Int,
    val progressFraction: Float,
    val streakDays: Int,
    val dueReviewCount: Int,
    val recentContents: List<UnifiedContentItem>,
    val recentSessions: List<LearningSession>,
    val totalVocabularyCount: Int,
    val hasAnyLearningData: Boolean,
    val todayReadingSeconds: Long = 0L,
    val todayVocabularySeconds: Long = 0L,
    val todayWordsReviewed: Int = 0,
    val todayWordsLearned: Int = 0,
    val dailyReviewTarget: Int = 20,
)

/** Personal vocabulary card and spaced-repetition state. */
@Serializable
data class VocabularyWord(
    val wordId: String,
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
    val reviewAlgorithm: ReviewAlgorithm = ReviewAlgorithm.SM2,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val repetitions: Int = 0,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val nextReviewAtUtc: Long = 0L,
    val lastReviewedAtUtc: Long? = null,
    val createdAtUtc: Long = 0L,
    val synonymsJson: String = "[]",
    val antonymsJson: String = "[]",
    val sourceTitle: String? = null,
    val aiMnemonicJson: String? = null,
    val totalReviewsCount: Int = 0,
    val correctReviewsCount: Int = 0,
    val audioCachePath: String? = null,
)

/** Historical review log entry for a vocabulary word. */
@Serializable
data class VocabularyReview(
    val reviewId: String,
    val wordId: String,
    val rating: Int,
    val reviewedAtUtc: Long,
    val previousIntervalDays: Int,
    val nextIntervalDays: Int,
    val elapsedDays: Int,
    val responseDurationMs: Long = 0L,
)

/** Reading progress snapshot per content item. */
@Serializable
data class ReadingProgress(
    val contentId: String,
    val scrollPosition: Int = 0,
    val progressPercent: Float = 0f,
    val lastReadParagraphIndex: Int = 0,
    val totalReadSeconds: Long = 0L,
    val isCompleted: Boolean = false,
    val lastReadAtUtc: Long = 0L,
    val currentChapter: String? = null,
)

/** Listening or movie playback progress snapshot per content item. */
@Serializable
data class ListeningProgress(
    val contentId: String,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val completedSentences: Int = 0,
    val totalSentences: Int = 0,
    val isCompleted: Boolean = false,
    val lastListenedAtUtc: Long = 0L,
)

/** Synchronized subtitle segment attached to a video or audio resource. */
@Serializable
data class SubtitleEntry(
    val id: String,
    val contentId: String,
    val sequenceIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val englishText: String,
    val translatedText: String? = null,
    val format: SubtitleFormat = SubtitleFormat.SRT,
)

/** Learner shadowing/speaking practice record. */
@Serializable
data class SpeakingRecord(
    val recordId: String,
    val contentId: String? = null,
    val subtitleId: String? = null,
    val referenceText: String,
    val recognizedText: String? = null,
    val pronunciationScore: Float? = null,
    val feedbackJson: String? = null,
    val recordedAtUtc: Long,
)

/** Learner mistake record across grammar, spelling, dictation, or pronunciation. */
@Serializable
data class ErrorRecord(
    val errorId: String,
    val module: LearningModule,
    val category: ErrorCategory,
    val contentId: String? = null,
    val sourceText: String,
    val correctedText: String? = null,
    val explanation: String? = null,
    val recordedAtUtc: Long,
)

/** Bookmarked learning content, vocabulary word, or sentence. */
@Serializable
data class FavoriteItem(
    val favoriteId: String,
    val targetType: FavoriteTargetType,
    val targetId: String,
    val contentId: String? = null,
    val title: String,
    val subtitle: String? = null,
    val note: String? = null,
    val createdAtUtc: Long,
)

/** Aggregated statistics summary displayed on the Statistics screen. */
@Serializable
data class StatisticsOverview(
    val totalStudySeconds: Long,
    val todayStudySeconds: Long,
    val streakDays: Int,
    val totalVocabularyCount: Int,
    val dueVocabularyCount: Int,
    val totalWordsReviewed: Int,
    val completedReadingsCount: Int,
    val totalListeningSeconds: Long,
    val totalErrorsCount: Int,
    val recentDailyStats: List<DailyStatistic>,
)
