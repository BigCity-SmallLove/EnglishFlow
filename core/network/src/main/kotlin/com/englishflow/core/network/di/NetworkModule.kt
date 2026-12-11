package com.englishflow.core.network.di

import com.englishflow.core.common.AppLogger
import com.englishflow.core.network.BuildConfig
import com.englishflow.core.network.NetworkClientFactory
import com.englishflow.core.network.NetworkJson
import com.englishflow.core.network.RedactingHttpLogging
import com.englishflow.core.network.api.FreeDictionaryApi
import com.englishflow.core.network.api.GutenbergOfficialApi
import com.englishflow.core.network.api.GutendexApi
import com.englishflow.core.network.api.LibriVoxApi
import com.englishflow.core.network.api.RawDownloadApi
import com.englishflow.core.network.api.WikimediaApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = NetworkJson.instance

    @Provides
    @Singleton
    fun provideOkHttpClient(logger: AppLogger): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "EnglishFlow-Android/0.1 (Personal English Learning App)")
                    .build()
                chain.proceed(request)
            }
            .addInterceptor(RedactingHttpLogging.createTimingInterceptor(logger, BuildConfig.DEBUG))
            .addInterceptor(RedactingHttpLogging.create(logger, BuildConfig.DEBUG))
            .build()

    @Provides
    @Singleton
    fun provideGutendexApi(factory: NetworkClientFactory): GutendexApi =
        factory.createService("https://gutendex.com/", timeoutSeconds = 15)

    @Provides
    @Singleton
    fun provideGutenbergOfficialApi(factory: NetworkClientFactory): GutenbergOfficialApi =
        factory.createService("https://www.gutenberg.org/", timeoutSeconds = 25)

    @Provides
    @Singleton
    fun provideWikimediaApi(factory: NetworkClientFactory): WikimediaApi =
        factory.createService("https://en.wikipedia.org/", timeoutSeconds = 25)

    @Provides
    @Singleton
    fun provideFreeDictionaryApi(factory: NetworkClientFactory): FreeDictionaryApi =
        factory.createService("https://api.dictionaryapi.dev/", timeoutSeconds = 20)

    @Provides
    @Singleton
    fun provideLibriVoxApi(factory: NetworkClientFactory): LibriVoxApi =
        factory.createService("https://librivox.org/", timeoutSeconds = 25)

    @Provides
    @Singleton
    fun provideRawDownloadApi(factory: NetworkClientFactory): RawDownloadApi =
        factory.createService("https://www.gutenberg.org/", timeoutSeconds = 45)
}
