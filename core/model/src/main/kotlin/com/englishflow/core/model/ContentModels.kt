package com.englishflow.core.model

import kotlinx.serialization.Serializable

/**
 * Unified learning content representation returned by all ContentProvider adapters
 * and persisted in the local Room database.
 */
@Serializable
data class UnifiedContentItem(
    val contentId: String,
    val providerId: String,
    val title: String,
    val description: String,
    val language: String,
    val level: CefrLevel,
    val contentType: ContentType,
    val sourceUrl: String,
    val thumbnailUrl: String? = null,
    val publishedAt: Long? = null,
    val license: String,
    val attribution: String,
    val author: String? = null,
    val duration: Long? = null,
    val availableFeatures: Set<ContentFeature> = emptySet(),
    val externalId: String = "",
    val bodyUrl: String? = null,
    val localBodyPath: String? = null,
    val cacheStatus: ContentCacheStatus = ContentCacheStatus.METADATA_ONLY,
    val isLevelAiEstimated: Boolean = false,
    val updatedAtUtc: Long = 0L,
    val isFavorite: Boolean = false,
)

/**
 * Metadata and configuration status for an online content source adapter.
 * Kept strictly decoupled from UI components.
 */
@Serializable
data class ContentProviderConfig(
    val providerId: String,
    val displayName: String,
    val providerType: ContentType,
    val baseUrl: String,
    val supportedTypes: Set<ContentType>,
    val licenseNote: String,
    val accessPolicy: String,
    val requiresWebFallback: Boolean,
    val isEnabled: Boolean,
    val statusNote: String,
    val lastSyncedAtUtc: Long? = null,
)
