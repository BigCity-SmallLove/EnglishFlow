package com.englishflow.domain.repository

import com.englishflow.core.common.AppResult
import com.englishflow.core.model.ActiveSessionCheckpoint
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiNoteType
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.model.AiReadingNote
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentCacheStatus
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.DailyStatistic
import com.englishflow.core.model.DashboardSummary
import com.englishflow.core.model.DictionaryEntry
import com.englishflow.core.model.ErrorRecord
import com.englishflow.core.model.FavoriteItem
import com.englishflow.core.model.FavoriteTargetType
import com.englishflow.core.model.LearningSession
import com.englishflow.core.model.ReaderPreferences
import com.englishflow.core.model.StatisticsOverview
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.model.UserSettings
import com.englishflow.core.model.VocabularyReview
import com.englishflow.core.model.VocabularyWord
import com.englishflow.domain.model.AiProviderSaveRequest
import kotlinx.coroutines.flow.Flow

interface DashboardRepository {
    fun observeDashboardSummary(): Flow<DashboardSummary>
}

interface UserSettingsRepository {
    fun observeSettings(): Flow<UserSettings>
    suspend fun getSettingsOnce(): UserSettings
    suspend fun updateDailyGoalMinutes(minutes: Int): AppResult<Unit>
    suspend fun updateDailyReviewTarget(target: Int): AppResult<Unit>
    suspend fun updateThemeMode(themeMode: AppThemeMode): AppResult<Unit>
    suspend fun updateAppLanguage(language: AppLanguage): AppResult<Unit>
    suspend fun markOnboardingCompleted(): AppResult<Unit>
    fun observeReaderPreferences(): Flow<ReaderPreferences>
    suspend fun updateReaderPreferences(preferences: ReaderPreferences): AppResult<Unit>
}

interface AiProviderRepository {
    fun observeAllProviders(): Flow<List<AiProviderConfig>>
    fun observeEnabledProviders(capability: AiCapability): Flow<List<AiProviderConfig>>
    suspend fun getProviderById(id: String): AiProviderConfig?
    suspend fun getDefaultProvider(capability: AiCapability): AiProviderConfig?
    suspend fun saveProvider(request: AiProviderSaveRequest): AppResult<AiProviderConfig>
    suspend fun deleteProvider(id: String): AppResult<Unit>
    suspend fun setEnabled(id: String, enabled: Boolean): AppResult<Unit>
    suspend fun setDefault(id: String): AppResult<Unit>
    fun observeSlotAssignments(): Flow<List<AiSlotAssignment>>
    suspend fun getSlotAssignment(slot: AiFeatureSlot): AiSlotAssignment?
    suspend fun setSlotAssignment(assignment: AiSlotAssignment): AppResult<Unit>
}

interface ContentProviderRepository {
    fun observeAllProviders(): Flow<List<ContentProviderConfig>>
    fun observeProvidersByType(type: ContentType): Flow<List<ContentProviderConfig>>
    suspend fun setProviderEnabled(providerId: String, enabled: Boolean): AppResult<Unit>
    suspend fun syncRegisteredProviders(): AppResult<Unit>
    suspend fun markProviderSynced(providerId: String, syncedAtUtc: Long): AppResult<Unit>
}

interface LearningContentRepository {
    fun observeRecentContents(limit: Int): Flow<List<UnifiedContentItem>>
    fun observeContentsByType(type: ContentType, level: CefrLevel? = null): Flow<List<UnifiedContentItem>>
    fun observeFilteredContents(
        type: ContentType,
        providerId: String? = null,
        level: CefrLevel? = null,
        query: String = "",
    ): Flow<List<UnifiedContentItem>>

    fun observeContentById(contentId: String): Flow<UnifiedContentItem?>
    suspend fun getContentById(contentId: String): UnifiedContentItem?
    suspend fun upsertContents(items: List<UnifiedContentItem>): AppResult<Unit>
    suspend fun updateCacheMetadata(
        contentId: String,
        localBodyPath: String?,
        cacheStatus: ContentCacheStatus,
        bodyUrl: String? = null,
    ): AppResult<Unit>

