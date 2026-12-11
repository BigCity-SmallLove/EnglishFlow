package com.englishflow.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.DispatcherProvider
import com.englishflow.core.database.EnglishFlowDatabase
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentCacheStatus
import com.englishflow.core.model.ContentType
import com.englishflow.core.network.NetworkErrorMapper
import com.englishflow.core.network.NetworkJson
import com.englishflow.core.network.api.FreeDictionaryApi
import com.englishflow.core.network.api.GutenbergOfficialApi
import com.englishflow.core.network.api.GutendexApi
import com.englishflow.core.network.api.RawDownloadApi
import com.englishflow.core.network.api.WikimediaApi
import com.englishflow.core.testing.FakeClockProvider
import com.englishflow.data.content.FreeDictionaryAdapter
import com.englishflow.data.content.ProjectGutenbergAdapter
import com.englishflow.data.content.WikimediaContentAdapter
import com.englishflow.data.repository.DictionaryRepositoryImpl
import com.englishflow.domain.model.ContentQuery
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase1ContentAdaptersTest {

    private lateinit var server: MockWebServer
    private lateinit var fastOkHttp: OkHttpClient
    private lateinit var errorMapper: NetworkErrorMapper
    private lateinit var db: EnglishFlowDatabase

    private val immediateDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        fastOkHttp = OkHttpClient.Builder()
            .connectTimeout(250, TimeUnit.MILLISECONDS)
            .readTimeout(250, TimeUnit.MILLISECONDS)
            .writeTimeout(250, TimeUnit.MILLISECONDS)
            .build()
        errorMapper = NetworkErrorMapper(NetworkJson.instance)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EnglishFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    private inline fun <reified T> createFastService(baseUrl: String): T =
        Retrofit.Builder()
            .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
            .client(fastOkHttp)
            .addConverterFactory(NetworkJson.instance.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(T::class.java)

    @After
    fun tearDown() {
        db.close()
        server.shutdown()
    }

    @Test
    fun `projectGutenbergAdapter parses official OPDS catalog strips boilerplate and handles errors and timeouts`() = runTest {
        val baseUrl = server.url("/").toString()
        val opdsFeed = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <link rel="next" href="${baseUrl}ebooks/search.opds/?start_index=26" type="application/atom+xml;profile=opds-catalog"/>
              <entry>
                <id>https://www.gutenberg.org/ebooks/1342.opds</id>
                <title>Pride and Prejudice</title>
                <updated>2025-12-01T10:00:00Z</updated>
                <author><name>Jane Austen</name></author>
                <content type="text">English romantic novel</content>
                <link rel="http://opds-spec.org/image" type="image/jpeg" href="https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg"/>
                <link rel="http://opds-spec.org/acquisition" type="text/plain; charset=utf-8" href="${baseUrl}cache/epub/1342/pg1342.txt"/>
                <link rel="alternate" type="text/html" href="https://www.gutenberg.org/ebooks/1342"/>
              </entry>
            </feed>
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(opdsFeed))

        val adapter = ProjectGutenbergAdapter(
            gutendexApi = createFastService<GutendexApi>(baseUrl),
            gutenbergOfficialApi = createFastService<GutenbergOfficialApi>(baseUrl),
            rawDownloadApi = createFastService<RawDownloadApi>(baseUrl),
            errorMapper = errorMapper,
        )

        val catalog = (adapter.fetchContents(ContentQuery(query = "pride", page = 1)) as AppResult.Success).value
        assertThat(catalog.hasNextPage).isTrue()
        val item = catalog.items.single()
        assertThat(item.contentId).isEqualTo("project_gutenberg_1342")
        assertThat(item.externalId).isEqualTo("1342")
        assertThat(item.level).isEqualTo(CefrLevel.UNKNOWN)
        assertThat(item.cacheStatus).isEqualTo(ContentCacheStatus.METADATA_ONLY)

        // Test plain-text download and boilerplate stripping
        val rawNovel = """
            Project Gutenberg header license notice
            *** START OF THIS PROJECT GUTENBERG EBOOK PRIDE AND PREJUDICE ***
            It is a truth universally acknowledged.
            *** END OF THIS PROJECT GUTENBERG EBOOK PRIDE AND PREJUDICE ***
            End license text
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(rawNovel))
        val textRes = adapter.fetchBookText(1342L, "${baseUrl}cache/epub/1342/pg1342.txt")
        assertThat((textRes as AppResult.Success).value).isEqualTo("It is a truth universally acknowledged.")

        // OPDS 500 + Gutendex 500 -> returns honest Http error
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(MockResponse().setResponseCode(500))
        val httpErr = adapter.fetchContents(ContentQuery(query = "austen"))
        assertThat(httpErr).isInstanceOf(AppResult.Error::class.java)
        assertThat((httpErr as AppResult.Error).error).isInstanceOf(AppError.Http::class.java)

        // Timeout handling
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val timeoutErr = adapter.fetchContents(ContentQuery(query = "emma"))
        assertThat((timeoutErr as AppResult.Error).error).isInstanceOf(AppError.Timeout::class.java)
    }

    @Test
    fun `wikimediaAdapter searches paginates fetches full extracts and retries HTTP 429`() = runTest {
        val baseUrl = server.url("/").toString()
        val adapter = WikimediaContentAdapter(
            wikimediaApi = createFastService<WikimediaApi>(baseUrl),
            errorMapper = errorMapper,
        )

        // First call returns 429, second call succeeds with paginated search results
        server.enqueue(MockResponse().setResponseCode(429))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "continue": {"sroffset": 15},
                  "query": {
                    "search": [
                      {
                        "pageid": 49610,
                        "title": "Renaissance",
                        "snippet": "The <span class=\"searchmatch\">Renaissance</span> was a cultural movement.",
                        "wordcount": 12000,
                        "timestamp": "2025-12-01T00:00:00Z"
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        val searchPage = (adapter.fetchContents(ContentQuery(contentType = ContentType.READING, query = "Renaissance", page = 1)) as AppResult.Success).value
        assertThat(searchPage.hasNextPage).isTrue()
        val wikiItem = searchPage.items.single()
        assertThat(wikiItem.contentId).isEqualTo("wikimedia_english_49610")
        assertThat(wikiItem.description).doesNotContain("<span")
        assertThat(wikiItem.level).isEqualTo(CefrLevel.UNKNOWN)

        // Full plain-text extract with missing thumbnail handled gracefully
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "query": {
                    "pages": [
                      {
                        "pageid": 49610,
                        "title": "Renaissance",
                        "extract": "First paragraph of Renaissance.\n\nSecond paragraph.",
                        "canonicalurl": "https://en.wikipedia.org/wiki/Renaissance"
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        val bodyRes = (adapter.fetchFullArticleBody(49610L, "Renaissance") as AppResult.Success).value
        assertThat(bodyRes.plainTextBody).contains("First paragraph of Renaissance.")
        assertThat(bodyRes.thumbnailUrl).isNull()

        // Timeout case
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val timeout = adapter.fetchFullArticleBody(49610L, "Renaissance")
        assertThat((timeout as AppResult.Error).error).isInstanceOf(AppError.Timeout::class.java)
    }

    @Test
    fun `freeDictionaryAdapter and DictionaryRepositoryImpl handle missing fields 404 timeout and offline cache`() = runTest {
        val baseUrl = server.url("/").toString()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val freeDict = FreeDictionaryAdapter(
            dictionaryApi = createFastService<FreeDictionaryApi>(baseUrl),
            errorMapper = errorMapper,
        )
        val rawApi = createFastService<RawDownloadApi>(baseUrl)
        val clock = FakeClockProvider()
        val repo = DictionaryRepositoryImpl(
            context = context,
            dictionaryCacheDao = db.dictionaryCacheDao(),
            freeDictionaryAdapter = freeDict,
            rawDownloadApi = rawApi,
            errorMapper = errorMapper,
            json = NetworkJson.instance,
            clockProvider = clock,
            dispatchers = immediateDispatchers,
        )

        // Missing phonetics audio and examples handled safely
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                [
                  {
                    "word": "ephemeral",
                    "meanings": [
                      {
                        "partOfSpeech": "adjective",
                        "definitions": [{"definition": "lasting for a very short time"}]
                      }
                    ],
                    "license": {"name": "CC BY-SA 3.0"}
                  }
                ]
                """.trimIndent(),
            ),
        )
        val fetched = (repo.lookupWord("ephemeral") as AppResult.Success).value
        assertThat(fetched.normalizedWord).isEqualTo("ephemeral")
        assertThat(fetched.primaryPhonetic()).isNull()
        assertThat(fetched.primaryAudioUrl()).isNull()
        assertThat(fetched.meanings.single().definitions.single().example).isNull()

        // Save Chinese note then verify offline Room cache serves it even if server is down
        repo.updateCachedChineseTranslation("ephemeral", "短暂的")
        server.enqueue(MockResponse().setResponseCode(500))
        val offlineCached = (repo.lookupWord("ephemeral", forceRefresh = true) as AppResult.Success).value
        assertThat(offlineCached.fromCache).isTrue()
        assertThat(offlineCached.translationZh).isEqualTo("短暂的")

        // 404 and timeout on uncached word
        server.enqueue(MockResponse().setResponseCode(404))
        val notFound = repo.lookupWord("nonexistentxyz")
        assertThat((notFound as AppResult.Error).error).isInstanceOf(AppError.UnsupportedFeature::class.java)

        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val timedOut = repo.lookupWord("anotherwordxyz")
        assertThat((timedOut as AppResult.Error).error).isInstanceOf(AppError.Timeout::class.java)
    }
}
