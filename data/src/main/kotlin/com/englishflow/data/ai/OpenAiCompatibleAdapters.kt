package com.englishflow.data.ai

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppLogger
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.AiModelInfo
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.network.NetworkClientFactory
import com.englishflow.core.network.NetworkErrorMapper
import com.englishflow.core.network.dto.OpenAiChatCompletionRequestDto
import com.englishflow.core.network.dto.OpenAiChatMessageDto
import com.englishflow.core.network.dto.OpenAiSpeechRequestDto
import com.englishflow.core.security.SecretStorage
import com.englishflow.data.mapper.toDomain
import com.englishflow.domain.ai.LlmProvider
import com.englishflow.domain.ai.SttProvider
import com.englishflow.domain.ai.TtsProvider
import com.englishflow.domain.model.AiConnectionTestResult
import com.englishflow.domain.model.LlmCompletionRequest
import com.englishflow.domain.model.LlmCompletionResponse
import com.englishflow.domain.model.SttTranscriptionRequest
import com.englishflow.domain.model.SttTranscriptionResponse
import com.englishflow.domain.model.TtsSynthesisRequest
import com.englishflow.domain.model.TtsSynthesisResponse
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

internal object OpenAiRequestSupport {
    fun secretKeyId(providerId: String): String = "ai_provider_key_$providerId"

    suspend fun resolveHeaders(
        config: AiProviderConfig,
        secretStorage: SecretStorage,
        json: Json,
    ): AppResult<Pair<Map<String, String>, String?>> {
        val secretResult = secretStorage.getSecret(secretKeyId(config.id))
        val apiKey = when (secretResult) {
            is AppResult.Success -> secretResult.value
            is AppResult.Error -> return secretResult
        }
        val customHeaders = parseStringObject(config.customHeadersJson, json, "custom headers")
        val headers = when (customHeaders) {
            is AppResult.Success -> customHeaders.value.toMutableMap()
            is AppResult.Error -> return customHeaders
        }
        if (!apiKey.isNullOrBlank()) {
            headers["Authorization"] = "Bearer $apiKey"
        }
        return AppResult.Success(headers to apiKey)
    }

    fun buildChatPayload(
        config: AiProviderConfig,
        request: LlmCompletionRequest,
        json: Json,
    ): AppResult<JsonObject> {
        val effectiveModel = request.modelId?.takeIf { it.isNotBlank() } ?: config.defaultModelId
        if (effectiveModel.isBlank()) {
            return AppResult.Error(AppError.Validation("Model ID cannot be empty."))
        }
        val systemPrompt = request.systemPrompt
        val dtoMessages = buildList {
            if (!systemPrompt.isNullOrBlank()) {
                add(OpenAiChatMessageDto(role = "system", content = systemPrompt))
            }
            request.messages.forEach { msg ->
                add(OpenAiChatMessageDto(role = msg.role, content = msg.content))
            }
        }
        val dto = OpenAiChatCompletionRequestDto(
            model = effectiveModel,
            messages = dtoMessages,
            temperature = request.temperature ?: config.temperature,
            maxTokens = request.maxTokens ?: config.maxTokens,
            stream = false,
        )
        val baseObject = json.encodeToJsonElement(dto).jsonObject
        val configExtra = parseJsonObject(config.customParamsJson, json, "custom parameters")
        val configExtraObj = when (configExtra) {
            is AppResult.Success -> configExtra.value
            is AppResult.Error -> return configExtra
        }
        val requestExtra = parseJsonObject(request.extraParamsJson ?: "{}", json, "request parameters")
        val requestExtraObj = when (requestExtra) {
            is AppResult.Success -> requestExtra.value
            is AppResult.Error -> return requestExtra
        }
        val merged = buildJsonObject {
            baseObject.forEach { (k, v) -> put(k, v) }
            configExtraObj.forEach { (k, v) ->
                if (k != "messages" && k != "stream") put(k, v)
            }
            requestExtraObj.forEach { (k, v) ->
                if (k != "messages" && k != "stream") put(k, v)
            }
        }
        return AppResult.Success(merged)
    }

