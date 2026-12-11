package com.englishflow.core.network

import kotlinx.serialization.json.Json

/** Shared lenient JSON serializer for remote APIs (strictly decoupled from domain models). */
object NetworkJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
        isLenient = true
    }
}
