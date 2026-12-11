package com.englishflow.core.network

import com.englishflow.core.common.AppError
import com.englishflow.core.network.dto.FreeDictionaryEntryDto
import com.englishflow.core.network.dto.GutendexResponseDto
import com.englishflow.core.network.dto.LibriVoxResponseDto
import com.englishflow.core.network.dto.OpenAiChatCompletionResponseDto
import com.englishflow.core.network.dto.OpenAiModelsResponseDto
import com.englishflow.core.network.dto.WikimediaSummaryDto
import com.google.common.truth.Truth.assertThat
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException

class NetworkSerializationAndMapperTest {

    private val json = NetworkJson.instance
    private val mapper = NetworkErrorMapper(json)

    @Test
    fun `openAi models and chat completion DTOs deserialize cleanly ignoring unknown fields`() {
        val modelsPayload = """
            {
              "object": "list",
              "data": [
                {"id": "gpt-4o-mini", "owned_by": "openai", "extra_field": 123}
              ]
            }
        """.trimIndent()
        val models = json.decodeFromString<OpenAiModelsResponseDto>(modelsPayload)
        assertThat(models.data).hasSize(1)
        assertThat(models.data.first().id).isEqualTo("gpt-4o-mini")

        val chatPayload = """
            {
              "id": "chatcmpl-1",
              "model": "gpt-4o-mini",
              "choices": [
                {"index": 0, "message": {"role": "assistant", "content": "Hello!"}, "finish_reason": "stop"}
              ],
              "usage": {"prompt_tokens": 10, "completion_tokens": 5, "total_tokens": 15}
            }
        """.trimIndent()
        val chat = json.decodeFromString<OpenAiChatCompletionResponseDto>(chatPayload)
        assertThat(chat.choices.first().message?.content).isEqualTo("Hello!")
        assertThat(chat.usage?.completionTokens).isEqualTo(5)
    }

    @Test
    fun `content source DTOs deserialize Gutendex Wikimedia FreeDictionary and LibriVox`() {
        val gutenberg = json.decodeFromString<GutendexResponseDto>(
            """{"count":1,"next":null,"results":[{"id":11,"title":"Alice","authors":[{"name":"Carroll, Lewis"}],"languages":["en"],"copyright":false,"formats":{"text/plain":"https://gutenberg.org/11.txt"}}]}""",
        )
        assertThat(gutenberg.results.first().title).isEqualTo("Alice")

        val wiki = json.decodeFromString<WikimediaSummaryDto>(
            """{"title":"Grammar","extract":"Grammar study","lang":"en","content_urls":{"mobile":{"page":"https://en.m.wikipedia.org/wiki/Grammar"}}}""",
        )
        assertThat(wiki.contentUrls?.mobile?.page).contains("Grammar")

        val dict = json.decodeFromString<List<FreeDictionaryEntryDto>>(
            """[{"word":"flow","phonetic":"/fləʊ/","meanings":[{"partOfSpeech":"noun","definitions":[{"definition":"steady movement"}]}]}]""",
        )
        assertThat(dict.first().word).isEqualTo("flow")

        val libri = json.decodeFromString<LibriVoxResponseDto>(
            """{"books":[{"id":"99","title":"Short Stories","language":"English","totaltimesecs":1800,"authors":[{"first_name":"O.","last_name":"Henry"}]}]}""",
        )
        assertThat(libri.books.first().totalTimeSecs).isEqualTo(1800L)
    }

    @Test
    fun `networkErrorMapper maps 401 timeout and redacts explicit API keys`() {
        val secret = "sk-secret-value-xyz123"
        val errorJson = """{"error":{"message":"Invalid key $secret"}}"""
        val http401 = HttpException(
            Response.error<String>(401, errorJson.toResponseBody("application/json".toMediaType())),
        )

        val mapped401 = mapper.map(http401, listOf(secret))
        assertThat(mapped401).isInstanceOf(AppError.Unauthorized::class.java)
        assertThat(mapped401.userMessage).doesNotContain(secret)
        assertThat(mapped401.technicalDetail).doesNotContain(secret)

        val mappedTimeout = mapper.map(SocketTimeoutException("timed out"))
        assertThat(mappedTimeout).isInstanceOf(AppError.Timeout::class.java)
    }
}
