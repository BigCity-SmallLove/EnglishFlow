package com.englishflow.domain.usecase

import com.englishflow.core.model.DashboardSummary
import com.englishflow.domain.repository.DashboardRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Observes the live local Dashboard summary sourced exclusively from Room/DataStore. */
class ObserveDashboardSummaryUseCase @Inject constructor(
    private val dashboardRepository: DashboardRepository,
) {
    operator fun invoke(): Flow<DashboardSummary> = dashboardRepository.observeDashboardSummary()
}
