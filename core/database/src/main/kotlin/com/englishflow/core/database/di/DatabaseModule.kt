package com.englishflow.core.database.di

import android.content.Context
import androidx.room.Room
import com.englishflow.core.database.DatabaseMigrations
import com.englishflow.core.database.DatabaseTransactionRunner
import com.englishflow.core.database.EnglishFlowDatabase
import com.englishflow.core.database.RoomTransactionRunner
import com.englishflow.core.database.dao.ActiveLearningSessionDao
import com.englishflow.core.database.dao.AiProviderDao
import com.englishflow.core.database.dao.AiReadingNoteDao
import com.englishflow.core.database.dao.ContentProviderDao
import com.englishflow.core.database.dao.DailyStatisticsDao
import com.englishflow.core.database.dao.DictionaryCacheDao
import com.englishflow.core.database.dao.ErrorRecordDao
import com.englishflow.core.database.dao.FavoriteDao
import com.englishflow.core.database.dao.LearningContentDao
import com.englishflow.core.database.dao.LearningSessionDao
import com.englishflow.core.database.dao.ListeningProgressDao
import com.englishflow.core.database.dao.ReadingProgressDao
import com.englishflow.core.database.dao.SpeakingRecordDao
import com.englishflow.core.database.dao.SubtitleDao
import com.englishflow.core.database.dao.UserSettingsDao
import com.englishflow.core.database.dao.VocabularyDao
import com.englishflow.core.database.dao.VocabularyReviewDao
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideEnglishFlowDatabase(
        @ApplicationContext context: Context,
    ): EnglishFlowDatabase =
        Room.databaseBuilder(
            context,
            EnglishFlowDatabase::class.java,
            "englishflow.db",
        )
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .build()

    @Provides fun provideUserSettingsDao(db: EnglishFlowDatabase): UserSettingsDao = db.userSettingsDao()
    @Provides fun provideAiProviderDao(db: EnglishFlowDatabase): AiProviderDao = db.aiProviderDao()
    @Provides fun provideContentProviderDao(db: EnglishFlowDatabase): ContentProviderDao = db.contentProviderDao()
    @Provides fun provideLearningContentDao(db: EnglishFlowDatabase): LearningContentDao = db.learningContentDao()
    @Provides fun provideSubtitleDao(db: EnglishFlowDatabase): SubtitleDao = db.subtitleDao()
    @Provides fun provideVocabularyDao(db: EnglishFlowDatabase): VocabularyDao = db.vocabularyDao()
    @Provides fun provideVocabularyReviewDao(db: EnglishFlowDatabase): VocabularyReviewDao = db.vocabularyReviewDao()
    @Provides fun provideReadingProgressDao(db: EnglishFlowDatabase): ReadingProgressDao = db.readingProgressDao()
    @Provides fun provideListeningProgressDao(db: EnglishFlowDatabase): ListeningProgressDao = db.listeningProgressDao()
    @Provides fun provideSpeakingRecordDao(db: EnglishFlowDatabase): SpeakingRecordDao = db.speakingRecordDao()
    @Provides fun provideLearningSessionDao(db: EnglishFlowDatabase): LearningSessionDao = db.learningSessionDao()
    @Provides fun provideErrorRecordDao(db: EnglishFlowDatabase): ErrorRecordDao = db.errorRecordDao()
    @Provides fun provideDailyStatisticsDao(db: EnglishFlowDatabase): DailyStatisticsDao = db.dailyStatisticsDao()
    @Provides fun provideFavoriteDao(db: EnglishFlowDatabase): FavoriteDao = db.favoriteDao()
    @Provides fun provideDictionaryCacheDao(db: EnglishFlowDatabase): DictionaryCacheDao = db.dictionaryCacheDao()
    @Provides fun provideAiReadingNoteDao(db: EnglishFlowDatabase): AiReadingNoteDao = db.aiReadingNoteDao()
    @Provides fun provideActiveLearningSessionDao(db: EnglishFlowDatabase): ActiveLearningSessionDao = db.activeLearningSessionDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseBindingsModule {
    @Binds
    @Singleton
    abstract fun bindTransactionRunner(impl: RoomTransactionRunner): DatabaseTransactionRunner
}
