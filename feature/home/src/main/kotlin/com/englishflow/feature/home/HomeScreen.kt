package com.englishflow.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishflow.core.common.UtcTimeFormatter
import com.englishflow.core.model.DashboardSummary
import com.englishflow.core.model.UiState
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.components.DashboardMetricCard
import com.englishflow.core.ui.components.EnglishFlowTopBar
import com.englishflow.core.ui.components.ErrorStateView
import com.englishflow.core.ui.components.LoadingStateView
import com.englishflow.core.ui.components.SectionHeader
import com.englishflow.core.ui.theme.BrandAmberAccent

@Composable
fun HomeRoute(
    onOpenAiTutor: () -> Unit,
    onOpenAiProviders: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenContentSources: () -> Unit,
    onOpenReading: () -> Unit,
    onOpenVocabulary: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    onOpenReader: (String) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        uiState = uiState,
        onRetry = viewModel::retry,
        onOpenAiTutor = onOpenAiTutor,
        onOpenAiProviders = onOpenAiProviders,
        onOpenStatistics = onOpenStatistics,
        onOpenContentSources = onOpenContentSources,
        onOpenReading = onOpenReading,
        onOpenVocabulary = onOpenVocabulary,
        modifier = modifier,
        onOpenReader = onOpenReader,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: UiState<DashboardSummary>,
    onRetry: () -> Unit,
    onOpenAiTutor: () -> Unit,
    onOpenAiProviders: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenContentSources: () -> Unit,
    onOpenReading: () -> Unit,
    onOpenVocabulary: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenReader: (String) -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(title = stringResource(UiR.string.home_title))
        },
    ) { innerPadding ->
        when (uiState) {
            is UiState.Loading -> LoadingStateView(modifier = Modifier.padding(innerPadding))
            is UiState.Error -> ErrorStateView(
                message = uiState.message,
                onRetry = onRetry,
                modifier = Modifier.padding(innerPadding),
            )
            is UiState.Empty -> Unit
            is UiState.Success -> {
                val summary = uiState.data
                val progressPercent = (summary.progressFraction * 100).toInt().coerceIn(0, 100)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Text(
                            text = stringResource(UiR.string.home_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Daily Study Goal & Progress Card
                    item {
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = stringResource(UiR.string.home_today_study_label),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                    Text(
                                        text = stringResource(UiR.string.home_daily_goal_label, summary.dailyGoalMinutes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    text = UtcTimeFormatter.formatDurationSeconds(summary.todayStudySeconds),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                LinearProgressIndicator(
                                    progress = { summary.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),
                                )
                                Text(
                                    text = stringResource(UiR.string.home_progress_label, progressPercent),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val reviewTarget = summary.dailyReviewTarget.coerceAtLeast(1)
                                val reviewCompletionPct =
                                    ((summary.todayWordsReviewed * 100) / reviewTarget).coerceIn(0, 100)
                                Text(
                                    text = "阅读时长 ${UtcTimeFormatter.formatDurationSeconds(summary.todayReadingSeconds)} · " +
                                        "单词时长 ${UtcTimeFormatter.formatDurationSeconds(summary.todayVocabularySeconds)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "今日复习 ${summary.todayWordsReviewed}/$reviewTarget · " +
                                        "新学 ${summary.todayWordsLearned} 词 · 复习完成率 $reviewCompletionPct%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    // Streak + Due Words row
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            DashboardMetricCard(
                                title = stringResource(UiR.string.home_streak_label),
                                value = stringResource(UiR.string.home_streak_value, summary.streakDays),
                                subtitle = stringResource(UiR.string.home_daily_goal_label, summary.dailyGoalMinutes),
                                icon = Icons.Outlined.LocalFireDepartment,
                                accentColor = BrandAmberAccent,
                                modifier = Modifier.weight(1f),
                            )
                            DashboardMetricCard(
                                title = stringResource(UiR.string.home_due_words_label),
                                value = stringResource(UiR.string.home_due_words_value, summary.dueReviewCount),
                                subtitle = stringResource(UiR.string.home_vocab_total, summary.totalVocabularyCount),
                                icon = Icons.Outlined.School,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Fresh-install authentic guidance card
                    if (!summary.hasAnyLearningData) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                ),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(UiR.string.home_welcome_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = stringResource(UiR.string.home_welcome_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = onOpenAiProviders) {
                                            Text(text = stringResource(UiR.string.home_quick_ai_config))
                                        }
                                        OutlinedButton(onClick = onOpenContentSources) {
                                            Text(text = stringResource(UiR.string.home_quick_sources))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick actions
                    item {
                        SectionHeader(title = stringResource(UiR.string.home_quick_actions))
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AssistChip(
                                onClick = onOpenAiTutor,
                                label = { Text(stringResource(UiR.string.home_quick_ai_tutor)) },
                                leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                            )
                            AssistChip(
                                onClick = onOpenAiProviders,
                                label = { Text(stringResource(UiR.string.home_quick_ai_config)) },
                                leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                            )
                            AssistChip(
                                onClick = onOpenStatistics,
                                label = { Text(stringResource(UiR.string.home_quick_statistics)) },
                                leadingIcon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                            )
                            AssistChip(
                                onClick = onOpenContentSources,
                                label = { Text(stringResource(UiR.string.home_quick_sources)) },
                                leadingIcon = { Icon(Icons.Outlined.Public, contentDescription = null) },
                            )
                            AssistChip(
                                onClick = onOpenReading,
                                label = { Text(stringResource(UiR.string.nav_reading)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null) },
                            )
                            AssistChip(
                                onClick = onOpenVocabulary,
                                label = { Text(stringResource(UiR.string.nav_vocabulary)) },
                                leadingIcon = { Icon(Icons.Outlined.Book, contentDescription = null) },
                            )
                        }
                    }

                    // Recent Contents
                    item {
                        SectionHeader(title = stringResource(UiR.string.home_recent_contents))
                    }
                    if (summary.recentContents.isEmpty()) {
                        item {
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = stringResource(UiR.string.home_empty_contents),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    } else {
                        items(summary.recentContents, key = { it.contentId }) { item ->
                            val levelLabel = when {
                                item.level == com.englishflow.core.model.CefrLevel.UNKNOWN -> "未分级"
                                item.isLevelAiEstimated -> "${item.level.name} (AI估算)"
                                else -> item.level.name
                            }
                            OutlinedCard(
                                onClick = { onOpenReader(item.contentId) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(text = item.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${item.contentType.name} • $levelLabel • ${item.attribution}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Recent Learning Sessions
                    item {
                        SectionHeader(title = stringResource(UiR.string.home_recent_sessions))
                    }
                    if (summary.recentSessions.isEmpty()) {
                        item {
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = stringResource(UiR.string.home_empty_sessions),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    } else {
                        items(summary.recentSessions, key = { it.sessionId }) { session ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.contentTitle ?: session.module.name,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = UtcTimeFormatter.formatLocalDateTime(session.startedAtUtc),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = UtcTimeFormatter.formatDurationSeconds(session.durationSeconds),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
