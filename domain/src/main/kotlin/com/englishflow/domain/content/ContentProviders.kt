package com.englishflow.domain.content

import com.englishflow.core.common.AppResult
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.domain.model.ContentPage
import com.englishflow.domain.model.ContentQuery
import com.englishflow.domain.model.ProviderAvailability

/** Unified online learning content provider interface implemented by each source adapter. */
interface ContentProvider {
    val descriptor: ContentProviderConfig
    fun availability(): ProviderAvailability
    suspend fun fetchContents(query: ContentQuery): AppResult<ContentPage>
    suspend fun lookupDictionary(word: String): AppResult<List<UnifiedContentItem>>
}

/** Registry managing all registered ContentProvider adapters independently of UI. */
interface ContentProviderRegistry {
    fun getAllProviders(): List<ContentProvider>
    fun getProvider(providerId: String): ContentProvider?
    fun getProvidersForType(type: ContentType): List<ContentProvider>
}
