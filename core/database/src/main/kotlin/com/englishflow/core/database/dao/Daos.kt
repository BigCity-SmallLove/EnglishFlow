package com.englishflow.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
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
import kotlinx.coroutines.flow.Flow

@Dao
interface UserSettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): UserSettingsEntity?

    @Upsert
    suspend fun upsert(entity: UserSettingsEntity)
}

@Dao
interface AiProviderDao {
    @Query("SELECT * FROM ai_providers ORDER BY isDefault DESC, createdAtUtc ASC")
    fun observeAll(): Flow<List<AiProviderEntity>>

    @Query("SELECT * FROM ai_providers WHERE capability = :capability AND isEnabled = 1 ORDER BY isDefault DESC, createdAtUtc ASC")
    fun observeEnabledByCapability(capability: String): Flow<List<AiProviderEntity>>

    @Query("SELECT * FROM ai_providers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AiProviderEntity?

    @Query("SELECT * FROM ai_providers WHERE capability = :capability AND isEnabled = 1 ORDER BY isDefault DESC, createdAtUtc ASC LIMIT 1")
    suspend fun getDefaultOrFirstEnabled(capability: String): AiProviderEntity?

    @Upsert
    suspend fun upsert(entity: AiProviderEntity)

    @Query("UPDATE ai_providers SET isEnabled = :enabled, updatedAtUtc = :updatedAtUtc WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, updatedAtUtc: Long)

    @Query("UPDATE ai_providers SET isDefault = 0, updatedAtUtc = :updatedAtUtc WHERE capability = :capability")
    suspend fun clearDefaultForCapability(capability: String, updatedAtUtc: Long)

    @Query("UPDATE ai_providers SET isDefault = 1, isEnabled = 1, updatedAtUtc = :updatedAtUtc WHERE id = :id")
    suspend fun markAsDefault(id: String, updatedAtUtc: Long)

    @Query("DELETE FROM ai_providers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ContentProviderDao {
    @Query("SELECT * FROM content_providers ORDER BY displayName ASC")
    fun observeAll(): Flow<List<ContentProviderEntity>>

    @Query("SELECT * FROM content_providers WHERE providerType = :type OR supportedTypesCsv LIKE '%' || :type || '%' ORDER BY displayName ASC")
    fun observeByType(type: String): Flow<List<ContentProviderEntity>>

    @Query("SELECT * FROM content_providers WHERE providerId = :providerId LIMIT 1")
    suspend fun getById(providerId: String): ContentProviderEntity?

    @Upsert
    suspend fun upsertAll(entities: List<ContentProviderEntity>)

    @Query("UPDATE content_providers SET isEnabled = :enabled WHERE providerId = :providerId")
    suspend fun setEnabled(providerId: String, enabled: Boolean)

    @Query("UPDATE content_providers SET lastSyncedAtUtc = :syncedAtUtc WHERE providerId = :providerId")
    suspend fun updateLastSyncedAt(providerId: String, syncedAtUtc: Long)
}

@Dao
interface LearningContentDao {
    @Query("SELECT * FROM learning_contents ORDER BY COALESCE(lastAccessedAtUtc, createdAtUtc) DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<LearningContentEntity>>

    @Query("SELECT * FROM learning_contents WHERE contentType = :contentType ORDER BY COALESCE(lastAccessedAtUtc, updatedAtUtc, createdAtUtc) DESC")
    fun observeByType(contentType: String): Flow<List<LearningContentEntity>>

    @Query("SELECT * FROM learning_contents WHERE contentType = :contentType AND level = :level ORDER BY COALESCE(lastAccessedAtUtc, updatedAtUtc, createdAtUtc) DESC")
    fun observeByTypeAndLevel(contentType: String, level: String): Flow<List<LearningContentEntity>>

    @Query("SELECT * FROM learning_contents WHERE contentType = :contentType AND (:providerId IS NULL OR providerId = :providerId) AND (:level IS NULL OR level = :level) AND (:query = '' OR title LIKE '%' || :query || '%' OR author LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%') ORDER BY COALESCE(lastAccessedAtUtc, updatedAtUtc, createdAtUtc) DESC")
    fun observeFiltered(
        contentType: String,
        providerId: String?,
        level: String?,
        query: String,
    ): Flow<List<LearningContentEntity>>

    @Query("SELECT * FROM learning_contents WHERE contentId = :contentId LIMIT 1")
    fun observeById(contentId: String): Flow<LearningContentEntity?>

    @Query("SELECT * FROM learning_contents WHERE contentId = :contentId LIMIT 1")
    suspend fun getById(contentId: String): LearningContentEntity?

    @Upsert
    suspend fun upsertAll(items: List<LearningContentEntity>)

    @Query("UPDATE learning_contents SET lastAccessedAtUtc = :accessedAtUtc WHERE contentId = :contentId")
    suspend fun updateLastAccessed(contentId: String, accessedAtUtc: Long)

    @Query("UPDATE learning_contents SET localBodyPath = :localBodyPath, cacheStatus = :cacheStatus, bodyUrl = COALESCE(:bodyUrl, bodyUrl), updatedAtUtc = :updatedAtUtc WHERE contentId = :contentId")
    suspend fun updateCacheMetadata(
        contentId: String,
        localBodyPath: String?,
        cacheStatus: String,
        bodyUrl: String?,
        updatedAtUtc: Long,
    )

    @Query("UPDATE learning_contents SET level = :level, isLevelAiEstimated = :isAiEstimated, updatedAtUtc = :updatedAtUtc WHERE contentId = :contentId")
    suspend fun updateEstimatedLevel(
        contentId: String,
        level: String,
        isAiEstimated: Boolean,
        updatedAtUtc: Long,
    )
}

@Dao
interface SubtitleDao {
    @Query("SELECT * FROM subtitles WHERE contentId = :contentId ORDER BY sequenceIndex ASC")
    fun observeByContentId(contentId: String): Flow<List<SubtitleEntity>>

    @Upsert
    suspend fun upsertAll(subtitles: List<SubtitleEntity>)

    @Query("DELETE FROM subtitles WHERE contentId = :contentId")
    suspend fun deleteByContentId(contentId: String)
}

@Dao
interface VocabularyDao {
    @Query("SELECT * FROM vocabulary ORDER BY createdAtUtc DESC")
    fun observeAll(): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary WHERE totalReviewsCount > 0 AND nextReviewAtUtc <= :nowUtcMillis ORDER BY nextReviewAtUtc ASC")
    fun observeDueReviewWords(nowUtcMillis: Long): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary WHERE nextReviewAtUtc <= :nowUtcMillis ORDER BY nextReviewAtUtc ASC")
    fun observeDueWords(nowUtcMillis: Long): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary WHERE totalReviewsCount = 0 ORDER BY createdAtUtc ASC")
    fun observeNewWords(): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary WHERE nextReviewAtUtc > :nowUtcMillis ORDER BY COALESCE(lastReviewedAtUtc, createdAtUtc) ASC LIMIT :limit")
    fun observeExtraPracticeWords(nowUtcMillis: Long, limit: Int): Flow<List<VocabularyEntity>>

    @Query("SELECT COUNT(*) FROM vocabulary WHERE nextReviewAtUtc <= :nowUtcMillis")
    fun observeDueWordCount(nowUtcMillis: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocabulary")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM vocabulary WHERE isFavorite = 1 ORDER BY createdAtUtc DESC")
    fun observeFavorites(): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary WHERE wordId = :wordId LIMIT 1")
    suspend fun getById(wordId: String): VocabularyEntity?

    @Query("SELECT * FROM vocabulary WHERE normalizedWord = :normalizedWord LIMIT 1")
    suspend fun getByNormalizedWord(normalizedWord: String): VocabularyEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(word: VocabularyEntity)

    @Upsert
    suspend fun upsert(word: VocabularyEntity)

    @Update
    suspend fun update(word: VocabularyEntity)

    @Query("UPDATE vocabulary SET isFavorite = :isFavorite WHERE wordId = :wordId")
    suspend fun updateFavorite(wordId: String, isFavorite: Boolean)

    @Query("UPDATE vocabulary SET aiMnemonicJson = :mnemonicJson WHERE wordId = :wordId")
    suspend fun updateAiMnemonic(wordId: String, mnemonicJson: String)

    @Query("UPDATE vocabulary SET audioCachePath = :audioCachePath WHERE wordId = :wordId")
    suspend fun updateAudioCachePath(wordId: String, audioCachePath: String)

    @Query("DELETE FROM vocabulary WHERE wordId = :wordId")
    suspend fun deleteById(wordId: String)
}

@Dao
interface VocabularyReviewDao {
    @Query("SELECT * FROM vocabulary_reviews WHERE wordId = :wordId ORDER BY reviewedAtUtc DESC")
    fun observeByWordId(wordId: String): Flow<List<VocabularyReviewEntity>>

    @Query("SELECT COUNT(*) FROM vocabulary_reviews")
    fun observeTotalReviewCount(): Flow<Int>

    @Query("SELECT COUNT(DISTINCT wordId) FROM vocabulary_reviews WHERE reviewedAtUtc >= :startUtc AND reviewedAtUtc < :endUtc")
    fun observeReviewedWordCountInRange(startUtc: Long, endUtc: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(review: VocabularyReviewEntity)
}

@Dao
interface ReadingProgressDao {
    @Query("SELECT * FROM reading_progress WHERE contentId = :contentId LIMIT 1")
    fun observeByContentId(contentId: String): Flow<ReadingProgressEntity?>

    @Query("SELECT * FROM reading_progress")
    fun observeAll(): Flow<List<ReadingProgressEntity>>

    @Query("SELECT * FROM reading_progress WHERE contentId = :contentId LIMIT 1")
    suspend fun getByContentId(contentId: String): ReadingProgressEntity?

    @Query("SELECT COUNT(*) FROM reading_progress WHERE isCompleted = 1")
    fun observeCompletedCount(): Flow<Int>

    @Upsert
    suspend fun upsert(progress: ReadingProgressEntity)
}

@Dao
interface ListeningProgressDao {
    @Query("SELECT * FROM listening_progress WHERE contentId = :contentId LIMIT 1")
    fun observeByContentId(contentId: String): Flow<ListeningProgressEntity?>

    @Query("SELECT COALESCE(SUM(positionMs), 0) / 1000 FROM listening_progress")
    fun observeTotalListeningSeconds(): Flow<Long>

    @Upsert
    suspend fun upsert(progress: ListeningProgressEntity)
}

@Dao
interface SpeakingRecordDao {
    @Query("SELECT * FROM speaking_records ORDER BY recordedAtUtc DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SpeakingRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: SpeakingRecordEntity)
}

@Dao
interface LearningSessionDao {
    @Query("SELECT * FROM learning_sessions ORDER BY startedAtUtc DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<LearningSessionEntity>>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM learning_sessions")
    fun observeTotalStudySeconds(): Flow<Long>

    @Query("SELECT COUNT(*) FROM learning_sessions")
    fun observeSessionCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: LearningSessionEntity)
}

@Dao
interface ErrorRecordDao {
    @Query("SELECT * FROM error_records ORDER BY recordedAtUtc DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ErrorRecordEntity>>

    @Query("SELECT COUNT(*) FROM error_records")
    fun observeTotalCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ErrorRecordEntity)
}

@Dao
interface DailyStatisticsDao {
    @Query("SELECT * FROM daily_statistics WHERE dateUtc = :dateUtc LIMIT 1")
    fun observeByDate(dateUtc: String): Flow<DailyStatisticsEntity?>

    @Query("SELECT * FROM daily_statistics WHERE dateUtc = :dateUtc LIMIT 1")
    suspend fun getByDate(dateUtc: String): DailyStatisticsEntity?

    @Query("SELECT * FROM daily_statistics ORDER BY dateEpochDayUtc DESC LIMIT :limit")
    fun observeRecentDays(limit: Int): Flow<List<DailyStatisticsEntity>>

    @Query("SELECT * FROM daily_statistics WHERE totalStudySeconds > 0 ORDER BY dateEpochDayUtc DESC")
    fun observeActiveDaysDescending(): Flow<List<DailyStatisticsEntity>>

    @Query("SELECT COALESCE(SUM(totalStudySeconds), 0) FROM daily_statistics")
    fun observeTotalStudySeconds(): Flow<Long>

    @Upsert
    suspend fun upsert(entity: DailyStatisticsEntity)
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY createdAtUtc DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT targetId FROM favorites WHERE targetType = :targetType")
    fun observeFavoriteIds(targetType: String): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE targetType = :targetType AND targetId = :targetId)")
    fun observeIsFavorite(targetType: String, targetId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE targetType = :targetType AND targetId = :targetId)")
    suspend fun isFavorite(targetType: String, targetId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE favoriteId = :favoriteId")
    suspend fun deleteById(favoriteId: String)

    @Query("DELETE FROM favorites WHERE targetType = :targetType AND targetId = :targetId")
    suspend fun deleteByTarget(targetType: String, targetId: String)
}

@Dao
interface DictionaryCacheDao {
    @Query("SELECT * FROM dictionary_cache WHERE normalizedWord = :normalizedWord LIMIT 1")
    suspend fun getByNormalizedWord(normalizedWord: String): DictionaryCacheEntity?

    @Query("SELECT * FROM dictionary_cache ORDER BY fetchedAtUtc DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DictionaryCacheEntity>>

    @Upsert
    suspend fun upsert(entity: DictionaryCacheEntity)

    @Query("UPDATE dictionary_cache SET translationZh = :translationZh WHERE normalizedWord = :normalizedWord")
    suspend fun updateTranslationZh(normalizedWord: String, translationZh: String)
}

@Dao
interface AiReadingNoteDao {
    @Query("SELECT * FROM ai_reading_notes WHERE contentId = :contentId ORDER BY updatedAtUtc DESC")
    fun observeByContentId(contentId: String): Flow<List<AiReadingNoteEntity>>

    @Query("SELECT * FROM ai_reading_notes WHERE noteType = :noteType AND sourceTextHash = :sourceTextHash ORDER BY updatedAtUtc DESC LIMIT 1")
    suspend fun findLatestByTypeAndHash(noteType: String, sourceTextHash: String): AiReadingNoteEntity?

    @Upsert
    suspend fun upsert(entity: AiReadingNoteEntity)

    @Query("DELETE FROM ai_reading_notes WHERE noteId = :noteId")
    suspend fun deleteById(noteId: String)
}

@Dao
interface ActiveLearningSessionDao {
    @Query("SELECT * FROM active_learning_sessions ORDER BY lastHeartbeatUtc DESC LIMIT 1")
    suspend fun getLatest(): ActiveLearningSessionEntity?

    @Upsert
    suspend fun upsert(entity: ActiveLearningSessionEntity)

    @Query("DELETE FROM active_learning_sessions WHERE sessionId = :sessionId")
    suspend fun deleteById(sessionId: String)

    @Query("DELETE FROM active_learning_sessions")
    suspend fun clearAll()
}
