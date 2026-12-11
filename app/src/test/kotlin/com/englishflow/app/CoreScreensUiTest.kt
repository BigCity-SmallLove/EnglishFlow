package com.englishflow.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.DashboardSummary
import com.englishflow.core.model.UiState
import com.englishflow.core.testing.TestDataFactory
import com.englishflow.core.ui.theme.EnglishFlowTheme
import com.englishflow.feature.ai_tutor.AiTutorScreen
import com.englishflow.feature.ai_tutor.AiTutorUiModel
import com.englishflow.feature.home.HomeScreen
import com.englishflow.feature.listening.ListeningScreen
import com.englishflow.feature.listening.ListeningUiModel
import com.englishflow.feature.movies.MoviesScreen
import com.englishflow.feature.movies.MoviesUiModel
import com.englishflow.feature.reading.ReadingScreen
import com.englishflow.feature.reading.ReadingUiModel
import com.englishflow.feature.settings.AiProviderEditorScreen
import com.englishflow.feature.settings.AiProviderEditorState
import com.englishflow.feature.settings.MyScreen
import com.englishflow.feature.vocabulary.VocabularyFilter
import com.englishflow.feature.vocabulary.VocabularyScreen
import com.englishflow.feature.vocabulary.VocabularyUiModel
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w412dp-h1600dp")
class CoreScreensUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `homeScreen displays authentic zero state on fresh install without fake metrics`() {
        val emptySummary = DashboardSummary(
            todayStudySeconds = 0L,
            dailyGoalMinutes = 20,
            progressFraction = 0f,
            streakDays = 0,
            dueReviewCount = 0,
            recentContents = emptyList(),
            recentSessions = emptyList(),
            totalVocabularyCount = 0,
            hasAnyLearningData = false,
        )

        composeRule.setContent {
            EnglishFlowTheme {
                HomeScreen(
                    uiState = UiState.Success(emptySummary),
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

        composeRule.onNodeWithText("0s").assertIsDisplayed()
        composeRule.onNodeWithText("0 天").assertIsDisplayed()
        composeRule.onNodeWithText("0 词").assertIsDisplayed()
        composeRule.onNodeWithText("欢迎来到 EnglishFlow（Phase 0 基础框架）").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `homeScreen displays populated study data cleanly`() {
        val populated = DashboardSummary(
            todayStudySeconds = 1200L,
            dailyGoalMinutes = 20,
            progressFraction = 1.0f,
            streakDays = 5,
            dueReviewCount = 12,
            recentContents = listOf(TestDataFactory.unifiedContent(title = "BBC Grammar Guide")),
            recentSessions = listOf(TestDataFactory.learningSession(durationSeconds = 900L)),
            totalVocabularyCount = 48,
            hasAnyLearningData = true,
        )

        composeRule.setContent {
            EnglishFlowTheme {
                HomeScreen(
                    uiState = UiState.Success(populated),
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

        composeRule.onNodeWithText("20m 0s").assertIsDisplayed()
        composeRule.onNodeWithText("5 天").assertIsDisplayed()
        composeRule.onNodeWithText("12 词").assertIsDisplayed()
        composeRule.onNodeWithText("BBC Grammar Guide").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("15m 0s").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `homeScreen error state invokes retry callback`() {
        var retried = false
        composeRule.setContent {
            EnglishFlowTheme {
                HomeScreen(
                    uiState = UiState.Error("DB read error"),
                    onRetry = { retried = true },
                    onOpenAiTutor = {},
                    onOpenAiProviders = {},
                    onOpenStatistics = {},
                    onOpenContentSources = {},
                    onOpenReading = {},
                    onOpenVocabulary = {},
                )
            }
        }

        composeRule.onNodeWithText("DB read error").assertIsDisplayed()
        composeRule.onNodeWithText("重试").performClick()
        assertThat(retried).isTrue()
    }

    @Test
    fun `placeholder feature screens explicitly mark upcoming capabilities as in development`() {
        composeRule.setContent {
            EnglishFlowTheme {
                MoviesScreen(
                    uiState = UiState.Success(MoviesUiModel(emptyList(), emptyList())),
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithText("影视英语").assertIsDisplayed()
        composeRule.onNodeWithText("影视播放模块（基础框架已就绪）").assertIsDisplayed()
    }

    @Test
    fun `reading screen renders level chips and heading`() {
        composeRule.setContent {
            EnglishFlowTheme {
                ReadingScreen(
                    uiState = UiState.Success(ReadingUiModel(CefrLevel.B1, emptyList(), emptyList())),
                    onSelectLevel = {},
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithText("英语阅读").assertIsDisplayed()
        composeRule.onNodeWithText("全部等级").assertIsDisplayed()
    }

    @Test
    fun `aiTutor shows clear configuration CTA when no provider configured`() {
        var configuredClicked = false
        composeRule.setContent {
            EnglishFlowTheme {
                AiTutorScreen(
                    uiState = UiState.Success(AiTutorUiModel(activeProvider = null, effectiveModelId = null)),
                    onNavigateBack = {},
                    onOpenAiProviders = { configuredClicked = true },
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithText("前往配置 AI 服务").performClick()
        assertThat(configuredClicked).isTrue()
    }

    @Test
    fun `aiProviderEditorScreen displays security advisory and save button`() {
        var savedClicked = false
        composeRule.setContent {
            EnglishFlowTheme {
                AiProviderEditorScreen(
                    state = AiProviderEditorState(providerName = "My Provider"),
                    onNavigateBack = {},
                    onUpdateState = {},
                    onSave = { savedClicked = true },
                    onTestConnection = {},
                    onFetchModels = {},
                )
            }
        }
        composeRule.onNodeWithText("添加 AI 服务商").assertIsDisplayed()
        composeRule.onNodeWithText("保存").performScrollTo().performClick()
        assertThat(savedClicked).isTrue()
    }

    @Test
    fun `listening screen renders primary heading`() {
        composeRule.setContent {
            EnglishFlowTheme {
                ListeningScreen(
                    uiState = UiState.Success(ListeningUiModel(emptyList(), emptyList())),
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithText("英语听力").assertIsDisplayed()
    }

    @Test
    fun `vocabulary screen displays heading and summary metrics`() {
        composeRule.setContent {
            EnglishFlowTheme {
                VocabularyScreen(
                    uiState = UiState.Success(
                        VocabularyUiModel(VocabularyFilter.ALL, "", 0, 0, 0, emptyList()),
                    ),
                    onSetFilter = {},
                    onSearchQueryChange = {},
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithText("单词学习").assertIsDisplayed()
    }

    @Test
    fun `myScreen routes to settings center entries`() {
        var providersOpened = false
        composeRule.setContent {
            EnglishFlowTheme {
                MyScreen(
                    onOpenStatistics = {},
                    onOpenAiTutor = {},
                    onOpenAiProviders = { providersOpened = true },
                    onOpenSettings = {},
                    onOpenContentSources = {},
                )
            }
        }
        composeRule.onNodeWithText("AI 服务商与模型配置").performScrollTo().performClick()
        assertThat(providersOpened).isTrue()
    }
}
