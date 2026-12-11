package com.englishflow.app.logging

import com.englishflow.core.common.AppLogger
import com.englishflow.core.common.RedactingAppLogger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import timber.log.Timber
import javax.inject.Singleton

/** Timber-backed AppLogger wrapped by [RedactingAppLogger] so secrets are always masked. */
class TimberAppLogger : AppLogger {
    override fun d(tag: String, message: String) {
        Timber.tag(tag).d(message)
    }

    override fun i(tag: String, message: String) {
        Timber.tag(tag).i(message)
    }

    override fun w(tag: String, message: String, throwable: Throwable?) {
        if (throwable != null) Timber.tag(tag).w(throwable, message) else Timber.tag(tag).w(message)
    }

    override fun e(tag: String, message: String, throwable: Throwable?) {
        if (throwable != null) Timber.tag(tag).e(throwable, message) else Timber.tag(tag).e(message)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AppLoggingModule {
    @Provides
    @Singleton
    fun provideAppLogger(): AppLogger = RedactingAppLogger(TimberAppLogger())
}
