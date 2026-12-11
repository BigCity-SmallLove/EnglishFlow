package com.englishflow.data.repository

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.common.UtcTimeFormatter
import com.englishflow.core.common.runCatchingResult
import com.englishflow.core.database.DatabaseTransactionRunner
import com.englishflow.core.database.dao.AiProviderDao
import com.englishflow.core.database.dao.ContentProviderDao
import com.englishflow.core.database.dao.DailyStatisticsDao
import com.englishflow.core.database.dao.ErrorRecordDao
import com.englishflow.core.database.dao.FavoriteDao
import com.englishflow.core.database.dao.LearningContentDao
import com.englishflow.core.database.dao.LearningSessionDao
import com.englishflow.core.database.dao.ListeningProgressDao
import com.englishflow.core.database.dao.ReadingProgressDao
import com.englishflow.core.database.dao.UserSettingsDao
import com.englishflow.core.database.dao.VocabularyDao
import com.englishflow.core.database.dao.VocabularyReviewDao
import com.englishflow.core.database.entity.DailyStatisticsEntity
import com.englishflow.core.datastore.UserPreferencesDataSource
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentCacheStatus
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.DailyStatistic
import com.englishflow.core.model.DashboardSummary
import com.englishflow.core.model.ErrorRecord
import com.englishflow.core.model.FavoriteItem
import com.englishflow.core.model.FavoriteTargetType
import com.englishflow.core.model.LearningModule
import com.englishflow.core.model.LearningSession
import com.englishflow.core.model.ReaderPreferences
import com.englishflow.core.model.StatisticsOverview
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.model.UserSettings
import com.englishflow.core.model.VocabularyReview
import com.englishflow.core.model.VocabularyWord
import com.englishflow.core.security.SecretStorage
import com.englishflow.data.ai.OpenAiRequestSupport
import com.englishflow.data.mapper.toConfig
import com.englishflow.data.mapper.toEntity
import com.englishflow.data.mapper.toModel
import com.englishflow.data.mapper.toUserSettings
import com.englishflow.domain.content.ContentProviderRegistry
import com.englishflow.domain.model.AiProviderSaveRequest
import com.englishflow.domain.repository.AiProviderRepository
import com.englishflow.domain.repository.ContentProviderRepository
import com.englishflow.domain.repository.DashboardRepository
import com.englishflow.domain.repository.FavoriteRepository
import com.englishflow.domain.repository.LearningContentRepository
import com.englishflow.domain.repository.LearningSessionRepository
import com.englishflow.domain.repository.StatisticsRepository
import com.englishflow.domain.repository.UserSettingsRepository
import com.englishflow.domain.repository.VocabularyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserSettingsRepositoryImpl @Inject constructor(
    private val preferencesDataSource: UserPreferencesDataSource,
    private val userSettingsDao: UserSettingsDao,
    private val clockProvider: ClockProvider,
) : UserSettingsRepository {

    override fun observeSettings(): Flow<UserSettings> =
        preferencesDataSource.preferencesFlow.map { snapshot ->
            snapshot.toUserSettings(clockProvider.nowUtcMillis())
        }

    override suspend fun getSettingsOnce(): UserSettings =
        preferencesDataSource.preferencesFlow.first().toUserSettings(clockProvider.nowUtcMillis())

    override suspend fun updateDailyGoalMinutes(minutes: Int): AppResult<Unit> = runDbResult {
        preferencesDataSource.updateDailyGoalMinutes(minutes)
        syncToRoom()
    }

    override suspend fun updateDailyReviewTarget(target: Int): AppResult<Unit> = runDbResult {
        preferencesDataSource.updateDailyReviewTarget(target)
        syncToRoom()
    }

    override suspend fun updateThemeMode(themeMode: AppThemeMode): AppResult<Unit> = runDbResult {
        preferencesDataSource.updateThemeMode(themeMode)
        syncToRoom()
    }

    override suspend fun updateAppLanguage(language: AppLanguage): AppResult<Unit> = runDbResult {
        preferencesDataSource.updateAppLanguage(language)
        syncToRoom()
    }

    override suspend fun markOnboardingCompleted(): AppResult<Unit> = runDbResult {
        preferencesDataSource.markOnboardingCompleted()
        syncToRoom()
    }

    override fun observeReaderPreferences(): Flow<ReaderPreferences> =
        preferencesDataSource.preferencesFlow.map { it.toReaderPreferences() }

    override suspend fun updateReaderPreferences(preferences: ReaderPreferences): AppResult<Unit> = runDbResult {
        preferencesDataSource.updateReaderPreferences(preferences)
    }

    private suspend fun syncToRoom() {
        val current = preferencesDataSource.preferencesFlow.first()
        userSettingsDao.upsert(current.toUserSettings(clockProvider.nowUtcMillis()).toEntity())
    }
}

