package com.englishflow.data.content

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.DictionaryEntry
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.network.NetworkErrorMapper
import com.englishflow.core.network.api.FreeDictionaryApi
import com.englishflow.core.network.api.GutenbergOfficialApi
import com.englishflow.core.network.api.GutendexApi
import com.englishflow.core.network.api.LibriVoxApi
import com.englishflow.core.network.api.RawDownloadApi
import com.englishflow.core.network.api.WikimediaApi
import com.englishflow.core.network.parser.GutenbergOpdsParser
import com.englishflow.data.mapper.toDictionaryEntry
import com.englishflow.data.mapper.toUnifiedContentItem
import com.englishflow.domain.content.ContentProvider
import com.englishflow.domain.content.ContentProviderRegistry
import com.englishflow.domain.model.ContentPage
import com.englishflow.domain.model.ContentQuery
import com.englishflow.domain.model.ProviderAvailability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectGutenbergAdapter @Inject constructor(
    private val gutendexApi: GutendexApi,
    private val gutenbergOfficialApi: GutenbergOfficialApi?,
    private val rawDownloadApi: RawDownloadApi?,
    private val errorMapper: NetworkErrorMapper,
) : ContentProvider {

    /** Convenience constructor preserving Phase 0 test compatibility. */
    constructor(
        gutendexApi: GutendexApi,
        errorMapper: NetworkErrorMapper,
    ) : this(gutendexApi, null, null, errorMapper)

    override val descriptor: ContentProviderConfig = ContentProviderConfig(
        providerId = PROVIDER_ID,
        displayName = "Project Gutenberg",
        providerType = ContentType.READING,
        baseUrl = "https://www.gutenberg.org/",
        supportedTypes = setOf(ContentType.READING),
        licenseNote = "Public Domain eBooks (verified per Project Gutenberg terms)",
        accessPolicy = "Official OPDS catalog & plain-text/EPUB downloads (gutenberg.org), with Gutendex metadata fallback.",
        requiresWebFallback = false,
        isEnabled = true,
        statusNote = "Ready via Project Gutenberg official OPDS catalog & full-text downloads.",
    )

    override fun availability(): ProviderAvailability = ProviderAvailability.Available

    override suspend fun fetchContents(query: ContentQuery): AppResult<ContentPage> {
        val page = query.page.coerceAtLeast(1)
        val searchExpr = buildOpdsQuery(query.query)
        val startIndex = ((page - 1) * OPDS_PAGE_SIZE) + 1

        if (gutenbergOfficialApi != null) {
            try {
                val xml = gutenbergOfficialApi.searchOpds(
                    query = searchExpr,
                    startIndex = startIndex,
                    sortOrder = if (query.query.isNullOrBlank()) "downloads" else null,
                ).string()
                val feed = GutenbergOpdsParser.parseSearchFeed(xml)
                if (feed.books.isNotEmpty() || query.query?.isNotBlank() == true) {
                    return AppResult.Success(
                        ContentPage(
                            items = feed.books.map { it.toUnifiedContentItem(PROVIDER_ID) },
                            page = page,
                            hasNextPage = feed.hasNextPage,
                            providerId = PROVIDER_ID,
                        ),
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Fall back to Gutendex catalog API if OPDS fails
            }
        }

        return try {
            val response = gutendexApi.getBooks(
                languages = "en",
                search = query.query?.takeIf { it.isNotBlank() },
                page = page,
            )
            AppResult.Success(
                ContentPage(
                    items = response.results.map { it.toUnifiedContentItem(PROVIDER_ID) },
                    page = page,
                    hasNextPage = response.next != null,
                    providerId = PROVIDER_ID,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t))
        }
    }

    suspend fun fetchBookText(bookId: Long, preferredUrl: String?): AppResult<String> {
        val downloader = rawDownloadApi
            ?: return AppResult.Error(AppError.UnsupportedFeature("Book downloader unavailable."))
        val candidates = buildList {
            if (!preferredUrl.isNullOrBlank()) add(preferredUrl)
            add("https://www.gutenberg.org/cache/epub/$bookId/pg$bookId.txt")
            add("https://www.gutenberg.org/files/$bookId/$bookId-0.txt")
            add("https://www.gutenberg.org/ebooks/$bookId.txt.utf-8")
        }.distinct()

        var lastError: Throwable? = null
        for (url in candidates) {
            try {
                val rawBytes = downloader.downloadBytes(url).bytes()
                val extracted = if (url.endsWith(".epub", ignoreCase = true) || url.contains("epub", ignoreCase = true) && !url.endsWith(".txt") && !url.endsWith(".utf-8")) {
                    extractPlainTextFromEpub(rawBytes)
                } else {
                    String(rawBytes, Charsets.UTF_8)
                }
                val cleaned = stripGutenbergBoilerplate(extracted)
                if (cleaned.isNotBlank()) {
                    return AppResult.Success(cleaned)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
            }
        }
        return AppResult.Error(
            lastError?.let { errorMapper.map(it) }
                ?: AppError.Network("Unable to download readable text for Gutenberg book #$bookId."),
        )
    }

    override suspend fun lookupDictionary(word: String): AppResult<List<UnifiedContentItem>> =
        AppResult.Error(AppError.UnsupportedFeature("Project Gutenberg does not provide dictionary lookups."))

    private fun buildOpdsQuery(rawQuery: String?): String {
        val clean = rawQuery?.trim().orEmpty()
        return if (clean.isEmpty()) "l.en" else "$clean l.en"
    }

    internal fun stripGutenbergBoilerplate(raw: String): String {
        val normalized = raw.replace("\r\n", "\n")
        val startMarker = Regex("""\*\*\*\s*START OF (?:THE|THIS) PROJECT GUTENBERG EBOOK[^\n]*\*\*\*""", RegexOption.IGNORE_CASE)
        val endMarker = Regex("""\*\*\*\s*END OF (?:THE|THIS) PROJECT GUTENBERG EBOOK[^\n]*\*\*\*""", RegexOption.IGNORE_CASE)

        val startIdx = startMarker.find(normalized)?.let { it.range.last + 1 } ?: 0
        val endIdx = endMarker.find(normalized, startIdx)?.range?.first ?: normalized.length
        return normalized.substring(startIdx, endIdx).trim()
    }

    private fun extractPlainTextFromEpub(bytes: ByteArray): String {
        val buffer = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.lowercase()
                if (!entry.isDirectory && (name.endsWith(".xhtml") || name.endsWith(".html") || name.endsWith(".htm"))) {
                    val html = zis.bufferedReader(Charsets.UTF_8).readText()
                    val plain = html
                        .replace(Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE), " ")
                        .replace(Regex("</?(p|div|h[1-6]|br|li)[^>]*>", RegexOption.IGNORE_CASE), "\n\n")
                        .replace(Regex("<[^>]+>"), "")
                        .replace("&nbsp;", " ")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .trim()
                    if (plain.isNotBlank()) {
                        buffer.append(plain).append("\n\n")
                    }
                }
                entry = zis.nextEntry
            }
        }
        return buffer.toString().trim()
    }

    companion object {
        const val PROVIDER_ID = "project_gutenberg"
        private const val OPDS_PAGE_SIZE = 25
    }
}

