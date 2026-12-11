package com.englishflow.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishflow.core.common.AppResult
import com.englishflow.core.database.EnglishFlowDatabase
import com.englishflow.core.database.RoomTransactionRunner
import com.englishflow.core.datastore.UserPreferencesDataSource
import com.englishflow.core.datastore.UserPreferencesSnapshot
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.LearningModule
import com.englishflow.core.model.LearningSession
import com.englishflow.core.testing.FakeClockProvider
import com.englishflow.core.testing.FakeSecretStorage
import com.englishflow.data.repository.AiProviderRepositoryImpl
import com.englishflow.data.repository.DashboardRepositoryImpl
import com.englishflow.data.repository.LearningSessionRepositoryImpl
import com.englishflow.data.repository.UserSettingsRepositoryImpl
import com.englishflow.domain.model.AiProviderSaveRequest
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
class RepositoriesImplTest {

    private lateinit var database: EnglishFlowDatabase
    private lateinit var transactionRunner: RoomTransactionRunner
    private lateinit var secretStorage: FakeSecretStorage
    private lateinit var fakePreferences: FakeUserPreferencesDataSource
    private lateinit var clock: FakeClockProvider

    private class FakeUserPreferencesDataSource : UserPreferencesDataSource {
        private val prefs = MutableStateFlow(UserPreferencesSnapshot())
        private val slots = MutableStateFlow(
            AiFeatureSlot.entries.map { AiSlotAssignment(it, null, null) },
        )

        override val preferencesFlow: Flow<UserPreferencesSnapshot> = prefs
        override val slotAssignmentsFlow: Flow<List<AiSlotAssignment>> = slots

        override suspend fun updateDailyGoalMinutes(minutes: Int) {
            prefs.update { it.copy(dailyGoalMinutes = minutes) }
        }

        override suspend fun updateDailyReviewTarget(target: Int) {
            prefs.update { it.copy(dailyReviewTarget = target) }
        }

        override suspend fun updateThemeMode(themeMode: AppThemeMode) {
            prefs.update { it.copy(themeMode = themeMode) }
        }

        override suspend fun updateAppLanguage(language: AppLanguage) {
            prefs.update { it.copy(appLanguage = language) }
        }

        override suspend fun markOnboardingCompleted() {
            prefs.update { it.copy(onboardingCompleted = true) }
        }

        override suspend fun setSlotAssignment(assignment: AiSlotAssignment) {
            slots.update { current ->
                current.map { if (it.slot == assignment.slot) assignment else it }
            }
        }

