package com.englishflow.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.englishflow.core.database.entity.ActiveLearningSessionEntity
import com.englishflow.core.database.entity.AiReadingNoteEntity
import com.englishflow.core.database.entity.DictionaryCacheEntity
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EnglishFlowDatabaseMigrationTest {

    private val dbName = "englishflow_migration_v1_to_v2_test.db"

    private val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        EnglishFlowDatabase::class.java,
    )

    @After
    fun cleanUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(dbName)
        File(context.applicationInfo.dataDir, "databases/$dbName").delete()
    }

    @Test
    fun `migrate 1 to 2 preserves existing v1 user data and adds v2 columns and tables cleanly`() = runTest {
        val now = 1_765_440_000_000L

        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO content_providers (
                    providerId, displayName, providerType, baseUrl, supportedTypesCsv,
                    licenseNote, accessPolicy, requiresWebFallback, isEnabled, statusNote, lastSyncedAtUtc
                ) VALUES (
                    'project_gutenberg', 'Project Gutenberg', 'READING', 'https://www.gutenberg.org/',
                    'READING', 'Public Domain', 'OPDS', 0, 1, 'Ready', $now
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO learning_contents (
                    contentId, providerId, title, description, language, level, contentType,
                    sourceUrl, thumbnailUrl, publishedAt, license, attribution, author, duration,
                    availableFeaturesCsv, lastAccessedAtUtc, createdAtUtc
                ) VALUES (
                    'pg_1342', 'project_gutenberg', 'Pride and Prejudice', 'Classic novel',
                    'en', 'B2', 'READING', 'https://www.gutenberg.org/ebooks/1342',
                    NULL, NULL, 'Public Domain', 'Project Gutenberg', 'Jane Austen', NULL,
                    'READING_TEXT', $now, $now
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO reading_progress (
                    contentId, scrollPosition, progressPercent, lastReadParagraphIndex,
                    totalReadSeconds, isCompleted, lastReadAtUtc
                ) VALUES (
                    'pg_1342', 120, 0.45, 18, 540, 0, $now
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO vocabulary (
                    wordId, word, normalizedWord, phoneticUk, phoneticUs, meaningZh, meaningEn,
                    examplesJson, phrasesJson, partOfSpeech, audioUrlUk, audioUrlUs, sourceContentId,
                    isFavorite, reviewAlgorithm, stability, difficulty, repetitions, intervalDays,
                    easeFactor, nextReviewAtUtc, lastReviewedAtUtc, createdAtUtc
                ) VALUES (
                    'vocab_resilient', 'resilient', 'resilient', '/rɪˈzɪl/', '/rɪˈzɪl/', '有弹性的',
                    'able to recover quickly', '[]', '[]', 'adjective', NULL, NULL, 'pg_1342',
                    1, 'SM2', 0.0, 0.0, 2, 6, 2.5, ${now + 86_400_000L}, $now, $now
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO learning_sessions (
                    sessionId, module, contentId, contentTitle, startedAtUtc, endedAtUtc, durationSeconds, completed
                ) VALUES (
                    'session_v1', 'READING', 'pg_1342', 'Pride and Prejudice', $now, ${now + 540_000L}, 540, 1
                )
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(
            dbName,
            2,
            true,
            DatabaseMigrations.MIGRATION_1_2,
        ).close()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val migratedDb = Room.databaseBuilder(context, EnglishFlowDatabase::class.java, dbName)
            .addMigrations(DatabaseMigrations.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val content = migratedDb.learningContentDao().getById("pg_1342")
            assertThat(content).isNotNull()
            assertThat(content?.title).isEqualTo("Pride and Prejudice")
            assertThat(content?.externalId).isEmpty()
            assertThat(content?.cacheStatus).isEqualTo("METADATA_ONLY")
            assertThat(content?.isLevelAiEstimated).isFalse()

            val progress = migratedDb.readingProgressDao().observeByContentId("pg_1342").first()
            assertThat(progress?.lastReadParagraphIndex).isEqualTo(18)
            assertThat(progress?.currentChapter).isNull()

            val vocab = migratedDb.vocabularyDao().getByNormalizedWord("resilient")
            assertThat(vocab).isNotNull()
            assertThat(vocab?.repetitions).isEqualTo(2)
            assertThat(vocab?.intervalDays).isEqualTo(6)
            assertThat(vocab?.synonymsJson).isEqualTo("[]")
            assertThat(vocab?.totalReviewsCount).isEqualTo(0)

            // Verify newly created v2 tables work with migrated DB
            migratedDb.dictionaryCacheDao().upsert(
                DictionaryCacheEntity(
                    normalizedWord = "lucid",
                    word = "lucid",
                    meaningsJson = "[]",
                    license = "CC BY-SA 3.0",
                    attribution = "Free Dictionary",
                    sourceUrl = "https://dictionaryapi.dev/",
                    fetchedAtUtc = now,
                ),
            )
            assertThat(migratedDb.dictionaryCacheDao().getByNormalizedWord("lucid")?.word).isEqualTo("lucid")

            migratedDb.aiReadingNoteDao().upsert(
                AiReadingNoteEntity(
                    noteId = "note_1",
                    contentId = "pg_1342",
                    noteType = "WORD_EXPLAIN",
                    sourceTextHash = "abc",
                    sourceText = "resilient",
                    resultText = "解释",
                    providerName = "Test",
                    modelId = "gpt-4o-mini",
                    status = "COMPLETED",
                    completedSegments = 1,
                    totalSegments = 1,
                    createdAtUtc = now,
                    updatedAtUtc = now,
                ),
            )
            assertThat(migratedDb.aiReadingNoteDao().observeByContentId("pg_1342").first()).hasSize(1)

            migratedDb.activeLearningSessionDao().upsert(
                ActiveLearningSessionEntity(
                    sessionId = "active_1",
                    module = "READING",
                    contentId = "pg_1342",
                    contentTitle = "Pride and Prejudice",
                    startedAtUtc = now,
                    lastHeartbeatUtc = now,
                    accumulatedSeconds = 30L,
                    isPaused = false,
                ),
            )
            assertThat(migratedDb.activeLearningSessionDao().getLatest()?.accumulatedSeconds).isEqualTo(30L)
        } finally {
            migratedDb.close()
        }
    }
}
