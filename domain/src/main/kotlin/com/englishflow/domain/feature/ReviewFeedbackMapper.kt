package com.englishflow.domain.feature

import com.englishflow.core.model.ReviewFeedback
import com.englishflow.core.model.VocabularyWord

/**
 * Maps UI review difficulty feedback options cleanly onto the 0..5 SM-2 quality scale
 * consumed by [Sm2SpacedRepetitionScheduler] without duplicating scheduling math.
 */
object ReviewFeedbackMapper {
    fun toSm2Rating(feedback: ReviewFeedback): Int = when (feedback) {
        ReviewFeedback.AGAIN -> 1
        ReviewFeedback.HARD -> 3
        ReviewFeedback.GOOD -> 4
        ReviewFeedback.EASY -> 5
    }

    fun isCorrectFeedback(feedback: ReviewFeedback): Boolean = feedback != ReviewFeedback.AGAIN

    fun previewNextIntervalDays(
        word: VocabularyWord,
        feedback: ReviewFeedback,
        nowUtcMillis: Long,
        scheduler: SpacedRepetitionScheduler,
    ): Int = scheduler.scheduleNextReview(word, toSm2Rating(feedback), nowUtcMillis).first.intervalDays
}
