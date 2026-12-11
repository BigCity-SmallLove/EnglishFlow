package com.englishflow.feature.reading

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentCacheStatus
import com.englishflow.core.model.UiState
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.components.EnglishFlowTopBar
import com.englishflow.core.ui.components.ErrorStateView
import com.englishflow.core.ui.components.LoadingStateView
import com.englishflow.core.ui.components.SectionHeader
import com.englishflow.core.ui.components.StatusPill

@Composable
fun ReadingRoute(
    onOpenReader: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReadingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ReadingScreen(
        uiState = uiState,
        onSelectLevel = viewModel::selectLevel,
        onRetry = viewModel::retry,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectSourceFilter = viewModel::selectSourceFilter,
        onSyncCatalog = { viewModel.syncCatalog(nextPage = false) },
        onLoadNextPage = { viewModel.syncCatalog(nextPage = true) },
        onToggleFavorite = viewModel::toggleFavorite,
        onOpenReader = onOpenReader,
        modifier = modifier,
    )
}

@Composable
fun ReadingScreen(
    uiState: UiState<ReadingUiModel>,
    onSelectLevel: (CefrLevel?) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onSearchQueryChange: (String) -> Unit = {},
    onSelectSourceFilter: (ReadingSourceFilter) -> Unit = {},
    onSyncCatalog: () -> Unit = {},
    onLoadNextPage: () -> Unit = {},
    onToggleFavorite: (UnifiedContentItem) -> Unit = {},
    onOpenReader: (String) -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(
                title = stringResource(UiR.string.reading_title),
                actions = {
                    IconButton(onClick = onSyncCatalog) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(UiR.string.reading_sync_button),
                        )
                    }
                },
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Online Search & Sync Bar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = model.searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = { Text(stringResource(UiR.string.reading_search_hint)) },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = onSyncCatalog,
                                enabled = !model.isSyncing,
                            ) {
                                if (model.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(stringResource(UiR.string.reading_sync_button))
                                }
                            }
                        }
                    }

                    // Sync status / offline banner
                    if (!model.syncErrorMessage.isNullOrBlank()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                ),
                            ) {
                                Text(
                                    text = model.syncErrorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    } else if (!model.syncStatusMessage.isNullOrBlank()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                            ) {
                                Text(
                                    text = model.syncStatusMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    // Source & category filter row
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReadingSourceFilter.entries.forEach { filter ->
                                val label = when (filter) {
                                    ReadingSourceFilter.ALL -> stringResource(UiR.string.reading_filter_all_sources)
                                    ReadingSourceFilter.GUTENBERG -> "Project Gutenberg"
                                    ReadingSourceFilter.WIKIMEDIA -> "Wikimedia"
                                    ReadingSourceFilter.FAVORITES -> stringResource(UiR.string.reading_filter_favorites)
                                    ReadingSourceFilter.RECENT -> stringResource(UiR.string.reading_filter_recent)
                                }
                                FilterChip(
                                    selected = model.sourceFilter == filter,
                                    onClick = { onSelectSourceFilter(filter) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }

                    // CEFR level chips (includes unrated UNKNOWN)
                    item {
                        val levels = listOf(
                            null,
                            CefrLevel.UNKNOWN,
                            CefrLevel.A1,
                            CefrLevel.A2,
                            CefrLevel.B1,
                            CefrLevel.B2,
                            CefrLevel.C1,
                            CefrLevel.C2,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            levels.forEach { level ->
                                FilterChip(
                                    selected = model.selectedLevel == level,
                                    onClick = { onSelectLevel(level) },
                                    label = {
                                        val labelText = when (level) {
                                            null -> stringResource(UiR.string.reading_filter_all)
                                            CefrLevel.UNKNOWN -> stringResource(UiR.string.reading_level_unknown)
                                            else -> level.name
                                        }
                                        Text(labelText)
                                    },
                                )
                            }
                        }
                    }

                    if (model.items.isEmpty()) {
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
                                    Text(
                                        text = stringResource(UiR.string.reading_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = "点击“同步/搜索”从 Project Gutenberg（公版英语名著）与 Wikimedia（维基百科英语文章）获取真实阅读资源并支持离线缓存。",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Button(onClick = onSyncCatalog, enabled = !model.isSyncing) {
                                        Text(stringResource(UiR.string.reading_sync_button))
                                    }
                                }
                            }
                        }
                    } else {
                        items(model.items, key = { it.contentId }) { item ->
                            val progress = model.progressByContentId[item.contentId]
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenReader(item.contentId) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    if (!item.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = item.thumbnailUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 64.dp, height = 88.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = { onToggleFavorite(item) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                    contentDescription = "Favorite",
                                                    tint = if (item.isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }

                                        if (!item.author.isNullOrBlank()) {
                                            Text(
                                                text = item.author!!,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }

                                        Text(
                                            text = item.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            val levelLabel = when {
                                                item.level == CefrLevel.UNKNOWN -> stringResource(UiR.string.reading_level_unknown)
                                                item.isLevelAiEstimated -> stringResource(UiR.string.reading_level_ai_tag, item.level.name)
                                                else -> item.level.name
                                            }
                                            StatusPill(
                                                text = levelLabel,
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                            val isCached = item.cacheStatus == ContentCacheStatus.CACHED
                                            StatusPill(
                                                text = stringResource(
                                                    if (isCached) UiR.string.reading_cached_badge else UiR.string.reading_metadata_badge,
                                                ),
                                                containerColor = if (isCached) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant
                                                },
                                                contentColor = if (isCached) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }

                                        Text(
                                            text = "${item.license} • ${item.attribution}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )

                                        if (progress != null && progress.progressPercent > 0f) {
                                            LinearProgressIndicator(
                                                progress = { progress.progressPercent },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (model.canLoadNextPage) {
                            item {
                                OutlinedButton(
                                    onClick = onLoadNextPage,
                                    enabled = !model.isSyncing,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Outlined.CloudDownload, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("加载更多在线内容（第 ${model.currentPage + 1} 页）")
                                }
                            }
                        }
                    }

                    if (model.providers.isNotEmpty()) {
                        item {
                            SectionHeader(title = stringResource(UiR.string.reading_sources_title))
                        }
                        items(model.providers, key = { it.providerId }) { provider ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = provider.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (provider.requiresWebFallback) {
                                            StatusPill(
                                                text = stringResource(UiR.string.badge_web_only),
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.CloudDone,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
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
                }
            }
        }
    }
}
