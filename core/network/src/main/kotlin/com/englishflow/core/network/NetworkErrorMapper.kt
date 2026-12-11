package com.englishflow.core.network

import com.englishflow.core.common.AppError
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.network.dto.OpenAiErrorEnvelopeDto
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

/** Maps low-level network/HTTP/serialization exceptions into typed sanitized [AppError]s. */
@Singleton
class NetworkErrorMapper @Inject constructor(
    private val json: Json,
) {
    fun map(throwable: Throwable, explicitSecrets: Collection<String> = emptyList()): AppError {
        val rawDetail = SecretRedactor.redact(throwable.message ?: throwable.toString(), explicitSecrets)
        return when (throwable) {
            is SocketTimeoutException -> AppError.Timeout(
                technicalDetail = rawDetail,
                causeThrowable = throwable,
            )
            is UnknownHostException -> AppError.Network(
                userMessage = "Unable to resolve host. Please verify the Base URL and network connection.",
                technicalDetail = rawDetail,
                causeThrowable = throwable,
            )
            is IOException -> AppError.Network(
                technicalDetail = rawDetail,
                causeThrowable = throwable,
            )
            is HttpException -> mapHttpException(throwable, explicitSecrets)
            is SerializationException -> AppError.Serialization(
                technicalDetail = rawDetail,
                causeThrowable = throwable,
            )
            else -> AppError.Unknown(
                userMessage = rawDetail.ifBlank { "Unexpected network error." },
                technicalDetail = rawDetail,
                causeThrowable = throwable,
            )
        }
    }

    private fun mapHttpException(
        exception: HttpException,
        explicitSecrets: Collection<String>,
    ): AppError {
        val code = exception.code()
        val rawBody = try {
            exception.response()?.errorBody()?.string().orEmpty()
        } catch (_: Exception) {
            ""
        }
        val parsedMessage = parseOpenAiErrorMessage(rawBody)
        val safeMessage = SecretRedactor.redact(
            parsedMessage ?: "HTTP $code: ${exception.message()}",
            explicitSecrets,
        )
        return when (code) {
            401, 403 -> AppError.Unauthorized(
                userMessage = "Authentication failed (HTTP $code). Please verify your API key.",
                technicalDetail = safeMessage,
                causeThrowable = exception,
            )
            429 -> AppError.RateLimited(
                userMessage = "Rate limit exceeded (HTTP 429). Please retry later.",
                technicalDetail = safeMessage,
                causeThrowable = exception,
            )
            else -> AppError.Http(
                statusCode = code,
                userMessage = safeMessage,
                technicalDetail = SecretRedactor.redact(rawBody.take(500), explicitSecrets),
                causeThrowable = exception,
            )
        }
    }

    private fun parseOpenAiErrorMessage(rawBody: String): String? {
        if (rawBody.isBlank()) return null
        return try {
            json.decodeFromString(OpenAiErrorEnvelopeDto.serializer(), rawBody).error?.message
        } catch (_: Exception) {
            null
        }
    }
}
