package com.englishflow.feature.vocabulary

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishflow.core.common.UtcTimeFormatter
import com.englishflow.core.model.AudioSourceType
import com.englishflow.core.model.ReviewFeedback
import com.englishflow.core.model.VocabularyWord
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.audio.PronunciationPlaybackState
import com.englishflow.core.ui.audio.rememberPronunciationPlayer
import com.englishflow.core.ui.components.ErrorStateView
import com.englishflow.core.ui.components.LoadingStateView

@Composable
fun VocabularyReviewRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VocabularyReviewViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    VocabularyReviewScreen(
        uiState = uiState,
        onNavigateBack = {
            viewModel.finishReviewSession()
            onNavigateBack()
        },
        onRetry = { viewModel.loadQueue() },
        onFlipCard = viewModel::flipCard,
        onToggleShowPhonetic = viewModel::toggleShowPhoneticOnFront,
        onSubmitFeedback = viewModel::submitFeedback,
        onToggleFavorite = viewModel::toggleFavoriteCurrentWord,
        onGenerateMnemonic = viewModel::generateAiMnemonic,
        onRestartExtraPractice = viewModel::restartWithExtraPractice,
        onCacheWordAudio = viewModel::cacheAudioForCurrentWord,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocabularyReviewScreen(
    uiState: VocabularyReviewUiState,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    onFlipCard: () -> Unit,
    onToggleShowPhonetic: () -> Unit,
    onSubmitFeedback: (ReviewFeedback) -> Unit,
    onToggleFavorite: () -> Unit,
    onGenerateMnemonic: () -> Unit,
    onRestartExtraPractice: () -> Unit,
    onCacheWordAudio: suspend (String, String) -> String? = { _, _ -> null },
    modifier: Modifier = Modifier,
) {
    val pronunciationPlayer = rememberPronunciationPlayer()
    val playbackState by pronunciationPlayer.state.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(UiR.string.vocab_review_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "返回",
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleShowPhonetic) {
                        Icon(
                            imageVector = if (uiState.showPhoneticOnFront) {
                                Icons.Outlined.Visibility
                            } else {
                                Icons.Outlined.VisibilityOff
                            },
                            contentDescription = "切换正面音标显示",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> LoadingStateView(modifier = Modifier.padding(innerPadding))
            uiState.errorMessage != null && uiState.sessionWords.isEmpty() -> ErrorStateView(
                message = uiState.errorMessage,
                onRetry = onRetry,
                modifier = Modifier.padding(innerPadding),
            )
            uiState.sessionCompleted || uiState.currentWord == null -> {
                ReviewSessionCompletedContent(
                    uiState = uiState,
                    onNavigateBack = onNavigateBack,
                    onRestartExtraPractice = onRestartExtraPractice,
                    modifier = Modifier.padding(innerPadding),
                )
            }
            else -> {
                val word = uiState.currentWord ?: return@Scaffold
                val total = uiState.sessionWords.size.coerceAtLeast(1)
                val progress = ((uiState.currentIndex + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "进度 ${uiState.currentIndex + 1} / $total",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "本次用时 ${UtcTimeFormatter.formatDurationSeconds(uiState.sessionElapsedSeconds)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val lastSaved = uiState.lastSavedIntervalDays
                    if (lastSaved != null) {
                        Text(
                            text = "上一词复习已保存，下次间隔 $lastSaved 天",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    val err = uiState.errorMessage
                    if (!err.isNullOrBlank()) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            ),
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    FlashcardView(
                        word = word,
                        isFlipped = uiState.isCardFlipped,
                        showPhoneticOnFront = uiState.showPhoneticOnFront,
                        playbackState = playbackState,
                        isGeneratingMnemonic = uiState.isGeneratingMnemonic,
                        mnemonicError = uiState.mnemonicError,
                        onPlayAudio = {
                            if (playbackState.activeWord == word.word && playbackState.isPlaying) {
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
                        onToggleFavorite = onToggleFavorite,
                        onGenerateMnemonic = onGenerateMnemonic,
                    )

                    if (!uiState.isCardFlipped) {
                        Button(
                            onClick = onFlipCard,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 14.dp),
                        ) {
                            Text(stringResource(UiR.string.vocab_review_show_answer))
                        }
                    } else {
                        Text(
                            text = "请根据回忆准确度评分（SM-2 自动计算下次复习时间）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FeedbackRatingButton(
                                label = "Again\n不认识",
                                intervalDays = uiState.intervalPreviews[ReviewFeedback.AGAIN] ?: 1,
                                enabled = !uiState.isSubmitting,
                                isDestructive = true,
                                onClick = { onSubmitFeedback(ReviewFeedback.AGAIN) },
                                modifier = Modifier.weight(1f),
                            )
                            FeedbackRatingButton(
                                label = "Hard\n困难",
                                intervalDays = uiState.intervalPreviews[ReviewFeedback.HARD] ?: 1,
                                enabled = !uiState.isSubmitting,
                                onClick = { onSubmitFeedback(ReviewFeedback.HARD) },
                                modifier = Modifier.weight(1f),
                            )
                            FeedbackRatingButton(
                                label = "Good\n一般",
                                intervalDays = uiState.intervalPreviews[ReviewFeedback.GOOD] ?: 1,
                                enabled = !uiState.isSubmitting,
                                isPrimary = true,
                                onClick = { onSubmitFeedback(ReviewFeedback.GOOD) },
                                modifier = Modifier.weight(1f),
                            )
                            FeedbackRatingButton(
                                label = "Easy\n简单",
                                intervalDays = uiState.intervalPreviews[ReviewFeedback.EASY] ?: 4,
                                enabled = !uiState.isSubmitting,
                                onClick = { onSubmitFeedback(ReviewFeedback.EASY) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardView(
    word: VocabularyWord,
    isFlipped: Boolean,
    showPhoneticOnFront: Boolean,
    playbackState: PronunciationPlaybackState,
    isGeneratingMnemonic: Boolean,
    mnemonicError: String?,
    onPlayAudio: () -> Unit,
    onReplayAudio: () -> Unit,
    onToggleFavorite: () -> Unit,
    onGenerateMnemonic: () -> Unit,
) {
    val phonetic = word.phoneticUs ?: word.phoneticUk
    val pos = word.partOfSpeech
    val zh = word.meaningZh
    val en = word.meaningEn
    val srcTitle = word.sourceTitle
    val remoteAudio = word.audioUrlUs?.takeIf { it.isNotBlank() } ?: word.audioUrlUk?.takeIf { it.isNotBlank() }
    val isActiveWord = playbackState.activeWord == word.word
    val isPlaying = isActiveWord && playbackState.isPlaying

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = word.word,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPlayAudio) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.VolumeUp,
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

            if ((showPhoneticOnFront || isFlipped) && !phonetic.isNullOrBlank()) {
                Text(
                    text = phonetic,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            val sourceLabel = when {
                isActiveWord && playbackState.sourceType != AudioSourceType.UNAVAILABLE ->
                    VocabularyTextParsers.audioSourceLabel(playbackState.sourceType)
                !word.audioCachePath.isNullOrBlank() -> "真人发音（已缓存）"
                !remoteAudio.isNullOrBlank() -> "真人发音（在线）"
                else -> "系统合成语音 (TTS 备用)"
            }
            AssistChip(
                onClick = onPlayAudio,
                label = { Text(sourceLabel) },
            )

            val playErr = playbackState.errorMessage
            if (isActiveWord && !playErr.isNullOrBlank()) {
                Text(
                    text = playErr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            if (isFlipped) {
                HorizontalDivider()

                if (!pos.isNullOrBlank()) {
                    Text(
                        text = "词性: $pos",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                if (!zh.isNullOrBlank()) {
                    Text(
                        text = zh,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                if (!en.isNullOrBlank()) {
                    Text(
                        text = en,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val examples = VocabularyTextParsers.parseStringList(word.examplesJson)
                if (examples.isNotEmpty()) {
                    Text(
                        text = "例句",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    examples.take(3).forEach { example ->
                        Text(
                            text = "• $example",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                val phrases = VocabularyTextParsers.parseStringList(word.phrasesJson)
                val synonyms = VocabularyTextParsers.parseStringList(word.synonymsJson)
                if (phrases.isNotEmpty() || synonyms.isNotEmpty()) {
                    val combined = (phrases + synonyms).distinct().take(6).joinToString(" · ")
                    Text(
                        text = "搭配/近义: $combined",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (!srcTitle.isNullOrBlank()) {
                    Text(
                        text = "来源文章: $srcTitle",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                HorizontalDivider()

                val mnemonic = VocabularyTextParsers.parseMnemonic(word.aiMnemonicJson)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (mnemonic != null) "AI 助记（AI 生成内容）" else "AI 智能助记",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(
                        onClick = onGenerateMnemonic,
                        enabled = !isGeneratingMnemonic,
                    ) {
                        if (isGeneratingMnemonic) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (mnemonic == null) {
                                    " " + stringResource(UiR.string.vocab_ai_mnemonic)
                                } else {
                                    " 重新生成"
                                },
                            )
                        }
                    }
                }

                if (!mnemonicError.isNullOrBlank()) {
                    Text(
                        text = mnemonicError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (mnemonic != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ) {
                        Text(
                            text = mnemonic.rawAiText.ifBlank { mnemonic.chineseMnemonic },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackRatingButton(
    label: String,
    intervalDays: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
    isPrimary: Boolean = false,
) {
    val containerColor = when {
        isDestructive -> MaterialTheme.colorScheme.errorContainer
        isPrimary -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = when {
        isDestructive -> MaterialTheme.colorScheme.onErrorContainer
        isPrimary -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "${intervalDays}天",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun ReviewSessionCompletedContent(
    uiState: VocabularyReviewUiState,
    onNavigateBack: () -> Unit,
    onRestartExtraPractice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accuracy = if (uiState.reviewedInSession > 0) {
        (uiState.correctInSession * 100) / uiState.reviewedInSession
    } else {
        100
    }
    val queueSummary = uiState.queueSummary

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (uiState.reviewedInSession > 0) {
                stringResource(UiR.string.vocab_review_done_title)
            } else {
                "今日暂无到期或新待学单词"
            },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (uiState.reviewedInSession > 0) {
                "本次复习 ${uiState.reviewedInSession} 个单词 · 正确率 $accuracy% · 本次学习 ${UtcTimeFormatter.formatDurationSeconds(uiState.sessionElapsedSeconds)}"
            } else {
                "你可以从阅读文章点击查词加入生词本，或直接开启额外巩固练习。"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (queueSummary != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "今日累计已复习 ${queueSummary.todayReviewedCount} / ${queueSummary.dailyReviewTarget}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onNavigateBack,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("返回词库")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onRestartExtraPractice,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(UiR.string.vocab_review_extra))
        }
    }
}
