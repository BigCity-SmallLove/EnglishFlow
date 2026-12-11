package com.englishflow.domain

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.model.AiNoteStatus
import com.englishflow.core.model.AiNoteType
import com.englishflow.core.model.AiReadingNote
import com.englishflow.core.model.VocabularyReview
import com.englishflow.core.model.VocabularyWord
import com.englishflow.domain.ai.AiAssistantPort
import com.englishflow.domain.model.AiChatMessage
import com.englishflow.domain.model.LlmCompletionResponse
import com.englishflow.domain.repository.AiReadingNoteRepository
import com.englishflow.domain.repository.VocabularyRepository
import com.englishflow.domain.usecase.AiReadingAssistantUseCase
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.ZoneId

class AiReadingAssistantUseCaseTest {

    private class FakeClock : ClockProvider {
        var now = 1_765_440_000_000L
        override fun nowUtcMillis(): Long = now
        override fun zoneId(): ZoneId = ZoneId.of("UTC")
    }

    private class FakeAiNoteRepo : AiReadingNoteRepository {
        val notes = linkedMapOf<String, AiReadingNote>()

        override fun observeNotesForContent(contentId: String): Flow<List<AiReadingNote>> =
            MutableStateFlow(notes.values.filter { it.contentId == contentId })

        override suspend fun findCachedNote(noteType: AiNoteType, sourceTextHash: String): AiReadingNote? =
            notes.values.firstOrNull { it.noteType == noteType && it.sourceTextHash == sourceTextHash }

        override suspend fun saveNote(note: AiReadingNote): AppResult<Unit> {
            notes[note.noteId] = note
            return AppResult.Success(Unit)
        }

        override suspend fun deleteNote(noteId: String): AppResult<Unit> {
            notes.remove(noteId)
            return AppResult.Success(Unit)
        }
    }

    private class MinimalVocabularyRepo : VocabularyRepository {
        val savedMnemonics = mutableMapOf<String, String>()
        override fun observeAllWords(): Flow<List<VocabularyWord>> = MutableStateFlow(emptyList())
        override fun observeDueWords(nowUtcMillis: Long): Flow<List<VocabularyWord>> = MutableStateFlow(emptyList())
        override fun observeDueReviewWords(nowUtcMillis: Long): Flow<List<VocabularyWord>> = MutableStateFlow(emptyList())
        override fun observeNewWords(): Flow<List<VocabularyWord>> = MutableStateFlow(emptyList())
        override fun observeExtraPracticeWords(nowUtcMillis: Long, limit: Int): Flow<List<VocabularyWord>> = MutableStateFlow(emptyList())
        override fun observeDueWordCount(nowUtcMillis: Long): Flow<Int> = MutableStateFlow(0)
        override fun observeTotalWordCount(): Flow<Int> = MutableStateFlow(0)
        override fun observeFavoriteWords(): Flow<List<VocabularyWord>> = MutableStateFlow(emptyList())
        override fun observeTodayReviewedCount(startOfDayUtc: Long, endOfDayUtc: Long): Flow<Int> = MutableStateFlow(0)
        override fun observeReviewHistory(wordId: String): Flow<List<VocabularyReview>> = MutableStateFlow(emptyList())
        override suspend fun getWordById(wordId: String): VocabularyWord? = null
        override suspend fun getWordByNormalized(normalizedWord: String): VocabularyWord? = null
        override suspend fun saveWord(word: VocabularyWord): AppResult<VocabularyWord> = AppResult.Success(word)
        override suspend fun toggleFavorite(wordId: String, isFavorite: Boolean): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun submitReview(updatedWord: VocabularyWord, review: VocabularyReview, isCorrect: Boolean, isFirstReview: Boolean): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun saveAiMnemonic(wordId: String, mnemonicJson: String): AppResult<Unit> {
            savedMnemonics[wordId] = mnemonicJson
            return AppResult.Success(Unit)
        }
        override suspend fun saveAudioCachePath(wordId: String, audioCachePath: String): AppResult<Unit> = AppResult.Success(Unit)
    }

    private class ScriptedAiAssistantPort : AiAssistantPort {
        val translatedSegmentsCalled = mutableListOf<String>()
        var failSegmentIndex: Int? = null
        var nextError: AppError? = null
        var delayMillis: Long = 0L

        private fun responseOrError(content: String): AppResult<LlmCompletionResponse> {
            nextError?.let { return AppResult.Error(it) }
            return AppResult.Success(LlmCompletionResponse(providerId = "mock-openai", modelId = "gpt-4o-mini", content = content))
        }

        override suspend fun explainText(text: String, contextSnippet: String?): AppResult<LlmCompletionResponse> =
            responseOrError("explain: $text")

        override suspend fun translateText(text: String, targetLanguage: String): AppResult<LlmCompletionResponse> =
            responseOrError("translate: $text")

        override suspend fun tutorReply(history: List<AiChatMessage>, learnerLevel: String): AppResult<LlmCompletionResponse> =
            responseOrError("tutor")

        override suspend fun explainWord(word: String, contextSnippet: String?, targetLanguage: String, learnerLevel: String): AppResult<LlmCompletionResponse> {
            if (delayMillis > 0) delay(delayMillis)
            return responseOrError("中文解释：$word 是高频动词")
        }

        override suspend fun explainPhrase(phrase: String, contextSnippet: String?, targetLanguage: String, learnerLevel: String): AppResult<LlmCompletionResponse> =
            responseOrError("词组解析：$phrase")

        override suspend fun analyzeSentence(sentence: String, targetLanguage: String, learnerLevel: String): AppResult<LlmCompletionResponse> =
            responseOrError("句法拆解：$sentence")

        override suspend fun explainParagraph(paragraph: String, targetLanguage: String, learnerLevel: String): AppResult<LlmCompletionResponse> =
            responseOrError("段落讲解：$paragraph")