@Singleton
class AiProviderRepositoryImpl @Inject constructor(
    private val aiProviderDao: AiProviderDao,
    private val secretStorage: SecretStorage,
    private val preferencesDataSource: UserPreferencesDataSource,
    private val transactionRunner: DatabaseTransactionRunner,
    private val clockProvider: ClockProvider,
) : AiProviderRepository {

    override fun observeAllProviders(): Flow<List<AiProviderConfig>> =
        aiProviderDao.observeAll().map { entities ->
            entities.map { entity ->
                val hasKey = secretStorage.hasSecret(entity.secretKeyRef)
                val preview = secretStorage.getMaskedPreview(entity.secretKeyRef)
                entity.toConfig(hasApiKey = hasKey, apiKeyMaskedPreview = preview)
            }
        }

    override fun observeEnabledProviders(capability: AiCapability): Flow<List<AiProviderConfig>> =
        aiProviderDao.observeEnabledByCapability(capability.name).map { entities ->
            entities.map { entity ->
                val hasKey = secretStorage.hasSecret(entity.secretKeyRef)
                val preview = secretStorage.getMaskedPreview(entity.secretKeyRef)
                entity.toConfig(hasApiKey = hasKey, apiKeyMaskedPreview = preview)
            }
        }

    override suspend fun getProviderById(id: String): AiProviderConfig? {
        val entity = aiProviderDao.getById(id) ?: return null
        val hasKey = secretStorage.hasSecret(entity.secretKeyRef)
        val preview = secretStorage.getMaskedPreview(entity.secretKeyRef)
        return entity.toConfig(hasApiKey = hasKey, apiKeyMaskedPreview = preview)
    }

    override suspend fun getDefaultProvider(capability: AiCapability): AiProviderConfig? {
        val entity = aiProviderDao.getDefaultOrFirstEnabled(capability.name) ?: return null
        val hasKey = secretStorage.hasSecret(entity.secretKeyRef)
        val preview = secretStorage.getMaskedPreview(entity.secretKeyRef)
        return entity.toConfig(hasApiKey = hasKey, apiKeyMaskedPreview = preview)
    }

    override suspend fun saveProvider(request: AiProviderSaveRequest): AppResult<AiProviderConfig> {
        val now = clockProvider.nowUtcMillis()
        val providerId = request.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val secretRef = OpenAiRequestSupport.secretKeyId(providerId)

        val trimmedKey = request.apiKeyInput?.trim()
        if (request.clearApiKey) {
            when (val del = secretStorage.deleteSecret(secretRef)) {
                is AppResult.Error -> return del
                is AppResult.Success -> Unit
            }
        } else if (!trimmedKey.isNullOrEmpty()) {
            when (val saveKey = secretStorage.saveSecret(secretRef, trimmedKey)) {
                is AppResult.Error -> return saveKey
                is AppResult.Success -> Unit
            }
        }

        return runDbResult {
            val existing = aiProviderDao.getById(providerId)
            val createdAt = existing?.createdAtUtc ?: now
            val config = AiProviderConfig(
                id = providerId,
                providerName = request.providerName,
                baseUrl = request.baseUrl,
                capability = request.capability,
                defaultModelId = request.defaultModelId,
                timeoutSeconds = request.timeoutSeconds,
                maxTokens = request.maxTokens,
                temperature = request.temperature,
                customHeadersJson = request.customHeadersJson,
                customParamsJson = request.customParamsJson,
                isEnabled = request.isEnabled,
                isDefault = request.isDefault,
                supportsModelListing = request.supportsModelListing,
                hasApiKey = secretStorage.hasSecret(secretRef),
                apiKeyMaskedPreview = secretStorage.getMaskedPreview(secretRef),
                createdAtUtc = createdAt,
                updatedAtUtc = now,
            )
            transactionRunner.runInTransaction {
                if (request.isDefault) {
                    aiProviderDao.clearDefaultForCapability(request.capability.name, now)
                }
                aiProviderDao.upsert(config.toEntity(secretRef))
            }
            config
        }
    }

    override suspend fun deleteProvider(id: String): AppResult<Unit> = runDbResult {
        val existing = aiProviderDao.getById(id)
        val secretRef = existing?.secretKeyRef ?: OpenAiRequestSupport.secretKeyId(id)
        secretStorage.deleteSecret(secretRef)
        preferencesDataSource.clearSlotReferencesToProvider(id)
        aiProviderDao.deleteById(id)
    }

    override suspend fun setEnabled(id: String, enabled: Boolean): AppResult<Unit> = runDbResult {
        aiProviderDao.setEnabled(id, enabled, clockProvider.nowUtcMillis())
    }

    override suspend fun setDefault(id: String): AppResult<Unit> = runDbResult {
        val entity = aiProviderDao.getById(id)
            ?: throw IllegalStateException("Provider $id not found")
        val now = clockProvider.nowUtcMillis()
        transactionRunner.runInTransaction {
            aiProviderDao.clearDefaultForCapability(entity.capability, now)
            aiProviderDao.markAsDefault(id, now)
        }
    }

    override fun observeSlotAssignments(): Flow<List<AiSlotAssignment>> =
        preferencesDataSource.slotAssignmentsFlow

    override suspend fun getSlotAssignment(slot: AiFeatureSlot): AiSlotAssignment? =
        preferencesDataSource.slotAssignmentsFlow.first().firstOrNull { it.slot == slot }

    override suspend fun setSlotAssignment(assignment: AiSlotAssignment): AppResult<Unit> = runDbResult {
        preferencesDataSource.setSlotAssignment(assignment)
    }
}

