package com.englishflow.core.common

import java.security.MessageDigest

/**
 * Splits long article text into paragraph-preserving segments for bounded LLM translation
 * and computes stable SHA-256 keys to avoid duplicate AI charges.
 */
object TextChunker {

    fun splitParagraphsIntoChunks(
        paragraphs: List<String>,
        maxChunkChars: Int = 1800,
    ): List<List<String>> {
        val safeMax = maxChunkChars.coerceAtLeast(200)
        val chunks = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        var currentLen = 0

        for (rawParagraph in paragraphs) {
            val paragraph = rawParagraph.trim()
            if (paragraph.isEmpty()) continue
            if (paragraph.length > safeMax) {
                if (current.isNotEmpty()) {
                    chunks.add(current)
                    current = mutableListOf()
                    currentLen = 0
                }
                splitOversizedParagraph(paragraph, safeMax).forEach { part ->
                    chunks.add(listOf(part))
                }
                continue
            }
            val addedLen = if (current.isEmpty()) paragraph.length else paragraph.length + 2
            if (currentLen + addedLen > safeMax && current.isNotEmpty()) {
                chunks.add(current)
                current = mutableListOf(paragraph)
                currentLen = paragraph.length
            } else {
                current.add(paragraph)
                currentLen += addedLen
            }
        }
        if (current.isNotEmpty()) {
            chunks.add(current)
        }
        return chunks
    }

    private fun splitOversizedParagraph(paragraph: String, maxChars: Int): List<String> {
        val results = mutableListOf<String>()
        var start = 0
        while (start < paragraph.length) {
            val tentativeEnd = (start + maxChars).coerceAtMost(paragraph.length)
            if (tentativeEnd == paragraph.length) {
                results.add(paragraph.substring(start).trim())
                break
            }
            val breakAt = paragraph.lastIndexOf('.', tentativeEnd).takeIf { it > start + maxChars / 3 }
                ?: paragraph.lastIndexOf(' ', tentativeEnd).takeIf { it > start + maxChars / 3 }
                ?: tentativeEnd
            val end = if (breakAt < tentativeEnd) breakAt + 1 else tentativeEnd
            results.add(paragraph.substring(start, end).trim())
            start = end
        }
        return results.filter { it.isNotEmpty() }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
