package com.englishflow.domain

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiModelInfo
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.model.DashboardSummary
import com.englishflow.core.model.LearningModule
import com.englishflow.core.model.LearningSession
import com.englishflow.core.model.VocabularyWord
import com.englishflow.domain.ai.AiServiceRouter
import com.englishflow.domain.feature.Sm2SpacedRepetitionScheduler
import com.englishflow.domain.model.AiChatMessage
import com.englishflow.domain.model.AiConnectionTestResult
import com.englishflow.domain.model.AiProviderSaveRequest
import com.englishflow.domain.model.LlmCompletionResponse
import com.englishflow.domain.repository.AiProviderRepository
import com.englishflow.domain.repository.DashboardRepository
import com.englishflow.domain.repository.LearningSessionRepository
import com.englishflow.domain.usecase.ObserveDashboardSummaryUseCase
import com.englishflow.domain.usecase.RecordLearningSessionUseCase
import com.englishflow.domain.usecase.SaveAiProviderUseCase
import com.englishflow.domain.usecase.TestAiProviderConnectionUseCase
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class DomainUseCasesTest {

    private class FakeAiProviderRepository : AiProviderRepository {
        val savedRequests = mutableListOf<AiProviderSaveRequest>()
        val providers = linkedMapOf<String, AiProviderConfig>()

        override fun observeAllProviders(): Flow<List<AiProviderConfig>> = MutableStateFlow(providers.values.toList())
        override fun observeEnabledProviders(capability: AiCapability): Flow<List<AiProviderConfig>> =
            MutableStateFlow(providers.values.filter { it.isEnabled && it.capability == capability })

        override suspend fun getProviderById(id: String): AiProviderConfig? = providers[id]
        override suspend fun getDefaultProvider(capability: AiCapability): AiProviderConfig? =
            providers.values.firstOrNull { it.isDefault && it.capability == capability }

        override suspend fun saveProvider(request: AiProviderSaveRequest): AppResult<AiProviderConfig> {
            savedRequests.add(request)
            val cfg = AiProviderConfig(
                id = request.id ?: "generated-1",
                providerName = request.providerName,
                baseUrl = request.baseUrl,
                capability = request.capability,
                defaultModelId = request.defaultModelId,
                timeoutSeconds = request.timeoutSeconds,
                maxTokens = request.maxTokens,
                temperature = request.temperature,
                customHeadersJson = request.customHeadersJson,
                customParamsJson = request.customParamsJson,
                isEnabled = request.isEnabled,
                isDefault = request.isDefault,
                supportsModelListing = request.supportsModelListing,
                hasApiKey = !request.apiKeyInput.isNullOrBlank(),
                createdAtUtc = 1000L,
                updatedAtUtc = 1000L,
            )
            providers[cfg.id] = cfg
            return AppResult.Success(cfg)
        }

        override suspend fun deleteProvider(id: String): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun setEnabled(id: String, enabled: Boolean): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun setDefault(id: String): AppResult<Unit> = AppResult.Success(Unit)
        override fun observeSlotAssignments(): Flow<List<AiSlotAssignment>> = MutableStateFlow(emptyList())
        override suspend fun getSlotAssignment(slot: AiFeatureSlot): AiSlotAssignment? = null
        override suspend fun setSlotAssignment(assignment: AiSlotAssignment): AppResult<Unit> = AppResult.Success(Unit)
    }

    private class FakeAiServiceRouter : AiServiceRouter {
        override suspend fun resolveProviderForSlot(slot: AiFeatureSlot, capability: AiCapability) =
            AppResult.Error(AppError.ProviderUnavailable())

        override suspend fun completeForSlot(slot: AiFeatureSlot, messages: List<AiChatMessage>, systemPrompt: String?) =
            AppResult.Error(AppError.ProviderUnavailable())

        override suspend fun testProviderConnection(config: AiProviderConfig): AppResult<AiConnectionTestResult> =
            AppResult.Success(
                AiConnectionTestResult(config.id, config.providerName, true, 42L, 3, true, "OK"),
            )

        override suspend fun fetchModelsForProvider(config: AiProviderConfig): AppResult<List<AiModelInfo>> =
            AppResult.Success(listOf(AiModelInfo("gpt-4o-mini")))
    }

    @Test
    fun `saveAiProviderUseCase validates URL and normalizes valid request`() = runTest {
        val repo = FakeAiProviderRepository()
        val useCase = SaveAiProviderUseCase(repo)

        val invalid = useCase(
            AiProviderSaveRequest(
                providerName = "Remote HTTP",
                baseUrl = "http://api.openai.com/v1",
                capability = AiCapability.LLM,
                defaultModelId = "gpt-4o-mini",
            ),
        )
        assertThat(invalid).isInstanceOf(AppResult.Error::class.java)
        assertThat((invalid as AppResult.Error).error).isInstanceOf(AppError.Validation::class.java)

        val valid = useCase(
            AiProviderSaveRequest(
                providerName = "  Local Ollama  ",
                baseUrl = "http://localhost:11434/v1",
                capability = AiCapability.LLM,
                defaultModelId = " qwen2.5:7b ",
                apiKeyInput = "sk-local-test",
            ),
        )
        assertThat(valid).isInstanceOf(AppResult.Success::class.java)
        assertThat(repo.savedRequests.single().providerName).isEqualTo("Local Ollama")
        assertThat(repo.savedRequests.single().baseUrl).isEqualTo("http://localhost:11434/v1/")
        assertThat(repo.savedRequests.single().defaultModelId).isEqualTo("qwen2.5:7b")
    }

    @Test
    fun `testAiProviderConnectionUseCase delegates to router when provider exists`() = runTest {
        val repo = FakeAiProviderRepository()
        val router = FakeAiServiceRouter()
        val saveUseCase = SaveAiProviderUseCase(repo)
        val saved = (saveUseCase(
            AiProviderSaveRequest(
                id = "p1",
                providerName = "OpenAI",
                baseUrl = "https://api.openai.com/v1",
                capability = AiCapability.LLM,
                defaultModelId = "gpt-4o-mini",
            ),
        ) as AppResult.Success).value

        val testUseCase = TestAiProviderConnectionUseCase(repo, router)
        val missing = testUseCase("missing")
        assertThat((missing as AppResult.Error).error).isInstanceOf(AppError.ProviderUnavailable::class.java)

        val found = testUseCase(saved.id)
        assertThat((found as AppResult.Success).value.reachable).isTrue()
    }

    @Test
    fun `observeDashboardSummaryUseCase emits summary from repository`() = runTest {
        val expected = DashboardSummary(
            todayStudySeconds = 1200L,
            dailyGoalMinutes = 20,
            progressFraction = 1.0f,
            streakDays = 4,
            dueReviewCount = 7,
            recentContents = emptyList(),
            recentSessions = emptyList(),
            totalVocabularyCount = 30,
            hasAnyLearningData = true,
        )
        val repo = object : DashboardRepository {
            override fun observeDashboardSummary(): Flow<DashboardSummary> = MutableStateFlow(expected)
        }
        val summary = ObserveDashboardSummaryUseCase(repo)().first()
        assertThat(summary).isEqualTo(expected)
    }

    @Test
    fun `recordLearningSessionUseCase rejects negative duration`() = runTest {
        val recorded = mutableListOf<LearningSession>()
        val repo = object : LearningSessionRepository {
            override fun observeRecentSessions(limit: Int): Flow<List<LearningSession>> = MutableStateFlow(recorded)
            override suspend fun recordSession(session: LearningSession): AppResult<Unit> {
                recorded.add(session)
                return AppResult.Success(Unit)
            }
        }
        val useCase = RecordLearningSessionUseCase(repo)

        val invalid = useCase(LearningSession("s1", LearningModule.READING, startedAtUtc = 1000L, durationSeconds = -5L))
        assertThat((invalid as AppResult.Error).error).isInstanceOf(AppError.Validation::class.java)

        val valid = useCase(LearningSession("s2", LearningModule.READING, startedAtUtc = 1000L, durationSeconds = 180L))
        assertThat(valid).isInstanceOf(AppResult.Success::class.java)
        assertThat(recorded).hasSize(1)
    }

    @Test
    fun `sm2 scheduler advances intervals on pass and resets on failure`() {
        val scheduler = Sm2SpacedRepetitionScheduler()
        val now = 1_765_440_000_000L
        val word = VocabularyWord(wordId = "w1", word = "eloquent", normalizedWord = "eloquent")

        val (after1, review1) = scheduler.scheduleNextReview(word, rating = 4, nowUtcMillis = now)
        assertThat(after1.repetitions).isEqualTo(1)
        assertThat(after1.intervalDays).isEqualTo(1)
        assertThat(review1.nextIntervalDays).isEqualTo(1)

        val (after2, _) = scheduler.scheduleNextReview(after1, rating = 5, nowUtcMillis = now + 86_400_000L)
        assertThat(after2.repetitions).isEqualTo(2)
        assertThat(after2.intervalDays).isEqualTo(6)

        val (afterFail, _) = scheduler.scheduleNextReview(after2, rating = 1, nowUtcMillis = now + 7 * 86_400_000L)
        assertThat(afterFail.repetitions).isEqualTo(0)
        assertThat(afterFail.intervalDays).isEqualTo(1)
    }
}
