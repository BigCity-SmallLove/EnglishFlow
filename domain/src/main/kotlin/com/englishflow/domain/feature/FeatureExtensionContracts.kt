package com.englishflow.domain.feature

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.model.LearningModule
import com.englishflow.core.model.ReadingProgress
import com.englishflow.core.model.SpeakingRecord
import com.englishflow.core.model.StatisticsOverview
import com.englishflow.core.model.SubtitleEntry
import com.englishflow.core.model.SubtitleFormat
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.model.VocabularyReview
import com.englishflow.core.model.VocabularyWord
import com.englishflow.domain.model.AiChatMessage
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

/** Phase 2 extension contract for video playback, bilingual subtitles, looping, and shadowing. */
interface VideoPlaybackContract {
    suspend fun prepareVideo(contentId: String): AppResult<Unit>
    suspend fun setPlaybackSpeed(speed: Float): AppResult<Unit>
    suspend fun loopSubtitleSegment(subtitleId: String?): AppResult<Unit>
    suspend fun submitShadowingRecording(audioPath: String, subtitle: SubtitleEntry): AppResult<SpeakingRecord>
}

/** Phase 1/2 extension contract for parsing SRT and WebVTT subtitles into unified entries. */
interface SubtitleParserContract {
    fun parse(contentId: String, rawText: String, format: SubtitleFormat): AppResult<List<SubtitleEntry>>
}

/** Phase 1 extension contract for reading text display, lookup, AI explanation, and progress. */
interface ReadingEngineContract {
    suspend fun loadArticleBody(content: UnifiedContentItem): AppResult<String>
    suspend fun saveProgress(progress: ReadingProgress): AppResult<Unit>
    fun observeProgress(contentId: String): Flow<ReadingProgress?>
    fun observeAllProgress(): Flow<Map<String, ReadingProgress>> = kotlinx.coroutines.flow.flowOf(emptyMap())
}

/** Phase 1/2 extension contract for listening playback, sentence stepping, and dictation. */
interface ListeningEngineContract {
    suspend fun prepareAudio(content: UnifiedContentItem): AppResult<Unit>
    suspend fun checkDictation(expectedText: String, userInput: String): AppResult<Double>
}

/** Spaced repetition scheduling contract supporting SM-2 and FSRS algorithms. */
interface SpacedRepetitionScheduler {
    fun scheduleNextReview(word: VocabularyWord, rating: Int, nowUtcMillis: Long): Pair<VocabularyWord, VocabularyReview>
}

/**
 * Pure Kotlin SM-2 baseline spaced repetition scheduler ready for Vocabulary Phase 1.
 * Ratings follow 0..5 scale (0-2 reset repetitions, 3-5 advance interval).
 */
class Sm2SpacedRepetitionScheduler : SpacedRepetitionScheduler {
    override fun scheduleNextReview(
        word: VocabularyWord,
        rating: Int,
        nowUtcMillis: Long,
    ): Pair<VocabularyWord, VocabularyReview> {
        val clampedRating = rating.coerceIn(0, 5)
        val previousInterval = word.intervalDays
        val newEase = (word.easeFactor + (0.1 - (5 - clampedRating) * (0.08 + (5 - clampedRating) * 0.02)))
            .coerceAtLeast(1.3)

        val (nextRepetitions, nextIntervalDays) = if (clampedRating < 3) {
            0 to 1
        } else {
            val reps = word.repetitions + 1
            val interval = when (reps) {
                1 -> 1
                2 -> 6
                else -> (word.intervalDays * newEase).roundToInt().coerceAtLeast(1)
            }
            reps to interval
        }

        val dayMillis = 24L * 60L * 60L * 1000L
        val nextReviewAt = nowUtcMillis + nextIntervalDays * dayMillis
        val elapsedDays = word.lastReviewedAtUtc?.let {
            ((nowUtcMillis - it).coerceAtLeast(0L) / dayMillis).toInt()
        } ?: 0

        val updatedWord = word.copy(
            repetitions = nextRepetitions,
            intervalDays = nextIntervalDays,
            easeFactor = newEase,
            nextReviewAtUtc = nextReviewAt,
            lastReviewedAtUtc = nowUtcMillis,
        )
        val review = VocabularyReview(
            reviewId = "${word.wordId}_$nowUtcMillis",
            wordId = word.wordId,
            rating = clampedRating,
            reviewedAtUtc = nowUtcMillis,
            previousIntervalDays = previousInterval,
            nextIntervalDays = nextIntervalDays,
            elapsedDays = elapsedDays,
        )
        return updatedWord to review
    }
}

/** Phase 2/3 extension contract for AI Tutor conversations, role-play, and grammar correction. */
interface AiTutorContract {
    suspend fun sendTurn(
        conversationId: String,
        history: List<AiChatMessage>,
        scenario: String?,
        cefrTarget: String,
    ): AppResult<AiChatMessage> = AppResult.Error(AppError.UnsupportedFeature("AI Tutor conversation is scheduled for Phase 3."))
}

/** Phase 1+ statistics aggregation contract across modules. */
interface StatisticsAggregationContract {
    fun observeOverview(): Flow<StatisticsOverview>
    fun observeStudySecondsForModule(module: LearningModule): Flow<Long>
}
