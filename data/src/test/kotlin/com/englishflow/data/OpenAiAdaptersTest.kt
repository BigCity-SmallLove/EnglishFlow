package com.englishflow.data

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.NoOpAppLogger
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.network.NetworkClientFactory
import com.englishflow.core.network.NetworkErrorMapper
import com.englishflow.core.network.NetworkJson
import com.englishflow.core.testing.FakeClockProvider
import com.englishflow.core.testing.FakeSecretStorage
import com.englishflow.data.ai.DefaultAiServiceRouter
import com.englishflow.data.ai.OpenAiCompatibleLlmProvider
import com.englishflow.data.ai.OpenAiCompatibleSttProvider
import com.englishflow.data.ai.OpenAiCompatibleTtsProvider
import com.englishflow.domain.model.AiChatMessage
import com.englishflow.domain.model.AiProviderSaveRequest
import com.englishflow.domain.model.LlmCompletionRequest
import com.englishflow.domain.model.TtsSynthesisRequest
import com.englishflow.domain.repository.AiProviderRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class OpenAiAdaptersTest {

    private lateinit var server: MockWebServer
    private lateinit var secretStorage: FakeSecretStorage
    private lateinit var llmProvider: OpenAiCompatibleLlmProvider
    private lateinit var sttProvider: OpenAiCompatibleSttProvider
    private lateinit var ttsProvider: OpenAiCompatibleTtsProvider

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        secretStorage = FakeSecretStorage()
        val json = NetworkJson.instance
        val factory = NetworkClientFactory(OkHttpClient(), json)
        val errorMapper = NetworkErrorMapper(json)
        val clock = FakeClockProvider()
        llmProvider = OpenAiCompatibleLlmProvider(factory, secretStorage, errorMapper, clock, json, NoOpAppLogger())
        sttProvider = OpenAiCompatibleSttProvider(factory, secretStorage, errorMapper, clock, json)
        ttsProvider = OpenAiCompatibleTtsProvider(factory, secretStorage, errorMapper, clock, json)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun testConfig(supportsModelListing: Boolean = true) = AiProviderConfig(
        id = "p1",
        providerName = "Mock OpenAI",
        baseUrl = server.url("/v1/").toString(),
        capability = AiCapability.LLM,
        defaultModelId = "gpt-4o-mini",
        customHeadersJson = """{"X-Custom-Header":"englishflow"}""",
        customParamsJson = """{"top_p":0.9}""",
        supportsModelListing = supportsModelListing,
        hasApiKey = true,
        createdAtUtc = 1000L,
        updatedAtUtc = 1000L,
    )

    @Test
    fun `llm testConnection sends auth header and parses models`() = runTest {
        secretStorage.saveSecret("ai_provider_key_p1", "sk-mock-secret-key-0001")
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"object":"list","data":[{"id":"gpt-4o-mini"},{"id":"gpt-4.1"}]}"""),
        )

        val result = llmProvider.testConnection(testConfig())
        assertThat(result).isInstanceOf(AppResult.Success::class.java)
        val data = (result as AppResult.Success).value
        assertThat(data.reachable).isTrue()
        assertThat(data.discoveredModelsCount).isEqualTo(2)

        val recorded = server.takeRequest()
        assertThat(recorded.path).isEqualTo("/v1/models")
        assertThat(recorded.getHeader("Authorization")).isEqualTo("Bearer sk-mock-secret-key-0001")
        assertThat(recorded.getHeader("X-Custom-Header")).isEqualTo("englishflow")
    }

    @Test
    fun `llm testConnection falls back to chat completions when models returns 404`() = runTest {
        secretStorage.saveSecret("ai_provider_key_p1", "sk-mock-secret-key-0002")
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"id":"1","model":"custom-model","choices":[{"message":{"role":"assistant","content":"OK"}}]}"""),
        )

        val result = llmProvider.testConnection(testConfig(supportsModelListing = true))
        assertThat(result).isInstanceOf(AppResult.Success::class.java)
        val data = (result as AppResult.Success).value
        assertThat(data.reachable).isTrue()
        assertThat(data.supportsModelListing).isFalse()
    }

    @Test
    fun `llm complete merges custom params and redacts secret on 401 failure`() = runTest {
        val secret = "sk-very-secret-test-9999"
        secretStorage.saveSecret("ai_provider_key_p1", secret)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"model":"gpt-4o-mini","choices":[{"message":{"role":"assistant","content":"Great sentence!"},"finish_reason":"stop"}],"usage":{"prompt_tokens":12,"completion_tokens":4}}"""),
        )

        val success = llmProvider.complete(
            testConfig(),
            LlmCompletionRequest("p1", messages = listOf(AiChatMessage("user", "Check my grammar"))),
        )
        assertThat((success as AppResult.Success).value.content).isEqualTo("Great sentence!")
        val reqBody = server.takeRequest().body.readUtf8()
        assertThat(reqBody).contains(""""top_p":0.9""")

        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":{"message":"Incorrect API key provided: $secret"}}"""),
        )
        val failed = llmProvider.complete(
            testConfig(),
            LlmCompletionRequest("p1", messages = listOf(AiChatMessage("user", "Hello"))),
        )
        val error = (failed as AppResult.Error).error
        assertThat(error).isInstanceOf(AppError.Unauthorized::class.java)
        assertThat(error.userMessage).doesNotContain(secret)
        assertThat(error.technicalDetail).doesNotContain(secret)
    }

    @Test
    fun `tts synthesize returns bytes and maps 404 to UnsupportedFeature`() = runTest {
        secretStorage.saveSecret("ai_provider_key_p1", "sk-tts-test")
        server.enqueue(MockResponse().setResponseCode(200).setBody("FAKE_MP3_BYTES"))

        val ok = ttsProvider.synthesize(testConfig(), TtsSynthesisRequest("p1", "Hello world"))
        assertThat(ok).isInstanceOf(AppResult.Success::class.java)
        assertThat(String((ok as AppResult.Success).value.audioBytes)).isEqualTo("FAKE_MP3_BYTES")

        server.enqueue(MockResponse().setResponseCode(404))
        val unsupported = ttsProvider.synthesize(testConfig(), TtsSynthesisRequest("p1", "Hello"))
        assertThat((unsupported as AppResult.Error).error).isInstanceOf(AppError.UnsupportedFeature::class.java)
    }

    @Test
    fun `aiServiceRouter returns ProviderUnavailable when no enabled provider exists`() = runTest {
        val emptyRepo = object : AiProviderRepository {
            override fun observeAllProviders(): Flow<List<AiProviderConfig>> = MutableStateFlow(emptyList())
            override fun observeEnabledProviders(capability: AiCapability): Flow<List<AiProviderConfig>> = MutableStateFlow(emptyList())
            override suspend fun getProviderById(id: String): AiProviderConfig? = null
            override suspend fun getDefaultProvider(capability: AiCapability): AiProviderConfig? = null
            override suspend fun saveProvider(request: AiProviderSaveRequest) = AppResult.Error(AppError.Unknown())
            override suspend fun deleteProvider(id: String) = AppResult.Success(Unit)
            override suspend fun setEnabled(id: String, enabled: Boolean) = AppResult.Success(Unit)
            override suspend fun setDefault(id: String) = AppResult.Success(Unit)
            override fun observeSlotAssignments(): Flow<List<AiSlotAssignment>> = MutableStateFlow(emptyList())
            override suspend fun getSlotAssignment(slot: AiFeatureSlot): AiSlotAssignment? = null
            override suspend fun setSlotAssignment(assignment: AiSlotAssignment) = AppResult.Success(Unit)
        }
        val router = DefaultAiServiceRouter(emptyRepo, llmProvider, sttProvider, ttsProvider)

        val resolved = router.resolveProviderForSlot(AiFeatureSlot.AI_TUTOR, AiCapability.LLM)
        assertThat((resolved as AppResult.Error).error).isInstanceOf(AppError.ProviderUnavailable::class.java)
    }
}
