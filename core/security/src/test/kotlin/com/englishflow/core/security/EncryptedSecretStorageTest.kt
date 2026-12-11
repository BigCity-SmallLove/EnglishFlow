package com.englishflow.core.security

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.DispatcherProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EncryptedSecretStorageTest {

    private lateinit var storage: EncryptedSecretStorage

    private val testCipher = object : SecretCipher {
        override fun encrypt(plainText: String): String =
            "ENC:" + Base64.encodeToString(plainText.toByteArray(), Base64.NO_WRAP)

        override fun decrypt(cipherPayload: String): String {
            val encoded = cipherPayload.removePrefix("ENC:")
            return String(Base64.decode(encoded, Base64.NO_WRAP))
        }
    }

    private val testDispatchers = object : DispatcherProvider {
        private val d = UnconfinedTestDispatcher()
        override val main: CoroutineDispatcher = d
        override val io: CoroutineDispatcher = d
        override val default: CoroutineDispatcher = d
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        storage = EncryptedSecretStorage(context, testCipher, testDispatchers)
    }

    @Test
    fun `saveSecret stores encrypted value and safe masked preview`() = runTest {
        val keyId = "ai_provider_key_test"
        val secret = "sk-test-fake-key-9876"

        val saveResult = storage.saveSecret(keyId, secret)
        assertThat(saveResult).isInstanceOf(AppResult.Success::class.java)
        assertThat(storage.hasSecret(keyId)).isTrue()
        assertThat(storage.getMaskedPreview(keyId)).isEqualTo("sk-****9876")

        val loaded = storage.getSecret(keyId)
        assertThat((loaded as AppResult.Success).value).isEqualTo(secret)

        storage.deleteSecret(keyId)
        assertThat(storage.hasSecret(keyId)).isFalse()
        assertThat((storage.getSecret(keyId) as AppResult.Success).value).isNull()
    }

    @Test
    fun `secretMasker hides short keys completely`() {
        assertThat(SecretMasker.mask("abcd1234")).isEqualTo("****")
        assertThat(SecretMasker.mask("token-abcdefgh1234")).isEqualTo("****1234")
    }
}
