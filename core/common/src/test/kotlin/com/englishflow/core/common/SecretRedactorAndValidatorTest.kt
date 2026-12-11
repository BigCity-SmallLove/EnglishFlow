package com.englishflow.core.common

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import org.junit.Test
import java.time.ZoneId

class SecretRedactorAndValidatorTest {

    @Test
    fun `redact masks sk tokens bearer headers and explicit secrets`() {
        val raw = """Authorization: Bearer sk-1234567890abcdef failed with {"api_key":"my-super-secret-value"}"""
        val redacted = SecretRedactor.redact(raw, explicitSecrets = listOf("my-super-secret-value"))

        assertThat(redacted).doesNotContain("sk-1234567890abcdef")
        assertThat(redacted).doesNotContain("my-super-secret-value")
        assertThat(redacted).contains("[REDACTED]")
    }

    @Test
    fun `baseUrl validator allows https and loopback http while rejecting remote http`() {
        val httpsResult = BaseUrlValidator.validateAndNormalize("https://api.openai.com/v1")
        assertThat(httpsResult).isInstanceOf(AppResult.Success::class.java)
        assertThat((httpsResult as AppResult.Success).value).isEqualTo("https://api.openai.com/v1/")

        val localResult = BaseUrlValidator.validateAndNormalize("http://127.0.0.1:11434/v1")
        assertThat(localResult).isInstanceOf(AppResult.Success::class.java)

        val insecureRemote = BaseUrlValidator.validateAndNormalize("http://api.example.com/v1")
        assertThat(insecureRemote).isInstanceOf(AppResult.Error::class.java)
    }

    @Test
    fun `utc time formatter converts utc millis to local date key`() {
        val utcMidnight = 1_765_411_200_000L // 2025-12-11T00:00:00Z
        val singapore = ZoneId.of("Asia/Singapore")
        val losAngeles = ZoneId.of("America/Los_Angeles")

        assertThat(UtcTimeFormatter.formatLocalDateKey(utcMidnight, singapore)).isEqualTo("2025-12-11")
        assertThat(UtcTimeFormatter.formatLocalDateKey(utcMidnight, losAngeles)).isEqualTo("2025-12-10")
    }

    @Test(expected = CancellationException::class)
    fun `runCatchingResult rethrows CancellationException`() {
        runCatchingResult {
            throw CancellationException("cancelled")
        }
    }
}
