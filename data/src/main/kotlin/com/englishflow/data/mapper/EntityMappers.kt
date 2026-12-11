package com.englishflow.data.mapper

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
import com.englishflow.core.database.entity.ReadingProgressEntity
import com.englishflow.core.database.entity.UserSettingsEntity
import com.englishflow.core.database.entity.VocabularyEntity
import com.englishflow.core.database.entity.VocabularyReviewEntity
import com.englishflow.core.datastore.UserPreferencesSnapshot
import com.englishflow.core.model.ActiveSessionCheckpoint
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiNoteStatus
import com.englishflow.core.model.AiNoteType
import com.englishflow.core.model.AiProviderConfig
import com.englishflow.core.model.AiReadingNote
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentCacheStatus
import com.englishflow.core.model.ContentFeature
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.DailyStatistic
import com.englishflow.core.model.DictionaryEntry
import com.englishflow.core.model.DictionaryMeaning
import com.englishflow.core.model.ErrorRecord
import com.englishflow.core.model.FavoriteItem
import com.englishflow.core.model.FavoriteTargetType
import com.englishflow.core.model.LearningModule
import com.englishflow.core.model.LearningSession
import com.englishflow.core.model.ReadingProgress
import com.englishflow.core.model.ReviewAlgorithm
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.model.UserSettings
import com.englishflow.core.model.VocabularyReview
import com.englishflow.core.model.VocabularyWord
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

fun AiProviderEntity.toConfig(
    hasApiKey: Boolean,
    apiKeyMaskedPreview: String?,
): AiProviderConfig = AiProviderConfig(
    id = id,
    providerName = providerName,
    baseUrl = baseUrl,
    capability = AiCapability.entries.firstOrNull { it.name == capability } ?: AiCapability.LLM,
    defaultModelId = defaultModelId,
    timeoutSeconds = timeoutSeconds,
    maxTokens = maxTokens,
    temperature = temperature,
    customHeadersJson = customHeadersJson,
    customParamsJson = customParamsJson,
    isEnabled = isEnabled,
    isDefault = isDefault,
    supportsModelListing = supportsModelListing,
    hasApiKey = hasApiKey,
    apiKeyMaskedPreview = apiKeyMaskedPreview,
    createdAtUtc = createdAtUtc,
    updatedAtUtc = updatedAtUtc,
)

fun AiProviderConfig.toEntity(secretKeyRef: String): AiProviderEntity = AiProviderEntity(
    id = id,
    providerName = providerName,
    baseUrl = baseUrl,
    capability = capability.name,
    defaultModelId = defaultModelId,
    timeoutSeconds = timeoutSeconds,
    maxTokens = maxTokens,
    temperature = temperature,
    customHeadersJson = customHeadersJson,
    customParamsJson = customParamsJson,
    isEnabled = isEnabled,
    isDefault = isDefault,
    supportsModelListing = supportsModelListing,
    secretKeyRef = secretKeyRef,
    createdAtUtc = createdAtUtc,
    updatedAtUtc = updatedAtUtc,
)

fun ContentProviderEntity.toModel(): ContentProviderConfig = ContentProviderConfig(
    providerId = providerId,
    displayName = displayName,
    providerType = ContentType.entries.firstOrNull { it.name == providerType } ?: ContentType.READING,
    baseUrl = baseUrl,
    supportedTypes = supportedTypesCsv
        .split(",")
        .mapNotNull { token -> ContentType.entries.firstOrNull { it.name == token.trim() } }
        .toSet(),
    licenseNote = licenseNote,
    accessPolicy = accessPolicy,
    requiresWebFallback = requiresWebFallback,
    isEnabled = isEnabled,
    statusNote = statusNote,
    lastSyncedAtUtc = lastSyncedAtUtc,
)

fun ContentProviderConfig.toEntity(): ContentProviderEntity = ContentProviderEntity(
    providerId = providerId,
    displayName = displayName,
    providerType = providerType.name,
    baseUrl = baseUrl,
    supportedTypesCsv = supportedTypes.joinToString(",") { it.name },
    licenseNote = licenseNote,
    accessPolicy = accessPolicy,
    requiresWebFallback = requiresWebFallback,
    isEnabled = isEnabled,
    statusNote = statusNote,
    lastSyncedAtUtc = lastSyncedAtUtc,
)

