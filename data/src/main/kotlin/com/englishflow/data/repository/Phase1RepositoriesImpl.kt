package com.englishflow.data.repository

import android.content.Context
import android.os.SystemClock
import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.DispatcherProvider
import com.englishflow.core.common.EnglishTextTokenizer
import com.englishflow.core.common.TextChunker
import com.englishflow.core.database.dao.ActiveLearningSessionDao
import com.englishflow.core.database.dao.AiReadingNoteDao
import com.englishflow.core.database.dao.DictionaryCacheDao
import com.englishflow.core.model.ActiveSessionCheckpoint
import com.englishflow.core.model.AiNoteType
import com.englishflow.core.model.AiReadingNote
import com.englishflow.core.model.DictionaryEntry
import com.englishflow.core.network.NetworkErrorMapper
import com.englishflow.core.network.api.RawDownloadApi
import com.englishflow.data.content.FreeDictionaryAdapter
import com.englishflow.data.mapper.toEntity
import com.englishflow.data.mapper.toModel
import com.englishflow.domain.repository.ActiveSessionRepository
import com.englishflow.domain.repository.AiReadingNoteRepository
import com.englishflow.domain.repository.DictionaryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Android-backed ClockProvider using [SystemClock.elapsedRealtime] for true monotonic timing. */
@Singleton
class AndroidClockProvider @Inject constructor() : ClockProvider {
    override fun nowUtcMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
    override fun zoneId(): ZoneId = ZoneId.systemDefault()
}

@Singleton
class DictionaryRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dictionaryCacheDao: DictionaryCacheDao,
    private val freeDictionaryAdapter: FreeDictionaryAdapter,
    private val rawDownloadApi: RawDownloadApi,
    private val errorMapper: NetworkErrorMapper,
    private val json: Json,
    private val clockProvider: ClockProvider,
    private val dispatchers: DispatcherProvider,
) : DictionaryRepository {

    private val audioCacheDir: File
        get() = File(context.cacheDir, "audio_cache").apply { mkdirs() }

    override suspend fun getCachedWord(rawWord: String): DictionaryEntry? =
        withContext(dispatchers.io) {
            val key = EnglishTextTokenizer.normalizeForLookup(rawWord)
            if (key.isEmpty()) return@withContext null
            dictionaryCacheDao.getByNormalizedWord(key)?.toModel(json)
        }

    override suspend fun lookupWord(rawWord: String, forceRefresh: Boolean): AppResult<DictionaryEntry> =
        withContext(dispatchers.io) {
            val normalized = EnglishTextTokenizer.normalizeForLookup(rawWord)
            if (normalized.isEmpty()) {
                return@withContext AppResult.Error(AppError.Validation("Please enter a valid English word."))
            }

            val cached = dictionaryCacheDao.getByNormalizedWord(normalized)?.toModel(json)
            if (cached != null && !forceRefresh) {
                return@withContext AppResult.Success(cached)
            }

            when (val remote = freeDictionaryAdapter.lookupDetailedWord(normalized, clockProvider.nowUtcMillis())) {
                is AppResult.Success -> {
                    val preserved = remote.value.copy(translationZh = cached?.translationZh)
                    dictionaryCacheDao.upsert(preserved.toEntity(json))
                    AppResult.Success(preserved)
                }
                is AppResult.Error -> {
                    if (cached != null) AppResult.Success(cached) else remote
                }
            }
        }

    override suspend fun updateCachedChineseTranslation(normalizedWord: String, translationZh: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            runDbResult {
                dictionaryCacheDao.updateTranslationZh(normalizedWord.lowercase(), translationZh)
            }
        }

    override suspend fun cachePronunciationAudio(audioUrl: String): AppResult<String> =
        withContext(dispatchers.io) {
            val clean = audioUrl.trim()
            if (!clean.startsWith("https://") && !clean.startsWith("http://")) {
                return@withContext AppResult.Error(AppError.Validation("Invalid pronunciation audio URL."))
            }
            val file = File(audioCacheDir, "${TextChunker.sha256Hex(clean)}.mp3")
            if (file.exists() && file.length() > 0L) {
                return@withContext AppResult.Success(file.absolutePath)
            }
            try {
                val bytes = rawDownloadApi.downloadBytes(clean).bytes()
                if (bytes.isEmpty()) {
                    return@withContext AppResult.Error(AppError.Network("Audio file was empty."))
                }
                val tmp = File(audioCacheDir, "${file.name}.tmp")
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(file)) {
                    file.writeBytes(bytes)
                    tmp.delete()
                }
                AppResult.Success(file.absolutePath)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppResult.Error(errorMapper.map(t))
            }
        }
}

@Singleton
class AiReadingNoteRepositoryImpl @Inject constructor(
    private val aiReadingNoteDao: AiReadingNoteDao,
) : AiReadingNoteRepository {

    override fun observeNotesForContent(contentId: String): Flow<List<AiReadingNote>> =
        aiReadingNoteDao.observeByContentId(contentId).map { rows -> rows.map { it.toModel() } }

    override suspend fun findCachedNote(noteType: AiNoteType, sourceTextHash: String): AiReadingNote? =
        aiReadingNoteDao.findLatestByTypeAndHash(noteType.name, sourceTextHash)?.toModel()

    override suspend fun saveNote(note: AiReadingNote): AppResult<Unit> = runDbResult {
        aiReadingNoteDao.upsert(note.toEntity())
    }

    override suspend fun deleteNote(noteId: String): AppResult<Unit> = runDbResult {
        aiReadingNoteDao.deleteById(noteId)
    }
}

@Singleton
class ActiveSessionRepositoryImpl @Inject constructor(
    private val activeLearningSessionDao: ActiveLearningSessionDao,
) : ActiveSessionRepository {

    override suspend fun getActiveSession(): ActiveSessionCheckpoint? =
        activeLearningSessionDao.getLatest()?.toModel()

    override suspend fun upsertActiveSession(checkpoint: ActiveSessionCheckpoint) {
        activeLearningSessionDao.upsert(checkpoint.toEntity())
    }

    override suspend fun clearActiveSession(sessionId: String) {
        activeLearningSessionDao.deleteById(sessionId)
    }
}
