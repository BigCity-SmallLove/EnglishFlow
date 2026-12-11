package com.englishflow.data

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.model.ContentType
import com.englishflow.core.network.NetworkClientFactory
import com.englishflow.core.network.NetworkErrorMapper
import com.englishflow.core.network.NetworkJson
import com.englishflow.core.network.api.FreeDictionaryApi
import com.englishflow.core.network.api.GutendexApi
import com.englishflow.core.network.api.LibriVoxApi
import com.englishflow.core.network.api.WikimediaApi
import com.englishflow.data.content.BbcLearningEnglishWebAdapter
import com.englishflow.data.content.FreeDictionaryAdapter
import com.englishflow.data.content.LibriVoxAudioAdapter
import com.englishflow.data.content.NewsInLevelsWebAdapter
import com.englishflow.data.content.ProjectGutenbergAdapter
import com.englishflow.data.content.WikimediaContentAdapter
import com.englishflow.data.content.YouTubeOfficialAdapter
import com.englishflow.domain.model.ContentQuery
import com.englishflow.domain.model.ProviderAvailability
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class ContentAdaptersTest {

    private lateinit var server: MockWebServer
    private lateinit var factory: NetworkClientFactory
    private lateinit var errorMapper: NetworkErrorMapper

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = NetworkJson.instance
        factory = NetworkClientFactory(OkHttpClient(), json)
        errorMapper = NetworkErrorMapper(json)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `projectGutenbergAdapter maps unified content fields and public domain license`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "count": 1,
                  "next": "https://gutendex.com/books/?page=2",
                  "results": [
                    {
                      "id": 1342,
                      "title": "Pride and Prejudice",
                      "authors": [{"name": "Austen, Jane"}],
                      "subjects": ["England -- Social life and customs"],
                      "languages": ["en"],
                      "copyright": false,
                      "formats": {"text/plain; charset=utf-8": "https://www.gutenberg.org/ebooks/1342.txt.utf-8"}
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )
        val adapter = ProjectGutenbergAdapter(
            factory.createService<GutendexApi>(server.url("/").toString()),
            errorMapper,
        )
        val result = adapter.fetchContents(ContentQuery(contentType = ContentType.READING))
        val page = (result as AppResult.Success).value

        assertThat(page.hasNextPage).isTrue()
        val item = page.items.single()
        assertThat(item.providerId).isEqualTo(ProjectGutenbergAdapter.PROVIDER_ID)
        assertThat(item.title).isEqualTo("Pride and Prejudice")
        assertThat(item.author).isEqualTo("Austen, Jane")
        assertThat(item.license).contains("Public Domain")
        assertThat(item.attribution).contains("Project Gutenberg")
        assertThat(item.contentType).isEqualTo(ContentType.READING)
    }

    @Test
    fun `wikimediaAdapter maps CC BY-SA 4_0 and attribution`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"title":"English language","extract":"West Germanic language","lang":"en","content_urls":{"mobile":{"page":"https://en.m.wikipedia.org/wiki/English_language"}}}""",
            ),
        )
        val adapter = WikimediaContentAdapter(
            factory.createService<WikimediaApi>(server.url("/").toString()),
            errorMapper,
        )
        val page = (adapter.fetchContents(ContentQuery(query = "English language")) as AppResult.Success).value
        val item = page.items.single()
        assertThat(item.license).isEqualTo("CC BY-SA 4.0")
        assertThat(item.attribution).contains("Wikimedia")
        assertThat(item.sourceUrl).contains("English_language")
    }

    @Test
    fun `freeDictionaryAdapter returns empty list on 404 and maps word entry on 200`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"word":"lucid","phonetic":"/ˈluːsɪd/","phonetics":[{"audio":"https://audio.test/lucid.mp3"}],"meanings":[{"partOfSpeech":"adjective","definitions":[{"definition":"expressed clearly; easy to understand"}]}],"license":{"name":"CC BY-SA 3.0"}}]""",
            ),
        )
        val adapter = FreeDictionaryAdapter(
            factory.createService<FreeDictionaryApi>(server.url("/").toString()),
            errorMapper,
        )
        val items = (adapter.lookupDictionary("lucid") as AppResult.Success).value
        assertThat(items.single().contentType).isEqualTo(ContentType.DICTIONARY)
        assertThat(items.single().description).contains("adjective")

        server.enqueue(MockResponse().setResponseCode(404))
        val notFound = (adapter.lookupDictionary("notawordxyz") as AppResult.Success).value
        assertThat(notFound).isEmpty()
    }

    @Test
    fun `libriVoxAdapter maps audio duration and public domain attribution`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"books":[{"id":"12","title":"Aesop's Fables","description":"<p>Classic fables</p>","url_librivox":"https://librivox.org/aesops-fables","language":"English","totaltimesecs":3600,"authors":[{"first_name":"Aesop","last_name":""}]}]}""",
            ),
        )
        val adapter = LibriVoxAudioAdapter(
            factory.createService<LibriVoxApi>(server.url("/").toString()),
            errorMapper,
        )
        val page = (adapter.fetchContents(ContentQuery(contentType = ContentType.AUDIO)) as AppResult.Success).value
        val item = page.items.single()
        assertThat(item.contentType).isEqualTo(ContentType.AUDIO)
        assertThat(item.duration).isEqualTo(3600L)
        assertThat(item.license).contains("Public Domain")
    }

    @Test
    fun `web only and unconfigured adapters honestly declare limitations without scraping`() = runTest {
        val bbc = BbcLearningEnglishWebAdapter()
        val news = NewsInLevelsWebAdapter()
        val yt = YouTubeOfficialAdapter()

        assertThat(bbc.availability()).isInstanceOf(ProviderAvailability.WebEntryOnly::class.java)
        assertThat(news.availability()).isInstanceOf(ProviderAvailability.WebEntryOnly::class.java)
        assertThat(yt.availability()).isInstanceOf(ProviderAvailability.RequiresConfiguration::class.java)

        assertThat((bbc.fetchContents(ContentQuery()) as AppResult.Error).error)
            .isInstanceOf(AppError.UnsupportedFeature::class.java)
        assertThat((news.fetchContents(ContentQuery()) as AppResult.Error).error)
            .isInstanceOf(AppError.UnsupportedFeature::class.java)
        assertThat((yt.fetchContents(ContentQuery()) as AppResult.Error).error)
            .isInstanceOf(AppError.UnsupportedFeature::class.java)
    }
}
