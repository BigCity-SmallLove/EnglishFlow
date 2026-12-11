package com.englishflow.feature.vocabulary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishflow.core.model.AudioSourceType
import com.englishflow.core.model.UiState
import com.englishflow.core.model.VocabularyWord
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.audio.rememberPronunciationPlayer
import com.englishflow.core.ui.components.EnglishFlowTopBar
import com.englishflow.core.ui.components.ErrorStateView
import com.englishflow.core.ui.components.InDevelopmentBadge
import com.englishflow.core.ui.components.LoadingStateView
import com.englishflow.core.ui.components.PlannedCapabilityCard
import com.englishflow.core.ui.components.SectionHeader

@Composable
fun VocabularyRoute(
    onStartDailyReview: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: VocabularyViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    VocabularyScreen(
        uiState = uiState,
        onSetFilter = viewModel::setFilter,
        onSearchQueryChange = viewModel::setSearchQuery,
        onRetry = viewModel::retry,
        onStartDailyReview = onStartDailyReview,
        onQuickLookupQueryChange = viewModel::setQuickLookupQuery,
        onSubmitQuickLookup = viewModel::lookupQuickWord,
        onSaveLookedUpWord = viewModel::saveLookedUpWord,
        onClearLookupResult = viewModel::clearLookupResult,
        onToggleFavorite = viewModel::toggleFavorite,
        onCacheWordAudio = viewModel::cacheWordAudio,
        modifier = modifier,
    )
}

