package com.englishflow.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.englishflow.core.common.DispatcherProvider
import com.englishflow.data.worker.WorkScheduler
import com.englishflow.domain.repository.ContentProviderRepository
import com.englishflow.domain.session.LearningSessionTracker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class EnglishFlowApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var contentProviderRepository: ContentProviderRepository
    @Inject lateinit var learningSessionTracker: LearningSessionTracker
    @Inject lateinit var workScheduler: WorkScheduler
    @Inject lateinit var dispatchers: DispatcherProvider

    private val appScope by lazy { CoroutineScope(SupervisorJob() + dispatchers.io) }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .build()

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        appScope.launch {
            learningSessionTracker.recoverStaleCheckpoint()
            contentProviderRepository.syncRegisteredProviders()
        }
        workScheduler.schedulePeriodicMaintenance()
    }
}
