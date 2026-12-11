package com.englishflow.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishflow.core.common.AppResult
import com.englishflow.core.database.EnglishFlowDatabase
import com.englishflow.core.database.RoomTransactionRunner
import com.englishflow.core.datastore.UserPreferencesDataSource
import com.englishflow.core.datastore.UserPreferencesSnapshot
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.ReviewFeedback
import com.englishflow.core.model.VocabularyWord
import com.englishflow.core.testing.FakeClockProvider
import com.englishflow.data.repository.UserSettingsRepositoryImpl
import com.englishflow.data.repository.VocabularyRepositoryImpl
import com.englishflow.domain.feature.ReviewFeedbackMapper
import com.englishflow.domain.feature.Sm2SpacedRepetitionScheduler
import com.englishflow.domain.usecase.BuildDailyReviewQueueUseCase
import com.englishflow.domain.usecase.SubmitVocabularyReviewUseCase
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VocabularyReviewFlowTest {

    private lateinit var db: EnglishFlowDatabase
    private lateinit var tx: RoomTransactionRunner
    private lateinit var clock: FakeClockProvider
    private lateinit var vocabRepo: VocabularyRepositoryImpl
    private lateinit var userSettingsRepo: UserSettingsRepositoryImpl
    private val scheduler = Sm2SpacedRepetitionScheduler()

    private class InMemoryPreferences : UserPreferencesDataSource {
        private val flow = MutableStateFlow(UserPreferencesSnapshot())
        private val slots = MutableStateFlow(emptyList<AiSlotAssignment>())
        override val preferencesFlow: Flow<UserPreferencesSnapshot> = flow
        override val slotAssignmentsFlow: Flow<List<AiSlotAssignment>> = slots
        override suspend fun updateDailyGoalMinutes(minutes: Int) = flow.update { it.copy(dailyGoalMinutes = minutes) }
        override suspend fun updateDailyReviewTarget(target: Int) = flow.update { it.copy(dailyReviewTarget = target) }
        override suspend fun updateThemeMode(themeMode: AppThemeMode) = flow.update { it.copy(themeMode = themeMode) }
        override suspend fun updateAppLanguage(language: AppLanguage) = flow.update { it.copy(appLanguage = language) }
        override suspend fun markOnboardingCompleted() = flow.update { it.copy(onboardingCompleted = true) }
        override suspend fun setSlotAssignment(assignment: AiSlotAssignment) = Unit
        override suspend fun clearSlotReferencesToProvider(providerId: String) = Unit
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EnglishFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tx = RoomTransactionRunner(db)
        clock = FakeClockProvider()
        val prefs = InMemoryPreferences()
        userSettingsRepo = UserSettingsRepositoryImpl(prefs, db.userSettingsDao(), clock)
        vocabRepo = VocabularyRepositoryImpl(
            vocabularyDao = db.vocabularyDao(),
            vocabularyReviewDao = db.vocabularyReviewDao(),
            dailyStatisticsDao = db.dailyStatisticsDao(),
            preferencesDataSource = prefs,
            transactionRunner = tx,
            clockProvider = clock,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `daily review queue prioritizes due reviews then new words excludes duplicates and handles SM2 feedback and cross-day stats`() = runTest {
        val day1Now = clock.nowUtcMillis()

        // 1. Due previously-reviewed word (nextReviewAtUtc <= now, totalReviewsCount > 0)
        vocabRepo.saveWord(
            VocabularyWord(
                wordId = "w_due",
                word = "dueword",
                normalizedWord = "dueword",
                repetitions = 1,
                intervalDays = 1,
                totalReviewsCount = 1,
                correctReviewsCount = 1,
                nextReviewAtUtc = day1Now - 5_000L,
                createdAtUtc = day1Now - 100_000L,
            ),
        )
        // 2. New unreviewed word (totalReviewsCount == 0, also has nextReviewAtUtc <= now)
        vocabRepo.saveWord(
            VocabularyWord(
                wordId = "w_new",
                word = "newword",
                normalizedWord = "newword",
                totalReviewsCount = 0,
                nextReviewAtUtc = day1Now,
                createdAtUtc = day1Now,
            ),
        )
        // 3. Future word (not due yet, for extra practice only)
        vocabRepo.saveWord(
            VocabularyWord(
                wordId = "w_future",
                word = "futureword",
                normalizedWord = "futureword",
                repetitions = 2,
                intervalDays = 6,
                totalReviewsCount = 2,
                correctReviewsCount = 2,
                nextReviewAtUtc = day1Now + 5 * 86_400_000L,
                createdAtUtc = day1Now - 200_000L,
            ),
        )

        val buildQueue = BuildDailyReviewQueueUseCase(vocabRepo, userSettingsRepo, clock)
        val submitReview = SubmitVocabularyReviewUseCase(vocabRepo, scheduler, clock)

        val day1Queue = buildQueue(includeExtraPractice = false).first()
        // Due word MUST come before new word, and ZERO duplicates even though both match <= now
        assertThat(day1Queue.queue.map { it.wordId }).containsExactly("w_due", "w_new").inOrder()
        assertThat(day1Queue.queue.map { it.wordId }.distinct()).hasSize(2)

        // Submit GOOD on due word -> interval increases (SM-2 rep 2 = 6 days), wordsReviewed += 1, wordsLearned unchanged (not first review)
        val dueWord = day1Queue.queue[0]
        val expectedGoodInterval = ReviewFeedbackMapper.previewNextIntervalDays(dueWord, ReviewFeedback.GOOD, day1Now, scheduler)
        assertThat(expectedGoodInterval).isEqualTo(6)
        val (updatedDue, dueReview) = (submitReview(dueWord, ReviewFeedback.GOOD, responseDurationMs = 1500L) as AppResult.Success).value
        assertThat(updatedDue.intervalDays).isEqualTo(6)
        assertThat(updatedDue.totalReviewsCount).isEqualTo(2)
        assertThat(dueReview.nextIntervalDays).isEqualTo(6)

        // Submit EASY on new word -> first review increments wordsLearned & wordsReviewed
        val newWord = day1Queue.queue[1]
        val (updatedNew, _) = (submitReview(newWord, ReviewFeedback.EASY, responseDurationMs = 900L) as AppResult.Success).value
        assertThat(updatedNew.totalReviewsCount).isEqualTo(1)
        assertThat(updatedNew.correctReviewsCount).isEqualTo(1)

        val day1Stats = db.dailyStatisticsDao().getByDate(clock.currentLocalDate().toString())
        assertThat(day1Stats?.wordsReviewed).isEqualTo(2)
        assertThat(day1Stats?.wordsLearned).isEqualTo(1)

        // With regular queue now empty, extra practice returns future/reviewed words cleanly
        val emptyRegular = buildQueue(includeExtraPractice = false).first()
        assertThat(emptyRegular.queue).isEmpty()
        assertThat(emptyRegular.todayReviewedCount).isEqualTo(2)

        val extraOnly = buildQueue(includeExtraPractice = true).first()
        assertThat(extraOnly.queue.map { it.wordId }).contains("w_future")

        // Advance clock by 2 days into the future -> cross-day isolation in daily_statistics & todayReviewedCount == 0
        clock.currentMillis = day1Now + 2 * 86_400_000L
        val day3Queue = buildQueue(includeExtraPractice = false).first()
        assertThat(day3Queue.todayReviewedCount).isEqualTo(0)

        // Re-submit AGAIN on w_new (now rescheduled or reviewed) to verify separate Day 3 daily_statistics row
        val day3Word = vocabRepo.getWordById("w_new")!!
        val (afterAgain, againReview) = (submitReview(day3Word, ReviewFeedback.AGAIN, 3200L) as AppResult.Success).value
        assertThat(againReview.nextIntervalDays).isEqualTo(1)
        assertThat(afterAgain.repetitions).isEqualTo(0)
        assertThat(afterAgain.totalReviewsCount).isEqualTo(2)
        assertThat(afterAgain.correctReviewsCount).isEqualTo(1)

        val day3Stats = db.dailyStatisticsDao().getByDate(clock.currentLocalDate().toString())
        assertThat(day3Stats?.wordsReviewed).isEqualTo(1)
        assertThat(day3Stats?.wordsLearned).isEqualTo(0)
    }
}
