package com.englishflow.domain.usecase

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.TextChunker
import com.englishflow.core.model.AiNoteStatus
import com.englishflow.core.model.AiNoteType
import com.englishflow.core.model.AiReadingNote
import com.englishflow.core.model.DailyReviewQueueSummary
import com.englishflow.core.model.ReviewFeedback
import com.englishflow.core.model.VocabularyReview
import com.englishflow.core.model.VocabularyWord
import com.englishflow.domain.ai.AiAssistantPort
import com.englishflow.domain.feature.ReviewFeedbackMapper
import com.englishflow.domain.feature.SpacedRepetitionScheduler
import com.englishflow.domain.repository.AiReadingNoteRepository
import com.englishflow.domain.repository.UserSettingsRepository
import com.englishflow.domain.repository.VocabularyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.yield
import java.time.ZoneOffset
import javax.inject.Inject

/**
 * Builds the daily vocabulary review queue respecting strict priority:
 * 1. Due review words (previously reviewed, nextReviewAtUtc <= now)
 * 2. New unreviewed words (totalReviewsCount == 0)
 * 3. Optional extra practice words (when requested)
 * Duplicate words are strictly eliminated across buckets.
 */
class BuildDailyReviewQueueUseCase @Inject constructor(
    private val vocabularyRepository: VocabularyRepository,
    private val userSettingsRepository: UserSettingsRepository,
    private val clockProvider: ClockProvider,
) {
    operator fun invoke(includeExtraPractice: Boolean = false): Flow<DailyReviewQueueSummary> {
        val nowUtc = clockProvider.nowUtcMillis()
        val localDate = clockProvider.currentLocalDate()
        val startOfDayUtc = localDate.atStartOfDay(clockProvider.zoneId()).toInstant().toEpochMilli()
        val endOfDayUtc = localDate.plusDays(1).atStartOfDay(clockProvider.zoneId()).toInstant().toEpochMilli()

        val firstGroup = combine(
            vocabularyRepository.observeDueReviewWords(nowUtc),
            vocabularyRepository.observeNewWords(),
            vocabularyRepository.observeExtraPracticeWords(nowUtc, limit = 20),
        ) { due, newWords, extra ->
            Triple(due, newWords, extra)
        }

        return combine(
            firstGroup,
            vocabularyRepository.observeTodayReviewedCount(startOfDayUtc, endOfDayUtc),
            userSettingsRepository.observeSettings(),
        ) { (due, newWords, extra), todayReviewed, settings ->
            val target = settings.dailyReviewTarget.coerceAtLeast(1)
            val seenIds = linkedSetOf<String>()
            val orderedDue = due.filter { seenIds.add(it.wordId) }
            val newSlotsRemaining = (target - orderedDue.size).coerceAtLeast(0).coerceAtLeast(
                if (orderedDue.isEmpty()) target else 0,
            )
            val orderedNew = newWords.filter { seenIds.add(it.wordId) }.take(newSlotsRemaining.coerceAtLeast(newWords.size.coerceAtMost(target)))
            val queue = buildList {
                addAll(orderedDue)
                addAll(orderedNew)
                if (isEmpty() && includeExtraPractice) {
                    addAll(extra.filter { seenIds.add(it.wordId) })
                }
            }
            val estMinutes = ((queue.size * 20) / 60.0).let { kotlin.math.ceil(it).toInt() }.coerceAtLeast(if (queue.isEmpty()) 0 else 1)
            DailyReviewQueueSummary(
                dueWords = orderedDue,
                newWords = orderedNew,
                queue = queue,
                todayReviewedCount = todayReviewed,
                todayNewWordsCount = orderedNew.size,
                dailyReviewTarget = target,
                estimatedMinutes = estMinutes,
            )
        }
    }
}

class SubmitVocabularyReviewUseCase @Inject constructor(
    private val vocabularyRepository: VocabularyRepository,
    private val scheduler: SpacedRepetitionScheduler,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        word: VocabularyWord,
        feedback: ReviewFeedback,
        responseDurationMs: Long = 0L,
    ): AppResult<Pair<VocabularyWord, VocabularyReview>> {
        val now = clockProvider.nowUtcMillis()
        val sm2Rating = ReviewFeedbackMapper.toSm2Rating(feedback)
        val isCorrect = ReviewFeedbackMapper.isCorrectFeedback(feedback)
        val isFirstReview = word.totalReviewsCount == 0

        val (scheduledWord, rawReview) = scheduler.scheduleNextReview(word, sm2Rating, now)
        val updatedWord = scheduledWord.copy(
            totalReviewsCount = word.totalReviewsCount + 1,
            correctReviewsCount = word.correctReviewsCount + if (isCorrect) 1 else 0,
        )
        val finalReview = rawReview.copy(responseDurationMs = responseDurationMs.coerceAtLeast(0L))

        return when (val res = vocabularyRepository.submitReview(updatedWord, finalReview, isCorrect, isFirstReview)) {
            is AppResult.Success -> AppResult.Success(updatedWord to finalReview)
            is AppResult.Error -> res
        }
    }
}

