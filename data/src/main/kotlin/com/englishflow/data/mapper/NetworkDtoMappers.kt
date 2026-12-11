package com.englishflow.data.mapper

import com.englishflow.core.common.EnglishTextTokenizer
import com.englishflow.core.model.AiModelInfo
import com.englishflow.core.model.CefrLevel
import com.englishflow.core.model.ContentCacheStatus
import com.englishflow.core.model.ContentFeature
import com.englishflow.core.model.ContentType
import com.englishflow.core.model.DictionaryDefinition
import com.englishflow.core.model.DictionaryEntry
import com.englishflow.core.model.DictionaryMeaning
import com.englishflow.core.model.UnifiedContentItem
import com.englishflow.core.network.dto.FreeDictionaryEntryDto
import com.englishflow.core.network.dto.GutenbergOpdsBookDto
import com.englishflow.core.network.dto.GutendexBookDto
import com.englishflow.core.network.dto.LibriVoxBookDto
import com.englishflow.core.network.dto.MediaWikiSearchHitDto
import com.englishflow.core.network.dto.OpenAiModelDto
import com.englishflow.core.network.dto.WikimediaSummaryDto
import java.time.Instant

fun OpenAiModelDto.toDomain(): AiModelInfo = AiModelInfo(
    id = id,
    displayName = id,
    ownedBy = ownedBy,
    contextWindow = contextLength,
)

fun GutendexBookDto.toUnifiedContentItem(
    providerId: String = "project_gutenberg",
    updatedAtUtc: Long = 0L,
): UnifiedContentItem {
    val authorNames = authors.joinToString(", ") { it.name }.ifBlank { null }
    val preferredBodyUrl = formats["text/plain; charset=utf-8"]
        ?: formats["text/plain; charset=us-ascii"]
        ?: formats["text/plain"]
        ?: formats["application/epub+zip"]
    val sourcePage = formats["text/html"] ?: "https://www.gutenberg.org/ebooks/$id"
    val licenseLabel = when (copyright) {
        false -> "Public Domain (Project Gutenberg)"
        true -> "Copyrighted - External Reference"
        null -> "See Project Gutenberg Terms"
    }
    return UnifiedContentItem(
        contentId = "${providerId}_$id",
        providerId = providerId,
        title = title,
        description = subjects.take(3).joinToString(" • ").ifBlank { "Public English literature from Project Gutenberg." },
        language = languages.firstOrNull() ?: "en",
        level = CefrLevel.UNKNOWN,
        contentType = ContentType.READING,
        sourceUrl = sourcePage,
        thumbnailUrl = formats["image/jpeg"],
        publishedAt = null,
        license = licenseLabel,
        attribution = "Project Gutenberg (via Gutendex catalog)",
        author = authorNames,
        duration = null,
        availableFeatures = setOf(
            ContentFeature.READING_TEXT,
            ContentFeature.DICTIONARY_LOOKUP,
            ContentFeature.OFFLINE_CACHE,
        ),
        externalId = id.toString(),
        bodyUrl = preferredBodyUrl ?: "https://www.gutenberg.org/cache/epub/$id/pg$id.txt",
        cacheStatus = ContentCacheStatus.METADATA_ONLY,
        isLevelAiEstimated = false,
        updatedAtUtc = updatedAtUtc,
    )
}