@Singleton
class ContentProviderRepositoryImpl @Inject constructor(
    private val contentProviderDao: ContentProviderDao,
    private val registry: ContentProviderRegistry,
    private val clockProvider: ClockProvider,
) : ContentProviderRepository {

    override fun observeAllProviders(): Flow<List<ContentProviderConfig>> =
        contentProviderDao.observeAll().map { rows -> rows.map { it.toModel() } }

    override fun observeProvidersByType(type: ContentType): Flow<List<ContentProviderConfig>> =
        contentProviderDao.observeByType(type.name).map { rows -> rows.map { it.toModel() } }

    override suspend fun setProviderEnabled(providerId: String, enabled: Boolean): AppResult<Unit> =
        runDbResult {
            contentProviderDao.setEnabled(providerId, enabled)
        }

    override suspend fun syncRegisteredProviders(): AppResult<Unit> = runDbResult {
        val now = clockProvider.nowUtcMillis()
        val entities = registry.getAllProviders().map { adapter ->
            val descriptor = adapter.descriptor
            val existing = contentProviderDao.getById(descriptor.providerId)
            descriptor.copy(
                isEnabled = existing?.isEnabled ?: descriptor.isEnabled,
                lastSyncedAtUtc = existing?.lastSyncedAtUtc ?: now,
            ).toEntity()
        }
        contentProviderDao.upsertAll(entities)
    }

    override suspend fun markProviderSynced(providerId: String, syncedAtUtc: Long): AppResult<Unit> =
        runDbResult {
            contentProviderDao.updateLastSyncedAt(providerId, syncedAtUtc)
        }
}

