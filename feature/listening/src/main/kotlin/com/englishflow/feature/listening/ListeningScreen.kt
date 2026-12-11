package com.englishflow.feature.listening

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
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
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
fun ListeningRoute(
    modifier: Modifier = Modifier,
    viewModel: ListeningViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ListeningScreen(
        uiState = uiState,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
fun ListeningScreen(
    uiState: UiState<ListeningUiModel>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(title = stringResource(UiR.string.listening_title))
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
                val phase1Label = stringResource(UiR.string.badge_phase_1)
                val phase2Label = stringResource(UiR.string.badge_phase_2)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (model.items.isEmpty()) {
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
                                            text = stringResource(UiR.string.listening_empty_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        InDevelopmentBadge(label = phase1Label)
                                    }
                                    Text(
                                        text = stringResource(UiR.string.listening_empty_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(model.items, key = { it.contentId }) { audio ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(text = audio.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${audio.license} • ${audio.attribution}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (model.providers.isNotEmpty()) {
                        item {
                            SectionHeader(title = stringResource(UiR.string.listening_sources_title))
                        }
                        items(model.providers, key = { it.providerId }) { provider ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(text = provider.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = provider.licenseNote,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = provider.statusNote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(title = "听力扩展功能规划")
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "在线音频目录与 Media3 播放",
                            description = "接入 LibriVox 公共领域有声书等合法音频源。",
                            phaseLabel = phase1Label,
                            icon = Icons.Outlined.Headphones,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "倍速播放与逐句精听",
                            description = "支持 0.5x-2.0x 变速不变调及按句子跳转。",
                            phaseLabel = phase2Label,
                            icon = Icons.Outlined.Speed,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "单句重播与字幕同步",
                            description = "实时高亮当前字幕句，支持单句复读。",
                            phaseLabel = phase2Label,
                            icon = Icons.Outlined.Subtitles,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "听写练习与错词统计",
                            description = "核对听写输入并将拼写错误自动记录到 ErrorRecords。",
                            phaseLabel = phase2Label,
                            icon = Icons.Outlined.EditNote,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "断点续听",
                            description = "基于 ListeningProgress 表自动保存播放位置。",
                            phaseLabel = phase1Label,
                            icon = Icons.Outlined.Replay,
                        )
                    }
                }
            }
        }
    }
}