class ToggleVocabularyFavoriteUseCase @Inject constructor(
    private val vocabularyRepository: VocabularyRepository,
) {
    suspend operator fun invoke(wordId: String, favorite: Boolean): AppResult<Unit> =
        vocabularyRepository.toggleFavorite(wordId, favorite)
}

/**
 * Coordinates AI reading assistance and vocabulary mnemonic requests via [AiAssistantPort],
 * enforcing input bounds, SHA-256 note deduplication, segmented full-article translation with
 * partial resume/retry (avoiding duplicate charges), and cooperative cancellation.
 */
class AiReadingAssistantUseCase @Inject constructor(
    private val aiAssistantPort: AiAssistantPort,
    private val aiReadingNoteRepository: AiReadingNoteRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val clockProvider: ClockProvider,
) {
    suspend fun explainWord(
        word: String,
        contextSnippet: String?,
        contentId: String? = null,
        learnerLevel: String = "B1",
        forceRefresh: Boolean = false,
    ): AppResult<AiReadingNote> {
        val clean = word.trim()
        if (clean.isEmpty()) return AppResult.Error(AppError.Validation("Word cannot be empty."))
        if (clean.length > MAX_WORD_CHARS) {
            return AppResult.Error(AppError.Validation("Selected word exceeds $MAX_WORD_CHARS characters."))
        }
        val hash = TextChunker.sha256Hex("${clean.lowercase()}|${contextSnippet.orEmpty().take(240)}")
        if (!forceRefresh) {
            aiReadingNoteRepository.findCachedNote(AiNoteType.WORD_EXPLAIN, hash)?.let { cached ->
                if (cached.status == AiNoteStatus.COMPLETED) return AppResult.Success(cached)
            }
        }
        return when (val res = aiAssistantPort.explainWord(clean, contextSnippet, "zh-CN", learnerLevel)) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                buildNote(
                    contentId = contentId,
                    type = AiNoteType.WORD_EXPLAIN,
                    hash = hash,
                    source = clean,
                    result = res.value.content,
                    provider = res.value.providerId,
                    model = res.value.modelId,
                ),
            )
        }
    }

    suspend fun explainPhrase(
        phrase: String,
        contextSnippet: String?,
        contentId: String? = null,
        learnerLevel: String = "B1",
        forceRefresh: Boolean = false,
    ): AppResult<AiReadingNote> {
        val clean = phrase.trim()
        if (clean.isEmpty()) return AppResult.Error(AppError.Validation("Phrase cannot be empty."))
        if (clean.length > MAX_SENTENCE_CHARS) {
            return AppResult.Error(AppError.Validation("Phrase exceeds $MAX_SENTENCE_CHARS characters."))
        }
        val hash = TextChunker.sha256Hex(clean.lowercase())
        if (!forceRefresh) {
            aiReadingNoteRepository.findCachedNote(AiNoteType.PHRASE_EXPLAIN, hash)?.let { cached ->
                if (cached.status == AiNoteStatus.COMPLETED) return AppResult.Success(cached)
            }
        }
        return when (val res = aiAssistantPort.explainPhrase(clean, contextSnippet, "zh-CN", learnerLevel)) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                buildNote(
                    contentId = contentId,
                    type = AiNoteType.PHRASE_EXPLAIN,
                    hash = hash,
                    source = clean,
                    result = res.value.content,
                    provider = res.value.providerId,
                    model = res.value.modelId,
                ),
            )
        }
    }

    suspend fun analyzeSentence(
        sentence: String,
        contentId: String? = null,
        learnerLevel: String = "B1",
        forceRefresh: Boolean = false,
    ): AppResult<AiReadingNote> {
        val clean = sentence.trim()
        if (clean.isEmpty()) return AppResult.Error(AppError.Validation("Sentence cannot be empty."))
        if (clean.length > MAX_SENTENCE_CHARS) {
            return AppResult.Error(AppError.Validation("Sentence exceeds $MAX_SENTENCE_CHARS characters."))
        }
        val hash = TextChunker.sha256Hex(clean)
        if (!forceRefresh) {
            aiReadingNoteRepository.findCachedNote(AiNoteType.SENTENCE_ANALYSIS, hash)?.let { cached ->
                if (cached.status == AiNoteStatus.COMPLETED) return AppResult.Success(cached)
            }
        }
        return when (val res = aiAssistantPort.analyzeSentence(clean, "zh-CN", learnerLevel)) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                buildNote(
                    contentId = contentId,
                    type = AiNoteType.SENTENCE_ANALYSIS,
                    hash = hash,
                    source = clean,
                    result = res.value.content,
                    provider = res.value.providerId,
                    model = res.value.modelId,
                ),
            )
        }
    }

    suspend fun explainParagraph(
        paragraph: String,
        contentId: String? = null,
        learnerLevel: String = "B1",
        forceRefresh: Boolean = false,
    ): AppResult<AiReadingNote> {
        val clean = paragraph.trim()
        if (clean.isEmpty()) return AppResult.Error(AppError.Validation("Paragraph cannot be empty."))
        if (clean.length > MAX_PARAGRAPH_CHARS) {
            return AppResult.Error(AppError.Validation("Paragraph is too long (max $MAX_PARAGRAPH_CHARS chars). Please split or select a single paragraph."))
        }
        val hash = TextChunker.sha256Hex(clean)
        if (!forceRefresh) {
            aiReadingNoteRepository.findCachedNote(AiNoteType.PARAGRAPH_EXPLAIN, hash)?.let { cached ->
                if (cached.status == AiNoteStatus.COMPLETED) return AppResult.Success(cached)
            }
        }
        return when (val res = aiAssistantPort.explainParagraph(clean, "zh-CN", learnerLevel)) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                buildNote(
                    contentId = contentId,
                    type = AiNoteType.PARAGRAPH_EXPLAIN,
                    hash = hash,
                    source = clean,
                    result = res.value.content,
                    provider = res.value.providerId,
                    model = res.value.modelId,
                ),
            )
        }
    }

    /**
     * Translates an entire article/chapter in bounded segments, preserving paragraph boundaries,
     * reporting progress, persisting completed segments so retries do NOT re-bill already
     * translated segments, and honoring coroutine cancellation.
     */
    suspend fun translateFullArticle(
        contentId: String,
        paragraphs: List<String>,
        targetLanguage: String = "zh-CN",
        maxParagraphsPerBatch: Int = MAX_FULL_TRANSLATION_PARAGRAPHS,
        onSegmentProgress: (completed: Int, total: Int, partialText: String) -> Unit = { _, _, _ -> },
    ): AppResult<AiReadingNote> {
        val boundedParagraphs = paragraphs.filter { it.isNotBlank() }.take(maxParagraphsPerBatch)
        if (boundedParagraphs.isEmpty()) {
            return AppResult.Error(AppError.Validation("No readable text available for translation."))
        }
        val combinedSource = boundedParagraphs.joinToString("\n\n")
        if (combinedSource.length > MAX_FULL_TRANSLATION_CHARS) {
            return AppResult.Error(
                AppError.Validation("Selected article section exceeds $MAX_FULL_TRANSLATION_CHARS characters. Use paragraph translation for long books."),
            )
        }
        val hash = TextChunker.sha256Hex("${contentId}_$combinedSource")
        val existing = aiReadingNoteRepository.findCachedNote(AiNoteType.FULL_TRANSLATION, hash)
        if (existing != null && existing.status == AiNoteStatus.COMPLETED) {
            onSegmentProgress(existing.totalSegments, existing.totalSegments, existing.resultText)
            return AppResult.Success(existing)
        }

        val chunks = TextChunker.splitParagraphsIntoChunks(boundedParagraphs, maxChunkChars = 1600)
        val completedSegmentsText = existing?.resultText
            ?.split(SEGMENT_SEPARATOR)
            ?.filter { it.isNotBlank() }
            ?.toMutableList()
            ?: mutableListOf()

        val startIndex = completedSegmentsText.size.coerceAtMost(chunks.size)
        var lastProvider = existing?.providerName ?: "LLM"
        var lastModel = existing?.modelId ?: ""

        for (index in startIndex until chunks.size) {
            yield()
            val chunkText = chunks[index].joinToString("\n\n")
            when (val res = aiAssistantPort.translateSegment(chunkText, targetLanguage)) {
                is AppResult.Success -> {
                    completedSegmentsText.add(res.value.content.trim())
                    lastProvider = res.value.providerId
                    lastModel = res.value.modelId
                    val joinedSoFar = completedSegmentsText.joinToString(SEGMENT_SEPARATOR)
                    val progressNote = buildNote(
                        noteId = existing?.noteId ?: "note_${AiNoteType.FULL_TRANSLATION.name}_$hash",
                        contentId = contentId,
                        type = AiNoteType.FULL_TRANSLATION,
                        hash = hash,
                        source = combinedSource.take(2000),
                        result = joinedSoFar,
                        provider = lastProvider,
                        model = lastModel,
                        status = if (index + 1 == chunks.size) AiNoteStatus.COMPLETED else AiNoteStatus.PARTIAL,
                        completedSegments = index + 1,
                        totalSegments = chunks.size,
                    )
                    aiReadingNoteRepository.saveNote(progressNote)
                    onSegmentProgress(index + 1, chunks.size, joinedSoFar)
                }
                is AppResult.Error -> {
                    // Persist partial progress before returning error so retry resumes instead of re-billing
                    if (completedSegmentsText.isNotEmpty()) {
                        val partial = buildNote(
                            noteId = existing?.noteId ?: "note_${AiNoteType.FULL_TRANSLATION.name}_$hash",
                            contentId = contentId,
                            type = AiNoteType.FULL_TRANSLATION,
                            hash = hash,
                            source = combinedSource.take(2000),
                            result = completedSegmentsText.joinToString(SEGMENT_SEPARATOR),
                            provider = lastProvider,
                            model = lastModel,
                            status = AiNoteStatus.PARTIAL,
                            completedSegments = completedSegmentsText.size,
                            totalSegments = chunks.size,
                        )
                        aiReadingNoteRepository.saveNote(partial)
                    }
                    return AppResult.Error(res.error)
                }
            }
        }

        val finalNote = buildNote(
            noteId = existing?.noteId ?: "note_${AiNoteType.FULL_TRANSLATION.name}_$hash",
            contentId = contentId,
            type = AiNoteType.FULL_TRANSLATION,
            hash = hash,
            source = combinedSource.take(2000),
            result = completedSegmentsText.joinToString(SEGMENT_SEPARATOR),
            provider = lastProvider,
            model = lastModel,
            status = AiNoteStatus.COMPLETED,
            completedSegments = chunks.size,
            totalSegments = chunks.size,
        )
        aiReadingNoteRepository.saveNote(finalNote)
        return AppResult.Success(finalNote)
    }

    suspend fun generateAndSaveMnemonic(
        word: VocabularyWord,
        contextSnippet: String? = null,
    ): AppResult<String> {
        val res = aiAssistantPort.generateVocabularyMnemonic(
            word = word.word,
            meaningEn = word.meaningEn,
            contextSnippet = contextSnippet,
        )
        return when (res) {
            is AppResult.Error -> res
            is AppResult.Success -> {
                val content = res.value.content.trim()
                vocabularyRepository.saveAiMnemonic(word.wordId, content)
                AppResult.Success(content)
            }
        }
    }

    suspend fun saveNote(note: AiReadingNote): AppResult<Unit> = aiReadingNoteRepository.saveNote(note)

    fun observeNotesForContent(contentId: String): Flow<List<AiReadingNote>> =
        aiReadingNoteRepository.observeNotesForContent(contentId)

    private fun buildNote(
        noteId: String? = null,
        contentId: String?,
        type: AiNoteType,
        hash: String,
        source: String,
        result: String,
        provider: String,
        model: String,
        status: AiNoteStatus = AiNoteStatus.COMPLETED,
        completedSegments: Int = 1,
        totalSegments: Int = 1,
    ): AiReadingNote {
        val now = clockProvider.nowUtcMillis()
        return AiReadingNote(
            noteId = noteId ?: "note_${type.name}_$hash",
            contentId = contentId,
            noteType = type,
            sourceTextHash = hash,
            sourceText = source,
            resultText = result,
            providerName = provider,
            modelId = model,
            status = status,
            completedSegments = completedSegments,
            totalSegments = totalSegments,
            createdAtUtc = now,
            updatedAtUtc = now,
        )
    }

    companion object {
        const val MAX_WORD_CHARS = 64
        const val MAX_SENTENCE_CHARS = 800
        const val MAX_PARAGRAPH_CHARS = 2500
        const val MAX_FULL_TRANSLATION_PARAGRAPHS = 40
        const val MAX_FULL_TRANSLATION_CHARS = 20000
        const val SEGMENT_SEPARATOR = "\n\n"
    }
}