        override suspend fun translateSegment(segment: String, targetLanguage: String): AppResult<LlmCompletionResponse> {
            if (delayMillis > 0) delay(delayMillis)
            val callIdx = translatedSegmentsCalled.size
            if (failSegmentIndex == callIdx) {
                return AppResult.Error(AppError.Timeout("Segment timed out"))
            }
            translatedSegmentsCalled.add(segment)
            return responseOrError("译文[$segment]")
        }

        override suspend fun generateVocabularyMnemonic(word: String, meaningEn: String?, contextSnippet: String?): AppResult<LlmCompletionResponse> =
            responseOrError("助记：$word 谐音记忆")
    }

    @Test
    fun `word phrase sentence paragraph and mnemonic operations work and enforce bounds`() = runTest {
        val aiPort = ScriptedAiAssistantPort()
        val noteRepo = FakeAiNoteRepo()
        val vocabRepo = MinimalVocabularyRepo()
        val useCase = AiReadingAssistantUseCase(aiPort, noteRepo, vocabRepo, FakeClock())

        val wordNote = (useCase.explainWord("resilient", "She stayed resilient.", "c1") as AppResult.Success).value
        assertThat(wordNote.noteType).isEqualTo(AiNoteType.WORD_EXPLAIN)
        assertThat(wordNote.resultText).contains("resilient")

        val tooLongWord = useCase.explainWord("a".repeat(65), null)
        assertThat((tooLongWord as AppResult.Error).error).isInstanceOf(AppError.Validation::class.java)

        val phraseNote = (useCase.explainPhrase("take off", "The plane took off.") as AppResult.Success).value
        assertThat(phraseNote.resultText).contains("take off")

        val sentNote = (useCase.analyzeSentence("Life is short, yet meaningful.") as AppResult.Success).value
        assertThat(sentNote.noteType).isEqualTo(AiNoteType.SENTENCE_ANALYSIS)

        val paraNote = (useCase.explainParagraph("First paragraph text.") as AppResult.Success).value
        assertThat(paraNote.noteType).isEqualTo(AiNoteType.PARAGRAPH_EXPLAIN)

        val word = VocabularyWord(wordId = "w1", word = "resilient", normalizedWord = "resilient")
        val mnemonicRes = useCase.generateAndSaveMnemonic(word)
        assertThat((mnemonicRes as AppResult.Success).value).contains("助记")
        assertThat(vocabRepo.savedMnemonics["w1"]).contains("助记")
    }

    @Test
    fun `missing AI provider error and HTTP failure propagate honestly without fake success`() = runTest {
        val aiPort = ScriptedAiAssistantPort().apply {
            nextError = AppError.ProviderUnavailable("未配置默认 LLM 服务")
        }
        val useCase = AiReadingAssistantUseCase(aiPort, FakeAiNoteRepo(), MinimalVocabularyRepo(), FakeClock())

        val result = useCase.explainWord("lucid", null)
        assertThat(result).isInstanceOf(AppResult.Error::class.java)
        assertThat((result as AppResult.Error).error).isInstanceOf(AppError.ProviderUnavailable::class.java)
    }

    @Test
    fun `translateFullArticle segments long text persists partial progress and resumes without re-billing completed chunks`() = runTest {
        val aiPort = ScriptedAiAssistantPort().apply {
            failSegmentIndex = 1 // fail on second chunk on first attempt
        }
        val noteRepo = FakeAiNoteRepo()
        val useCase = AiReadingAssistantUseCase(aiPort, noteRepo, MinimalVocabularyRepo(), FakeClock())

        val paragraphs = listOf(
            "A".repeat(1000),
            "B".repeat(1000),
            "C".repeat(1000),
        )

        val firstAttempt = useCase.translateFullArticle("c1", paragraphs)
        assertThat(firstAttempt).isInstanceOf(AppResult.Error::class.java)
        assertThat(aiPort.translatedSegmentsCalled).hasSize(1)
        val persistedPartial = noteRepo.notes.values.single()
        assertThat(persistedPartial.status).isEqualTo(AiNoteStatus.PARTIAL)
        assertThat(persistedPartial.completedSegments).isEqualTo(1)

        // Retry after transient failure stops failing
        aiPort.failSegmentIndex = null
        val secondAttempt = useCase.translateFullArticle("c1", paragraphs)
        assertThat(secondAttempt).isInstanceOf(AppResult.Success::class.java)
        val completed = (secondAttempt as AppResult.Success).value
        assertThat(completed.status).isEqualTo(AiNoteStatus.COMPLETED)
        assertThat(completed.completedSegments).isEqualTo(3)
        // Only segments 2 & 3 were newly billed on retry (total 3 calls across both attempts, NOT 4!)
        assertThat(aiPort.translatedSegmentsCalled).hasSize(3)
        assertThat(completed.resultText).contains("译文[${"A".repeat(1000)}]")
        assertThat(completed.resultText).contains("译文[${"B".repeat(1000)}]")
        assertThat(completed.resultText).contains("译文[${"C".repeat(1000)}]")
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `active AI translation honors cooperative cancellation cleanly`() = runTest {
        val aiPort = ScriptedAiAssistantPort().apply { delayMillis = 5_000L }
        val useCase = AiReadingAssistantUseCase(aiPort, FakeAiNoteRepo(), MinimalVocabularyRepo(), FakeClock())

        var cancelledCaught = false
        val job = launch {
            try {
                useCase.explainWord("resilient", "context")
            } catch (_: CancellationException) {
                cancelledCaught = true
            }
        }
        testScheduler.advanceTimeBy(100L)
        job.cancel()
        job.join()
        assertThat(cancelledCaught).isTrue()
    }
}
