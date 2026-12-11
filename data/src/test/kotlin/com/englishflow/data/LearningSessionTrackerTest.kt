package com.englishflow.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.database.EnglishFlowDatabase
import com.englishflow.core.database.RoomTransactionRunner
import com.englishflow.core.datastore.UserPreferencesDataSource
import com.englishflow.core.datastore.UserPreferencesSnapshot
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.LearningModule
import com.englishflow.data.repository.ActiveSessionRepositoryImpl
import com.englishflow.data.repository.DashboardRepositoryImpl
import com.englishflow.data.repository.LearningSessionRepositoryImpl
import com.englishflow.data.repository.UserSettingsRepositoryImpl
import com.englishflow.domain.session.LearningSessionTracker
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
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LearningSessionTrackerTest {

    private class ControllableClock : ClockProvider {
        var utcMillis: Long = 1_765_440_000_000L
        var elapsedMillis: Long = 50_000L
        override fun nowUtcMillis(): Long = utcMillis
        override fun elapsedRealtimeMillis(): Long = elapsedMillis
        override fun zoneId(): ZoneId = ZoneId.of("UTC")
    }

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

    private lateinit var db: EnglishFlowDatabase
    private lateinit var clock: ControllableClock
    private lateinit var tracker: LearningSessionTracker
    private lateinit var dashboardRepo: DashboardRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EnglishFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tx = RoomTransactionRunner(db)
        clock = ControllableClock()
        val prefs = InMemoryPreferences()
        val userSettingsRepo = UserSettingsRepositoryImpl(prefs, db.userSettingsDao(), clock)
        val sessionRepo = LearningSessionRepositoryImpl(
            sessionDao = db.learningSessionDao(),
            dailyStatisticsDao = db.dailyStatisticsDao(),
            learningContentDao = db.learningContentDao(),
            preferencesDataSource = prefs,
            transactionRunner = tx,
            clockProvider = clock,
        )
        val activeSessionRepo = ActiveSessionRepositoryImpl(db.activeLearningSessionDao())
        tracker = LearningSessionTracker(sessionRepo, activeSessionRepo, clock)
        dashboardRepo = DashboardRepositoryImpl(
            userSettingsRepository = userSettingsRepo,
            dailyStatisticsDao = db.dailyStatisticsDao(),
            vocabularyDao = db.vocabularyDao(),
            learningContentDao = db.learningContentDao(),
            learningSessionDao = db.learningSessionDao(),
            clockProvider = clock,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `tracker measures monotonic elapsed duration handles background pause dedups recreation and updates dashboard`() = runTest {
        tracker.startOrResume(LearningModule.READING, contentId = null, contentTitle = "Sample Article")
        // Screen recreation calls startOrResume again -> same sessionId preserved
        val initialCheckpointId = db.activeLearningSessionDao().getLatest()?.sessionId
        clock.elapsedMillis += 10_000L
        // Even if system wall clock shifts arbitrarily, monotonic duration stays exact
        clock.utcMillis -= 600_000L
        tracker.startOrResume(LearningModule.READING, contentId = null, contentTitle = "Sample Article")
        assertThat(db.activeLearningSessionDao().getLatest()?.sessionId).isEqualTo(initialCheckpointId)

        // Move app to background for 5 minutes -> paused, must NOT count toward study duration
        tracker.onAppBackgrounded()
        clock.elapsedMillis += 300_000L
        tracker.onAppForegrounded()

        // Active again for 20s -> total monotonic active = 10s + 20s = 30s
        clock.elapsedMillis += 20_000L
        clock.utcMillis += 630_000L

        val recorded = tracker.finishSession(LearningModule.READING, contentId = null, completed = true)
        assertThat(recorded).isEqualTo(30L)
        assertThat(db.activeLearningSessionDao().getLatest()).isNull()

        val summary = dashboardRepo.observeDashboardSummary().first()
        assertThat(summary.todayStudySeconds).isEqualTo(30L)
        assertThat(summary.todayReadingSeconds).isEqualTo(30L)
        assertThat(summary.recentSessions.single().durationSeconds).isEqualTo(30L)
    }

    @Test
    fun `short session below threshold is ignored module switch prevents overlap and crash recovery caps offline gap`() = runTest {
        // Short 3-second visit (< 5s threshold) must NOT create a noisy session
        tracker.startOrResume(LearningModule.VOCABULARY, contentTitle = "Brief Visit")
        clock.elapsedMillis += 3_000L
        val discarded = tracker.finishSession(LearningModule.VOCABULARY)
        assertThat(discarded).isEqualTo(0L)
        assertThat(db.learningSessionDao().observeRecent(10).first()).isEmpty()

        // Switching modules finalizes first session cleanly without overlapping double counting
        tracker.startOrResume(LearningModule.READING, contentTitle = "Book A")
        clock.elapsedMillis += 12_000L
        tracker.startOrResume(LearningModule.VOCABULARY, contentTitle = "Review Deck")
        clock.elapsedMillis += 15_000L
        tracker.finishSession(LearningModule.VOCABULARY)

        val sessions = db.learningSessionDao().observeRecent(10).first()
        assertThat(sessions).hasSize(2)
        val total = dashboardRepo.observeDashboardSummary().first()
        assertThat(total.todayReadingSeconds).isEqualTo(12L)
        assertThat(total.todayVocabularySeconds).isEqualTo(15L)
        assertThat(total.todayStudySeconds).isEqualTo(27L)

        // Simulate app crash with a stale checkpoint left at accumulatedSeconds = 40s,
        // even if wall clock restarted hours later -> recovery commits strictly 40s, never hours.
        tracker.startOrResume(LearningModule.READING, contentTitle = "Crashed Read")
        clock.elapsedMillis += 40_000L
        tracker.heartbeat()
        // Re-instantiate tracker as on fresh process restart
        val activeRepo = ActiveSessionRepositoryImpl(db.activeLearningSessionDao())
        val restartedTracker = LearningSessionTracker(
            learningSessionRepository = LearningSessionRepositoryImpl(
                db.learningSessionDao(),
                db.dailyStatisticsDao(),
                db.learningContentDao(),
                InMemoryPreferences(),
                RoomTransactionRunner(db),
                clock,
            ),
            activeSessionRepository = activeRepo,
            clockProvider = clock,
        )
        clock.utcMillis += 3_600_000L * 4 // 4 hours after crash
        restartedTracker.recoverStaleCheckpoint()
        assertThat(db.activeLearningSessionDao().getLatest()).isNull()
        val afterCrash = dashboardRepo.observeDashboardSummary().first()
        assertThat(afterCrash.todayReadingSeconds).isEqualTo(52L) // 12s + 40s capped checkpoint
    }
}
