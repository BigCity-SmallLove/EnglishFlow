package com.englishflow.data.reading

import android.content.Context
import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.DispatcherProvider
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.common.runCatchingResult
import com.englishflow.core.database.dao.LearningContentDao
import com.englishflow.core.database.dao.ReadingProgressDao
import com.englishflow.core.model.ContentCacheStatus
import com.englishflow.core.model.ReadingProgress
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.network.NetworkErrorMapper
import com.englishflow.core.network.api.RawDownloadApi
import com.englishflow.data.content.ProjectGutenbergAdapter
import com.englishflow.data.content.WikimediaContentAdapter
import com.englishflow.data.mapper.toEntity
import com.englishflow.data.mapper.toModel
import com.englishflow.domain.feature.ReadingEngineContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages internal file storage (`filesDir/reading_cache/`) for full book/article texts
 * so large plain-text payloads are NOT stored inside SQLite blobs.
 */
@Singleton
class ReadingFileCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val cacheDir: File
        get() = File(context.filesDir, "reading_cache").apply { mkdirs() }

    fun readIfExists(localPath: String?, contentId: String): String? {
        val candidate = localPath?.let(::File)?.takeIf { it.exists() && it.length() > 0 }
            ?: fileFor(contentId).takeIf { it.exists() && it.length() > 0 }
            ?: return null
        return try {
            candidate.readText(Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun writeAtomic(contentId: String, bodyText: String): File {
        val target = fileFor(contentId)
        val tmp = File(cacheDir, "${target.name}.tmp")
        tmp.writeText(bodyText, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(bodyText, Charsets.UTF_8)
            tmp.delete()
        }
        return target
    }

    private fun fileFor(contentId: String): File {
        val safeName = contentId.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
        return File(cacheDir, "$safeName.txt")
    }
}

@Singleton
class ReadingEngineImpl @Inject constructor(
    private val readingFileCache: ReadingFileCache,
    private val learningContentDao: LearningContentDao,
    private val readingProgressDao: ReadingProgressDao,
    private val gutenbergAdapter: ProjectGutenbergAdapter,
    private val wikimediaAdapter: WikimediaContentAdapter,
    private val rawDownloadApi: RawDownloadApi,
    private val errorMapper: NetworkErrorMapper,
    private val clockProvider: ClockProvider,
    private val dispatchers: DispatcherProvider,
) : ReadingEngineContract {

    override suspend fun loadArticleBody(content: UnifiedContentItem): AppResult<String> =
        withContext(dispatchers.io) {
            val cached = readingFileCache.readIfExists(content.localBodyPath, content.contentId)
            if (cached != null) {
                learningContentDao.updateLastAccessed(content.contentId, clockProvider.nowUtcMillis())
                return@withContext AppResult.Success(cached)
            }

            val fetchedResult: AppResult<String> = when (content.providerId) {
                ProjectGutenbergAdapter.PROVIDER_ID -> {
                    val bookId = content.externalId.toLongOrNull()
                        ?: content.contentId.substringAfterLast('_').toLongOrNull()
                    if (bookId == null) {
                        AppResult.Error(AppError.Validation("Invalid Project Gutenberg book ID."))
                    } else {
                        gutenbergAdapter.fetchBookText(bookId, content.bodyUrl)
                    }
                }
                WikimediaContentAdapter.PROVIDER_ID -> {
                    val pageId = content.externalId.toLongOrNull()
                        ?: content.bodyUrl?.substringAfterLast('/')?.toLongOrNull()
                    when (val wikiRes = wikimediaAdapter.fetchFullArticleBody(pageId, content.title)) {
                        is AppResult.Success -> AppResult.Success(wikiRes.value.plainTextBody)
                        is AppResult.Error -> wikiRes
                    }
                }
                else -> {
                    val url = content.bodyUrl?.takeIf { it.startsWith("http") }
                    if (url != null) {
                        try {
                            AppResult.Success(rawDownloadApi.downloadText(url).string())
                        } catch (t: Throwable) {
                            AppResult.Error(errorMapper.map(t))
                        }
                    } else if (content.description.isNotBlank()) {
                        AppResult.Success(content.description)
                    } else {
                        AppResult.Error(AppError.UnsupportedFeature("This source does not support in-app text extraction."))
                    }
                }
            }

            val now = clockProvider.nowUtcMillis()
            when (fetchedResult) {
                is AppResult.Success -> {
                    val savedFile = readingFileCache.writeAtomic(content.contentId, fetchedResult.value)
                    learningContentDao.updateCacheMetadata(
                        contentId = content.contentId,
                        localBodyPath = savedFile.absolutePath,
                        cacheStatus = ContentCacheStatus.CACHED.name,
                        bodyUrl = content.bodyUrl,
                        updatedAtUtc = now,
                    )
                    learningContentDao.updateLastAccessed(content.contentId, now)
                    fetchedResult
                }
                is AppResult.Error -> {
                    // Preserve any existing file path; only mark FAILED if no cached file existed
                    if (content.localBodyPath == null) {
                        learningContentDao.updateCacheMetadata(
                            contentId = content.contentId,
                            localBodyPath = null,
                            cacheStatus = ContentCacheStatus.FAILED.name,
                            bodyUrl = content.bodyUrl,
                            updatedAtUtc = now,
                        )
                    }
                    fetchedResult
                }
            }
        }

    override suspend fun saveProgress(progress: ReadingProgress): AppResult<Unit> =
        withContext(dispatchers.io) {
            runCatchingResult(
                errorMapper = { t ->
                    AppError.Database(
                        userMessage = "Failed to save reading progress.",
                        technicalDetail = SecretRedactor.redact(t.message ?: t.toString()),
                        causeThrowable = t,
                    )
                },
            ) {
                readingProgressDao.upsert(progress.toEntity())
                learningContentDao.updateLastAccessed(progress.contentId, progress.lastReadAtUtc)
            }
        }

    override fun observeProgress(contentId: String): Flow<ReadingProgress?> =
        readingProgressDao.observeByContentId(contentId).map { it?.toModel() }

    override fun observeAllProgress(): Flow<Map<String, ReadingProgress>> =
        readingProgressDao.observeAll().map { rows ->
            rows.associate { it.contentId to it.toModel() }
        }
}