fun LearningContentEntity.toModel(): UnifiedContentItem = UnifiedContentItem(
    contentId = contentId,
    providerId = providerId,
    title = title,
    description = description,
    language = language,
    level = CefrLevel.entries.firstOrNull { it.name == level } ?: CefrLevel.UNKNOWN,
    contentType = ContentType.entries.firstOrNull { it.name == contentType } ?: ContentType.READING,
    sourceUrl = sourceUrl,
    thumbnailUrl = thumbnailUrl,
    publishedAt = publishedAt,
    license = license,
    attribution = attribution,
    author = author,
    duration = duration,
    availableFeatures = availableFeaturesCsv
        .split(",")
        .mapNotNull { token -> ContentFeature.entries.firstOrNull { it.name == token.trim() } }
        .toSet(),
    externalId = externalId,
    bodyUrl = bodyUrl,
    localBodyPath = localBodyPath,
    cacheStatus = ContentCacheStatus.entries.firstOrNull { it.name == cacheStatus } ?: ContentCacheStatus.METADATA_ONLY,
    isLevelAiEstimated = isLevelAiEstimated,
    updatedAtUtc = updatedAtUtc,
)

fun UnifiedContentItem.toEntity(
    createdAtUtc: Long,
    lastAccessedAtUtc: Long? = null,
): LearningContentEntity = LearningContentEntity(
    contentId = contentId,
    providerId = providerId,
    title = title,
    description = description,
    language = language,
    level = level.name,
    contentType = contentType.name,
    sourceUrl = sourceUrl,
    thumbnailUrl = thumbnailUrl,
    publishedAt = publishedAt,
    license = license,
    attribution = attribution,
    author = author,
    duration = duration,
    availableFeaturesCsv = availableFeatures.joinToString(",") { it.name },
    lastAccessedAtUtc = lastAccessedAtUtc,
    createdAtUtc = createdAtUtc,
    externalId = externalId,
    bodyUrl = bodyUrl,
    localBodyPath = localBodyPath,
    cacheStatus = cacheStatus.name,
    isLevelAiEstimated = isLevelAiEstimated,
    updatedAtUtc = updatedAtUtc,
)

fun ReadingProgressEntity.toModel(): ReadingProgress = ReadingProgress(
    contentId = contentId,
    scrollPosition = scrollPosition,
    progressPercent = progressPercent,
    lastReadParagraphIndex = lastReadParagraphIndex,
    totalReadSeconds = totalReadSeconds,
    isCompleted = isCompleted,
    lastReadAtUtc = lastReadAtUtc,
    currentChapter = currentChapter,
)

fun ReadingProgress.toEntity(): ReadingProgressEntity = ReadingProgressEntity(
    contentId = contentId,
    scrollPosition = scrollPosition,
    progressPercent = progressPercent,
    lastReadParagraphIndex = lastReadParagraphIndex,
    totalReadSeconds = totalReadSeconds,
    isCompleted = isCompleted,
    lastReadAtUtc = lastReadAtUtc,
    currentChapter = currentChapter,
)

fun UserPreferencesSnapshot.toUserSettings(updatedAtUtc: Long = 0L): UserSettings = UserSettings(
    id = 1,
    dailyGoalMinutes = dailyGoalMinutes,
    dailyReviewTarget = dailyReviewTarget,
    themeMode = themeMode,
    appLanguage = appLanguage,
    preferredReviewAlgorithm = preferredReviewAlgorithm,
    onboardingCompleted = onboardingCompleted,
    updatedAtUtc = updatedAtUtc,
)

fun UserSettings.toEntity(): UserSettingsEntity = UserSettingsEntity(
    id = id,
    dailyGoalMinutes = dailyGoalMinutes,
    dailyReviewTarget = dailyReviewTarget,
    themeMode = themeMode.name,
    appLanguage = appLanguage.name,
    preferredReviewAlgorithm = preferredReviewAlgorithm.name,
    onboardingCompleted = onboardingCompleted,
    updatedAtUtc = updatedAtUtc,
)

fun UserSettingsEntity.toModel(): UserSettings = UserSettings(
    id = id,
    dailyGoalMinutes = dailyGoalMinutes,
    dailyReviewTarget = dailyReviewTarget,
    themeMode = AppThemeMode.entries.firstOrNull { it.name == themeMode } ?: AppThemeMode.SYSTEM,
    appLanguage = AppLanguage.entries.firstOrNull { it.name == appLanguage } ?: AppLanguage.SYSTEM,
    preferredReviewAlgorithm = ReviewAlgorithm.entries.firstOrNull { it.name == preferredReviewAlgorithm }
        ?: ReviewAlgorithm.SM2,
    onboardingCompleted = onboardingCompleted,
    updatedAtUtc = updatedAtUtc,
)

fun LearningSessionEntity.toModel(): LearningSession = LearningSession(
    sessionId = sessionId,
    module = LearningModule.entries.firstOrNull { it.name == module } ?: LearningModule.HOME,
    contentId = contentId,
    contentTitle = contentTitle,
    startedAtUtc = startedAtUtc,
    endedAtUtc = endedAtUtc,
    durationSeconds = durationSeconds,
    completed = completed,
)

