package com.englishflow.feature.ai_tutor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
fun AiTutorRoute(
    onNavigateBack: () -> Unit,
    onOpenAiProviders: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiTutorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AiTutorScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onOpenAiProviders = onOpenAiProviders,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
fun AiTutorScreen(
    uiState: UiState<AiTutorUiModel>,
    onNavigateBack: () -> Unit,
    onOpenAiProviders: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(
                title = stringResource(UiR.string.ai_tutor_title),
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
                val model = uiState.data
                val phase3Label = stringResource(UiR.string.badge_phase_3)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(UiR.string.ai_tutor_current_provider),
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    InDevelopmentBadge(label = phase3Label)
                                }
                                if (model.activeProvider == null) {
                                    Text(
                                        text = stringResource(UiR.string.ai_tutor_no_provider),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Button(onClick = onOpenAiProviders) {
                                        Text(text = stringResource(UiR.string.ai_tutor_configure_cta))
                                    }
                                } else {
                                    Text(
                                        text = "${model.activeProvider.providerName} (${model.effectiveModelId ?: model.activeProvider.defaultModelId})",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = stringResource(UiR.string.ai_tutor_phase_notice),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(onClick = onOpenAiProviders) {
                                        Text(text = stringResource(UiR.string.home_quick_ai_config))
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(title = "AI 导师能力规划")
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "AI 对话与自由交流",
                            description = "围绕日常主题进行多轮英文对话，不伪造离线回复。",
                            phaseLabel = phase3Label,
                            icon = Icons.Outlined.ChatBubbleOutline,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "场景角色扮演",
                            description = "机场值机、技术面试、点餐等高频实用场景训练。",
                            phaseLabel = phase3Label,
                            icon = Icons.Outlined.Forum,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "语法纠错与表达优化",
                            description = "精准标注时态/搭配错误，并自动归档至本地 ErrorRecords。",
                            phaseLabel = phase3Label,
                            icon = Icons.Outlined.Spellcheck,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "词汇语境解释与难度自适应",
                            description = "根据当前 CEFR 等级自动调节输出复杂度。",
                            phaseLabel = phase3Label,
                            icon = Icons.Outlined.Tune,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "对话记录与学习报告",
                            description = "本地保留历次练习与高频薄弱项诊断。",
                            phaseLabel = phase3Label,
                            icon = Icons.Outlined.Assessment,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "地道表达改写",
                            description = "对比口语/书面母语者表达方式。",
                            phaseLabel = phase3Label,
                            icon = Icons.Outlined.AutoFixHigh,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "统一 AiAssistantPort 隔离",
                            description = "不绑定任何特定模型供应商，可自由切换 OpenAI 兼容服务。",
                            phaseLabel = phase3Label,
                            icon = Icons.Outlined.Psychology,
                        )
                    }
                }
            }
        }
    }
}