@Composable
fun VocabularyScreen(
    uiState: UiState<VocabularyUiModel>,
    onSetFilter: (VocabularyFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onStartDailyReview: (Boolean) -> Unit = {},
    onQuickLookupQueryChange: (String) -> Unit = {},
    onSubmitQuickLookup: () -> Unit = {},
    onSaveLookedUpWord: () -> Unit = {},
    onClearLookupResult: () -> Unit = {},
    onToggleFavorite: (VocabularyWord) -> Unit = {},
    onCacheWordAudio: suspend (String?, String) -> String? = { _, _ -> null },
) {
    val pronunciationPlayer = rememberPronunciationPlayer()
    val playbackState by pronunciationPlayer.state.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(title = stringResource(UiR.string.vocabulary_title))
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        DailyReviewSummaryCard(
                            model = model,
                            onStartDailyReview = onStartDailyReview,
                        )
                    }

                    item {
                        QuickDictionaryLookupCard(
                            model = model,
                            activeAudioWord = playbackState.activeWord,
                            isAudioPlaying = playbackState.isPlaying,
                            activeAudioSourceType = playbackState.sourceType,
                            onQueryChange = onQuickLookupQueryChange,
                            onLookup = onSubmitQuickLookup,
                            onSaveWord = onSaveLookedUpWord,
                            onClear = onClearLookupResult,
                            onPlayPronunciation = { wordText, audioUrl ->
                                if (playbackState.activeWord == wordText && playbackState.isPlaying) {
                                    pronunciationPlayer.togglePlayPause()
                                } else {
                                    pronunciationPlayer.play(
                                        word = wordText,
                                        localFilePath = null,
                                        remoteUrl = audioUrl,
                                        cacheAudioAsync = { url -> onCacheWordAudio(null, url) },
                                    )
                                }
                            },
                            onReplayPronunciation = { pronunciationPlayer.replay() },
                        )
                    }

                    if (!playbackState.errorMessage.isNullOrBlank()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                ),
                            ) {
                                Text(
                                    text = playbackState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedCard(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(UiR.string.vocabulary_stat_total, model.totalCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                            OutlinedCard(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(UiR.string.vocabulary_stat_due, model.dueCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                            OutlinedCard(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(UiR.string.vocabulary_stat_favorite, model.favoriteCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = model.searchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            label = { Text("搜索本地单词 / 释义") },
                        )
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = model.filter == VocabularyFilter.ALL,
                                onClick = { onSetFilter(VocabularyFilter.ALL) },
                                label = { Text(stringResource(UiR.string.vocabulary_filter_all)) },
                            )
                            FilterChip(
                                selected = model.filter == VocabularyFilter.DUE,
                                onClick = { onSetFilter(VocabularyFilter.DUE) },
                                label = { Text(stringResource(UiR.string.vocabulary_filter_due)) },
                            )
                            FilterChip(
                                selected = model.filter == VocabularyFilter.FAVORITE,
                                onClick = { onSetFilter(VocabularyFilter.FAVORITE) },
                                label = { Text(stringResource(UiR.string.vocabulary_filter_favorite)) },
                            )
                        }
                    }

                    if (model.filteredWords.isEmpty()) {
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
                                            text = stringResource(UiR.string.vocabulary_empty_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        InDevelopmentBadge(label = phase1Label)
                                    }
                                    Text(
                                        text = stringResource(UiR.string.vocabulary_empty_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(model.filteredWords, key = { it.wordId }) { word ->
                            val isActiveWord = playbackState.activeWord == word.word
                            VocabularyListWordCard(
                                word = word,
                                isActiveWord = isActiveWord,
                                isPlaying = isActiveWord && playbackState.isPlaying,
                                activeSourceType = if (isActiveWord) playbackState.sourceType else AudioSourceType.UNAVAILABLE,
                                onToggleFavorite = { onToggleFavorite(word) },
                                onPlayAudio = {
                                    if (isActiveWord && playbackState.isPlaying) {
                                        pronunciationPlayer.togglePlayPause()
                                    } else {
                                        val remoteAudio = word.audioUrlUs?.takeIf { it.isNotBlank() }
                                            ?: word.audioUrlUk?.takeIf { it.isNotBlank() }
                                        pronunciationPlayer.play(
                                            word = word.word,
                                            localFilePath = word.audioCachePath,
                                            remoteUrl = remoteAudio,
                                            cacheAudioAsync = { url -> onCacheWordAudio(word.wordId, url) },
                                        )
                                    }
                                },
                                onReplayAudio = { pronunciationPlayer.replay() },
                            )
                        }
                    }

                    item {
                        SectionHeader(title = "词汇模块扩展能力")
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "SM-2 每日间隔重复复习",
                            description = "今日队列去重调度、4 档回忆反馈与复习结果事务化落盘（Phase 2 将扩展 FSRS）。",
                            phaseLabel = phase1Label,
                            icon = Icons.Outlined.EventRepeat,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "英美音标、真人发音缓存与 TTS 备用",
                            description = "已接入 Free Dictionary API 音标/音频缓存，无真人录音时自动区分标注系统 TTS。",
                            phaseLabel = phase1Label,
                            icon = Icons.Outlined.VolumeUp,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "AI 词义助记与词库联动",
                            description = "复习卡片支持可选生成中文助记与例句；无 AI 配置时基础查词与复习仍完整可用。",
                            phaseLabel = phase1Label,
                            icon = Icons.Outlined.AutoAwesome,
                        )
                    }
                    item {
                        PlannedCapabilityCard(
                            title = "FSRS 算法升级",
                            description = "基于稳定度与难度参数动态调整长期记忆间隔。",
                            phaseLabel = stringResource(UiR.string.badge_phase_2),
                            icon = Icons.Outlined.Book,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyReviewSummaryCard(
    model: VocabularyUiModel,
    onStartDailyReview: (Boolean) -> Unit,
) {
    val target = model.dailyReviewTarget.coerceAtLeast(1)
    val progress = (model.todayReviewedCount.toFloat() / target.toFloat()).coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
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
                Text(
                    text = stringResource(UiR.string.vocab_review_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = "预计 ${model.estimatedReviewMinutes} 分钟",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Text(
                text = "到期复习 ${model.dueCount} · 新增词 ${model.newWordsCount} · 今日已复习 ${model.todayReviewedCount}/$target",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onStartDailyReview(false) },
                    enabled = model.hasReviewQueue,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(UiR.string.vocab_review_start))
                }
                if (model.totalCount > 0) {
                    OutlinedButton(
                        onClick = { onStartDailyReview(true) },
                    ) {
                        Text(stringResource(UiR.string.vocab_review_extra))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickDictionaryLookupCard(
    model: VocabularyUiModel,
    activeAudioWord: String?,
    isAudioPlaying: Boolean,
    activeAudioSourceType: AudioSourceType,
    onQueryChange: (String) -> Unit,
    onLookup: () -> Unit,
    onSaveWord: () -> Unit,
    onClear: () -> Unit,
    onPlayPronunciation: (String, String?) -> Unit,
    onReplayPronunciation: () -> Unit,
) {
    val entry = model.lookedUpEntry
    val errMsg = model.lookupError
    val statusMsg = model.lookupStatusMessage

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = model.quickLookupQuery,
                    onValueChange = onQueryChange,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text(stringResource(UiR.string.vocab_lookup_placeholder)) },
                )
                Button(
                    onClick = onLookup,
                    enabled = !model.isLookingUp,
                ) {
                    if (model.isLookingUp) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("查词")
                    }
                }
            }

            if (!errMsg.isNullOrBlank()) {
                Text(
                    text = errMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (!statusMsg.isNullOrBlank()) {
                Text(
                    text = statusMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (entry != null) {
                val phonetic = entry.primaryPhonetic()
                val audioUrl = entry.primaryAudioUrl()
                val isPlayingThis = activeAudioWord == entry.word && isAudioPlaying
                val isActiveThis = activeAudioWord == entry.word

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.word,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (!phonetic.isNullOrBlank()) {
                                    Text(
                                        text = phonetic,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onPlayPronunciation(entry.word, audioUrl) },
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingThis) Icons.Outlined.Pause else Icons.Outlined.VolumeUp,
                                        contentDescription = "播放发音",
                                    )
                                }
                                if (isActiveThis) {
                                    IconButton(onClick = onReplayPronunciation) {
                                        Icon(
                                            imageVector = Icons.Outlined.Replay,
                                            contentDescription = "重播发音",
                                        )
                                    }
                                }
                                IconButton(onClick = onClear) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "关闭查词结果",
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(
                                        if (audioUrl != null) {
                                            "含真人音频"
                                        } else {
                                            "无真人音频 · 备用系统 TTS"
                                        },
                                    )
                                },
                            )
                            if (entry.fromCache) {
                                AssistChip(
                                    onClick = {},
                                    label = { Text("离线缓存") },
                                )
                            }
                            if (isActiveThis && activeAudioSourceType != AudioSourceType.UNAVAILABLE) {
                                AssistChip(
                                    onClick = {},
                                    label = { Text(VocabularyTextParsers.audioSourceLabel(activeAudioSourceType)) },
                                )
                            }
                        }

                        entry.meanings.take(2).forEach { meaning ->
                            val firstDef = meaning.definitions.firstOrNull()
                            if (firstDef != null) {
                                Text(
                                    text = "[${meaning.partOfSpeech}] ${firstDef.definition}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                val ex = firstDef.example
                                if (!ex.isNullOrBlank()) {
                                    Text(
                                        text = "例句: $ex",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onSaveWord) {
                                Text(stringResource(UiR.string.reader_word_add_vocab))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VocabularyListWordCard(
    word: VocabularyWord,
    isActiveWord: Boolean,
    isPlaying: Boolean,
    activeSourceType: AudioSourceType,
    onToggleFavorite: () -> Unit,
    onPlayAudio: () -> Unit,
    onReplayAudio: () -> Unit,
) {
    val phonetic = word.phoneticUs ?: word.phoneticUk
    val pos = word.partOfSpeech
    val zh = word.meaningZh
    val en = word.meaningEn
    val srcTitle = word.sourceTitle
    val remoteAudio = word.audioUrlUs?.takeIf { it.isNotBlank() } ?: word.audioUrlUk?.takeIf { it.isNotBlank() }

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
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = word.word,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (!pos.isNullOrBlank()) {
                            Text(
                                text = pos,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    if (!phonetic.isNullOrBlank()) {
                        Text(
                            text = phonetic,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPlayAudio) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = "播放发音",
                        )
                    }
                    if (isActiveWord) {
                        IconButton(onClick = onReplayAudio) {
                            Icon(
                                imageVector = Icons.Outlined.Replay,
                                contentDescription = "重播",
                            )
                        }
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (word.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "收藏单词",
                            tint = if (word.isFavorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }

            if (!zh.isNullOrBlank()) {
                Text(
                    text = zh,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (!en.isNullOrBlank()) {
                Text(
                    text = en,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val accuracyText = if (word.totalReviewsCount > 0) {
                val pct = (word.correctReviewsCount * 100) / word.totalReviewsCount
                " · 正确率 $pct%"
            } else {
                ""
            }
            val audioBadge = when {
                isActiveWord && activeSourceType != AudioSourceType.UNAVAILABLE ->
                    " · ${VocabularyTextParsers.audioSourceLabel(activeSourceType)}"
                !word.audioCachePath.isNullOrBlank() -> " · 已缓存真人发音"
                !remoteAudio.isNullOrBlank() -> " · 含真人发音"
                else -> " · 备用系统 TTS"
            }

            Text(
                text = "复习 ${word.totalReviewsCount} 次$accuracyText · 间隔 ${word.intervalDays} 天$audioBadge",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!srcTitle.isNullOrBlank()) {
                Text(
                    text = "来源: $srcTitle",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}
