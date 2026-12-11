package com.englishflow.feature.movies

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.UiState
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.domain.usecase.ObserveContentProvidersUseCase
import com.englishflow.domain.usecase.ObserveModuleContentsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * AndroidX Media3 bridge prepared for Phase 2 video playback, speed control, and subtitle looping.
 * Only plays authorized/user-provided streams or official embeds; never extracts DRM/commercial video streams.
 */
class Media3PlayerControllerFactory @Inject constructor() {
    fun createPlayer(context: Context): ExoPlayer = ExoPlayer.Builder(context).build()

    fun buildMediaItem(streamUrl: String): MediaItem = MediaItem.fromUri(streamUrl)

    fun setPlaybackSpeed(player: ExoPlayer, speed: Float) {
        player.playbackParameters = PlaybackParameters(speed.coerceIn(0.5f, 2.5f))
    }
}

data class MoviesUiModel(
    val videoProviders: List<ContentProviderConfig>,
    val cachedVideos: List<UnifiedContentItem>,
)

@HiltViewModel
class MoviesViewModel @Inject constructor(
    private val observeContentProvidersUseCase: ObserveContentProvidersUseCase,
    private val observeModuleContentsUseCase: ObserveModuleContentsUseCase,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<MoviesUiModel>> = retryTrigger
        .flatMapLatest {
            combine(
                observeContentProvidersUseCase(ContentType.VIDEO),
                observeModuleContentsUseCase(ContentType.VIDEO),
            ) { providers, contents ->
                UiState.Success(MoviesUiModel(videoProviders = providers, cachedVideos = contents)) as UiState<MoviesUiModel>
            }.catch { throwable ->
                emit(UiState.Error(SecretRedactor.redact(throwable.message ?: "Failed to load movies module.")))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    fun retry() {
        retryTrigger.value += 1
    }
}