fun GutenbergOpdsBookDto.toUnifiedContentItem(
    providerId: String = "project_gutenberg",
    nowUtcMillis: Long = 0L,
): UnifiedContentItem {
    val parsedUpdated = updatedIso?.let {
        try {
            Instant.parse(it).toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }
    return UnifiedContentItem(
        contentId = "${providerId}_$bookId",
        providerId = providerId,
        title = title,
        description = summary.ifBlank { "Public Domain eBook #$bookId from Project Gutenberg." },
        language = language,
        level = CefrLevel.UNKNOWN,
        contentType = ContentType.READING,
        sourceUrl = sourceUrl,
        thumbnailUrl = thumbnailUrl,
        publishedAt = parsedUpdated,
        license = "Public Domain (Project Gutenberg)",
        attribution = "Project Gutenberg Official OPDS Catalog",
        author = authorsText,
        duration = null,
        availableFeatures = setOf(
            ContentFeature.READING_TEXT,
            ContentFeature.DICTIONARY_LOOKUP,
            ContentFeature.OFFLINE_CACHE,
        ),
        externalId = bookId.toString(),
        bodyUrl = plainTextUrl ?: epubUrl,
        cacheStatus = ContentCacheStatus.METADATA_ONLY,
        isLevelAiEstimated = false,
        updatedAtUtc = parsedUpdated ?: nowUtcMillis,
    )
}

fun WikimediaSummaryDto.toUnifiedContentItem(
    providerId: String = "wikimedia_english",
    updatedAtUtc: Long = 0L,
): UnifiedContentItem {
    val pageUrl = contentUrls?.mobile?.page
        ?: contentUrls?.desktop?.page
        ?: "https://en.wikipedia.org/wiki/${title.replace(' ', '_')}"
    return UnifiedContentItem(
        contentId = "${providerId}_${title.lowercase().replace(' ', '_')}",
        providerId = providerId,
        title = title,
        description = extract ?: description ?: "",
        language = lang,
        level = CefrLevel.UNKNOWN,
        contentType = ContentType.READING,
        sourceUrl = pageUrl,
        thumbnailUrl = thumbnail?.source,
        publishedAt = null,
        license = "CC BY-SA 4.0",
        attribution = "Wikimedia / Wikipedia Contributors",
        author = "Wikipedia Contributors",
        duration = null,
        availableFeatures = setOf(ContentFeature.READING_TEXT, ContentFeature.DICTIONARY_LOOKUP),
        externalId = title,
        bodyUrl = "mediawiki://title/${title.replace(' ', '_')}",
        updatedAtUtc = updatedAtUtc,
    )
}

fun MediaWikiSearchHitDto.toUnifiedContentItem(
    providerId: String = "wikimedia_english",
    nowUtcMillis: Long = 0L,
): UnifiedContentItem {
    val cleanSnippet = snippet
        ?.replace(Regex("<[^>]*>"), "")
        ?.replace("&quot;", "\"")
        ?.replace("&amp;", "&")
        ?.replace("&#039;", "'")
        ?.trim()
        .orEmpty()
    val summaryDescription = if (cleanSnippet.isNotBlank()) {
        "$cleanSnippet… (搜索摘要，点击进入加载完整文章)"
    } else {
        "Wikipedia English article (${wordCount ?: 0} words). Open to load full text."
    }
    val parsedTimestamp = timestamp?.let {
        try {
            Instant.parse(it).toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }
    return UnifiedContentItem(
        contentId = "${providerId}_$pageId",
        providerId = providerId,
        title = title,
        description = summaryDescription,
        language = "en",
        level = CefrLevel.UNKNOWN,
        contentType = ContentType.READING,
        sourceUrl = "https://en.wikipedia.org/?curid=$pageId",
        thumbnailUrl = null,
        publishedAt = parsedTimestamp,
        license = "CC BY-SA 4.0",
        attribution = "Wikimedia / Wikipedia Contributors (MediaWiki API)",
        author = "Wikipedia Contributors",
        duration = null,
        availableFeatures = setOf(
            ContentFeature.READING_TEXT,
            ContentFeature.DICTIONARY_LOOKUP,
            ContentFeature.OFFLINE_CACHE,
        ),
        externalId = pageId.toString(),
        bodyUrl = "mediawiki://pageid/$pageId",
        cacheStatus = ContentCacheStatus.METADATA_ONLY,
        isLevelAiEstimated = false,
        updatedAtUtc = parsedTimestamp ?: nowUtcMillis,
    )
}

fun FreeDictionaryEntryDto.toUnifiedContentItem(providerId: String = "free_dictionary"): UnifiedContentItem {
    val primaryMeaning = meanings.firstOrNull()
    val primaryDefinition = primaryMeaning?.definitions?.firstOrNull()?.definition ?: ""
    val pos = primaryMeaning?.partOfSpeech?.let { "($it) " }.orEmpty()
    val hasAudio = phonetics.any { !it.audio.isNullOrBlank() }
    val features = buildSet {
        add(ContentFeature.DICTIONARY_LOOKUP)
        if (hasAudio) add(ContentFeature.AUDIO_PLAYBACK)
    }
    return UnifiedContentItem(
        contentId = "${providerId}_${word.lowercase()}",
        providerId = providerId,
        title = word,
        description = "$pos$primaryDefinition".trim(),
        language = "en",
        level = CefrLevel.UNKNOWN,
        contentType = ContentType.DICTIONARY,
        sourceUrl = sourceUrls.firstOrNull() ?: "https://en.wiktionary.org/wiki/$word",
        thumbnailUrl = null,
        publishedAt = null,
        license = license?.name ?: "CC BY-SA 3.0",
        attribution = "Free Dictionary API / Wiktionary",
        author = null,
        duration = null,
        availableFeatures = features,
        externalId = word.lowercase(),
    )
}

fun List<FreeDictionaryEntryDto>.toDictionaryEntry(nowUtcMillis: Long): DictionaryEntry? {
    val first = firstOrNull() ?: return null
    val allPhonetics = flatMap { it.phonetics }
    val ukPhonetic = allPhonetics.firstOrNull {
        !it.text.isNullOrBlank() && (it.audio?.contains("-uk", ignoreCase = true) == true)
    }?.text
    val usPhonetic = allPhonetics.firstOrNull {
        !it.text.isNullOrBlank() && (it.audio?.contains("-us", ignoreCase = true) == true)
    }?.text
    val fallbackPhonetic = first.phonetic?.takeIf { it.isNotBlank() }
        ?: allPhonetics.firstNotNullOfOrNull { it.text?.takeIf { t -> t.isNotBlank() } }

    val ukAudio = allPhonetics.firstNotNullOfOrNull { p ->
        p.audio?.takeIf { it.isNotBlank() && it.contains("-uk", ignoreCase = true) }
    }
    val usAudio = allPhonetics.firstNotNullOfOrNull { p ->
        p.audio?.takeIf { it.isNotBlank() && it.contains("-us", ignoreCase = true) }
    } ?: allPhonetics.firstNotNullOfOrNull { p -> p.audio?.takeIf { it.isNotBlank() } }

    val mergedMeanings = flatMap { entry ->
        entry.meanings.mapNotNull { meaning ->
            val defs = meaning.definitions.mapNotNull { def ->
                val text = def.definition.trim()
                if (text.isEmpty()) null
                else DictionaryDefinition(
                    definition = text,
                    example = def.example?.trim()?.takeIf { it.isNotEmpty() },
                    synonyms = def.synonyms.filter { it.isNotBlank() },
                    antonyms = def.antonyms.filter { it.isNotBlank() },
                )
            }
            if (defs.isEmpty()) null
            else DictionaryMeaning(
                partOfSpeech = meaning.partOfSpeech?.trim()?.takeIf { it.isNotEmpty() } ?: "unknown",
                definitions = defs,
                synonyms = meaning.synonyms.filter { it.isNotBlank() },
                antonyms = meaning.antonyms.filter { it.isNotBlank() },
            )
        }
    }

    val normalized = EnglishTextTokenizer.normalizeForLookup(first.word).ifEmpty { first.word.lowercase() }
    return DictionaryEntry(
        word = first.word,
        normalizedWord = normalized,
        phoneticUk = ukPhonetic ?: fallbackPhonetic,
        phoneticUs = usPhonetic ?: fallbackPhonetic,
        audioUrlUk = ukAudio,
        audioUrlUs = usAudio,
        meanings = mergedMeanings,
        translationZh = null,
        license = first.license?.name ?: "CC BY-SA 3.0",
        attribution = "Free Dictionary API / Wiktionary",
        sourceUrl = first.sourceUrls.firstOrNull() ?: "https://en.wiktionary.org/wiki/$normalized",
        fetchedAtUtc = nowUtcMillis,
        fromCache = false,
    )
}

fun LibriVoxBookDto.toUnifiedContentItem(providerId: String = "librivox_audio"): UnifiedContentItem {
    val authorNames = authors.mapNotNull { author ->
        listOfNotNull(author.firstName?.takeIf { it.isNotBlank() }, author.lastName?.takeIf { it.isNotBlank() })
            .joinToString(" ")
            .takeIf { it.isNotBlank() }
    }.joinToString(", ").ifBlank { null }

    return UnifiedContentItem(
        contentId = "${providerId}_$id",
        providerId = providerId,
        title = title,
        description = description?.replace(Regex("<[^>]*>"), "")?.trim().orEmpty(),
        language = language ?: "English",
        level = CefrLevel.UNKNOWN,
        contentType = ContentType.AUDIO,
        sourceUrl = urlRss ?: urlLibriVox ?: "https://librivox.org/",
        thumbnailUrl = null,
        publishedAt = null,
        license = "Public Domain (LibriVox)",
        attribution = "LibriVox Volunteer Recordings",
        author = authorNames,
        duration = totalTimeSecs,
        availableFeatures = setOf(ContentFeature.AUDIO_PLAYBACK),
        externalId = id,
    )
}
