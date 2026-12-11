package com.englishflow.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.englishflow.core.common.AppLogger
import com.englishflow.domain.repository.ContentProviderRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Background periodic maintenance worker keeping registered content provider
 * metadata synced without interfering with user learning records.
 */
@HiltWorker
class DailyStatsMaintenanceWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val contentProviderRepository: ContentProviderRepository,
    private val logger: AppLogger,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        logger.d(TAG, "Running scheduled provider metadata maintenance")
        contentProviderRepository.syncRegisteredProviders()
        return Result.success()
    }

    private companion object {
        const val TAG = "DailyStatsWorker"
    }
}

@Singleton
class WorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun schedulePeriodicMaintenance() {
        val request = PeriodicWorkRequestBuilder<DailyStatsMaintenanceWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    private companion object {
        const val UNIQUE_WORK_NAME = "englishflow_daily_maintenance"
    }
}