    private fun parseJsonObject(raw: String, json: Json, label: String): AppResult<JsonObject> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == "{}") return AppResult.Success(JsonObject(emptyMap()))
        return try {
            val element = json.parseToJsonElement(trimmed)
            AppResult.Success(element.jsonObject)
        } catch (e: Exception) {
            AppResult.Error(AppError.Validation("Invalid JSON for $label.", e.message))
        }
    }

    private fun parseStringObject(raw: String, json: Json, label: String): AppResult<Map<String, String>> {
        val objResult = parseJsonObject(raw, json, label)
        return when (objResult) {
            is AppResult.Error -> objResult
            is AppResult.Success -> {
                val map = linkedMapOf<String, String>()
                objResult.value.forEach { (key, value) ->
                    val strValue = (value as? JsonPrimitive)?.content ?: value.toString()
                    map[key] = strValue
                }
                AppResult.Success(map)
            }
        }
    }
}

@Singleton
class OpenAiCompatibleLlmProvider @Inject constructor(
    private val clientFactory: NetworkClientFactory,
    private val secretStorage: SecretStorage,
    private val errorMapper: NetworkErrorMapper,
    private val clockProvider: ClockProvider,
    private val json: Json,
    private val logger: AppLogger,
) : LlmProvider {

    override suspend fun testConnection(config: AiProviderConfig): AppResult<AiConnectionTestResult> {
        val startMs = clockProvider.nowUtcMillis()
        val (headers, apiKey) = when (val res = OpenAiRequestSupport.resolveHeaders(config, secretStorage, json)) {
            is AppResult.Success -> res.value
            is AppResult.Error -> return res
        }
        val explicitSecrets = listOfNotNull(apiKey)
        val api = clientFactory.createOpenAiApi(config.baseUrl, config.timeoutSeconds)

        return try {
            if (config.supportsModelListing) {
                try {
                    val models = api.listModels(headers)
                    val latency = (clockProvider.nowUtcMillis() - startMs).coerceAtLeast(0L)
                    logger.i(TAG, "Connection test succeeded via /models for provider=${config.providerName}")
                    return AppResult.Success(
                        AiConnectionTestResult(
                            providerId = config.id,
                            providerName = config.providerName,
                            reachable = true,
                            latencyMs = latency,
                            discoveredModelsCount = models.data.size,
                            supportsModelListing = true,
                            statusMessage = "Connected (${models.data.size} models discovered).",
                        ),
                    )
                } catch (http: HttpException) {
                    if (http.code() != 404 && http.code() != 405) throw http
                }
            }

            // Fallback probe for gateways without /models
            val pingRequest = LlmCompletionRequest(
                providerId = config.id,
                modelId = config.defaultModelId,
                messages = listOf(com.englishflow.domain.model.AiChatMessage(role = "user", content = "Reply with OK.")),
                maxTokens = 4,
                temperature = 0.0,
            )
            val payload = when (val body = OpenAiRequestSupport.buildChatPayload(config, pingRequest, json)) {
                is AppResult.Success -> body.value
                is AppResult.Error -> return body
            }
            api.createChatCompletion(headers, payload)
            val latency = (clockProvider.nowUtcMillis() - startMs).coerceAtLeast(0L)
            logger.i(TAG, "Connection test succeeded via /chat/completions for provider=${config.providerName}")
            AppResult.Success(
                AiConnectionTestResult(
                    providerId = config.id,
                    providerName = config.providerName,
                    reachable = true,
                    latencyMs = latency,
                    discoveredModelsCount = 0,
                    supportsModelListing = false,
                    statusMessage = "Connected via chat completions endpoint.",
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val mapped = errorMapper.map(t, explicitSecrets)
            logger.w(TAG, SecretRedactor.redact("Connection test failed for ${config.providerName}: ${mapped.userMessage}", explicitSecrets))
            AppResult.Error(mapped)
        }
    }

    override suspend fun listModels(config: AiProviderConfig): AppResult<List<AiModelInfo>> {
        if (!config.supportsModelListing) {
            return AppResult.Error(AppError.UnsupportedFeature("Model listing is disabled for this provider."))
        }
        val (headers, apiKey) = when (val res = OpenAiRequestSupport.resolveHeaders(config, secretStorage, json)) {
            is AppResult.Success -> res.value
            is AppResult.Error -> return res
        }
        val explicitSecrets = listOfNotNull(apiKey)
        val api = clientFactory.createOpenAiApi(config.baseUrl, config.timeoutSeconds)
        return try {
            val response = api.listModels(headers)
            AppResult.Success(response.data.map { it.toDomain() })
        } catch (ce: CancellationException) {
            throw ce
        } catch (http: HttpException) {
            if (http.code() == 404 || http.code() == 405) {
                AppResult.Error(AppError.UnsupportedFeature("Provider does not expose /models; enter Model ID manually."))
            } else {
                AppResult.Error(errorMapper.map(http, explicitSecrets))
            }
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t, explicitSecrets))
        }
    }

    override suspend fun complete(
        config: AiProviderConfig,
        request: LlmCompletionRequest,
    ): AppResult<LlmCompletionResponse> {
        if (!config.isEnabled) {
            return AppResult.Error(AppError.ProviderUnavailable("Provider '${config.providerName}' is currently disabled."))
        }
        val (headers, apiKey) = when (val res = OpenAiRequestSupport.resolveHeaders(config, secretStorage, json)) {
            is AppResult.Success -> res.value
            is AppResult.Error -> return res
        }
        val explicitSecrets = listOfNotNull(apiKey)
        val payload = when (val body = OpenAiRequestSupport.buildChatPayload(config, request, json)) {
            is AppResult.Success -> body.value
            is AppResult.Error -> return body
        }
        val api = clientFactory.createOpenAiApi(config.baseUrl, config.timeoutSeconds)
        return try {
            val response = api.createChatCompletion(headers, payload)
            val firstChoice = response.choices.firstOrNull()
            val text = firstChoice?.message?.content?.trim().orEmpty()
            if (text.isEmpty()) {
                return AppResult.Error(AppError.Serialization("Provider returned an empty completion response."))
            }
            AppResult.Success(
                LlmCompletionResponse(
                    providerId = config.id,
                    modelId = response.model ?: request.modelId ?: config.defaultModelId,
                    content = text,
                    promptTokens = response.usage?.promptTokens,
                    completionTokens = response.usage?.completionTokens,
                    finishReason = firstChoice?.finishReason,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t, explicitSecrets))
        }
    }

    private companion object {
        const val TAG = "OpenAiLlmProvider"
    }
}

