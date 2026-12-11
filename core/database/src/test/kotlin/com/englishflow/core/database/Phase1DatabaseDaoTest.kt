package com.englishflow.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishflow.core.database.entity.ActiveLearningSessionEntity
import com.englishflow.core.database.entity.AiReadingNoteEntity
import com.englishflow.core.database.entity.ContentProviderEntity
import com.englishflow.core.database.entity.DictionaryCacheEntity
import com.englishflow.core.database.entity.LearningContentEntity
import com.englishflow.core.database.entity.ReadingProgressEntity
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
class Phase1DatabaseDaoTest {

    private lateinit var db: EnglishFlowDatabase
    private lateinit var tx: RoomTransactionRunner
    private val now = 1_765_440_000_000L

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EnglishFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tx = RoomTransactionRunner(db)
        db.contentProviderDao().upsertAll(
            listOf(
                ContentProviderEntity(
                    providerId = "project_gutenberg",
                    displayName = "Project Gutenberg",
                    providerType = "READING",
                    baseUrl = "https://www.gutenberg.org/",
                    supportedTypesCsv = "READING",
                    licenseNote = "Public Domain",
                    accessPolicy = "OPDS",
                    requiresWebFallback = false,
                    isEnabled = true,
                    statusNote = "Ready",
                ),
            ),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `content upsert updates existing entry without creating duplicate rows`() = runTest {
        val initial = LearningContentEntity(
            contentId = "project_gutenberg_1342",
            providerId = "project_gutenberg",
            externalId = "1342",
            title = "Pride and Prejudice",
            description = "Draft description",
            language = "en",
            level = "UNKNOWN",
            contentType = "READING",
            sourceUrl = "https://www.gutenberg.org/ebooks/1342",
            license = "Public Domain",
            attribution = "Project Gutenberg",
            availableFeaturesCsv = "READING_TEXT",
            createdAtUtc = now,
            updatedAtUtc = now,
        )
        db.learningContentDao().upsertAll(listOf(initial))

        val updated = initial.copy(
            description = "Full novel by Jane Austen",
            localBodyPath = "/tmp/cache/1342.txt",
            cacheStatus = "CACHED",
            updatedAtUtc = now + 1000L,
        )
        db.learningContentDao().upsertAll(listOf(updated))

        val rows = db.learningContentDao().observeFiltered(
            contentType = "READING",
            providerId = "project_gutenberg",
            level = null,
            query = "Pride",
        ).first()

        assertThat(rows).hasSize(1)
        assertThat(rows.single().description).isEqualTo("Full novel by Jane Austen")
        assertThat(rows.single().cacheStatus).isEqualTo("CACHED")
    }

    @Test
    fun `vocabulary favorite review transaction and reading progress persist reliably`() = runTest {
        db.learningContentDao().upsertAll(
            listOf(
                LearningContentEntity(
                    contentId = "pg_1",
                    providerId = "project_gutenberg",
                    title = "Alice in Wonderland",
                    description = "Fantasy novel",
                    language = "en",
                    level = "B1",
                    contentType = "READING",
                    sourceUrl = "https://www.gutenberg.org/ebooks/11",
                    license = "Public Domain",
                    attribution = "Project Gutenberg",
                    availableFeaturesCsv = "READING_TEXT",
                    createdAtUtc = now,
                    updatedAtUtc = now,
                ),
            ),
        )

        val word = VocabularyEntity(
            wordId = "vocab_curious",
            word = "curious",
            normalizedWord = "curious",
            meaningEn = "eager to know",
            sourceContentId = "pg_1",
            sourceTitle = "Alice in Wonderland",
            isFavorite = false,
            nextReviewAtUtc = now - 1000L,
            createdAtUtc = now,
        )
        db.vocabularyDao().upsert(word)
        db.vocabularyDao().updateFavorite("vocab_curious", true)
        assertThat(db.vocabularyDao().observeFavorites().first().single().isFavorite).isTrue()

        tx.runInTransaction {
            db.vocabularyDao().upsert(
                word.copy(
                    isFavorite = true,
                    totalReviewsCount = 1,
                    correctReviewsCount = 1,
                    repetitions = 1,
                    intervalDays = 1,
                    nextReviewAtUtc = now + 86_400_000L,
                    lastReviewedAtUtc = now,
                ),
            )
            db.vocabularyReviewDao().insert(
                VocabularyReviewEntity(
                    reviewId = "rev_1",
                    wordId = "vocab_curious",
                    rating = 4,
                    reviewedAtUtc = now,
                    previousIntervalDays = 0,
                    nextIntervalDays = 1,
                    elapsedDays = 0,
                    responseDurationMs = 2100L,
                ),
            )
        }

        assertThat(db.vocabularyDao().observeDueReviewWords(now).first()).isEmpty()
        assertThat(db.vocabularyDao().observeExtraPracticeWords(now, 10).first()).hasSize(1)
        assertThat(db.vocabularyReviewDao().observeReviewedWordCountInRange(now - 1000L, now + 1000L).first())
            .isEqualTo(1)

        db.readingProgressDao().upsert(
            ReadingProgressEntity(
                contentId = "pg_1",
                scrollPosition = 320,
                progressPercent = 0.6f,
                lastReadParagraphIndex = 24,
                totalReadSeconds = 180L,
                isCompleted = false,
                lastReadAtUtc = now,
                currentChapter = "Chapter III",
            ),
        )
        val restored = db.readingProgressDao().observeByContentId("pg_1").first()
        assertThat(restored?.lastReadParagraphIndex).isEqualTo(24)
        assertThat(restored?.currentChapter).isEqualTo("Chapter III")
    }

    @Test
    fun `dictionary cache ai notes and active session checkpoint DAOs behave consistently`() = runTest {
        db.dictionaryCacheDao().upsert(
            DictionaryCacheEntity(
                normalizedWord = "serene",
                word = "serene",
                phoneticUs = "/səˈriːn/",
                meaningsJson = "[]",
                license = "CC BY-SA 3.0",
                attribution = "Free Dictionary",
                sourceUrl = "https://dictionaryapi.dev/",
                fetchedAtUtc = now,
            ),
        )
        db.dictionaryCacheDao().updateTranslationZh("serene", "宁静的；安详的")
        assertThat(db.dictionaryCacheDao().getByNormalizedWord("serene")?.translationZh)
            .isEqualTo("宁静的；安详的")

        db.aiReadingNoteDao().upsert(
            AiReadingNoteEntity(
                noteId = "note_full",
                contentId = null,
                noteType = "FULL_TRANSLATION",
                sourceTextHash = "hash_abc",
                sourceText = "Paragraph 1",
                resultText = "第一段",
                providerName = "Mock",
                modelId = "gpt-4o-mini",
                status = "PARTIAL",
                completedSegments = 1,
                totalSegments = 2,
                createdAtUtc = now,
                updatedAtUtc = now,
            ),
        )
        val note = db.aiReadingNoteDao().findLatestByTypeAndHash("FULL_TRANSLATION", "hash_abc")
        assertThat(note?.status).isEqualTo("PARTIAL")

        db.activeLearningSessionDao().upsert(
            ActiveLearningSessionEntity(
                sessionId = "act_1",
                module = "VOCABULARY",
                contentId = null,
                contentTitle = "Daily Review",
                startedAtUtc = now,
                lastHeartbeatUtc = now + 5000L,
                accumulatedSeconds = 5L,
                isPaused = false,
            ),
        )
        assertThat(db.activeLearningSessionDao().getLatest()?.sessionId).isEqualTo("act_1")
        db.activeLearningSessionDao().deleteById("act_1")
        assertThat(db.activeLearningSessionDao().getLatest()).isNull()
    }
}