@Singleton
class LearningContentRepositoryImpl @Inject constructor(
    private val learningContentDao: LearningContentDao,
    private val transactionRunner: DatabaseTransactionRunner,
    private val clockProvider: ClockProvider,
) : LearningContentRepository {

    override fun observeRecentContents(limit: Int): Flow<List<UnifiedContentItem>> =
        learningContentDao.observeRecent(limit).map { rows -> rows.map { it.toModel() } }

    override fun observeContentsByType(type: ContentType, level: CefrLevel?): Flow<List<UnifiedContentItem>> {
        val flow = if (level == null) {
            learningContentDao.observeByType(type.name)
        } else {
            learningContentDao.observeByTypeAndLevel(type.name, level.name)
        }
        return flow.map { rows -> rows.map { it.toModel() } }
    }

    override fun observeFilteredContents(
        type: ContentType,
        providerId: String?,
        level: CefrLevel?,
        query: String,
    ): Flow<List<UnifiedContentItem>> =
        learningContentDao.observeFiltered(
            contentType = type.name,
            providerId = providerId,
            level = level?.name,
            query = query,
        ).map { rows -> rows.map { it.toModel() } }

    override fun observeContentById(contentId: String): Flow<UnifiedContentItem?> =
        learningContentDao.observeById(contentId).map { it?.toModel() }

    override suspend fun getContentById(contentId: String): UnifiedContentItem? =
        learningContentDao.getById(contentId)?.toModel()

    override suspend fun upsertContents(items: List<UnifiedContentItem>): AppResult<Unit> = runDbResult {
        val now = clockProvider.nowUtcMillis()
        transactionRunner.runInTransaction {
            val entities = items.map { item ->
                val existing = learningContentDao.getById(item.contentId)
                val mergedLevel = if (existing != null && existing.isLevelAiEstimated) {
                    CefrLevel.entries.firstOrNull { it.name == existing.level } ?: item.level
                } else {
                    item.level
                }
                item.copy(
                    level = mergedLevel,
                    localBodyPath = existing?.localBodyPath ?: item.localBodyPath,
                    cacheStatus = existing?.cacheStatus?.let { status ->
                        ContentCacheStatus.entries.firstOrNull { it.name == status }
                    } ?: item.cacheStatus,
                    isLevelAiEstimated = existing?.isLevelAiEstimated ?: item.isLevelAiEstimated,
                    updatedAtUtc = if (item.updatedAtUtc > 0L) item.updatedAtUtc else now,
                ).toEntity(
                    createdAtUtc = existing?.createdAtUtc ?: now,
                    lastAccessedAtUtc = existing?.lastAccessedAtUtc,
                )
            }
            learningContentDao.upsertAll(entities)
        }
    }

    override suspend fun updateCacheMetadata(
        contentId: String,
        localBodyPath: String?,
        cacheStatus: ContentCacheStatus,
        bodyUrl: String?,
    ): AppResult<Unit> = runDbResult {
        learningContentDao.updateCacheMetadata(
            contentId = contentId,
            localBodyPath = localBodyPath,
            cacheStatus = cacheStatus.name,
            bodyUrl = bodyUrl,
            updatedAtUtc = clockProvider.nowUtcMillis(),
        )
    }

    override suspend fun updateEstimatedLevel(
        contentId: String,
        level: CefrLevel,
        isAiEstimated: Boolean,
    ): AppResult<Unit> = runDbResult {
        learningContentDao.updateEstimatedLevel(
            contentId = contentId,
            level = level.name,
            isAiEstimated = isAiEstimated,
            updatedAtUtc = clockProvider.nowUtcMillis(),
        )
    }
}

