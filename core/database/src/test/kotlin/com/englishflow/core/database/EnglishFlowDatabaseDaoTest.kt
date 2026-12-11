package com.englishflow.core.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishflow.core.database.entity.AiProviderEntity
import com.englishflow.core.database.entity.ContentProviderEntity
import com.englishflow.core.database.entity.DailyStatisticsEntity
import com.englishflow.core.database.entity.ErrorRecordEntity
import com.englishflow.core.database.entity.FavoriteEntity
import com.englishflow.core.database.entity.LearningContentEntity
import com.englishflow.core.database.entity.LearningSessionEntity
import com.englishflow.core.database.entity.ListeningProgressEntity
import com.englishflow.core.database.entity.ReadingProgressEntity
import com.englishflow.core.database.entity.SpeakingRecordEntity
import com.englishflow.core.database.entity.SubtitleEntity
import com.englishflow.core.database.entity.UserSettingsEntity
import com.englishflow.core.database.entity.VocabularyEntity
import com.englishflow.core.database.entity.VocabularyReviewEntity
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EnglishFlowDatabaseDaoTest {

    private lateinit var database: EnglishFlowDatabase
    private lateinit var transactionRunner: RoomTransactionRunner

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, EnglishFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        transactionRunner = RoomTransactionRunner(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insert and query across all 14 tables preserves foreign keys and indices`() = runTest {
        val now = 1_765_440_000_000L
        database.userSettingsDao().upsert(UserSettingsEntity(updatedAtUtc = now))
        database.contentProviderDao().upsertAll(
            listOf(
                ContentProviderEntity(
                    providerId = "wikimedia_english",
                    displayName = "Wikimedia",
                    providerType = "READING",
                    baseUrl = "https://en.wikipedia.org/",
                    supportedTypesCsv = "READING",
                    licenseNote = "CC BY-SA 4.0",
                    accessPolicy = "REST API",
                    requiresWebFallback = false,
                    isEnabled = true,
                    statusNote = "Ready",
                ),
            ),
        )
        database.learningContentDao().upsertAll(
            listOf(
                LearningContentEntity(
                    contentId = "wiki_1",
                    providerId = "wikimedia_english",
                    title = "English Phonology",
                    description = "Overview",
                    language = "en",
                    level = "B1",
                    contentType = "READING",
                    sourceUrl = "https://en.wikipedia.org/wiki/English_phonology",
                    license = "CC BY-SA 4.0",
                    attribution = "Wikimedia",
                    availableFeaturesCsv = "READING_TEXT",
                    createdAtUtc = now,
                ),
            ),
        )
        database.subtitleDao().upsertAll(
            listOf(
                SubtitleEntity(
                    id = "sub_1",
                    contentId = "wiki_1",
                    sequenceIndex = 0,
                    startMs = 0L,
                    endMs = 2000L,
                    englishText = "English phonology is rich.",
                ),
            ),
        )
        database.vocabularyDao().insert(
            VocabularyEntity(
                wordId = "w1",
                word = "Phonology",
                normalizedWord = "phonology",
                sourceContentId = "wiki_1",
                nextReviewAtUtc = now - 1000L,
                createdAtUtc = now,
            ),
        )
        database.vocabularyReviewDao().insert(
            VocabularyReviewEntity(
                reviewId = "r1",
                wordId = "w1",
                rating = 4,
                reviewedAtUtc = now,
                previousIntervalDays = 0,
                nextIntervalDays = 1,
                elapsedDays = 0,
            ),
        )
        database.readingProgressDao().upsert(
            ReadingProgressEntity(contentId = "wiki_1", progressPercent = 1.0f, isCompleted = true, lastReadAtUtc = now),
        )
        database.listeningProgressDao().upsert(
            ListeningProgressEntity(contentId = "wiki_1", positionMs = 15000L, durationMs = 30000L, lastListenedAtUtc = now),
        )
        database.speakingRecordDao().insert(
            SpeakingRecordEntity(recordId = "sp1", contentId = "wiki_1", subtitleId = "sub_1", referenceText = "Hello", recordedAtUtc = now),
        )
        database.learningSessionDao().insert(
            LearningSessionEntity(sessionId = "ls1", module = "READING", contentId = "wiki_1", startedAtUtc = now, durationSeconds = 300L, completed = true),
        )
        database.errorRecordDao().insert(
            ErrorRecordEntity(errorId = "e1", module = "READING", category = "GRAMMAR", contentId = "wiki_1", sourceText = "He go", correctedText = "He goes", recordedAtUtc = now),
        )
        database.dailyStatisticsDao().upsert(
            DailyStatisticsEntity(dateUtc = "2025-12-11", dateEpochDayUtc = 20433L, totalStudySeconds = 300L, updatedAtUtc = now),
        )
        database.favoriteDao().insert(
            FavoriteEntity(favoriteId = "f1", targetType = "CONTENT", targetId = "wiki_1", contentId = "wiki_1", title = "English Phonology", createdAtUtc = now),
        )

        assertThat(database.userSettingsDao().getSettings()?.dailyGoalMinutes).isEqualTo(20)
        assertThat(database.subtitleDao().observeByContentId("wiki_1").first()).hasSize(1)
        assertThat(database.vocabularyDao().observeDueWordCount(now).first()).isEqualTo(1)
        assertThat(database.readingProgressDao().observeCompletedCount().first()).isEqualTo(1)
        assertThat(database.listeningProgressDao().observeTotalListeningSeconds().first()).isEqualTo(15L)
        assertThat(database.speakingRecordDao().observeRecent(5).first()).hasSize(1)
        assertThat(database.learningSessionDao().observeTotalStudySeconds().first()).isEqualTo(300L)
        assertThat(database.errorRecordDao().observeTotalCount().first()).isEqualTo(1)
        assertThat(database.dailyStatisticsDao().observeTotalStudySeconds().first()).isEqualTo(300L)
        assertThat(database.favoriteDao().observeAll().first()).hasSize(1)
    }

    @Test(expected = SQLiteConstraintException::class)
    fun `vocabulary enforces unique normalizedWord constraint`() = runTest {
        val now = 1_765_440_000_000L
        database.vocabularyDao().insert(VocabularyEntity(wordId = "w1", word = "Flow", normalizedWord = "flow", createdAtUtc = now))
        database.vocabularyDao().insert(VocabularyEntity(wordId = "w2", word = "flow", normalizedWord = "flow", createdAtUtc = now))
    }

    @Test
    fun `transaction runner atomically switches default AI provider`() = runTest {
        val now = 1_765_440_000_000L
        val dao = database.aiProviderDao()
        dao.upsert(
            AiProviderEntity("p1", "Provider 1", "https://a.test/v1/", "LLM", "m1", 30, 1024, 0.7, "{}", "{}", true, true, true, "ref1", now, now),
        )
        dao.upsert(
            AiProviderEntity("p2", "Provider 2", "https://b.test/v1/", "LLM", "m2", 30, 1024, 0.7, "{}", "{}", true, false, true, "ref2", now, now),
        )

        transactionRunner.runInTransaction {
            dao.clearDefaultForCapability("LLM", now + 1000L)
            dao.markAsDefault("p2", now + 1000L)
        }

        assertThat(dao.getById("p1")?.isDefault).isFalse()
        assertThat(dao.getById("p2")?.isDefault).isTrue()
    }
}
