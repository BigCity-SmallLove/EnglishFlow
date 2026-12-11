package com.englishflow.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Project Gutenberg (Gutendex public API) DTOs. */
@Serializable
data class GutendexResponseDto(
    val count: Int = 0,
    val next: String? = null,
    val previous: String? = null,
    val results: List<GutendexBookDto> = emptyList(),
)

@Serializable
data class GutendexBookDto(
    val id: Long,
    val title: String,
    val authors: List<GutendexAuthorDto> = emptyList(),
    val subjects: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val copyright: Boolean? = null,
    val formats: Map<String, String> = emptyMap(),
)

@Serializable
data class GutendexAuthorDto(
    val name: String,
    @SerialName("birth_year") val birthYear: Int? = null,
    @SerialName("death_year") val deathYear: Int? = null,
)

/** Official Project Gutenberg OPDS parsed catalog & detail DTOs. */
data class GutenbergOpdsBookDto(
    val bookId: Long,
    val title: String,
    val authorsText: String?,
    val summary: String,
    val language: String,
    val sourceUrl: String,
    val plainTextUrl: String?,
    val epubUrl: String?,
    val thumbnailUrl: String?,
    val updatedIso: String?,
    val subjects: List<String> = emptyList(),
)

data class GutenbergOpdsFeedDto(
    val books: List<GutenbergOpdsBookDto>,
    val nextStartIndex: Int?,
    val hasNextPage: Boolean,
)

/** Wikimedia REST v1 page summary DTO (retained for backward compatibility). */
@Serializable
data class WikimediaSummaryDto(
    val title: String,
    @SerialName("displaytitle") val displayTitle: String? = null,
    val extract: String? = null,
    val description: String? = null,
    val lang: String = "en",
    val timestamp: String? = null,
    val thumbnail: WikimediaThumbnailDto? = null,
    @SerialName("content_urls") val contentUrls: WikimediaContentUrlsDto? = null,
)

@Serializable
data class WikimediaThumbnailDto(
    val source: String? = null,
)

@Serializable
data class WikimediaContentUrlsDto(
    val desktop: WikimediaPageUrlDto? = null,
    val mobile: WikimediaPageUrlDto? = null,
)

@Serializable
data class WikimediaPageUrlDto(
    val page: String? = null,
)

/** Official MediaWiki Action API DTOs (search + full plain-text extracts). */
@Serializable
data class MediaWikiSearchResponseDto(
    @SerialName("continue") val continueToken: MediaWikiContinueDto? = null,
    val query: MediaWikiSearchQueryDto? = null,
    val title: String? = null,
    @SerialName("displaytitle") val displayTitle: String? = null,
    val extract: String? = null,
    val description: String? = null,
    val lang: String = "en",
    val timestamp: String? = null,
    val thumbnail: WikimediaThumbnailDto? = null,
    @SerialName("content_urls") val contentUrls: WikimediaContentUrlsDto? = null,
)

@Serializable
data class MediaWikiContinueDto(
    @SerialName("sroffset") val srOffset: Int? = null,
    @SerialName("continue") val continueMarker: String? = null,
)

@Serializable
data class MediaWikiSearchQueryDto(
    @SerialName("searchinfo") val searchInfo: MediaWikiSearchInfoDto? = null,
    val search: List<MediaWikiSearchHitDto> = emptyList(),
)

@Serializable
data class MediaWikiSearchInfoDto(
    @SerialName("totalhits") val totalHits: Int? = null,
)

@Serializable
data class MediaWikiSearchHitDto(
    val ns: Int = 0,
    val title: String,
    @SerialName("pageid") val pageId: Long,
    val size: Int? = null,
    @SerialName("wordcount") val wordCount: Int? = null,
    val snippet: String? = null,
    val timestamp: String? = null,
)

@Serializable
data class MediaWikiPagesResponseDto(
    val query: MediaWikiPagesQueryDto? = null,
)

@Serializable
data class MediaWikiPagesQueryDto(
    val pages: List<MediaWikiPageDetailDto> = emptyList(),
)

@Serializable
data class MediaWikiPageDetailDto(
    @SerialName("pageid") val pageId: Long = 0L,
    val title: String = "",
    val extract: String? = null,
    @SerialName("fullurl") val fullUrl: String? = null,
    @SerialName("canonicalurl") val canonicalUrl: String? = null,
    val thumbnail: WikimediaThumbnailDto? = null,
    val touched: String? = null,
    val missing: Boolean = false,
)

/** Free Dictionary API (Wiktionary CC BY-SA 3.0) DTOs. */
@Serializable
data class FreeDictionaryEntryDto(
    val word: String,
    val phonetic: String? = null,
    val phonetics: List<FreeDictionaryPhoneticDto> = emptyList(),
    val meanings: List<FreeDictionaryMeaningDto> = emptyList(),
    val license: FreeDictionaryLicenseDto? = null,
    val sourceUrls: List<String> = emptyList(),
)

@Serializable
data class FreeDictionaryPhoneticDto(
    val text: String? = null,
    val audio: String? = null,
    val sourceUrl: String? = null,
)

@Serializable
data class FreeDictionaryMeaningDto(
    val partOfSpeech: String? = null,
    val definitions: List<FreeDictionaryDefinitionDto> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
)

@Serializable
data class FreeDictionaryDefinitionDto(
    val definition: String,
    val example: String? = null,
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
)

@Serializable
data class FreeDictionaryLicenseDto(
    val name: String? = null,
    val url: String? = null,
)

/** LibriVox Public Domain Audiobook API DTOs. */
@Serializable
data class LibriVoxResponseDto(
    val books: List<LibriVoxBookDto> = emptyList(),
)

@Serializable
data class LibriVoxBookDto(
    val id: String,
    val title: String,
    val description: String? = null,
    @SerialName("url_librivox") val urlLibriVox: String? = null,
    @SerialName("url_rss") val urlRss: String? = null,
    val language: String? = null,
    @SerialName("totaltimesecs") val totalTimeSecs: Long? = null,
    val authors: List<LibriVoxAuthorDto> = emptyList(),
)

@Serializable
data class LibriVoxAuthorDto(
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
)