@Singleton
class VocabularyRepositoryImpl @Inject constructor(
    private val vocabularyDao: VocabularyDao,
    private val vocabularyReviewDao: VocabularyReviewDao,
    private val dailyStatisticsDao: DailyStatisticsDao,
    private val preferencesDataSource: UserPreferencesDataSource,
    private val transactionRunner: DatabaseTransactionRunner,
    private val clockProvider: ClockProvider,
) : VocabularyRepository {

    override fun observeAllWords(): Flow<List<VocabularyWord>> =
        vocabularyDao.observeAll().map { rows -> rows.map { it.toModel() } }

    override fun observeDueWords(nowUtcMillis: Long): Flow<List<VocabularyWord>> =
        vocabularyDao.observeDueWords(nowUtcMillis).map { rows -> rows.map { it.toModel() } }

    override fun observeDueReviewWords(nowUtcMillis: Long): Flow<List<VocabularyWord>> =
        vocabularyDao.observeDueReviewWords(nowUtcMillis).map { rows -> rows.map { it.toModel() } }

    override fun observeNewWords(): Flow<List<VocabularyWord>> =
        vocabularyDao.observeNewWords().map { rows -> rows.map { it.toModel() } }

    override fun observeExtraPracticeWords(nowUtcMillis: Long, limit: Int): Flow<List<VocabularyWord>> =
        vocabularyDao.observeExtraPracticeWords(nowUtcMillis, limit).map { rows -> rows.map { it.toModel() } }

    override fun observeDueWordCount(nowUtcMillis: Long): Flow<Int> =
        vocabularyDao.observeDueWordCount(nowUtcMillis)

    override fun observeTotalWordCount(): Flow<Int> =
        vocabularyDao.observeTotalCount()

    override fun observeFavoriteWords(): Flow<List<VocabularyWord>> =
        vocabularyDao.observeFavorites().map { rows -> rows.map { it.toModel() } }

    override fun observeTodayReviewedCount(startOfDayUtc: Long, endOfDayUtc: Long): Flow<Int> =
        vocabularyReviewDao.observeReviewedWordCountInRange(startOfDayUtc, endOfDayUtc)

    override fun observeReviewHistory(wordId: String): Flow<List<VocabularyReview>> =
        vocabularyReviewDao.observeByWordId(wordId).map { rows -> rows.map { it.toModel() } }

    override suspend fun getWordById(wordId: String): VocabularyWord? =
        vocabularyDao.getById(wordId)?.toModel()

    override suspend fun getWordByNormalized(normalizedWord: String): VocabularyWord? =
        vocabularyDao.getByNormalizedWord(normalizedWord)?.toModel()

    override suspend fun saveWord(word: VocabularyWord): AppResult<VocabularyWord> = runDbResult {
        vocabularyDao.upsert(word.toEntity())
        word
    }

    override suspend fun toggleFavorite(wordId: String, isFavorite: Boolean): AppResult<Unit> = runDbResult {
        vocabularyDao.updateFavorite(wordId, isFavorite)
    }

    override suspend fun submitReview(
        updatedWord: VocabularyWord,
        review: VocabularyReview,
        isCorrect: Boolean,
        isFirstReview: Boolean,
    ): AppResult<Unit> = runDbResult {
        val now = clockProvider.nowUtcMillis()
        val goalMinutes = preferencesDataSource.preferencesFlow.first().dailyGoalMinutes
        val localDate = UtcTimeFormatter.toLocalDate(review.reviewedAtUtc, clockProvider.zoneId())
        val dateKey = localDate.toString()
        val epochDay = localDate.toEpochDay()

        transactionRunner.runInTransaction {
            vocabularyDao.upsert(updatedWord.toEntity())
            vocabularyReviewDao.insert(review.toEntity())

            val current = dailyStatisticsDao.getByDate(dateKey) ?: DailyStatisticsEntity(
                dateUtc = dateKey,
                dateEpochDayUtc = epochDay,
                goalMinutesSnapshot = goalMinutes,
                updatedAtUtc = now,
            )
            dailyStatisticsDao.upsert(
                current.copy(
                    wordsReviewed = current.wordsReviewed + 1,
                    wordsLearned = current.wordsLearned + if (isFirstReview) 1 else 0,
                    goalMinutesSnapshot = goalMinutes,
                    updatedAtUtc = now,
                ),
            )
        }
    }

    override suspend fun saveAiMnemonic(wordId: String, mnemonicJson: String): AppResult<Unit> = runDbResult {
        vocabularyDao.updateAiMnemonic(wordId, mnemonicJson)
    }

    override suspend fun saveAudioCachePath(wordId: String, audioCachePath: String): AppResult<Unit> = runDbResult {
        vocabularyDao.updateAudioCachePath(wordId, audioCachePath)
    }
}

