package com.englishflow.domain.usecase

import com.englishflow.core.common.AppResult
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.domain.repository.ContentProviderRepository
import com.englishflow.domain.repository.LearningContentRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveContentProvidersUseCase @Inject constructor(
    private val repository: ContentProviderRepository,
) {
    operator fun invoke(type: ContentType? = null): Flow<List<ContentProviderConfig>> =
        if (type == null) repository.observeAllProviders() else repository.observeProvidersByType(type)
}

class ToggleContentProviderUseCase @Inject constructor(
    private val repository: ContentProviderRepository,
) {
    suspend operator fun invoke(providerId: String, enabled: Boolean): AppResult<Unit> =
        repository.setProviderEnabled(providerId, enabled)
}

class ObserveModuleContentsUseCase @Inject constructor(
    private val repository: LearningContentRepository,
) {
    operator fun invoke(type: ContentType, level: CefrLevel? = null): Flow<List<UnifiedContentItem>> =
        repository.observeContentsByType(type, level)
}
