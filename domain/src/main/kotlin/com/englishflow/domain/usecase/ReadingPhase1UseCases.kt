package com.englishflow.domain.usecase

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.EnglishLemmatizer
import com.englishflow.core.common.EnglishTextTokenizer
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.DictionaryEntry
import com.englishflow.core.model.FavoriteTargetType
import com.englishflow.core.model.ParsedArticleBody
import com.englishflow.core.model.ReaderPreferences
import com.englishflow.core.model.ReadingProgress
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.model.VocabularyWord
import com.englishflow.domain.content.ContentProviderRegistry
import com.englishflow.domain.feature.ReadingEngineContract
import com.englishflow.domain.model.ContentQuery
import com.englishflow.domain.model.ProviderAvailability
import com.englishflow.domain.repository.ContentProviderRepository
import com.englishflow.domain.repository.DictionaryRepository
import com.englishflow.domain.repository.FavoriteRepository
import com.englishflow.domain.repository.LearningContentRepository
import com.englishflow.domain.repository.UserSettingsRepository
import com.englishflow.domain.repository.VocabularyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

data class ReadingCatalogSyncResult(
    val syncedItemsCount: Int,
    val hasNextPageByProvider: Map<String, Boolean>,
    val warnings: List<String>,
)

class SyncReadingCatalogUseCase @Inject constructor(
    private val contentProviderRegistry: ContentProviderRegistry,
    private val learningContentRepository: LearningContentRepository,
    private val contentProviderRepository: ContentProviderRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        providerIdFilter: String? = null,
        query: String? = null,
        page: Int = 1,
    ): AppResult<ReadingCatalogSyncResult> {
        val candidates = contentProviderRegistry.getProvidersForType(ContentType.READING)
            .filter { provider ->
                val matchesFilter = providerIdFilter == null || provider.descriptor.providerId == providerIdFilter
                matchesFilter && provider.availability() is ProviderAvailability.Available
            }

        if (candidates.isEmpty()) {
            return AppResult.Error(AppError.ProviderUnavailable("No online API-enabled reading providers available."))
        }

        val collected = mutableListOf<UnifiedContentItem>()
        val hasNext = linkedMapOf<String, Boolean>()
        val warnings = mutableListOf<String>()
        var lastError: AppError? = null

        for (provider in candidates) {
            val id = provider.descriptor.providerId
            when (val res = provider.fetchContents(ContentQuery(ContentType.READING, query = query, page = page, pageSize = 15))) {
                is AppResult.Success -> {
                    collected.addAll(res.value.items)
                    hasNext[id] = res.value.hasNextPage
                    contentProviderRepository.markProviderSynced(id, clockProvider.nowUtcMillis())
                }
                is AppResult.Error -> {
                    lastError = res.error
                    warnings.add("${provider.descriptor.displayName}: ${res.error.userMessage}")
                }
            }
        }

        if (collected.isNotEmpty()) {
            when (val save = learningContentRepository.upsertContents(collected)) {
                is AppResult.Error -> return save
                is AppResult.Success -> Unit
            }
            return AppResult.Success(
                ReadingCatalogSyncResult(
                    syncedItemsCount = collected.size,
                    hasNextPageByProvider = hasNext,
                    warnings = warnings,
                ),
            )
        }

        return AppResult.Error(
            lastError ?: AppError.Network("Failed to sync reading catalog. Existing offline cache was preserved."),
        )
    }
}

class ObserveReadingCatalogUseCase @Inject constructor(
    private val learningContentRepository: LearningContentRepository,
    private val favoriteRepository: FavoriteRepository,
) {
    operator fun invoke(
        providerId: String? = null,
        level: CefrLevel? = null,
        query: String = "",
        favoritesOnly: Boolean = false,
        recentOnly: Boolean = false,
    ): Flow<List<UnifiedContentItem>> = combine(
        learningContentRepository.observeFilteredContents(
            type = ContentType.READING,
            providerId = providerId,
            level = level,
            query = query.trim(),
        ),
        favoriteRepository.observeFavoriteIds(FavoriteTargetType.CONTENT),
    ) { items, favIds ->
        items.map { item -> item.copy(isFavorite = item.contentId in favIds) }
            .filter { item -> !favoritesOnly || item.isFavorite }
            .let { list -> if (recentOnly) list.take(10) else list }
    }
}