@Singleton
class LearningSessionRepositoryImpl @Inject constructor(
    private val sessionDao: LearningSessionDao,
    private val dailyStatisticsDao: DailyStatisticsDao,
    private val learningContentDao: LearningContentDao,
    private val preferencesDataSource: UserPreferencesDataSource,
    private val transactionRunner: DatabaseTransactionRunner,
    private val clockProvider: ClockProvider,
) : LearningSessionRepository {

    override fun observeRecentSessions(limit: Int): Flow<List<LearningSession>> =
        sessionDao.observeRecent(limit).map { rows -> rows.map { it.toModel() } }

    override suspend fun recordSession(session: LearningSession): AppResult<Unit> = runDbResult {
        val now = clockProvider.nowUtcMillis()
        val goalMinutes = preferencesDataSource.preferencesFlow.first().dailyGoalMinutes
        val localDate = UtcTimeFormatter.toLocalDate(session.startedAtUtc, clockProvider.zoneId())
        val dateKey = localDate.toString()
        val epochDay = localDate.toEpochDay()

        transactionRunner.runInTransaction {
            sessionDao.insert(session.toEntity())
            session.contentId?.let { contentId ->
                learningContentDao.updateLastAccessed(contentId, now)
            }
            val current = dailyStatisticsDao.getByDate(dateKey) ?: DailyStatisticsEntity(
                dateUtc = dateKey,
                dateEpochDayUtc = epochDay,
                goalMinutesSnapshot = goalMinutes,
                updatedAtUtc = now,
            )
            val addSec = session.durationSeconds.coerceAtLeast(0L)
            val newTotal = current.totalStudySeconds + addSec
            val updated = current.copy(
                totalStudySeconds = newTotal,
                readingSeconds = current.readingSeconds + if (session.module == LearningModule.READING) addSec else 0L,
                listeningSeconds = current.listeningSeconds + if (session.module == LearningModule.LISTENING) addSec else 0L,
                moviesSeconds = current.moviesSeconds + if (session.module == LearningModule.MOVIES) addSec else 0L,
                vocabularySeconds = current.vocabularySeconds + if (session.module == LearningModule.VOCABULARY) addSec else 0L,
                aiTutorSeconds = current.aiTutorSeconds + if (session.module == LearningModule.AI_TUTOR) addSec else 0L,
                listeningMinutes = ((current.listeningSeconds + if (session.module == LearningModule.LISTENING) addSec else 0L) / 60L).toInt(),
                goalMinutesSnapshot = goalMinutes,
                goalAchieved = newTotal >= goalMinutes * 60L,
                updatedAtUtc = now,
            )
            dailyStatisticsDao.upsert(updated)
        }
    }
}