        override suspend fun clearSlotReferencesToProvider(providerId: String) {
            slots.update { current ->
                current.map {
                    if (it.providerId == providerId) it.copy(providerId = null, modelIdOverride = null) else it
                }
            }
        }
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, EnglishFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        transactionRunner = RoomTransactionRunner(database)
        secretStorage = FakeSecretStorage()
        fakePreferences = FakeUserPreferencesDataSource()
        clock = FakeClockProvider(
            currentMillis = 1_765_440_000_000L, // 2025-12-11T08:00:00Z
            zone = ZoneId.of("UTC"),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `aiProviderRepository stores key only in SecretStorage and clears slot on delete`() = runTest {
        val repo = AiProviderRepositoryImpl(
            aiProviderDao = database.aiProviderDao(),
            secretStorage = secretStorage,
            preferencesDataSource = fakePreferences,
            transactionRunner = transactionRunner,
            clockProvider = clock,
        )

        val saved = (repo.saveProvider(
            AiProviderSaveRequest(
                id = "llm-1",
                providerName = "Custom Provider",
                baseUrl = "https://api.example.com/v1/",
                capability = AiCapability.LLM,
                defaultModelId = "gpt-4o-mini",
                apiKeyInput = "sk-test-1234567890",
                isDefault = true,
            ),
        ) as AppResult.Success).value

        assertThat(saved.hasApiKey).isTrue()
        assertThat(saved.apiKeyMaskedPreview).isEqualTo("sk-****7890")
        assertThat((secretStorage.getSecret("ai_provider_key_llm-1") as AppResult.Success).value)
            .isEqualTo("sk-test-1234567890")
        // Verify Room entity stores reference only, not plaintext key
        val entity = database.aiProviderDao().getById("llm-1")!!
        assertThat(entity.secretKeyRef).isEqualTo("ai_provider_key_llm-1")

        repo.setSlotAssignment(AiSlotAssignment(AiFeatureSlot.AI_TUTOR, "llm-1"))
        assertThat(repo.getSlotAssignment(AiFeatureSlot.AI_TUTOR)?.providerId).isEqualTo("llm-1")

        repo.deleteProvider("llm-1")
        assertThat(secretStorage.hasSecret("ai_provider_key_llm-1")).isFalse()
        assertThat(repo.getSlotAssignment(AiFeatureSlot.AI_TUTOR)?.providerId).isNull()
    }

    @Test
    fun `dashboardRepository returns authentic zero stats initially and aggregates recorded sessions`() = runTest {
        val settingsRepo = UserSettingsRepositoryImpl(fakePreferences, database.userSettingsDao(), clock)
        val sessionRepo = LearningSessionRepositoryImpl(
            sessionDao = database.learningSessionDao(),
            dailyStatisticsDao = database.dailyStatisticsDao(),
            learningContentDao = database.learningContentDao(),
            preferencesDataSource = fakePreferences,
            transactionRunner = transactionRunner,
            clockProvider = clock,
        )
        val dashboardRepo = DashboardRepositoryImpl(
            userSettingsRepository = settingsRepo,
            dailyStatisticsDao = database.dailyStatisticsDao(),
            vocabularyDao = database.vocabularyDao(),
            learningContentDao = database.learningContentDao(),
            learningSessionDao = database.learningSessionDao(),
            clockProvider = clock,
        )

        val emptySummary = dashboardRepo.observeDashboardSummary().first()
        assertThat(emptySummary.hasAnyLearningData).isFalse()
        assertThat(emptySummary.todayStudySeconds).isEqualTo(0L)
        assertThat(emptySummary.streakDays).isEqualTo(0)

        // Record a session yesterday and a session today
        val dayMs = 24L * 60L * 60L * 1000L
        sessionRepo.recordSession(
            LearningSession("s-yest", LearningModule.LISTENING, startedAtUtc = clock.currentMillis - dayMs, durationSeconds = 400L, completed = true),
        )
        sessionRepo.recordSession(
            LearningSession("s-today", LearningModule.READING, startedAtUtc = clock.currentMillis, durationSeconds = 600L, completed = true),
        )

        val updatedSummary = dashboardRepo.observeDashboardSummary().first()
        assertThat(updatedSummary.hasAnyLearningData).isTrue()
        assertThat(updatedSummary.todayStudySeconds).isEqualTo(600L)
        assertThat(updatedSummary.progressFraction).isWithin(0.01f).of(0.5f)
        assertThat(updatedSummary.streakDays).isEqualTo(2)
        assertThat(updatedSummary.recentSessions).hasSize(2)
    }

    @Test
    fun `userSettingsRepository updates preferences and mirrors to Room`() = runTest {
        val settingsRepo = UserSettingsRepositoryImpl(fakePreferences, database.userSettingsDao(), clock)
        settingsRepo.updateDailyGoalMinutes(45)
        settingsRepo.updateThemeMode(AppThemeMode.DARK)
        settingsRepo.updateAppLanguage(AppLanguage.EN)

        val current = settingsRepo.getSettingsOnce()
        assertThat(current.dailyGoalMinutes).isEqualTo(45)
        assertThat(current.themeMode).isEqualTo(AppThemeMode.DARK)
        assertThat(current.appLanguage).isEqualTo(AppLanguage.EN)
        assertThat(database.userSettingsDao().getSettings()?.dailyGoalMinutes).isEqualTo(45)
    }
}