@Singleton
class WikimediaContentAdapter @Inject constructor(
    private val wikimediaApi: WikimediaApi,
    private val errorMapper: NetworkErrorMapper,
) : ContentProvider {

    override val descriptor: ContentProviderConfig = ContentProviderConfig(
        providerId = PROVIDER_ID,
        displayName = "Wikimedia / Wikipedia English",
        providerType = ContentType.READING,
        baseUrl = "https://en.wikipedia.org/",
        supportedTypes = setOf(ContentType.READING),
        licenseNote = "CC BY-SA 4.0 (attribution required)",
        accessPolicy = "Official MediaWiki Action & REST APIs with descriptive User-Agent and rate-limit backoff.",
        requiresWebFallback = false,
        isEnabled = true,
        statusNote = "Ready via MediaWiki search & full plain-text extract APIs.",
    )

    override fun availability(): ProviderAvailability = ProviderAvailability.Available

    override suspend fun fetchContents(query: ContentQuery): AppResult<ContentPage> {
        val searchTerm = query.query?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_TOPIC
        val pageSize = query.pageSize.coerceIn(1, 25)
        val page = query.page.coerceAtLeast(1)
        val offset = (page - 1) * pageSize

        return executeWithRateLimitRetry {
            try {
                val searchRes = wikimediaApi.searchArticles(
                    search = searchTerm,
                    limit = pageSize,
                    offset = offset,
                )
                val hits = searchRes.query?.search.orEmpty()
                if (hits.isNotEmpty()) {
                    return@executeWithRateLimitRetry AppResult.Success(
                        ContentPage(
                            items = hits.map { it.toUnifiedContentItem(PROVIDER_ID) },
                            page = page,
                            hasNextPage = searchRes.continueToken?.srOffset != null,
                            providerId = PROVIDER_ID,
                        ),
                    )
                }
                val compatTitle = searchRes.title
                if (searchRes.query == null && !compatTitle.isNullOrBlank()) {
                    val compatSummary = com.englishflow.core.network.dto.WikimediaSummaryDto(
                        title = compatTitle,
                        displayTitle = searchRes.displayTitle,
                        extract = searchRes.extract,
                        description = searchRes.description,
                        lang = searchRes.lang,
                        timestamp = searchRes.timestamp,
                        thumbnail = searchRes.thumbnail,
                        contentUrls = searchRes.contentUrls,
                    )
                    return@executeWithRateLimitRetry AppResult.Success(
                        ContentPage(
                            items = listOf(compatSummary.toUnifiedContentItem(PROVIDER_ID)),
                            page = 1,
                            hasNextPage = false,
                            providerId = PROVIDER_ID,
                        ),
                    )
                }
                // Fallback to single page summary endpoint if Action API returned zero hits
                val summary = wikimediaApi.getPageSummary(searchTerm.replace(' ', '_'))
                AppResult.Success(
                    ContentPage(
                        items = listOf(summary.toUnifiedContentItem(PROVIDER_ID)),
                        page = 1,
                        hasNextPage = false,
                        providerId = PROVIDER_ID,
                    ),
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppResult.Error(errorMapper.map(t))
            }
        }
    }

    suspend fun fetchFullArticleBody(
        pageId: Long?,
        fallbackTitle: String?,
    ): AppResult<WikimediaFullArticle> = executeWithRateLimitRetry {
        try {
            if (pageId != null && pageId > 0L) {
                val response = wikimediaApi.getArticleExtracts(pageIds = pageId.toString())
                val page = response.query?.pages?.firstOrNull { !it.missing }
                val extract = page?.extract?.trim().orEmpty()
                if (extract.isNotEmpty()) {
                    return@executeWithRateLimitRetry AppResult.Success(
                        WikimediaFullArticle(
                            title = page?.title ?: fallbackTitle.orEmpty(),
                            plainTextBody = extract,
                            canonicalUrl = page?.canonicalUrl ?: page?.fullUrl,
                            thumbnailUrl = page?.thumbnail?.source,
                        ),
                    )
                }
            }
            val titleTopic = fallbackTitle?.trim()?.takeIf { it.isNotBlank() }?.replace(' ', '_')
                ?: return@executeWithRateLimitRetry AppResult.Error(AppError.UnsupportedFeature("Article reference missing."))
            val summary = wikimediaApi.getPageSummary(titleTopic)
            val summaryBody = summary.extract?.trim().orEmpty()
            if (summaryBody.isEmpty()) {
                AppResult.Error(AppError.UnsupportedFeature("Wikimedia returned empty article text."))
            } else {
                AppResult.Success(
                    WikimediaFullArticle(
                        title = summary.title,
                        plainTextBody = summaryBody,
                        canonicalUrl = summary.contentUrls?.mobile?.page ?: summary.contentUrls?.desktop?.page,
                        thumbnailUrl = summary.thumbnail?.source,
                    ),
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t))
        }
    }

    private suspend fun <T> executeWithRateLimitRetry(block: suspend () -> AppResult<T>): AppResult<T> {
        var attempt = 0
        var delayMs = 400L
        while (true) {
            val result = block()
            if (result is AppResult.Error &&
                (result.error is AppError.RateLimited || (result.error as? AppError.Http)?.statusCode == 503) &&
                attempt < 2
            ) {
                attempt++
                delay(delayMs)
                delayMs *= 2
                continue
            }
            return result
        }
    }

    override suspend fun lookupDictionary(word: String): AppResult<List<UnifiedContentItem>> =
        AppResult.Error(AppError.UnsupportedFeature("Use Free Dictionary provider for word lookups."))

    data class WikimediaFullArticle(
        val title: String,
        val plainTextBody: String,
        val canonicalUrl: String?,
        val thumbnailUrl: String?,
    )

    companion object {
        const val PROVIDER_ID = "wikimedia_english"
        private const val DEFAULT_TOPIC = "English language"
    }
}

@Singleton
class FreeDictionaryAdapter @Inject constructor(
    private val dictionaryApi: FreeDictionaryApi,
    private val errorMapper: NetworkErrorMapper,
) : ContentProvider {

    override val descriptor: ContentProviderConfig = ContentProviderConfig(
        providerId = PROVIDER_ID,
        displayName = "Free Dictionary API (Wiktionary)",
        providerType = ContentType.DICTIONARY,
        baseUrl = "https://api.dictionaryapi.dev/",
        supportedTypes = setOf(ContentType.DICTIONARY),
        licenseNote = "CC BY-SA 3.0 (sourced from Wiktionary)",
        accessPolicy = "Public unauthenticated dictionary REST API.",
        requiresWebFallback = false,
        isEnabled = true,
        statusNote = "Ready for English word, phonetic, audio, and synonym lookups.",
    )

    override fun availability(): ProviderAvailability = ProviderAvailability.Available

    override suspend fun fetchContents(query: ContentQuery): AppResult<ContentPage> {
        val word = query.query?.trim()?.takeIf { it.isNotBlank() }
            ?: return AppResult.Error(AppError.Validation("Dictionary query requires a non-empty word."))
        return when (val lookup = lookupDictionary(word)) {
            is AppResult.Success -> AppResult.Success(
                ContentPage(items = lookup.value, page = 1, hasNextPage = false, providerId = PROVIDER_ID),
            )
            is AppResult.Error -> lookup
        }
    }

    suspend fun lookupDetailedWord(word: String, nowUtcMillis: Long): AppResult<DictionaryEntry> {
        val clean = word.trim().lowercase()
        if (clean.isEmpty()) {
            return AppResult.Error(AppError.Validation("Word cannot be empty."))
        }
        return try {
            val entries = dictionaryApi.lookupWord(clean)
            val mapped = entries.toDictionaryEntry(nowUtcMillis)
                ?: return AppResult.Error(AppError.UnsupportedFeature("No dictionary definition found for \"$word\"."))
            AppResult.Success(mapped)
        } catch (ce: CancellationException) {
            throw ce
        } catch (http: HttpException) {
            if (http.code() == 404) {
                AppResult.Error(AppError.UnsupportedFeature("Word \"$word\" was not found in Free Dictionary."))
            } else {
                AppResult.Error(errorMapper.map(http))
            }
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t))
        }
    }

    override suspend fun lookupDictionary(word: String): AppResult<List<UnifiedContentItem>> {
        val clean = word.trim().lowercase()
        if (clean.isEmpty()) {
            return AppResult.Error(AppError.Validation("Word cannot be empty."))
        }
        return try {
            val entries = dictionaryApi.lookupWord(clean)
            AppResult.Success(entries.map { it.toUnifiedContentItem(PROVIDER_ID) })
        } catch (ce: CancellationException) {
            throw ce
        } catch (http: HttpException) {
            if (http.code() == 404) {
                AppResult.Success(emptyList())
            } else {
                AppResult.Error(errorMapper.map(http))
            }
        } catch (t: Throwable) {
            AppResult.Error(errorMapper.map(t))
        }
    }

    companion object {
        const val PROVIDER_ID = "free_dictionary"
    }
}

