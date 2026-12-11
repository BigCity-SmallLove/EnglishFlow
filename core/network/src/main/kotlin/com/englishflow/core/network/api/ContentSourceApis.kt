package com.englishflow.core.network.api

import com.englishflow.core.network.dto.FreeDictionaryEntryDto
import com.englishflow.core.network.dto.GutendexResponseDto
import com.englishflow.core.network.dto.LibriVoxResponseDto
import com.englishflow.core.network.dto.MediaWikiPagesResponseDto
import com.englishflow.core.network.dto.MediaWikiSearchResponseDto
import com.englishflow.core.network.dto.WikimediaSummaryDto
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

interface GutendexApi {
    @GET("books")
    suspend fun getBooks(
        @Query("languages") languages: String = "en",
        @Query("search") search: String? = null,
        @Query("page") page: Int = 1,
    ): GutendexResponseDto
}

interface GutenbergOfficialApi {
    @GET("ebooks/search.opds/")
    suspend fun searchOpds(
        @Query("query") query: String? = null,
        @Query("start_index") startIndex: Int = 1,
        @Query("sort_order") sortOrder: String? = null,
    ): ResponseBody

    @GET("ebooks/{bookId}.opds")
    suspend fun getBookDetailOpds(
        @Path("bookId") bookId: Long,
    ): ResponseBody
}

interface WikimediaApi {
    @GET("api/rest_v1/page/summary/{title}")
    suspend fun getPageSummary(
        @Path("title") title: String,
    ): WikimediaSummaryDto

    @GET("w/api.php")
    suspend fun searchArticles(
        @Query("action") action: String = "query",
        @Query("list") list: String = "search",
        @Query("srsearch") search: String,
        @Query("srlimit") limit: Int = 15,
        @Query("sroffset") offset: Int = 0,
        @Query("format") format: String = "json",
        @Query("formatversion") formatVersion: Int = 2,
    ): MediaWikiSearchResponseDto

    @GET("w/api.php")
    suspend fun getArticleExtracts(
        @Query("action") action: String = "query",
        @Query("prop") prop: String = "extracts|pageimages|info",
        @Query("inprop") inProp: String = "url",
        @Query("explaintext") explainText: Int = 1,
        @Query("pithumbsize") thumbSize: Int = 400,
        @Query("pageids") pageIds: String,
        @Query("format") format: String = "json",
        @Query("formatversion") formatVersion: Int = 2,
    ): MediaWikiPagesResponseDto
}

interface FreeDictionaryApi {
    @GET("api/v2/entries/en/{word}")
    suspend fun lookupWord(
        @Path("word") word: String,
    ): List<FreeDictionaryEntryDto>
}

interface LibriVoxApi {
    @GET("api/feed/audiobooks/")
    suspend fun getAudiobooks(
        @Query("format") format: String = "json",
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
        @Query("title") titleSearch: String? = null,
    ): LibriVoxResponseDto
}

interface RawDownloadApi {
    @GET
    suspend fun downloadText(@Url url: String): ResponseBody

    @GET
    @Streaming
    suspend fun downloadBytes(@Url url: String): ResponseBody
}