class LoadArticleForReaderUseCase @Inject constructor(
    private val learningContentRepository: LearningContentRepository,
    private val readingEngine: ReadingEngineContract,
) {
    suspend operator fun invoke(contentId: String): AppResult<Pair<UnifiedContentItem, ParsedArticleBody>> {
        val item = learningContentRepository.getContentById(contentId)
            ?: return AppResult.Error(AppError.Validation("Reading item not found locally."))

        val wasCached = item.localBodyPath != null && item.cacheStatus == com.englishflow.core.model.ContentCacheStatus.CACHED
        return when (val bodyResult = readingEngine.loadArticleBody(item)) {
            is AppResult.Error -> bodyResult
            is AppResult.Success -> {
                val rawBody = bodyResult.value
                val paragraphs = parseParagraphs(rawBody)
                val chapters = paragraphs.filter { looksLikeChapterHeading(it) }.take(40)
                val updatedItem = learningContentRepository.getContentById(contentId) ?: item
                AppResult.Success(
                    updatedItem to ParsedArticleBody(
                        contentId = contentId,
                        paragraphs = paragraphs,
                        chapters = chapters,
                        totalChars = rawBody.length,
                        fromCache = wasCached,
                    ),
                )
            }
        }
    }

    private fun parseParagraphs(rawText: String): List<String> {
        val normalized = rawText.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return emptyList()
        val rawBlocks = normalized.split(Regex("\\n\\s*\\n+"))
            .map { block -> block.replace(Regex("\\s*\\n\\s*"), " ").trim() }
            .filter { it.isNotEmpty() }
        // Guard against oversized single paragraphs so Compose LazyColumn remains smooth
        val result = mutableListOf<String>()
        for (block in rawBlocks) {
            if (block.length <= 1600) {
                result.add(block)
            } else {
                var start = 0
                while (start < block.length) {
                    val endLimit = (start + 1200).coerceAtMost(block.length)
                    val splitAt = if (endLimit == block.length) {
                        endLimit
                    } else {
                        block.lastIndexOf('.', endLimit).takeIf { it > start + 400 }?.plus(1)
                            ?: block.lastIndexOf(' ', endLimit).takeIf { it > start + 400 }
                            ?: endLimit
                    }
                    result.add(block.substring(start, splitAt).trim())
                    start = splitAt
                }
            }
        }
        return result.filter { it.isNotEmpty() }
    }

    private fun looksLikeChapterHeading(paragraph: String): Boolean {
        if (paragraph.length > 80) return false
        return paragraph.startsWith("CHAPTER ", ignoreCase = true) ||
            paragraph.startsWith("Chapter ") ||
            paragraph.startsWith("== ") ||
            Regex("""^[IVXLCDM]+\.\s+.+""").matches(paragraph)
    }
}

class ObserveReadingProgressUseCase @Inject constructor(
    private val readingEngine: ReadingEngineContract,
) {
    operator fun invoke(contentId: String): Flow<ReadingProgress?> = readingEngine.observeProgress(contentId)
}

class SaveReadingProgressUseCase @Inject constructor(
    private val readingEngine: ReadingEngineContract,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        contentId: String,
        scrollPosition: Int,
        lastReadParagraphIndex: Int,
        totalParagraphs: Int,
        currentChapter: String?,
        additionalReadSeconds: Long = 0L,
        previousTotalReadSeconds: Long = 0L,
    ): AppResult<Unit> {
        val safeTotal = totalParagraphs.coerceAtLeast(1)
        val clampedIdx = lastReadParagraphIndex.coerceIn(0, safeTotal - 1)
        val percent = ((clampedIdx + 1).toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
        val isCompleted = percent >= 0.95f
        return readingEngine.saveProgress(
            ReadingProgress(
                contentId = contentId,
                scrollPosition = scrollPosition.coerceAtLeast(0),
                progressPercent = percent,
                lastReadParagraphIndex = clampedIdx,
                totalReadSeconds = (previousTotalReadSeconds + additionalReadSeconds.coerceAtLeast(0L)),
                isCompleted = isCompleted,
                lastReadAtUtc = clockProvider.nowUtcMillis(),
                currentChapter = currentChapter,
            ),
        )
    }
}

