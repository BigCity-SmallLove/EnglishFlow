package com.englishflow.feature.movies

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
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Translate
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
import com.englishflow.core.model.UiState
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.components.EnglishFlowTopBar
import com.englishflow.core.ui.components.ErrorStateView
import com.englishflow.core.ui.components.InDevelopmentBadge
import com.englishflow.core.ui.components.LoadingStateView
import com.englishflow.core.ui.components.PlannedCapabilityCard
import com.englishflow.core.ui.components.SectionHeader

@Composable
fun MoviesRoute(
    modifier: Modifier = Modifier,
    viewModel: MoviesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    MoviesScreen(
        uiState = uiState,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
fun MoviesScreen(
    uiState: UiState<MoviesUiModel>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(title = stringResource(UiR.string.movies_title))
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
                val model = uiState.data
                val phase2Label = stringResource(UiR.string.badge_phase_2)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (model.cachedVideos.isEmpty()) {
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
                                            text = stringResource(UiR.string.movies_empty_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        InDevelopmentBadge(label = phase2Label)
                                    }
                                    Text(
                                        text = stringResource(UiR.string.movies_empty_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(model.cachedVideos, key = { it.contentId }) { video ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(text = video.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${video.license} • ${video.attribution}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (model.videoProviders.isNotEmpty()) {
                        item {
                            SectionHeader(title = "视频来源状态 / Video Providers")
                        }
                        items(model.videoProviders, key = { it.providerId }) { provider ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(text = provider.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = provider.statusNote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = provider.accessPolicy,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(title = stringResource(UiR.string.movies_roadmap_title))
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "Media3 视频播放与倍速",
                            description = "基于 AndroidX Media3 的视频播放、0.5x-2.0x 倍速与进度记忆。",
                            phaseLabel = phase2Label,
                            icon = Icons.Outlined.Movie,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "SRT / WebVTT 双语字幕同步",
                            description = "支持 SRT、WebVTT 解析、中英双语切换与时间轴联动。",
                            phaseLabel = phase2Label,
                            icon = Icons.Outlined.ClosedCaption,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "单句循环与点击字幕查词",
                            description = "精听单句 AB 循环，点击字幕单词即时弹出释义并可收藏至生词本。",
                            phaseLabel = phase2Label,
                            icon = Icons.Outlined.RepeatOne,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "录音跟读、STT 识别与发音分析",
                            description = "接入用户配置的 STT 与 AI 服务，进行跟读对比与发音反馈。",
                            phaseLabel = phase2Label,
                            icon = Icons.Outlined.Mic,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "播放速度与场景词句提取",
                            description = "按句标注难度与台词例句关联。",
                            phaseLabel = phase2Label,
                            icon = Icons.Outlined.Speed,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "AI 台词解释",
                            description = "通过统一 AI 接口解析俚语与地道表达。",
                            phaseLabel = phase2Label,
                            icon = Icons.Outlined.Translate,
                        )
                    }
                }
            }
        }
    }
}
