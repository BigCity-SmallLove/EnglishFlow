package com.englishflow.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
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
import com.englishflow.core.database.entity.ActiveLearningSessionEntity
import com.englishflow.core.database.entity.AiProviderEntity
import com.englishflow.core.database.entity.AiReadingNoteEntity
import com.englishflow.core.database.entity.ContentProviderEntity
import com.englishflow.core.database.entity.DailyStatisticsEntity
import com.englishflow.core.database.entity.DictionaryCacheEntity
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
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central Room database for EnglishFlow.
 *
 * Schema versioning policy:
 * - [exportSchema] = true so every version is archived under `core/database/schemas/`.
 * - Never enable `fallbackToDestructiveMigration()` so user learning history is preserved across upgrades.
 */
@Database(
    entities = [
        UserSettingsEntity::class,
        AiProviderEntity::class,
        ContentProviderEntity::class,
        LearningContentEntity::class,
        SubtitleEntity::class,
        VocabularyEntity::class,
        VocabularyReviewEntity::class,
        ReadingProgressEntity::class,
        ListeningProgressEntity::class,
        SpeakingRecordEntity::class,
        LearningSessionEntity::class,
        ErrorRecordEntity::class,
        DailyStatisticsEntity::class,
        FavoriteEntity::class,
        DictionaryCacheEntity::class,
        AiReadingNoteEntity::class,
        ActiveLearningSessionEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class EnglishFlowDatabase : RoomDatabase() {
    abstract fun userSettingsDao(): UserSettingsDao
    abstract fun aiProviderDao(): AiProviderDao
    abstract fun contentProviderDao(): ContentProviderDao
    abstract fun learningContentDao(): LearningContentDao
    abstract fun subtitleDao(): SubtitleDao
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun vocabularyReviewDao(): VocabularyReviewDao
    abstract fun readingProgressDao(): ReadingProgressDao
    abstract fun listeningProgressDao(): ListeningProgressDao
    abstract fun speakingRecordDao(): SpeakingRecordDao
    abstract fun learningSessionDao(): LearningSessionDao
    abstract fun errorRecordDao(): ErrorRecordDao
    abstract fun dailyStatisticsDao(): DailyStatisticsDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun dictionaryCacheDao(): DictionaryCacheDao
    abstract fun aiReadingNoteDao(): AiReadingNoteDao
    abstract fun activeLearningSessionDao(): ActiveLearningSessionDao
}

/** Registry for explicit incremental schema migrations across versions. */
object DatabaseMigrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE learning_contents ADD COLUMN externalId TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE learning_contents ADD COLUMN bodyUrl TEXT")
            db.execSQL("ALTER TABLE learning_contents ADD COLUMN localBodyPath TEXT")
            db.execSQL("ALTER TABLE learning_contents ADD COLUMN cacheStatus TEXT NOT NULL DEFAULT 'METADATA_ONLY'")
            db.execSQL("ALTER TABLE learning_contents ADD COLUMN isLevelAiEstimated INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE learning_contents ADD COLUMN updatedAtUtc INTEGER NOT NULL DEFAULT 0")

            db.execSQL("ALTER TABLE reading_progress ADD COLUMN currentChapter TEXT")

            db.execSQL("ALTER TABLE vocabulary ADD COLUMN synonymsJson TEXT NOT NULL DEFAULT '[]'")
            db.execSQL("ALTER TABLE vocabulary ADD COLUMN antonymsJson TEXT NOT NULL DEFAULT '[]'")
            db.execSQL("ALTER TABLE vocabulary ADD COLUMN sourceTitle TEXT")
            db.execSQL("ALTER TABLE vocabulary ADD COLUMN aiMnemonicJson TEXT")
            db.execSQL("ALTER TABLE vocabulary ADD COLUMN totalReviewsCount INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE vocabulary ADD COLUMN correctReviewsCount INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE vocabulary ADD COLUMN audioCachePath TEXT")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `dictionary_cache` (
                    `normalizedWord` TEXT NOT NULL,
                    `word` TEXT NOT NULL,
                    `phoneticUk` TEXT,
                    `phoneticUs` TEXT,
                    `audioUrlUk` TEXT,
                    `audioUrlUs` TEXT,
                    `meaningsJson` TEXT NOT NULL,
                    `translationZh` TEXT,
                    `license` TEXT NOT NULL,
                    `attribution` TEXT NOT NULL,
                    `sourceUrl` TEXT NOT NULL,
                    `fetchedAtUtc` INTEGER NOT NULL,
                    PRIMARY KEY(`normalizedWord`)
                )
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `ai_reading_notes` (
                    `noteId` TEXT NOT NULL,
                    `contentId` TEXT,
                    `noteType` TEXT NOT NULL,
                    `sourceTextHash` TEXT NOT NULL,
                    `sourceText` TEXT NOT NULL,
                    `resultText` TEXT NOT NULL,
                    `providerName` TEXT NOT NULL,
                    `modelId` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `completedSegments` INTEGER NOT NULL,
                    `totalSegments` INTEGER NOT NULL,
                    `createdAtUtc` INTEGER NOT NULL,
                    `updatedAtUtc` INTEGER NOT NULL,
                    PRIMARY KEY(`noteId`),
                    FOREIGN KEY(`contentId`) REFERENCES `learning_contents`(`contentId`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_reading_notes_contentId` ON `ai_reading_notes` (`contentId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_reading_notes_noteType_sourceTextHash` ON `ai_reading_notes` (`noteType`, `sourceTextHash`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `active_learning_sessions` (
                    `sessionId` TEXT NOT NULL,
                    `module` TEXT NOT NULL,
                    `contentId` TEXT,
                    `contentTitle` TEXT,
                    `startedAtUtc` INTEGER NOT NULL,
                    `lastHeartbeatUtc` INTEGER NOT NULL,
                    `accumulatedSeconds` INTEGER NOT NULL,
                    `isPaused` INTEGER NOT NULL,
                    PRIMARY KEY(`sessionId`)
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_active_learning_sessions_module` ON `active_learning_sessions` (`module`)")
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
}

/** Transaction runner abstraction enabling atomic multi-table updates in repositories. */
interface DatabaseTransactionRunner {
    suspend fun <R> runInTransaction(block: suspend () -> R): R
}

@Singleton
class RoomTransactionRunner @Inject constructor(
    private val database: EnglishFlowDatabase,
) : DatabaseTransactionRunner {
    override suspend fun <R> runInTransaction(block: suspend () -> R): R =
        database.withTransaction(block)
}
