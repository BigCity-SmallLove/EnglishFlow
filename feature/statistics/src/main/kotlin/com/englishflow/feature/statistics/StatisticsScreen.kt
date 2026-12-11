package com.englishflow.feature.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishflow.core.common.UtcTimeFormatter
import com.englishflow.core.model.StatisticsOverview
import com.englishflow.core.model.UiState
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.components.DashboardMetricCard
import com.englishflow.core.ui.components.EnglishFlowTopBar
import com.englishflow.core.ui.components.ErrorStateView
import com.englishflow.core.ui.components.InDevelopmentBadge
import com.englishflow.core.ui.components.LoadingStateView
import com.englishflow.core.ui.components.PlannedCapabilityCard
import com.englishflow.core.ui.components.SectionHeader

@Composable
fun StatisticsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    StatisticsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
fun StatisticsScreen(
    uiState: UiState<StatisticsOverview>,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(
                title = stringResource(UiR.string.statistics_title),
                onNavigateBack = onNavigateBack,
            )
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
                val stats = uiState.data
                val phase1Label = stringResource(UiR.string.badge_phase_1)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            DashboardMetricCard(
                                title = stringResource(UiR.string.statistics_total_study),
                                value = UtcTimeFormatter.formatDurationSeconds(stats.totalStudySeconds),
                                subtitle = "今日 ${UtcTimeFormatter.formatDurationSeconds(stats.todayStudySeconds)}",
                                icon = Icons.Outlined.Schedule,
                                modifier = Modifier.weight(1f),
                            )
                            DashboardMetricCard(
                                title = stringResource(UiR.string.statistics_words_reviewed),
                                value = stats.totalWordsReviewed.toString(),
                                subtitle = "词库 ${stats.totalVocabularyCount} / 待复习 ${stats.dueVocabularyCount}",
                                icon = Icons.Outlined.CheckCircle,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            DashboardMetricCard(
                                title = stringResource(UiR.string.statistics_readings_done),
                                value = stats.completedReadingsCount.toString(),
                                subtitle = "听力 ${UtcTimeFormatter.formatDurationSeconds(stats.totalListeningSeconds)}",
                                icon = Icons.Outlined.MenuBook,
                                modifier = Modifier.weight(1f),
                            )
                            DashboardMetricCard(
                                title = stringResource(UiR.string.statistics_errors_count),
                                value = stats.totalErrorsCount.toString(),
                                subtitle = "连续学习 ${stats.streakDays} 天",
                                icon = Icons.Outlined.BugReport,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (stats.recentDailyStats.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = stringResource(UiR.string.statistics_empty_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        InDevelopmentBadge(label = phase1Label)
                                    }
                                    Text(
                                        text = stringResource(UiR.string.statistics_empty_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            SectionHeader(title = "每日学习明细")
                        }
                        items(stats.recentDailyStats, key = { it.dateUtc }) { day ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(text = day.dateUtc, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = UtcTimeFormatter.formatDurationSeconds(day.totalStudySeconds),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(title = "统计图表扩展规划")
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "学习趋势折线图与目标达成率",
                            description = "基于 DailyStatistics 表的周/月学习曲线与复习完成率可视化。",
                            phaseLabel = phase1Label,
                            icon = Icons.Outlined.ShowChart,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "语法与听写错误分类分析",
                            description = "基于 ErrorRecords 聚合语法、拼写与发音薄弱点。",
                            phaseLabel = stringResource(UiR.string.badge_phase_2),
                            icon = Icons.Outlined.BarChart,
                        )
                    }
                }
            }
        }
    }
}