@Singleton
class OpenAiCompatibleSttProvider @Inject constructor(
    private val clientFactory: NetworkClientFactory,
    private val secretStorage: SecretStorage,
    private val errorMapper: NetworkErrorMapper,
    private val clockProvider: ClockProvider,
    private val json: Json,
) : SttProvider {

    override suspend fun testConnection(config: AiProviderConfig): AppResult<AiConnectionTestResult> {
        val startMs = clockProvider.nowUtcMillis()
        val (headers, apiKey) = when (val res = OpenAiRequestSupport.resolveHeaders(config, secretStorage, json)) {
            is AppResult.Success -> res.value
            is AppResult.Error -> return res
        }
        val explicitSecrets = listOfNotNull(apiKey)
        if (!config.supportsModelListing) {
            return AppResult.Error(AppError.UnsupportedFeature("STT endpoint test requires model listing or an audio sample in Phase 2."))
        }
        val api = clientFactory.createOpenAiApi(config.baseUrl, config.timeoutSeconds)
        return try {
            val models = api.listModels(headers)
            val latency = (clockProvider.nowUtcMillis() - startMs).coerceAtLeast(0L)
            AppResult.Success(
                AiConnectionTestResult(
                    providerId = config.id,
                    providerName = config.providerName,
                    reachable = true,
                    latencyMs = latency,
                    discoveredModelsCount = models.data.size,
                    supportsModelListing = true,
                    statusMessage = "STT provider reachable (${models.data.size} models listed).",
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t, explicitSecrets))
        }
    }

    override suspend fun transcribe(
        config: AiProviderConfig,
        request: SttTranscriptionRequest,
    ): AppResult<SttTranscriptionResponse> {
        if (!config.isEnabled) {
            return AppResult.Error(AppError.ProviderUnavailable("STT provider '${config.providerName}' is disabled."))
        }
        val file = File(request.audioFilePath)
        if (!file.exists()) {
            return AppResult.Error(AppError.Validation("Audio file does not exist."))
        }
        val (headers, apiKey) = when (val res = OpenAiRequestSupport.resolveHeaders(config, secretStorage, json)) {
            is AppResult.Success -> res.value
            is AppResult.Error -> return res
        }
        val explicitSecrets = listOfNotNull(apiKey)
        val api = clientFactory.createOpenAiApi(config.baseUrl, config.timeoutSeconds)
        return try {
            val fileBody = file.asRequestBody("audio/mpeg".toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData("file", file.name, fileBody)
            val modelBody = config.defaultModelId.toRequestBody("text/plain".toMediaTypeOrNull())
            val langBody = request.language.toRequestBody("text/plain".toMediaTypeOrNull())
            val promptBody = request.prompt?.toRequestBody("text/plain".toMediaTypeOrNull())
            val response = api.createTranscription(headers, part, modelBody, langBody, promptBody)
            AppResult.Success(
                SttTranscriptionResponse(
                    providerId = config.id,
                    modelId = config.defaultModelId,
                    text = response.text,
                    language = response.language,
                    durationSeconds = response.duration,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (http: HttpException) {
            if (http.code() == 404 || http.code() == 405 || http.code() == 501) {
                AppResult.Error(AppError.UnsupportedFeature("Provider does not support /audio/transcriptions."))
            } else {
                AppResult.Error(errorMapper.map(http, explicitSecrets))
            }
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t, explicitSecrets))
        }
    }
}

@Singleton
class OpenAiCompatibleTtsProvider @Inject constructor(
    private val clientFactory: NetworkClientFactory,
    private val secretStorage: SecretStorage,
    private val errorMapper: NetworkErrorMapper,
    private val clockProvider: ClockProvider,
    private val json: Json,
) : TtsProvider {

    override suspend fun testConnection(config: AiProviderConfig): AppResult<AiConnectionTestResult> {
        val startMs = clockProvider.nowUtcMillis()
        val (headers, apiKey) = when (val res = OpenAiRequestSupport.resolveHeaders(config, secretStorage, json)) {
            is AppResult.Success -> res.value
            is AppResult.Error -> return res
        }
        val explicitSecrets = listOfNotNull(apiKey)
        if (!config.supportsModelListing) {
            return AppResult.Error(AppError.UnsupportedFeature("TTS endpoint test requires model listing or speech synthesis probe."))
        }
        val api = clientFactory.createOpenAiApi(config.baseUrl, config.timeoutSeconds)
        return try {
            val models = api.listModels(headers)
            val latency = (clockProvider.nowUtcMillis() - startMs).coerceAtLeast(0L)
            AppResult.Success(
                AiConnectionTestResult(
                    providerId = config.id,
                    providerName = config.providerName,
                    reachable = true,
                    latencyMs = latency,
                    discoveredModelsCount = models.data.size,
                    supportsModelListing = true,
                    statusMessage = "TTS provider reachable (${models.data.size} models listed).",
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t, explicitSecrets))
        }
    }

    override suspend fun synthesize(
        config: AiProviderConfig,
        request: TtsSynthesisRequest,
    ): AppResult<TtsSynthesisResponse> {
        if (!config.isEnabled) {
            return AppResult.Error(AppError.ProviderUnavailable("TTS provider '${config.providerName}' is disabled."))
        }
        val (headers, apiKey) = when (val res = OpenAiRequestSupport.resolveHeaders(config, secretStorage, json)) {
            is AppResult.Success -> res.value
            is AppResult.Error -> return res
        }
        val explicitSecrets = listOfNotNull(apiKey)
        val api = clientFactory.createOpenAiApi(config.baseUrl, config.timeoutSeconds)
        return try {
            val body = api.createSpeech(
                headers,
                OpenAiSpeechRequestDto(
                    model = config.defaultModelId,
                    input = request.text,
                    voice = request.voice,
                    speed = request.speed,
                ),
            )
            val bytes = body.bytes()
            AppResult.Success(
                TtsSynthesisResponse(
                    providerId = config.id,
                    modelId = config.defaultModelId,
                    audioBytes = bytes,
                    mimeType = body.contentType()?.toString() ?: "audio/mpeg",
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (http: HttpException) {
            if (http.code() == 404 || http.code() == 405 || http.code() == 501) {
                AppResult.Error(AppError.UnsupportedFeature("Provider does not support /audio/speech."))
            } else {
                AppResult.Error(errorMapper.map(http, explicitSecrets))
            }
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t, explicitSecrets))
        }
    }
}
