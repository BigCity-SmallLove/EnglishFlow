package com.englishflow.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import com.englishflow.core.model.AiNoteType
import com.englishflow.core.model.AiReadingNote
import com.englishflow.core.model.AudioSourceType
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentCacheStatus
import com.englishflow.core.model.DashboardSummary
import com.englishflow.core.model.DictionaryDefinition
import com.englishflow.core.model.DictionaryEntry
import com.englishflow.core.model.DictionaryMeaning
import com.englishflow.core.model.ParsedArticleBody
import com.englishflow.core.model.ReaderPreferences
import com.englishflow.core.model.ReviewFeedback
import com.englishflow.core.model.UiState
import com.englishflow.core.model.VocabularyWord
import com.englishflow.core.testing.TestDataFactory
import com.englishflow.core.ui.audio.PronunciationPlaybackState
import com.englishflow.core.ui.theme.EnglishFlowTheme
import com.englishflow.feature.home.HomeScreen
import com.englishflow.feature.reading.AiAssistantSheetState
import com.englishflow.feature.reading.ReaderScreen
import com.englishflow.feature.reading.ReaderUiModel
import com.englishflow.feature.reading.ReadingScreen
import com.englishflow.feature.reading.ReadingSourceFilter
import com.englishflow.feature.reading.ReadingUiModel
import com.englishflow.feature.reading.WordLookupSheetState
import com.englishflow.feature.vocabulary.VocabularyReviewScreen
import com.englishflow.feature.vocabulary.VocabularyReviewUiState
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w412dp-h1600dp")
class Phase1ScreensUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `readingScreen shows search sync controls and authentic ungraded or AI estimated CEFR labels`() {
        val ungradedBook = TestDataFactory.unifiedContent(
            contentId = "pg_1342",
            providerId = "project_gutenberg",
            title = "Pride and Prejudice",
            level = CefrLevel.UNKNOWN,
        ).copy(cacheStatus = ContentCacheStatus.CACHED)

        val aiEstimatedArticle = TestDataFactory.unifiedContent(
            contentId = "wiki_1",
            providerId = "wikimedia_english",
            title = "English Renaissance",
            level = CefrLevel.B2,
        ).copy(isLevelAiEstimated = true)

        var syncTriggered = false
        var openedContentId: String? = null

        composeRule.setContent {
            EnglishFlowTheme {
                ReadingScreen(
                    uiState = UiState.Success(
                        ReadingUiModel(
                            selectedLevel = null,
                            providers = emptyList(),
                            items = listOf(ungradedBook, aiEstimatedArticle),
                            sourceFilter = ReadingSourceFilter.ALL,
                            syncStatusMessage = "已同步 2 条真实内容",
                        ),
                    ),
                    onSelectLevel = {},
                    onRetry = {},
                    onSyncCatalog = { syncTriggered = true },
                    onOpenReader = { id -> openedContentId = id },
                )
            }
        }

        composeRule.onNodeWithText("搜索英文书名、作者或百科文章").assertIsDisplayed()
        composeRule.onNodeWithText("同步/搜索").performClick()
        assertThat(syncTriggered).isTrue()

        composeRule.onNodeWithText("Pride and Prejudice").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("未分级").assertCountEquals(2)
        composeRule.onAllNodesWithText("未分级").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("已缓存正文").assertIsDisplayed()
        composeRule.onNodeWithText("Pride and Prejudice").performClick()
        assertThat(openedContentId).isEqualTo("pg_1342")
        composeRule.onNodeWithText("B2 (AI估算)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `readerScreen displays article paragraphs word lookup sheet and AI generated badge`() {
        val item = TestDataFactory.unifiedContent(
            contentId = "wiki_alice",
            title = "Alice's Adventures",
            level = CefrLevel.B1,
        )
        val body = ParsedArticleBody(
            contentId = "wiki_alice",
            paragraphs = listOf("Alice was beginning to get very tired of sitting by her sister."),
            chapters = emptyList(),
            totalChars = 60,
            fromCache = false,
        )
        val entry = DictionaryEntry(
            word = "tired",
            normalizedWord = "tired",
            phoneticUs = "/ˈtaɪərd/",
            audioUrlUs = "https://audio.test/tired.mp3",
            meanings = listOf(
                DictionaryMeaning(
                    partOfSpeech = "adjective",
                    definitions = listOf(DictionaryDefinition(definition = "in need of sleep or rest")),
                ),
            ),
            license = "CC BY-SA 3.0",
            attribution = "Free Dictionary",
            sourceUrl = "https://dictionaryapi.dev/",
        )
        val note = AiReadingNote(
            noteId = "n1",
            contentId = "wiki_alice",
            noteType = AiNoteType.SENTENCE_ANALYSIS,
            sourceTextHash = "h1",
            sourceText = body.paragraphs.first(),
            resultText = "句子翻译与语法解析内容",
            providerName = "MockOpenAI",
            modelId = "gpt-4o-mini",
            createdAtUtc = 1000L,
            updatedAtUtc = 1000L,
        )

        var addedToVocab = false
        val lookupSheetState = WordLookupSheetState(
            surfaceWord = "tired",
            contextSentence = body.paragraphs.first(),
            isLoading = false,
            entry = entry,
        )
        val aiSheetState = AiAssistantSheetState(
            title = "AI 句子分析",
            sourceSnippet = body.paragraphs.first(),
            isLoading = false,
            note = note,
        )
        composeRule.setContent {
            val showAiSheet = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            EnglishFlowTheme {
                ReaderScreen(
                    uiState = UiState.Success(ReaderUiModel(content = item, body = body)),
                    preferences = ReaderPreferences(),
                    isFavorite = false,
                    wordLookupSheet = if (showAiSheet.value) null else lookupSheetState,
                    aiSheet = if (showAiSheet.value) aiSheetState else null,
                    audioState = PronunciationPlaybackState(activeWord = "tired", sourceType = AudioSourceType.HUMAN_RECORDING),
                    showSettingsSheet = false,
                    phraseDialogParagraph = null,
                    onNavigateBack = {},
                    onRetry = {},
                    onViewportChanged = { _, _ -> },
                    onPersistProgress = {},
                    onToggleFavorite = {},
                    onToggleSettingsSheet = {},
                    onUpdatePreferences = { _, _, _ -> },
                    onWordTapped = { _, _ -> },
                    onDismissWordLookup = {},
                    onPlayWordPronunciation = { _, _ -> },
                    onToggleAudioPause = {},
                    onReplayAudio = {},
                    onSaveWordToVocabulary = { addedToVocab = true },
                    onTranslateWordWithAi = {},
                    onRequestAiWordExplain = { _, _ -> showAiSheet.value = true },
                    onRequestAiSentenceAnalysis = {},
                    onRequestAiParagraphExplain = {},
                    onOpenPhraseDialog = {},
                    onRequestAiPhraseExplain = { _, _ -> },
                    onRequestFullTranslation = {},
                    onCancelAiRequest = {},
                    onSaveAiNote = {},
                    onDismissAiSheet = {},
                )
            }
        }

        composeRule.onAllNodesWithText("Alice's Adventures").assertCountEquals(2)
        composeRule.onAllNodesWithText("Alice's Adventures").onFirst().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("全文翻译").assertIsDisplayed()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("加入生词本").assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertThat(addedToVocab).isTrue()
        composeRule.onNodeWithText("AI 详细解释").assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AI 生成内容").assertExists()
        composeRule.onNodeWithText("句子翻译与语法解析内容").assertExists()
    }