@Singleton
class LibriVoxAudioAdapter @Inject constructor(
    private val libriVoxApi: LibriVoxApi,
    private val errorMapper: NetworkErrorMapper,
) : ContentProvider {

    override val descriptor: ContentProviderConfig = ContentProviderConfig(
        providerId = PROVIDER_ID,
        displayName = "LibriVox Public Audiobooks",
        providerType = ContentType.AUDIO,
        baseUrl = "https://librivox.org/",
        supportedTypes = setOf(ContentType.AUDIO),
        licenseNote = "Public Domain volunteer audiobook recordings",
        accessPolicy = "Public LibriVox JSON catalog API.",
        requiresWebFallback = false,
        isEnabled = true,
        statusNote = "Ready via LibriVox catalog API; Media3 playback arrives in Phase 2.",
    )

    override fun availability(): ProviderAvailability = ProviderAvailability.Available

    override suspend fun fetchContents(query: ContentQuery): AppResult<ContentPage> = try {
        val limit = query.pageSize.coerceIn(1, 50)
        val offset = ((query.page.coerceAtLeast(1) - 1) * limit)
        val response = libriVoxApi.getAudiobooks(
            limit = limit,
            offset = offset,
            titleSearch = query.query?.takeIf { it.isNotBlank() },
        )
        AppResult.Success(
            ContentPage(
                items = response.books.map { it.toUnifiedContentItem(PROVIDER_ID) },
                page = query.page.coerceAtLeast(1),
                hasNextPage = response.books.size >= limit,
                providerId = PROVIDER_ID,
            ),
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        AppResult.Error(errorMapper.map(t))
    }

    override suspend fun lookupDictionary(word: String): AppResult<List<UnifiedContentItem>> =
        AppResult.Error(AppError.UnsupportedFeature("LibriVox does not provide dictionary lookups."))

    companion object {
        const val PROVIDER_ID = "librivox_audio"
    }
}

@Singleton
class BbcLearningEnglishWebAdapter @Inject constructor() : ContentProvider {
    override val descriptor: ContentProviderConfig = ContentProviderConfig(
        providerId = PROVIDER_ID,
        displayName = "BBC Learning English",
        providerType = ContentType.LEARNING_COURSE,
        baseUrl = OFFICIAL_URL,
        supportedTypes = setOf(ContentType.READING, ContentType.AUDIO, ContentType.LEARNING_COURSE),
        licenseNote = "BBC copyright; no public redistribution API",
        accessPolicy = "No official public REST API; opens official website entry only without scraping.",
        requiresWebFallback = true,
        isEnabled = true,
        statusNote = "Official website entry only (copyrighted, no scraping).",
    )

    override fun availability(): ProviderAvailability = ProviderAvailability.WebEntryOnly(
        entryUrl = OFFICIAL_URL,
        reason = "BBC Learning English does not offer an open API; open official webpage directly.",
    )

    override suspend fun fetchContents(query: ContentQuery): AppResult<ContentPage> =
        AppResult.Error(
            AppError.UnsupportedFeature(
                "BBC Learning English does not provide an open API. Please open the official website ($OFFICIAL_URL).",
            ),
        )

    override suspend fun lookupDictionary(word: String): AppResult<List<UnifiedContentItem>> =
        AppResult.Error(AppError.UnsupportedFeature("BBC Learning English does not expose a dictionary API."))

    companion object {
        const val PROVIDER_ID = "bbc_learning_english"
        const val OFFICIAL_URL = "https://www.bbc.co.uk/learningenglish"
    }
}

@Singleton
class NewsInLevelsWebAdapter @Inject constructor() : ContentProvider {
    override val descriptor: ContentProviderConfig = ContentProviderConfig(
        providerId = PROVIDER_ID,
        displayName = "News in Levels",
        providerType = ContentType.READING,
        baseUrl = OFFICIAL_URL,
        supportedTypes = setOf(ContentType.READING, ContentType.AUDIO),
        licenseNote = "Proprietary website terms; no public API documented",
        accessPolicy = "No documented public API; provides official website entry without scraping.",
        requiresWebFallback = true,
        isEnabled = true,
        statusNote = "Official website entry only (no public API).",
    )

    override fun availability(): ProviderAvailability = ProviderAvailability.WebEntryOnly(
        entryUrl = OFFICIAL_URL,
        reason = "News in Levels has no public REST API; access via official website.",
    )

    override suspend fun fetchContents(query: ContentQuery): AppResult<ContentPage> =
        AppResult.Error(
            AppError.UnsupportedFeature(
                "News in Levels does not offer a documented public API. Please visit $OFFICIAL_URL.",
            ),
        )

    override suspend fun lookupDictionary(word: String): AppResult<List<UnifiedContentItem>> =
        AppResult.Error(AppError.UnsupportedFeature("News in Levels does not provide dictionary lookups."))

    companion object {
        const val PROVIDER_ID = "news_in_levels"
        const val OFFICIAL_URL = "https://www.newsinlevels.com/"
    }
}

@Singleton
class YouTubeOfficialAdapter @Inject constructor() : ContentProvider {
    override val descriptor: ContentProviderConfig = ContentProviderConfig(
        providerId = PROVIDER_ID,
        displayName = "YouTube Official (API / Embed)",
        providerType = ContentType.VIDEO,
        baseUrl = "https://www.googleapis.com/youtube/v3/",
        supportedTypes = setOf(ContentType.VIDEO),
        licenseNote = "YouTube Terms of Service & individual creator licenses",
        accessPolicy = "Requires user-supplied YouTube Data API v3 key & official embed player (Phase 2). Never extracts raw video streams.",
        requiresWebFallback = false,
        isEnabled = true,
        statusNote = "Pending Phase 2 YouTube Data API v3 configuration.",
    )

    override fun availability(): ProviderAvailability = ProviderAvailability.RequiresConfiguration(
        reason = "Requires user YouTube Data API v3 key & official embed integration (Phase 2).",
    )

    override suspend fun fetchContents(query: ContentQuery): AppResult<ContentPage> =
        AppResult.Error(
            AppError.UnsupportedFeature(
                "YouTube Official video discovery requires Phase 2 API key configuration and uses official embed playback only.",
            ),
        )

    override suspend fun lookupDictionary(word: String): AppResult<List<UnifiedContentItem>> =
        AppResult.Error(AppError.UnsupportedFeature("YouTube does not provide dictionary lookups."))

    companion object {
        const val PROVIDER_ID = "youtube_official"
    }
}

@Singleton
class DefaultContentProviderRegistry @Inject constructor(
    private val providers: Set<@JvmSuppressWildcards ContentProvider>,
) : ContentProviderRegistry {
    override fun getAllProviders(): List<ContentProvider> =
        providers.sortedBy { it.descriptor.displayName }

    override fun getProvider(providerId: String): ContentProvider? =
        providers.firstOrNull { it.descriptor.providerId == providerId }

    override fun getProvidersForType(type: ContentType): List<ContentProvider> =
        providers
            .filter { type in it.descriptor.supportedTypes || it.descriptor.providerType == type }
            .sortedBy { it.descriptor.displayName }
}