@Singleton
class DashboardRepositoryImpl @Inject constructor(
    private val userSettingsRepository: UserSettingsRepository,
    private val dailyStatisticsDao: DailyStatisticsDao,
    private val vocabularyDao: VocabularyDao,
    private val learningContentDao: LearningContentDao,
    private val learningSessionDao: LearningSessionDao,
    private val clockProvider: ClockProvider,
) : DashboardRepository {

    override fun observeDashboardSummary(): Flow<DashboardSummary> {
        val localDate = clockProvider.currentLocalDate()
        val todayKey = localDate.toString()
        val todayEpochDay = localDate.toEpochDay()
        val nowMillis = clockProvider.nowUtcMillis()

        val firstTriple = combine(
            userSettingsRepository.observeSettings(),
            dailyStatisticsDao.observeByDate(todayKey),
            dailyStatisticsDao.observeActiveDaysDescending(),
        ) { settings, todayRow, activeDays ->
            Triple(settings, todayRow, activeDays)
        }

        val secondTriple = combine(
            vocabularyDao.observeDueWordCount(nowMillis),
            vocabularyDao.observeTotalCount(),
            learningContentDao.observeRecent(5),
        ) { dueCount, totalVocab, recentContents ->
            Triple(dueCount, totalVocab, recentContents)
        }

        return combine(
            firstTriple,
            secondTriple,
            learningSessionDao.observeRecent(5),
        ) { (settings, todayRow, activeDays), (dueCount, totalVocab, recentContents), recentSessions ->
            val todayStudySeconds = todayRow?.totalStudySeconds ?: 0L
            val goalSeconds = (settings.dailyGoalMinutes.coerceAtLeast(1) * 60L).toFloat()
            val progressFraction = (todayStudySeconds / goalSeconds).coerceIn(0f, 1f)
            val streakDays = calculateConsecutiveStreak(
                activeEpochDaysDescending = activeDays.map { it.dateEpochDayUtc },
                todayEpochDay = todayEpochDay,
            )
            val mappedContents = recentContents.map { it.toModel() }
            val mappedSessions = recentSessions.map { it.toModel() }
            val hasAnyData = todayStudySeconds > 0L ||
                streakDays > 0 ||
                totalVocab > 0 ||
                mappedContents.isNotEmpty() ||
                mappedSessions.isNotEmpty() ||
                (todayRow?.wordsReviewed ?: 0) > 0

            DashboardSummary(
                todayStudySeconds = todayStudySeconds,
                dailyGoalMinutes = settings.dailyGoalMinutes,
                progressFraction = progressFraction,
                streakDays = streakDays,
                dueReviewCount = dueCount,
                recentContents = mappedContents,
                recentSessions = mappedSessions,
                totalVocabularyCount = totalVocab,
                hasAnyLearningData = hasAnyData,
                todayReadingSeconds = todayRow?.readingSeconds ?: 0L,
                todayVocabularySeconds = todayRow?.vocabularySeconds ?: 0L,
                todayWordsReviewed = todayRow?.wordsReviewed ?: 0,
                todayWordsLearned = todayRow?.wordsLearned ?: 0,
                dailyReviewTarget = settings.dailyReviewTarget,
            )
        }
    }

    internal fun calculateConsecutiveStreak(
        activeEpochDaysDescending: List<Long>,
        todayEpochDay: Long,
    ): Int {
        if (activeEpochDaysDescending.isEmpty()) return 0
        val distinctSorted = activeEpochDaysDescending.distinct().sortedDescending()
        val anchor = when (distinctSorted.first()) {
            todayEpochDay -> todayEpochDay
            todayEpochDay - 1 -> todayEpochDay - 1
            else -> return 0
        }
        var streak = 0
        var expected = anchor
        for (day in distinctSorted) {
            if (day == expected) {
                streak++
                expected--
            } else if (day < expected) {
                break
            }
        }
        return streak
    }
}

