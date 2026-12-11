package com.englishflow.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.components.EnglishFlowTopBar
import com.englishflow.core.ui.components.SectionHeader

@Composable
fun MyRoute(
    onOpenStatistics: () -> Unit,
    onOpenAiTutor: () -> Unit,
    onOpenAiProviders: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenContentSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MyScreen(
        onOpenStatistics = onOpenStatistics,
        onOpenAiTutor = onOpenAiTutor,
        onOpenAiProviders = onOpenAiProviders,
        onOpenSettings = onOpenSettings,
        onOpenContentSources = onOpenContentSources,
        modifier = modifier,
    )
}

@Composable
fun MyScreen(
    onOpenStatistics: () -> Unit,
    onOpenAiTutor: () -> Unit,
    onOpenAiProviders: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenContentSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(title = stringResource(UiR.string.my_title))
        },
    ) { innerPadding ->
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
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(UiR.string.my_profile_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(UiR.string.my_profile_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            item {
                SectionHeader(title = "学习与 AI")
            }
            item {
                MyMenuRow(
                    icon = Icons.Outlined.BarChart,
                    title = stringResource(UiR.string.my_entry_stats),
                    subtitle = "查看本地累计时长、词汇复习和错误统计",
                    onClick = onOpenStatistics,
                )
            }
            item {
                MyMenuRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = stringResource(UiR.string.my_entry_ai_tutor),
                    subtitle = "查看当前 AI 导师路由服务与能力规划",
                    onClick = onOpenAiTutor,
                )
            }

            item {
                SectionHeader(title = stringResource(UiR.string.settings_title))
            }
            item {
                MyMenuRow(
                    icon = Icons.Outlined.Tune,
                    title = stringResource(UiR.string.my_entry_ai_providers),
                    subtitle = "管理 OpenAI 兼容服务商、模型、测试连接与分功能路由",
                    onClick = onOpenAiProviders,
                )
            }
            item {
                MyMenuRow(
                    icon = Icons.Outlined.Settings,
                    title = stringResource(UiR.string.my_entry_general_settings),
                    subtitle = "每日目标、复习目标、浅色/深色主题与界面语言",
                    onClick = onOpenSettings,
                )
            }
            item {
                MyMenuRow(
                    icon = Icons.Outlined.Public,
                    title = stringResource(UiR.string.my_entry_content_sources),
                    subtitle = "查看已注册公开资源授权协议、状态与启用开关",
                    onClick = onOpenContentSources,
                )
            }

            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(UiR.string.ai_providers_security_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(UiR.string.ai_providers_security_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Version: Phase 0 Foundation (v0.1.0)",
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

@Composable
private fun MyMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
