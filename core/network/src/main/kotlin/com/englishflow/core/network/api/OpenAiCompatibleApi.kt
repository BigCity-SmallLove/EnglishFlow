package com.englishflow.core.network.api

import com.englishflow.core.network.dto.OpenAiChatCompletionResponseDto
import com.englishflow.core.network.dto.OpenAiModelsResponseDto
import com.englishflow.core.network.dto.OpenAiSpeechRequestDto
import com.englishflow.core.network.dto.OpenAiTranscriptionResponseDto
import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

/** Retrofit interface for OpenAI-compatible LLM, STT, and TTS endpoints. */
interface OpenAiCompatibleApi {
    @GET("models")
    suspend fun listModels(
        @HeaderMap headers: Map<String, String>,
    ): OpenAiModelsResponseDto

    @POST("chat/completions")
    suspend fun createChatCompletion(
        @HeaderMap headers: Map<String, String>,
        @Body request: JsonObject,
    ): OpenAiChatCompletionResponseDto

    @Multipart
    @POST("audio/transcriptions")
    suspend fun createTranscription(
        @HeaderMap headers: Map<String, String>,
        @Part file: MultipartBody.Part,
        @Part("model") model: RequestBody,
        @Part("language") language: RequestBody? = null,
        @Part("prompt") prompt: RequestBody? = null,
    ): OpenAiTranscriptionResponseDto

    @POST("audio/speech")
    suspend fun createSpeech(
        @HeaderMap headers: Map<String, String>,
        @Body request: OpenAiSpeechRequestDto,
    ): ResponseBody
}
