package com.englishflow.core.network.parser

import com.englishflow.core.network.dto.GutenbergOpdsBookDto
import com.englishflow.core.network.dto.GutenbergOpdsFeedDto
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Parses official Project Gutenberg OPDS Atom feeds (https://www.gutenberg.org/ebooks/search.opds/)
 * and single-book OPDS entries safely with XXE protection enabled.
 */
object GutenbergOpdsParser {

    private val idRegex = Regex("""/ebooks/(\d+)""")
    private val startIndexRegex = Regex("""start_index=(\d+)""")

    fun parseSearchFeed(xml: String, baseOrigin: String = "https://www.gutenberg.org"): GutenbergOpdsFeedDto {
        val doc = parseSecureXml(xml)
        val root = doc.documentElement

        var nextStartIndex: Int? = null
        val topLinks = directChildElements(root, "link")
        for (link in topLinks) {
            if (link.getAttribute("rel") == "next") {
                val href = link.getAttribute("href")
                nextStartIndex = startIndexRegex.find(href)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
        }

        val entries = directChildElements(root, "entry")
        val books = entries.mapNotNull { entry -> parseEntry(entry, baseOrigin) }
        return GutenbergOpdsFeedDto(
            books = books,
            nextStartIndex = nextStartIndex,
            hasNextPage = nextStartIndex != null,
        )
    }

    fun parseBookDetail(xml: String, fallbackBookId: Long, baseOrigin: String = "https://www.gutenberg.org"): GutenbergOpdsBookDto? {
        val feed = parseSearchFeed(xml, baseOrigin)
        val first = feed.books.firstOrNull()
        if (first != null) return first
        // Some detail feeds place XHTML inside <entry><content type="xhtml"> without numeric <id>
        val doc = parseSecureXml(xml)
        val entries = directChildElements(doc.documentElement, "entry")
        val entry = entries.firstOrNull() ?: return null
        val title = directChildText(entry, "title")?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val rawContent = extractElementText(directChildElements(entry, "content").firstOrNull())
        val authorLine = extractLabeledField(rawContent, "Author:")
        val summaryLine = extractLabeledField(rawContent, "Summary:") ?: rawContent.take(500)
        val subjects = Regex("""Subject:\s*([^\n]+)""").findAll(rawContent).map { it.groupValues[1].trim() }.toList()
        val links = directChildElements(entry, "link")
        val (plainUrl, epubUrl, thumbUrl) = extractResourceLinks(links, fallbackBookId, baseOrigin)
        return GutenbergOpdsBookDto(
            bookId = fallbackBookId,
            title = title,
            authorsText = authorLine,
            summary = summaryLine,
            language = "en",
            sourceUrl = "$baseOrigin/ebooks/$fallbackBookId",
            plainTextUrl = plainUrl,
            epubUrl = epubUrl,
            thumbnailUrl = thumbUrl,
            updatedIso = directChildText(entry, "updated"),
            subjects = subjects,
        )
    }

    private fun parseEntry(entry: Element, baseOrigin: String): GutenbergOpdsBookDto? {
        val rawId = directChildText(entry, "id").orEmpty()
        val links = directChildElements(entry, "link")
        val subsectionHref = links.firstOrNull { it.getAttribute("rel") == "subsection" }?.getAttribute("href").orEmpty()
        val bookId = idRegex.find(rawId)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: idRegex.find(subsectionHref)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: return null

        val title = directChildText(entry, "title")?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val contentEl = directChildElements(entry, "content").firstOrNull()
        val contentType = contentEl?.getAttribute("type").orEmpty()
        val rawContent = extractElementText(contentEl)

        val authorsText = if (contentType == "xhtml") {
            extractLabeledField(rawContent, "Author:")
        } else {
            rawContent.takeIf { it.isNotBlank() }
                ?: directChildElements(entry, "author").firstOrNull()?.let { directChildText(it, "name") }
        }
        val summary = if (contentType == "xhtml") {
            extractLabeledField(rawContent, "Summary:")
                ?: "Public Domain eBook #$bookId from Project Gutenberg."
        } else {
            authorsText?.let { "Author: $it • Public Domain eBook #$bookId (Project Gutenberg)." }
                ?: "Public Domain eBook #$bookId from Project Gutenberg."
        }

        val (plainUrl, epubUrl, thumbUrl) = extractResourceLinks(links, bookId, baseOrigin)
        return GutenbergOpdsBookDto(
            bookId = bookId,
            title = title,
            authorsText = authorsText,
            summary = summary.trim(),
            language = "en",
            sourceUrl = "$baseOrigin/ebooks/$bookId",
            plainTextUrl = plainUrl,
            epubUrl = epubUrl,
            thumbnailUrl = thumbUrl,
            updatedIso = directChildText(entry, "updated"),
        )
    }

    private fun extractResourceLinks(
        links: List<Element>,
        bookId: Long,
        baseOrigin: String,
    ): Triple<String, String?, String?> {
        var plainUrl: String? = null
        var epubUrl: String? = null
        var thumbUrl: String? = null
        for (link in links) {
            val type = link.getAttribute("type")
            val rel = link.getAttribute("rel")
            val href = resolveHref(link.getAttribute("href"), baseOrigin) ?: continue
            when {
                type.startsWith("text/plain") -> if (plainUrl == null) plainUrl = href
                type.contains("epub") -> if (epubUrl == null) epubUrl = href
                rel.contains("image") && !href.startsWith("data:") -> if (thumbUrl == null) thumbUrl = href
            }
        }
        val resolvedPlain = plainUrl ?: "$baseOrigin/cache/epub/$bookId/pg$bookId.txt"
        val resolvedThumb = thumbUrl ?: "$baseOrigin/cache/epub/$bookId/pg$bookId.cover.medium.jpg"
        return Triple(resolvedPlain, epubUrl, resolvedThumb)
    }

    private fun resolveHref(href: String, baseOrigin: String): String? {
        val clean = href.trim()
        if (clean.isEmpty()) return null
        return when {
            clean.startsWith("http://") || clean.startsWith("https://") || clean.startsWith("data:") -> clean
            clean.startsWith("/") -> "$baseOrigin$clean"
            else -> "$baseOrigin/$clean"
        }
    }

    private fun parseSecureXml(xml: String): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            try {
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            } catch (_: Exception) {
                // Supported on standard Xerces/Android XML parsers; safe fallback below
            }
            isExpandEntityReferences = false
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
    }

    private fun directChildElements(parent: Element, localName: String): List<Element> {
        val nodes = parent.childNodes
        val result = mutableListOf<Element>()
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            if (node.nodeType == Node.ELEMENT_NODE && (node.localName == localName || node.nodeName == localName)) {
                result.add(node as Element)
            }
        }
        return result
    }

    private fun directChildText(parent: Element, localName: String): String? =
        directChildElements(parent, localName).firstOrNull()?.textContent?.trim()

    private fun extractElementText(element: Element?): String {
        if (element == null) return ""
        return element.textContent
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{2,}"), "\n")
            .trim()
    }

    private fun extractLabeledField(text: String, label: String): String? {
        val idx = text.indexOf(label)
        if (idx < 0) return null
        val after = text.substring(idx + label.length).trimStart()
        val end = after.indexOf('\n').takeIf { it > 0 } ?: after.length
        return after.substring(0, end).trim().takeIf { it.isNotEmpty() }
    }
}