    @Test
    fun `vocabularyReviewScreen renders flashcard flip audio label and 4 SM2 feedback buttons`() {
        val word = VocabularyWord(
            wordId = "w1",
            word = "resilient",
            normalizedWord = "resilient",
            phoneticUs = "/rɪˈzɪliənt/",
            meaningZh = "有弹性的；能迅速恢复的",
            meaningEn = "able to recover quickly",
            partOfSpeech = "adjective",
            audioUrlUs = "https://audio.test/resilient.mp3",
        )
        var submittedFeedback: ReviewFeedback? = null

        composeRule.setContent {
            EnglishFlowTheme {
                VocabularyReviewScreen(
                    uiState = VocabularyReviewUiState(
                        isLoading = false,
                        sessionWords = listOf(word),
                        currentIndex = 0,
                        isCardFlipped = true,
                        intervalPreviews = mapOf(
                            ReviewFeedback.AGAIN to 1,
                            ReviewFeedback.HARD to 1,
                            ReviewFeedback.GOOD to 4,
                            ReviewFeedback.EASY to 6,
                        ),
                    ),
                    onNavigateBack = {},
                    onRetry = {},
                    onFlipCard = {},
                    onToggleShowPhonetic = {},
                    onSubmitFeedback = { submittedFeedback = it },
                    onToggleFavorite = {},
                    onGenerateMnemonic = {},
                    onRestartExtraPractice = {},
                )
            }
        }

        composeRule.onNodeWithText("resilient").assertIsDisplayed()
        composeRule.onNodeWithText("真人发音（在线）").assertIsDisplayed()
        composeRule.onNodeWithText("有弹性的；能迅速恢复的").assertIsDisplayed()
        composeRule.onNodeWithText("Again\n不认识").assertIsDisplayed()
        composeRule.onNodeWithText("Good\n一般").performClick()
        assertThat(submittedFeedback).isEqualTo(ReviewFeedback.GOOD)
    }

    @Test
    fun `homeScreen displays Phase 1 reading and vocabulary study breakdown metrics`() {
        val summary = DashboardSummary(
            todayStudySeconds = 1500L,
            dailyGoalMinutes = 30,
            progressFraction = 0.83f,
            streakDays = 3,
            dueReviewCount = 5,
            recentContents = emptyList(),
            recentSessions = emptyList(),
            totalVocabularyCount = 24,
            hasAnyLearningData = true,
            todayReadingSeconds = 900L,
            todayVocabularySeconds = 600L,
            todayWordsReviewed = 10,
            todayWordsLearned = 4,
            dailyReviewTarget = 20,
        )

        composeRule.setContent {
            EnglishFlowTheme {
                HomeScreen(
                    uiState = UiState.Success(summary),
                    onRetry = {},
                    onOpenAiTutor = {},
                    onOpenAiProviders = {},
                    onOpenStatistics = {},
                    onOpenContentSources = {},
                    onOpenReading = {},
                    onOpenVocabulary = {},
                )
            }
        }

        composeRule.onNodeWithText("25m 0s").assertIsDisplayed()
        composeRule.onNodeWithText("阅读时长 15m 0s · 单词时长 10m 0s").assertIsDisplayed()
        composeRule.onNodeWithText("今日复习 10/20 · 新学 4 词 · 复习完成率 50%").assertIsDisplayed()
    }
}