@Singleton
class StatisticsRepositoryImpl @Inject constructor(
    private val dailyStatisticsDao: DailyStatisticsDao,
    private val vocabularyDao: VocabularyDao,
    private val vocabularyReviewDao: VocabularyReviewDao,
    private val readingProgressDao: ReadingProgressDao,
    private val listeningProgressDao: ListeningProgressDao,
    private val errorRecordDao: ErrorRecordDao,
    private val clockProvider: ClockProvider,
) : StatisticsRepository {

    override fun observeStatisticsOverview(): Flow<StatisticsOverview> {
        val localDate = clockProvider.currentLocalDate()
        val todayKey = localDate.toString()
        val todayEpochDay = localDate.toEpochDay()
        val nowMillis = clockProvider.nowUtcMillis()

        val firstGroup = combine(
            dailyStatisticsDao.observeTotalStudySeconds(),
            dailyStatisticsDao.observeByDate(todayKey),
            dailyStatisticsDao.observeActiveDaysDescending(),
            dailyStatisticsDao.observeRecentDays(14),
        ) { totalSeconds, todayRow, activeDays, recentDays ->
            Quad(totalSeconds, todayRow?.totalStudySeconds ?: 0L, activeDays, recentDays)
        }

        val secondGroup = combine(
            vocabularyDao.observeTotalCount(),
            vocabularyDao.observeDueWordCount(nowMillis),
            vocabularyReviewDao.observeTotalReviewCount(),
            readingProgressDao.observeCompletedCount(),
        ) { totalVocab, dueVocab, reviews, readings ->
            Quad(totalVocab, dueVocab, reviews, readings)
        }

        return combine(
            firstGroup,
            secondGroup,
            listeningProgressDao.observeTotalListeningSeconds(),
            errorRecordDao.observeTotalCount(),
        ) { stats1, stats2, listeningSeconds, errorsCount ->
            val streak = calculateStreak(stats1.third.map { it.dateEpochDayUtc }, todayEpochDay)
            StatisticsOverview(
                totalStudySeconds = stats1.first,
                todayStudySeconds = stats1.second,
                streakDays = streak,
                totalVocabularyCount = stats2.first,
                dueVocabularyCount = stats2.second,
                totalWordsReviewed = stats2.third,
                completedReadingsCount = stats2.fourth,
                totalListeningSeconds = listeningSeconds,
                totalErrorsCount = errorsCount,
                recentDailyStats = stats1.fourth.map { it.toModel() },
            )
        }
    }

    override fun observeDailyStatistics(limit: Int): Flow<List<DailyStatistic>> =
        dailyStatisticsDao.observeRecentDays(limit).map { rows -> rows.map { it.toModel() } }

    override suspend fun recordError(error: ErrorRecord): AppResult<Unit> = runDbResult {
        errorRecordDao.insert(error.toEntity())
    }

    private fun calculateStreak(activeEpochDaysDescending: List<Long>, todayEpochDay: Long): Int {
        if (activeEpochDaysDescending.isEmpty()) return 0
        val distinct = activeEpochDaysDescending.distinct().sortedDescending()
        var expected = when (distinct.first()) {
            todayEpochDay -> todayEpochDay
            todayEpochDay - 1 -> todayEpochDay - 1
            else -> return 0
        }
        var streak = 0
        for (day in distinct) {
            if (day == expected) {
                streak++
                expected--
            } else if (day < expected) {
                break
            }
        }
        return streak
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}

@Singleton
class FavoriteRepositoryImpl @Inject constructor(
    private val favoriteDao: FavoriteDao,
    private val clockProvider: ClockProvider,
) : FavoriteRepository {
    override fun observeFavorites(): Flow<List<FavoriteItem>> =
        favoriteDao.observeAll().map { rows -> rows.map { it.toModel() } }

    override fun observeFavoriteIds(targetType: FavoriteTargetType): Flow<Set<String>> =
        favoriteDao.observeFavoriteIds(targetType.name).map { it.toSet() }

    override fun observeIsFavorite(targetType: FavoriteTargetType, targetId: String): Flow<Boolean> =
        favoriteDao.observeIsFavorite(targetType.name, targetId)

    override suspend fun addFavorite(item: FavoriteItem): AppResult<Unit> = runDbResult {
        favoriteDao.insert(item.toEntity())
    }

    override suspend fun removeFavorite(favoriteId: String): AppResult<Unit> = runDbResult {
        favoriteDao.deleteById(favoriteId)
    }

    override suspend fun toggleFavorite(
        targetType: FavoriteTargetType,
        targetId: String,
        contentId: String?,
        title: String,
        subtitle: String?,
    ): AppResult<Boolean> = runDbResult {
        val currentlyFav = favoriteDao.isFavorite(targetType.name, targetId)
        if (currentlyFav) {
            favoriteDao.deleteByTarget(targetType.name, targetId)
            false
        } else {
            favoriteDao.insert(
                FavoriteItem(
                    favoriteId = "${targetType.name}_$targetId",
                    targetType = targetType,
                    targetId = targetId,
                    contentId = contentId,
                    title = title,
                    subtitle = subtitle,
                    createdAtUtc = clockProvider.nowUtcMillis(),
                ).toEntity(),
            )
            true
        }
    }
}

internal inline fun <T> runDbResult(block: () -> T): AppResult<T> =
    runCatchingResult(
        errorMapper = { t ->
            AppError.Database(
                userMessage = "Database operation failed.",
                technicalDetail = SecretRedactor.redact(t.message ?: t.toString()),
                causeThrowable = t,
            )
        },
        block = block,
    )
