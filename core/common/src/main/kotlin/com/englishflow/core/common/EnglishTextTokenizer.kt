package com.englishflow.core.common

/**
 * Extracts clickable English tokens from paragraph text without mutating the original text.
 * Handles hyphens (well-known), contractions (don't), possessives (Elizabeth's), and punctuation.
 */
object EnglishTextTokenizer {

    data class TokenSpan(
        val surface: String,
        val normalizedLookup: String,
        val startIndex: Int,
        val endIndex: Int,
        val sentenceContext: String,
    )

    private val wordRegex = Regex("""[A-Za-z]+(?:['’\-][A-Za-z]+)*""")
    private val sentenceBoundaryChars = charArrayOf('.', '!', '?', '\n')

    fun tokenizeParagraph(paragraph: String): List<TokenSpan> {
        if (paragraph.isBlank()) return emptyList()
        return wordRegex.findAll(paragraph).map { match ->
            val surface = match.value
            TokenSpan(
                surface = surface,
                normalizedLookup = normalizeForLookup(surface),
                startIndex = match.range.first,
                endIndex = match.range.last + 1,
                sentenceContext = extractSentenceAround(paragraph, match.range.first, match.range.last + 1),
            )
        }.toList()
    }

    fun tokenAtOffset(paragraph: String, offset: Int): TokenSpan? {
        if (offset < 0 || offset >= paragraph.length) return null
        return tokenizeParagraph(paragraph).firstOrNull { offset in it.startIndex until it.endIndex }
    }

    fun normalizeForLookup(rawSurface: String): String {
        val cleaned = rawSurface
            .trim()
            .replace('’', '\'')
            .trim('\'', '"', '-', '.', ',', '!', '?', ';', ':', '(', ')', '[', ']')
        if (cleaned.isEmpty()) return ""
        val withoutPossessive = when {
            cleaned.endsWith("'s", ignoreCase = true) -> cleaned.dropLast(2)
            cleaned.endsWith("s'", ignoreCase = true) && cleaned.length > 2 -> cleaned.dropLast(1)
            else -> cleaned
        }
        return withoutPossessive.lowercase()
    }

    fun extractSentenceAround(text: String, start: Int, end: Int): String {
        val safeStart = start.coerceIn(0, text.length)
        val safeEnd = end.coerceIn(safeStart, text.length)
        var left = safeStart
        while (left > 0 && text[left - 1] !in sentenceBoundaryChars) {
            left--
        }
        var right = safeEnd
        while (right < text.length && text[right] !in sentenceBoundaryChars) {
            right++
        }
        if (right < text.length && text[right] in sentenceBoundaryChars) {
            right++
        }
        return text.substring(left, right).trim()
    }
}

/**
 * Generates ordered dictionary lookup candidates from inflected English words
 * while preserving the original surface word for display.
 */
object EnglishLemmatizer {
    private val irregulars = mapOf(
        "better" to "good",
        "best" to "good",
        "worse" to "bad",
        "worst" to "bad",
        "went" to "go",
        "gone" to "go",
        "saw" to "see",
        "seen" to "see",
        "took" to "take",
        "taken" to "take",
        "gave" to "give",
        "given" to "give",
        "wrote" to "write",
        "written" to "write",
        "spoke" to "speak",
        "spoken" to "speak",
        "children" to "child",
        "men" to "man",
        "women" to "woman",
        "people" to "person",
        "feet" to "foot",
        "teeth" to "tooth",
        "mice" to "mouse",
        "was" to "be",
        "were" to "be",
        "been" to "be",
        "has" to "have",
        "had" to "have",
        "does" to "do",
        "did" to "do",
        "done" to "do",
    )

    private val contractionPrefixes = mapOf(
        "don't" to "do",
        "doesn't" to "do",
        "didn't" to "do",
        "can't" to "can",
        "couldn't" to "could",
        "won't" to "will",
        "wouldn't" to "would",
        "shouldn't" to "should",
        "isn't" to "be",
        "aren't" to "be",
        "wasn't" to "be",
        "weren't" to "be",
        "haven't" to "have",
        "hasn't" to "have",
        "hadn't" to "have",
    )

    fun candidateLemmas(rawWord: String): List<String> {
        val base = EnglishTextTokenizer.normalizeForLookup(rawWord)
        if (base.isEmpty()) return emptyList()
        val candidates = linkedSetOf(base)

        contractionPrefixes[base]?.let { candidates.add(it) }
        if ("'" in base) {
            val head = base.substringBefore("'")
            if (head.length >= 2) candidates.add(head)
        }
        if ("-" in base) {
            base.split("-").filter { it.length >= 2 }.forEach { candidates.add(it) }
        }
        irregulars[base]?.let { candidates.add(it) }

        if (base.length > 4 && base.endsWith("ies")) {
            candidates.add(base.dropLast(3) + "y")
        }
        if (base.length > 4 && base.endsWith("ied")) {
            candidates.add(base.dropLast(3) + "y")
        }
        if (base.length > 4 && (base.endsWith("ches") || base.endsWith("shes") || base.endsWith("xes") || base.endsWith("sses"))) {
            candidates.add(base.dropLast(2))
        }
        if (base.length > 3 && base.endsWith("s") && !base.endsWith("ss")) {
            candidates.add(base.dropLast(1))
        }
        if (base.length > 5 && base.endsWith("ing")) {
            val stem = base.dropLast(3)
            candidates.add(stem)
            candidates.add(stem + "e")
            if (stem.length >= 2 && stem.last() == stem[stem.length - 2]) {
                candidates.add(stem.dropLast(1))
            }
        }
        if (base.length > 4 && base.endsWith("ed")) {
            val stem = base.dropLast(2)
            candidates.add(stem)
            candidates.add(stem + "e")
            if (stem.length >= 2 && stem.last() == stem[stem.length - 2]) {
                candidates.add(stem.dropLast(1))
            }
        }
        if (base.length > 4 && base.endsWith("ly")) {
            candidates.add(base.dropLast(2))
        }
        return candidates.toList()
    }
}
