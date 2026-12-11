package com.englishflow.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EnglishTextTokenizerTest {

    @Test
    fun `tokenizeParagraph handles punctuation hyphens contractions and possessives without mutating source text`() {
        val original = "Elizabeth's well-known book didn't fail, \"hopefully\"!"
        val tokens = EnglishTextTokenizer.tokenizeParagraph(original)

        assertThat(tokens.map { it.surface }).containsExactly(
            "Elizabeth's",
            "well-known",
            "book",
            "didn't",
            "fail",
            "hopefully",
        ).inOrder()

        // Verify original character indices map back identically to the untouched source text
        tokens.forEach { span ->
            assertThat(original.substring(span.startIndex, span.endIndex)).isEqualTo(span.surface)
            assertThat(span.sentenceContext).isEqualTo(original)
        }
        assertThat(tokens[0].normalizedLookup).isEqualTo("elizabeth")
        assertThat(tokens[1].normalizedLookup).isEqualTo("well-known")
        assertThat(tokens[3].normalizedLookup).isEqualTo("didn't")
    }

    @Test
    fun `tokenAtOffset resolves tapped word inside sentence`() {
        val text = "She walked swiftly. Another sentence follows."
        val offset = text.indexOf("swiftly") + 2
        val hit = EnglishTextTokenizer.tokenAtOffset(text, offset)

        assertThat(hit).isNotNull()
        assertThat(hit?.surface).isEqualTo("swiftly")
        assertThat(hit?.sentenceContext).isEqualTo("She walked swiftly.")
        assertThat(EnglishTextTokenizer.tokenAtOffset(text, -1)).isNull()
        assertThat(EnglishTextTokenizer.tokenAtOffset(text, text.length)).isNull()
    }

    @Test
    fun `lemmatizer preserves surface form and generates ordered lookup candidates`() {
        val stopped = EnglishLemmatizer.candidateLemmas("stopped")
        assertThat(stopped.first()).isEqualTo("stopped")
        assertThat(stopped).contains("stop")

        val cities = EnglishLemmatizer.candidateLemmas("cities")
        assertThat(cities).contains("city")

        val cant = EnglishLemmatizer.candidateLemmas("don't")
        assertThat(cant).contains("do")

        val hyphenated = EnglishLemmatizer.candidateLemmas("well-known")
        assertThat(hyphenated).containsAtLeast("well-known", "well", "known").inOrder()

        val irregular = EnglishLemmatizer.candidateLemmas("went")
        assertThat(irregular).containsAtLeast("went", "go")
    }

    @Test
    fun `textChunker splits paragraphs without breaking sentences across boundaries unnecessarily`() {
        val paragraphs = listOf(
            "P".repeat(120),
            "Q".repeat(120),
            "R".repeat(120),
        )
        val chunks = TextChunker.splitParagraphsIntoChunks(paragraphs, maxChunkChars = 260)
        assertThat(chunks).hasSize(2)
        assertThat(chunks[0]).containsExactly("P".repeat(120), "Q".repeat(120)).inOrder()
        assertThat(chunks[1]).containsExactly("R".repeat(120))
        assertThat(TextChunker.sha256Hex("hello")).isEqualTo(TextChunker.sha256Hex("hello"))
        assertThat(TextChunker.sha256Hex("hello")).isNotEqualTo(TextChunker.sha256Hex("world"))
    }
}