class ObserveReaderPreferencesUseCase @Inject constructor(
    private val userSettingsRepository: UserSettingsRepository,
) {
    operator fun invoke(): Flow<ReaderPreferences> = userSettingsRepository.observeReaderPreferences()
}

class UpdateReaderPreferencesUseCase @Inject constructor(
    private val userSettingsRepository: UserSettingsRepository,
) {
    suspend operator fun invoke(preferences: ReaderPreferences): AppResult<Unit> =
        userSettingsRepository.updateReaderPreferences(preferences)
}

class ToggleContentFavoriteUseCase @Inject constructor(
    private val favoriteRepository: FavoriteRepository,
) {
    fun observeIsFavorite(contentId: String): Flow<Boolean> =
        favoriteRepository.observeIsFavorite(FavoriteTargetType.CONTENT, contentId)

    suspend operator fun invoke(item: UnifiedContentItem): AppResult<Boolean> =
        favoriteRepository.toggleFavorite(
            targetType = FavoriteTargetType.CONTENT,
            targetId = item.contentId,
            contentId = item.contentId,
            title = item.title,
            subtitle = item.author ?: item.attribution,
        )
}

class LookupWordUseCase @Inject constructor(
    private val dictionaryRepository: DictionaryRepository,
    private val vocabularyRepository: VocabularyRepository,
) {
    suspend operator fun invoke(rawSurfaceWord: String, forceRefresh: Boolean = false): AppResult<Pair<String, DictionaryEntry>> {
        val normalized = EnglishTextTokenizer.normalizeForLookup(rawSurfaceWord)
        if (normalized.isEmpty()) {
            return AppResult.Error(AppError.Validation("Please tap or enter a valid English word."))
        }
        val candidates = EnglishLemmatizer.candidateLemmas(rawSurfaceWord)

        if (!forceRefresh) {
            for (candidate in candidates) {
                val cached = dictionaryRepository.getCachedWord(candidate)
                if (cached != null) {
                    return AppResult.Success(rawSurfaceWord to cached)
                }
                val localVocab = vocabularyRepository.getWordByNormalized(candidate)
                if (localVocab != null && (!localVocab.meaningEn.isNullOrBlank() || !localVocab.meaningZh.isNullOrBlank())) {
                    val syntheticFromDeck = DictionaryEntry(
                        word = localVocab.word,
                        normalizedWord = localVocab.normalizedWord,
                        phoneticUk = localVocab.phoneticUk,
                        phoneticUs = localVocab.phoneticUs,
                        audioUrlUk = localVocab.audioUrlUk,
                        audioUrlUs = localVocab.audioUrlUs,
                        meanings = listOf(
                            com.englishflow.core.model.DictionaryMeaning(
                                partOfSpeech = localVocab.partOfSpeech ?: "word",
                                definitions = listOf(
                                    com.englishflow.core.model.DictionaryDefinition(
                                        definition = localVocab.meaningEn ?: localVocab.meaningZh.orEmpty(),
                                    ),
                                ),
                            ),
                        ),
                        translationZh = localVocab.meaningZh,
                        license = "Local Vocabulary Deck",
                        attribution = localVocab.sourceTitle ?: "Saved Vocabulary",
                        sourceUrl = "",
                        fetchedAtUtc = localVocab.createdAtUtc,
                        fromCache = true,
                    )
                    return AppResult.Success(rawSurfaceWord to syntheticFromDeck)
                }
            }
        }

        var lastError: AppError? = null
        for (candidate in candidates) {
            when (val res = dictionaryRepository.lookupWord(candidate, forceRefresh)) {
                is AppResult.Success -> return AppResult.Success(rawSurfaceWord to res.value)
                is AppResult.Error -> {
                    lastError = res.error
                    if (res.error is AppError.Network || res.error is AppError.Timeout) {
                        // Offline: check cache on remaining candidates before giving up
                        continue
                    }
                }
            }
        }
        return AppResult.Error(
            lastError ?: AppError.UnsupportedFeature("No dictionary entry found for \"$rawSurfaceWord\"."),
        )
    }
}

