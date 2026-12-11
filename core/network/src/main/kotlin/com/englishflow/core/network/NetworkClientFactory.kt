package com.englishflow.core.network

import com.englishflow.core.network.api.OpenAiCompatibleApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Factory creating Retrofit clients from a shared [OkHttpClient] connection pool
 * while supporting per-provider timeouts and dynamic normalized base URLs.
 */
@Singleton
class NetworkClientFactory @Inject constructor(
    private val baseOkHttpClient: OkHttpClient,
    private val json: Json,
) {
    private val jsonMediaType = "application/json".toMediaType()

    fun createRetrofit(baseUrl: String, timeoutSeconds: Int = 30): Retrofit {
        val safeTimeout = timeoutSeconds.coerceIn(5, 300).toLong()
        val client = baseOkHttpClient.newBuilder()
            .connectTimeout(safeTimeout, TimeUnit.SECONDS)
            .readTimeout(safeTimeout, TimeUnit.SECONDS)
            .writeTimeout(safeTimeout, TimeUnit.SECONDS)
            .build()

        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(client)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
    }

    fun createOpenAiApi(baseUrl: String, timeoutSeconds: Int = 30): OpenAiCompatibleApi =
        createRetrofit(baseUrl, timeoutSeconds).create(OpenAiCompatibleApi::class.java)

    inline fun <reified T> createService(baseUrl: String, timeoutSeconds: Int = 30): T =
        createRetrofit(baseUrl, timeoutSeconds).create(T::class.java)
}
