package com.englishflow.core.common

import java.net.URI

/**
 * Validates and normalizes AI and content provider base URLs.
 * Allows HTTPS everywhere and HTTP strictly for local loopback self-hosted services.
 */
object BaseUrlValidator {
    private val localHosts = setOf("localhost", "127.0.0.1", "::1", "10.0.2.2")

    fun validateAndNormalize(rawUrl: String): AppResult<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Error(AppError.Validation("Base URL cannot be empty."))
        }
        val uri = try {
            URI(trimmed)
        } catch (e: Exception) {
            return AppResult.Error(AppError.Validation("Invalid URL format.", e.message))
        }
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        if (scheme == null || host.isNullOrBlank()) {
            return AppResult.Error(AppError.Validation("Base URL must include scheme and host (e.g. https://api.example.com/v1/)."))
        }
        val isAllowedScheme = when (scheme) {
            "https" -> true
            "http" -> host in localHosts
            else -> false
        }
        if (!isAllowedScheme) {
            return AppResult.Error(
                AppError.Validation("Only HTTPS URLs (or HTTP for local loopback hosts like localhost / 10.0.2.2) are permitted."),
            )
        }
        val normalized = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        return AppResult.Success(normalized)
    }
}