class SaveWordToVocabularyUseCase @Inject constructor(
    private val vocabularyRepository: VocabularyRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        entry: DictionaryEntry,
        chineseMeaning: String? = null,
        contextExample: String? = null,
        sourceContentId: String? = null,
        sourceTitle: String? = null,
        isFavorite: Boolean = true,
    ): AppResult<VocabularyWord> {
        val now = clockProvider.nowUtcMillis()
        val existing = vocabularyRepository.getWordByNormalized(entry.normalizedWord)
        val firstMeaning = entry.meanings.firstOrNull()
        val firstDefinition = firstMeaning?.definitions?.firstOrNull()
        val examples = buildList {
            if (!contextExample.isNullOrBlank()) add(contextExample.trim())
            entry.meanings.flatMap { it.definitions }.mapNotNull { it.example?.takeIf { ex -> ex.isNotBlank() } }.take(3).forEach {
                if (it !in this) add(it)
            }
        }
        val synonyms = entry.meanings
            .flatMap { it.synonyms + it.definitions.flatMap { d -> d.synonyms } }
            .distinct()
            .take(8)
        val antonyms = entry.meanings
            .flatMap { it.antonyms + it.definitions.flatMap { d -> d.antonyms } }
            .distinct()
            .take(8)

        val wordToSave = existing?.copy(
            phoneticUk = existing.phoneticUk ?: entry.phoneticUk,
            phoneticUs = existing.phoneticUs ?: entry.phoneticUs,
            meaningZh = chineseMeaning?.takeIf { it.isNotBlank() } ?: existing.meaningZh ?: entry.translationZh,
            meaningEn = existing.meaningEn ?: firstDefinition?.definition,
            examplesJson = if (examples.isNotEmpty()) encodeJsonStringList(examples) else existing.examplesJson,
            synonymsJson = if (synonyms.isNotEmpty()) encodeJsonStringList(synonyms) else existing.synonymsJson,
            antonymsJson = if (antonyms.isNotEmpty()) encodeJsonStringList(antonyms) else existing.antonymsJson,
            partOfSpeech = existing.partOfSpeech ?: firstMeaning?.partOfSpeech,
            audioUrlUk = existing.audioUrlUk ?: entry.audioUrlUk,
            audioUrlUs = existing.audioUrlUs ?: entry.audioUrlUs,
            sourceContentId = existing.sourceContentId ?: sourceContentId,
            sourceTitle = existing.sourceTitle ?: sourceTitle,
            isFavorite = existing.isFavorite || isFavorite,
        ) ?: VocabularyWord(
            wordId = "vocab_${entry.normalizedWord}",
            word = entry.word,
            normalizedWord = entry.normalizedWord,
            phoneticUk = entry.phoneticUk,
            phoneticUs = entry.phoneticUs,
            meaningZh = chineseMeaning?.takeIf { it.isNotBlank() } ?: entry.translationZh,
            meaningEn = firstDefinition?.definition,
            examplesJson = encodeJsonStringList(examples),
            synonymsJson = encodeJsonStringList(synonyms),
            antonymsJson = encodeJsonStringList(antonyms),
            partOfSpeech = firstMeaning?.partOfSpeech,
            audioUrlUk = entry.audioUrlUk,
            audioUrlUs = entry.audioUrlUs,
            sourceContentId = sourceContentId,
            sourceTitle = sourceTitle,
            isFavorite = isFavorite,
            nextReviewAtUtc = now,
            createdAtUtc = now,
        )
        return vocabularyRepository.saveWord(wordToSave)
    }

    private fun encodeJsonStringList(values: List<String>): String {
        if (values.isEmpty()) return "[]"
        return values.joinToString(prefix = "[", postfix = "]", separator = ",") { raw ->
            val escaped = buildString(raw.length + 8) {
                for (ch in raw) {
                    when (ch) {
                        '\\' -> append("\\\\")
                        '"' -> append("\\\"")
                        '\n' -> append("\\n")
                        '\r' -> append("\\r")
                        '\t' -> append("\\t")
                        else -> append(ch)
                    }
                }
            }
            "\"$escaped\""
        }
    }
}