fun LearningSession.toEntity(): LearningSessionEntity = LearningSessionEntity(
    sessionId = sessionId,
    module = module.name,
    contentId = contentId,
    contentTitle = contentTitle,
    startedAtUtc = startedAtUtc,
    endedAtUtc = endedAtUtc,
    durationSeconds = durationSeconds,
    completed = completed,
)

fun DailyStatisticsEntity.toModel(): DailyStatistic = DailyStatistic(
    dateUtc = dateUtc,
    dateEpochDayUtc = dateEpochDayUtc,
    totalStudySeconds = totalStudySeconds,
    readingSeconds = readingSeconds,
    listeningSeconds = listeningSeconds,
    moviesSeconds = moviesSeconds,
    vocabularySeconds = vocabularySeconds,
    aiTutorSeconds = aiTutorSeconds,
    wordsReviewed = wordsReviewed,
    wordsLearned = wordsLearned,
    articlesRead = articlesRead,
    listeningMinutes = listeningMinutes,
    errorCount = errorCount,
    goalMinutesSnapshot = goalMinutesSnapshot,
    goalAchieved = goalAchieved,
    updatedAtUtc = updatedAtUtc,
)

fun VocabularyEntity.toModel(): VocabularyWord = VocabularyWord(
    wordId = wordId,
    word = word,
    normalizedWord = normalizedWord,
    phoneticUk = phoneticUk,
    phoneticUs = phoneticUs,
    meaningZh = meaningZh,
    meaningEn = meaningEn,
    examplesJson = examplesJson,
    phrasesJson = phrasesJson,
    partOfSpeech = partOfSpeech,
    audioUrlUk = audioUrlUk,
    audioUrlUs = audioUrlUs,
    sourceContentId = sourceContentId,
    isFavorite = isFavorite,
    reviewAlgorithm = ReviewAlgorithm.entries.firstOrNull { it.name == reviewAlgorithm } ?: ReviewAlgorithm.SM2,
    stability = stability,
    difficulty = difficulty,
    repetitions = repetitions,
    intervalDays = intervalDays,
    easeFactor = easeFactor,
    nextReviewAtUtc = nextReviewAtUtc,
    lastReviewedAtUtc = lastReviewedAtUtc,
    createdAtUtc = createdAtUtc,
    synonymsJson = synonymsJson,
    antonymsJson = antonymsJson,
    sourceTitle = sourceTitle,
    aiMnemonicJson = aiMnemonicJson,
    totalReviewsCount = totalReviewsCount,
    correctReviewsCount = correctReviewsCount,
    audioCachePath = audioCachePath,
)

fun VocabularyWord.toEntity(): VocabularyEntity = VocabularyEntity(
    wordId = wordId,
    word = word,
    normalizedWord = normalizedWord,
    phoneticUk = phoneticUk,
    phoneticUs = phoneticUs,
    meaningZh = meaningZh,
    meaningEn = meaningEn,
    examplesJson = examplesJson,
    phrasesJson = phrasesJson,
    partOfSpeech = partOfSpeech,
    audioUrlUk = audioUrlUk,
    audioUrlUs = audioUrlUs,
    sourceContentId = sourceContentId,
    isFavorite = isFavorite,
    reviewAlgorithm = reviewAlgorithm.name,
    stability = stability,
    difficulty = difficulty,
    repetitions = repetitions,
    intervalDays = intervalDays,
    easeFactor = easeFactor,
    nextReviewAtUtc = nextReviewAtUtc,
    lastReviewedAtUtc = lastReviewedAtUtc,
    createdAtUtc = createdAtUtc,
    synonymsJson = synonymsJson,
    antonymsJson = antonymsJson,
    sourceTitle = sourceTitle,
    aiMnemonicJson = aiMnemonicJson,
    totalReviewsCount = totalReviewsCount,
    correctReviewsCount = correctReviewsCount,
    audioCachePath = audioCachePath,
)

fun VocabularyReviewEntity.toModel(): VocabularyReview = VocabularyReview(
    reviewId = reviewId,
    wordId = wordId,
    rating = rating,
    reviewedAtUtc = reviewedAtUtc,
    previousIntervalDays = previousIntervalDays,
    nextIntervalDays = nextIntervalDays,
    elapsedDays = elapsedDays,
    responseDurationMs = responseDurationMs,
)

fun VocabularyReview.toEntity(): VocabularyReviewEntity = VocabularyReviewEntity(
    reviewId = reviewId,
    wordId = wordId,
    rating = rating,
    reviewedAtUtc = reviewedAtUtc,
    previousIntervalDays = previousIntervalDays,
    nextIntervalDays = nextIntervalDays,
    elapsedDays = elapsedDays,
    responseDurationMs = responseDurationMs,
)

