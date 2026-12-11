package com.englishflow.core.common

/**
 * Typed domain and infrastructure error hierarchy.
 * All user-facing messages are sanitized so secrets are never exposed.
 */
sealed class AppError(
    open val userMessage: String,
    open val technicalDetail: String? = null,
    open val causeThrowable: Throwable? = null,
) {
    data class Network(
        override val userMessage: String = "Network connection failed. Please check your internet connection.",
        override val technicalDetail: String? = null,
        override val causeThrowable: Throwable? = null,
    ) : AppError(userMessage, technicalDetail, causeThrowable)

    data class Timeout(
        override val userMessage: String = "Request timed out. You can adjust timeout in AI Provider settings.",
        override val technicalDetail: String? = null,
        override val causeThrowable: Throwable? = null,
    ) : AppError(userMessage, technicalDetail, causeThrowable)

    data class Http(
        val statusCode: Int,
        override val userMessage: String,
        override val technicalDetail: String? = null,
        override val causeThrowable: Throwable? = null,
    ) : AppError(userMessage, technicalDetail, causeThrowable)

    data class Unauthorized(
        override val userMessage: String = "Authentication failed. Please verify your API key.",
        override val technicalDetail: String? = null,
        override val causeThrowable: Throwable? = null,
    ) : AppError(userMessage, technicalDetail, causeThrowable)

    data class RateLimited(
        override val userMessage: String = "Rate limit exceeded by the service provider. Please try again later.",
        override val technicalDetail: String? = null,
        override val causeThrowable: Throwable? = null,
    ) : AppError(userMessage, technicalDetail, causeThrowable)

    data class Serialization(
        override val userMessage: String = "Failed to parse response data from the service.",
        override val technicalDetail: String? = null,
        override val causeThrowable: Throwable? = null,
    ) : AppError(userMessage, technicalDetail, causeThrowable)

    data class Database(
        override val userMessage: String = "Local database operation failed.",
        override val technicalDetail: String? = null,
        override val causeThrowable: Throwable? = null,
    ) : AppError(userMessage, technicalDetail, causeThrowable)

    data class Security(
        override val userMessage: String = "Secure key storage operation failed.",
        override val technicalDetail: String? = null,
        override val causeThrowable: Throwable? = null,
    ) : AppError(userMessage, technicalDetail, causeThrowable)

    data class Validation(
        override val userMessage: String,
        override val technicalDetail: String? = null,
    ) : AppError(userMessage, technicalDetail)

    data class UnsupportedFeature(
        override val userMessage: String = "This feature is not supported by the selected provider or is still in development.",
        override val technicalDetail: String? = null,
    ) : AppError(userMessage, technicalDetail)

    data class ProviderUnavailable(
        override val userMessage: String = "No enabled provider is currently configured for this capability.",
        override val technicalDetail: String? = null,
    ) : AppError(userMessage, technicalDetail)

    data class Unknown(
        override val userMessage: String = "An unexpected error occurred.",
        override val technicalDetail: String? = null,
        override val causeThrowable: Throwable? = null,
    ) : AppError(userMessage, technicalDetail, causeThrowable)
}
