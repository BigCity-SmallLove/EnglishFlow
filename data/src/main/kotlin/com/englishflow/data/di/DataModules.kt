package com.englishflow.data.di

import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.DefaultDispatcherProvider
import com.englishflow.core.common.DispatcherProvider
import com.englishflow.data.ai.DefaultAiAssistantPort
import com.englishflow.data.ai.DefaultAiServiceRouter
import com.englishflow.data.ai.OpenAiCompatibleLlmProvider
import com.englishflow.data.ai.OpenAiCompatibleSttProvider
import com.englishflow.data.ai.OpenAiCompatibleTtsProvider
import com.englishflow.data.content.BbcLearningEnglishWebAdapter
import com.englishflow.data.content.DefaultContentProviderRegistry
import com.englishflow.data.content.FreeDictionaryAdapter
import com.englishflow.data.content.LibriVoxAudioAdapter
import com.englishflow.data.content.NewsInLevelsWebAdapter
import com.englishflow.data.content.ProjectGutenbergAdapter
import com.englishflow.data.content.WikimediaContentAdapter
import com.englishflow.data.content.YouTubeOfficialAdapter
import com.englishflow.data.reading.ReadingEngineImpl
import com.englishflow.data.repository.ActiveSessionRepositoryImpl
import com.englishflow.data.repository.AiProviderRepositoryImpl
import com.englishflow.data.repository.AiReadingNoteRepositoryImpl
import com.englishflow.data.repository.AndroidClockProvider
import com.englishflow.data.repository.ContentProviderRepositoryImpl
import com.englishflow.data.repository.DashboardRepositoryImpl
import com.englishflow.data.repository.DictionaryRepositoryImpl
import com.englishflow.data.repository.FavoriteRepositoryImpl
import com.englishflow.data.repository.LearningContentRepositoryImpl
import com.englishflow.data.repository.LearningSessionRepositoryImpl
import com.englishflow.data.repository.StatisticsRepositoryImpl
import com.englishflow.data.repository.UserSettingsRepositoryImpl
import com.englishflow.data.repository.VocabularyRepositoryImpl
import com.englishflow.domain.ai.AiAssistantPort
import com.englishflow.domain.ai.AiServiceRouter
import com.englishflow.domain.ai.LlmProvider
import com.englishflow.domain.ai.SttProvider
import com.englishflow.domain.ai.TtsProvider
import com.englishflow.domain.content.ContentProvider
import com.englishflow.domain.content.ContentProviderRegistry
import com.englishflow.domain.feature.ReadingEngineContract
import com.englishflow.domain.feature.Sm2SpacedRepetitionScheduler
import com.englishflow.domain.feature.SpacedRepetitionScheduler
import com.englishflow.domain.repository.ActiveSessionRepository
import com.englishflow.domain.repository.AiProviderRepository
import com.englishflow.domain.repository.AiReadingNoteRepository
import com.englishflow.domain.repository.ContentProviderRepository
import com.englishflow.domain.repository.DashboardRepository
import com.englishflow.domain.repository.DictionaryRepository
import com.englishflow.domain.repository.FavoriteRepository
import com.englishflow.domain.repository.LearningContentRepository
import com.englishflow.domain.repository.LearningSessionRepository
import com.englishflow.domain.repository.StatisticsRepository
import com.englishflow.domain.repository.UserSettingsRepository
import com.englishflow.domain.repository.VocabularyRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CommonProvidersModule {
    @Provides
    @Singleton
    fun provideDispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider()

    @Provides
    @Singleton
    fun provideClockProvider(impl: AndroidClockProvider): ClockProvider = impl

    @Provides
    @Singleton
    fun provideSpacedRepetitionScheduler(): SpacedRepetitionScheduler = Sm2SpacedRepetitionScheduler()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindingsModule {
    @Binds @Singleton abstract fun bindUserSettingsRepo(impl: UserSettingsRepositoryImpl): UserSettingsRepository
    @Binds @Singleton abstract fun bindAiProviderRepo(impl: AiProviderRepositoryImpl): AiProviderRepository
    @Binds @Singleton abstract fun bindContentProviderRepo(impl: ContentProviderRepositoryImpl): ContentProviderRepository
    @Binds @Singleton abstract fun bindLearningContentRepo(impl: LearningContentRepositoryImpl): LearningContentRepository
    @Binds @Singleton abstract fun bindVocabularyRepo(impl: VocabularyRepositoryImpl): VocabularyRepository
    @Binds @Singleton abstract fun bindLearningSessionRepo(impl: LearningSessionRepositoryImpl): LearningSessionRepository
    @Binds @Singleton abstract fun bindDashboardRepo(impl: DashboardRepositoryImpl): DashboardRepository
    @Binds @Singleton abstract fun bindStatisticsRepo(impl: StatisticsRepositoryImpl): StatisticsRepository
    @Binds @Singleton abstract fun bindFavoriteRepo(impl: FavoriteRepositoryImpl): FavoriteRepository
    @Binds @Singleton abstract fun bindDictionaryRepo(impl: DictionaryRepositoryImpl): DictionaryRepository
    @Binds @Singleton abstract fun bindAiReadingNoteRepo(impl: AiReadingNoteRepositoryImpl): AiReadingNoteRepository
    @Binds @Singleton abstract fun bindActiveSessionRepo(impl: ActiveSessionRepositoryImpl): ActiveSessionRepository
    @Binds @Singleton abstract fun bindReadingEngine(impl: ReadingEngineImpl): ReadingEngineContract
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AiBindingsModule {
    @Binds @Singleton abstract fun bindLlmProvider(impl: OpenAiCompatibleLlmProvider): LlmProvider
    @Binds @Singleton abstract fun bindSttProvider(impl: OpenAiCompatibleSttProvider): SttProvider
    @Binds @Singleton abstract fun bindTtsProvider(impl: OpenAiCompatibleTtsProvider): TtsProvider
    @Binds @Singleton abstract fun bindAiServiceRouter(impl: DefaultAiServiceRouter): AiServiceRouter
    @Binds @Singleton abstract fun bindAiAssistantPort(impl: DefaultAiAssistantPort): AiAssistantPort
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ContentBindingsModule {
    @Binds @Singleton abstract fun bindContentRegistry(impl: DefaultContentProviderRegistry): ContentProviderRegistry

    @Binds @IntoSet abstract fun bindGutenberg(impl: ProjectGutenbergAdapter): ContentProvider
    @Binds @IntoSet abstract fun bindWikimedia(impl: WikimediaContentAdapter): ContentProvider
    @Binds @IntoSet abstract fun bindFreeDictionary(impl: FreeDictionaryAdapter): ContentProvider
    @Binds @IntoSet abstract fun bindLibriVox(impl: LibriVoxAudioAdapter): ContentProvider
    @Binds @IntoSet abstract fun bindBbcWeb(impl: BbcLearningEnglishWebAdapter): ContentProvider
    @Binds @IntoSet abstract fun bindNewsInLevelsWeb(impl: NewsInLevelsWebAdapter): ContentProvider
    @Binds @IntoSet abstract fun bindYouTubeOfficial(impl: YouTubeOfficialAdapter): ContentProvider
}
