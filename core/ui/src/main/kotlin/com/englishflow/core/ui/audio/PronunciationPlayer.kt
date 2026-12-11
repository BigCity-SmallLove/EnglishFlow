package com.englishflow.core.ui.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.englishflow.core.model.AudioSourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class PronunciationPlaybackState(
    val activeWord: String? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val sourceType: AudioSourceType = AudioSourceType.UNAVAILABLE,
    val errorMessage: String? = null,
)

/**
 * Plays Free Dictionary human pronunciation MP3s (with cache support, play/pause/replay)
 * and transparently falls back to Android System TTS while labeling [AudioSourceType] clearly.
 */
class PronunciationPlayer(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PronunciationPlaybackState())
    val state: StateFlow<PronunciationPlaybackState> = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingTtsWord: String? = null

    private var lastWord: String? = null
    private var lastLocalPath: String? = null
    private var lastRemoteUrl: String? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = tts?.setLanguage(Locale.US)
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(isPlaying = true, isLoading = false)
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.value = _state.value.copy(isPlaying = false, isLoading = false)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            isLoading = false,
                            errorMessage = "系统 TTS 朗读失败。",
                        )
                    }
                })
                pendingTtsWord?.let { pending ->
                    pendingTtsWord = null
                    speakWithTts(pending)
                }
            }
        }
    }

    fun play(
        word: String,
        localFilePath: String?,
        remoteUrl: String?,
        cacheAudioAsync: (suspend (String) -> String?)? = null,
    ) {
        lastWord = word
        lastLocalPath = localFilePath
        lastRemoteUrl = remoteUrl

        val localFile = localFilePath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
        if (localFile != null) {
            playMediaSource(
                word = word,
                dataSource = localFile.absolutePath,
                sourceType = AudioSourceType.HUMAN_CACHED,
            )
            return
        }

        val url = remoteUrl?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        if (url != null) {
            playMediaSource(
                word = word,
                dataSource = url,
                sourceType = AudioSourceType.HUMAN_RECORDING,
            )
            if (cacheAudioAsync != null) {
                scope.launch(Dispatchers.IO) {
                    val cachedPath = runCatching { cacheAudioAsync(url) }.getOrNull()
                    if (!cachedPath.isNullOrBlank()) {
                        lastLocalPath = cachedPath
                    }
                }
            }
            return
        }

        speakWithTts(word)
    }

    fun togglePlayPause() {
        val player = mediaPlayer
        if (player != null) {
            try {
                if (player.isPlaying) {
                    player.pause()
                    _state.value = _state.value.copy(isPlaying = false)
                } else {
                    player.start()
                    _state.value = _state.value.copy(isPlaying = true, errorMessage = null)
                }
                return
            } catch (_: IllegalStateException) {
                // Fall through to replay
            }
        }
        replay()
    }

    fun replay() {
        val word = lastWord ?: return
        play(word, lastLocalPath, lastRemoteUrl)
    }

    fun playSystemTts(word: String) {
        lastWord = word
        speakWithTts(word)
    }

    private fun playMediaSource(
        word: String,
        dataSource: String,
        sourceType: AudioSourceType,
    ) {
        stopPlaybackInternal()
        _state.value = PronunciationPlaybackState(
            activeWord = word,
            isPlaying = false,
            isLoading = true,
            sourceType = sourceType,
            errorMessage = null,
        )
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build(),
                )
                setDataSource(dataSource)
                setOnPreparedListener { player ->
                    player.start()
                    _state.value = _state.value.copy(isPlaying = true, isLoading = false, errorMessage = null)
                }
                setOnCompletionListener {
                    _state.value = _state.value.copy(isPlaying = false, isLoading = false)
                }
                setOnErrorListener { _, _, _ ->
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isLoading = false,
                        errorMessage = "真人发音音频播放失败，已切换系统合成语音 (TTS)。",
                    )
                    speakWithTts(word, preserveFailureNote = true)
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (t: Throwable) {
            _state.value = _state.value.copy(
                isPlaying = false,
                isLoading = false,
                errorMessage = "真人发音加载失败，已切换系统合成语音 (TTS)。",
            )
            speakWithTts(word, preserveFailureNote = true)
        }
    }

    private fun speakWithTts(word: String, preserveFailureNote: Boolean = false) {
        stopMediaPlayerOnly()
        val existingNote = if (preserveFailureNote) _state.value.errorMessage else null
        if (!ttsReady) {
            pendingTtsWord = word
            _state.value = PronunciationPlaybackState(
                activeWord = word,
                isPlaying = false,
                isLoading = false,
                sourceType = AudioSourceType.SYSTEM_TTS,
                errorMessage = existingNote ?: "系统 TTS 初始化中或设备未安装英语语音包。",
            )
            return
        }
        _state.value = PronunciationPlaybackState(
            activeWord = word,
            isPlaying = true,
            isLoading = false,
            sourceType = AudioSourceType.SYSTEM_TTS,
            errorMessage = existingNote,
        )
        tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "englishflow_tts_${System.currentTimeMillis()}")
    }

    private fun stopMediaPlayerOnly() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun stopPlaybackInternal() {
        stopMediaPlayerOnly()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun release() {
        stopPlaybackInternal()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        scope.cancel()
    }
}

@Composable
fun rememberPronunciationPlayer(): PronunciationPlayer {
    val context = LocalContext.current
    val player = remember(context) { PronunciationPlayer(context) }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    return player
}