fun ErrorRecord.toEntity(): ErrorRecordEntity = ErrorRecordEntity(
    errorId = errorId,
    module = module.name,
    category = category.name,
    contentId = contentId,
    sourceText = sourceText,
    correctedText = correctedText,
    explanation = explanation,
    recordedAtUtc = recordedAtUtc,
)

fun FavoriteEntity.toModel(): FavoriteItem = FavoriteItem(
    favoriteId = favoriteId,
    targetType = FavoriteTargetType.entries.firstOrNull { it.name == targetType } ?: FavoriteTargetType.CONTENT,
    targetId = targetId,
    contentId = contentId,
    title = title,
    subtitle = subtitle,
    note = note,
    createdAtUtc = createdAtUtc,
)

fun FavoriteItem.toEntity(): FavoriteEntity = FavoriteEntity(
    favoriteId = favoriteId,
    targetType = targetType.name,
    targetId = targetId,
    contentId = contentId,
    title = title,
    subtitle = subtitle,
    note = note,
    createdAtUtc = createdAtUtc,
)

fun DictionaryCacheEntity.toModel(json: Json): DictionaryEntry {
    val decodedMeanings = try {
        json.decodeFromString<List<DictionaryMeaning>>(meaningsJson)
    } catch (_: Exception) {
        emptyList()
    }
    return DictionaryEntry(
        word = word,
        normalizedWord = normalizedWord,
        phoneticUk = phoneticUk,
        phoneticUs = phoneticUs,
        audioUrlUk = audioUrlUk,
        audioUrlUs = audioUrlUs,
        meanings = decodedMeanings,
        translationZh = translationZh,
        license = license,
        attribution = attribution,
        sourceUrl = sourceUrl,
        fetchedAtUtc = fetchedAtUtc,
        fromCache = true,
    )
}

fun DictionaryEntry.toEntity(json: Json): DictionaryCacheEntity = DictionaryCacheEntity(
    normalizedWord = normalizedWord,
    word = word,
    phoneticUk = phoneticUk,
    phoneticUs = phoneticUs,
    audioUrlUk = audioUrlUk,
    audioUrlUs = audioUrlUs,
    meaningsJson = json.encodeToString(meanings),
    translationZh = translationZh,
    license = license,
    attribution = attribution,
    sourceUrl = sourceUrl,
    fetchedAtUtc = fetchedAtUtc,
)

fun AiReadingNoteEntity.toModel(): AiReadingNote = AiReadingNote(
    noteId = noteId,
    contentId = contentId,
    noteType = AiNoteType.entries.firstOrNull { it.name == noteType } ?: AiNoteType.WORD_EXPLAIN,
    sourceTextHash = sourceTextHash,
    sourceText = sourceText,
    resultText = resultText,
    providerName = providerName,
    modelId = modelId,
    status = AiNoteStatus.entries.firstOrNull { it.name == status } ?: AiNoteStatus.COMPLETED,
    completedSegments = completedSegments,
    totalSegments = totalSegments,
    createdAtUtc = createdAtUtc,
    updatedAtUtc = updatedAtUtc,
)

fun AiReadingNote.toEntity(): AiReadingNoteEntity = AiReadingNoteEntity(
    noteId = noteId,
    contentId = contentId,
    noteType = noteType.name,
    sourceTextHash = sourceTextHash,
    sourceText = sourceText,
    resultText = resultText,
    providerName = providerName,
    modelId = modelId,
    status = status.name,
    completedSegments = completedSegments,
    totalSegments = totalSegments,
    createdAtUtc = createdAtUtc,
    updatedAtUtc = updatedAtUtc,
)

fun ActiveLearningSessionEntity.toModel(): ActiveSessionCheckpoint = ActiveSessionCheckpoint(
    sessionId = sessionId,
    module = LearningModule.entries.firstOrNull { it.name == module } ?: LearningModule.HOME,
    contentId = contentId,
    contentTitle = contentTitle,
    startedAtUtc = startedAtUtc,
    lastHeartbeatUtc = lastHeartbeatUtc,
    accumulatedSeconds = accumulatedSeconds,
    isPaused = isPaused,
)

fun ActiveSessionCheckpoint.toEntity(): ActiveLearningSessionEntity = ActiveLearningSessionEntity(
    sessionId = sessionId,
    module = module.name,
    contentId = contentId,
    contentTitle = contentTitle,
    startedAtUtc = startedAtUtc,
    lastHeartbeatUtc = lastHeartbeatUtc,
    accumulatedSeconds = accumulatedSeconds,
    isPaused = isPaused,
)