    suspend fun updateEstimatedLevel(
        contentId: String,
        level: CefrLevel,
        isAiEstimated: Boolean,
    ): AppResult<Unit>
}

interface VocabularyRepository {
    fun observeAllWords(): Flow<List<VocabularyWord>>
    fun observeDueWords(nowUtcMillis: Long): Flow<List<VocabularyWord>>
    fun observeDueReviewWords(nowUtcMillis: Long): Flow<List<VocabularyWord>>
    fun observeNewWords(): Flow<List<VocabularyWord>>
    fun observeExtraPracticeWords(nowUtcMillis: Long, limit: Int): Flow<List<VocabularyWord>>
    fun observeDueWordCount(nowUtcMillis: Long): Flow<Int>
    fun observeTotalWordCount(): Flow<Int>
    fun observeFavoriteWords(): Flow<List<VocabularyWord>>
    fun observeTodayReviewedCount(startOfDayUtc: Long, endOfDayUtc: Long): Flow<Int>
    fun observeReviewHistory(wordId: String): Flow<List<VocabularyReview>>
    suspend fun getWordById(wordId: String): VocabularyWord?
    suspend fun getWordByNormalized(normalizedWord: String): VocabularyWord?
    suspend fun saveWord(word: VocabularyWord): AppResult<VocabularyWord>
    suspend fun toggleFavorite(wordId: String, isFavorite: Boolean): AppResult<Unit>
    suspend fun submitReview(
        updatedWord: VocabularyWord,
        review: VocabularyReview,
        isCorrect: Boolean,
        isFirstReview: Boolean,
    ): AppResult<Unit>

    suspend fun saveAiMnemonic(wordId: String, mnemonicJson: String): AppResult<Unit>
    suspend fun saveAudioCachePath(wordId: String, audioCachePath: String): AppResult<Unit>
}

interface LearningSessionRepository {
    fun observeRecentSessions(limit: Int): Flow<List<LearningSession>>
    suspend fun recordSession(session: LearningSession): AppResult<Unit>
}

interface StatisticsRepository {
    fun observeStatisticsOverview(): Flow<StatisticsOverview>
    fun observeDailyStatistics(limit: Int): Flow<List<DailyStatistic>>
    suspend fun recordError(error: ErrorRecord): AppResult<Unit>
}

interface FavoriteRepository {
    fun observeFavorites(): Flow<List<FavoriteItem>>
    fun observeFavoriteIds(targetType: FavoriteTargetType): Flow<Set<String>>
    fun observeIsFavorite(targetType: FavoriteTargetType, targetId: String): Flow<Boolean>
    suspend fun addFavorite(item: FavoriteItem): AppResult<Unit>
    suspend fun removeFavorite(favoriteId: String): AppResult<Unit>
    suspend fun toggleFavorite(
        targetType: FavoriteTargetType,
        targetId: String,
        contentId: String?,
        title: String,
        subtitle: String?,
    ): AppResult<Boolean>
}

interface DictionaryRepository {
    suspend fun lookupWord(rawWord: String, forceRefresh: Boolean = false): AppResult<DictionaryEntry>
    suspend fun getCachedWord(rawWord: String): DictionaryEntry?
    suspend fun updateCachedChineseTranslation(normalizedWord: String, translationZh: String): AppResult<Unit>
    suspend fun cachePronunciationAudio(audioUrl: String): AppResult<String>
}

interface AiReadingNoteRepository {
    fun observeNotesForContent(contentId: String): Flow<List<AiReadingNote>>
    suspend fun findCachedNote(noteType: AiNoteType, sourceTextHash: String): AiReadingNote?
    suspend fun saveNote(note: AiReadingNote): AppResult<Unit>
    suspend fun deleteNote(noteId: String): AppResult<Unit>
}

interface ActiveSessionRepository {
    suspend fun getActiveSession(): ActiveSessionCheckpoint?
    suspend fun upsertActiveSession(checkpoint: ActiveSessionCheckpoint)
    suspend fun clearActiveSession(sessionId: String)
}
