package com.englishflow.domain.usecase

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.model.LearningSession
import com.englishflow.core.model.StatisticsOverview
import com.englishflow.core.model.VocabularyWord
import com.englishflow.domain.repository.LearningSessionRepository
import com.englishflow.domain.repository.StatisticsRepository
import com.englishflow.domain.repository.VocabularyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

data class VocabularySummary(
    val words: List<VocabularyWord>,
    val totalCount: Int,
    val dueCount: Int,
    val favoriteCount: Int,
)

class ObserveVocabularySummaryUseCase @Inject constructor(
    private val repository: VocabularyRepository,
    private val clockProvider: ClockProvider,
) {
    operator fun invoke(): Flow<VocabularySummary> {
        val now = clockProvider.nowUtcMillis()
        return combine(
            repository.observeAllWords(),
            repository.observeDueWordCount(now),
            repository.observeFavoriteWords(),
        ) { words, dueCount, favorites ->
            VocabularySummary(
                words = words,
                totalCount = words.size,
                dueCount = dueCount,
                favoriteCount = favorites.size,
            )
        }
    }
}

class ObserveStatisticsOverviewUseCase @Inject constructor(
    private val repository: StatisticsRepository,
) {
    operator fun invoke(): Flow<StatisticsOverview> = repository.observeStatisticsOverview()
}

class RecordLearningSessionUseCase @Inject constructor(
    private val repository: LearningSessionRepository,
) {
    suspend operator fun invoke(session: LearningSession): AppResult<Unit> {
        if (session.durationSeconds < 0L) {
            return AppResult.Error(AppError.Validation("Session duration cannot be negative."))
        }
        return repository.recordSession(session)
    }
}
