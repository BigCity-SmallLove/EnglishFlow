package com.englishflow.core.security

import android.content.Context
import android.content.SharedPreferences
import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.common.DispatcherProvider
import com.englishflow.core.common.SecretRedactor
import com.englishflow.core.common.runCatchingResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Secure key-value secret storage abstraction for user-configured API keys. */
interface SecretStorage {
    suspend fun saveSecret(keyId: String, plainSecret: String): AppResult<Unit>
    suspend fun getSecret(keyId: String): AppResult<String?>
    suspend fun deleteSecret(keyId: String): AppResult<Unit>
    suspend fun hasSecret(keyId: String): Boolean
    suspend fun getMaskedPreview(keyId: String): String?
    suspend fun clearAll(): AppResult<Unit>
}

/** Formats user API keys into safe UI previews without revealing sensitive material. */
object SecretMasker {
    fun mask(secret: String): String {
        val trimmed = secret.trim()
        if (trimmed.length <= 8) return "****"
        val prefix = if (trimmed.startsWith("sk-", ignoreCase = true)) "sk-" else ""
        val suffix = trimmed.takeLast(4)
        return "${prefix}****$suffix"
    }
}

/**
 * Stores encrypted API keys inside private SharedPreferences using [SecretCipher].
 * Raw API keys are never written to logs, Room database tables, or Git.
 */
@Singleton
class EncryptedSecretStorage @Inject constructor(
    @ApplicationContext context: Context,
    private val cipher: SecretCipher,
    private val dispatchers: DispatcherProvider,
) : SecretStorage {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun saveSecret(keyId: String, plainSecret: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            val trimmed = plainSecret.trim()
            if (keyId.isBlank() || trimmed.isEmpty()) {
                return@withContext AppResult.Error(AppError.Validation("Secret key and value must not be empty."))
            }
            runCatchingResult(
                errorMapper = { t ->
                    AppError.Security(
                        userMessage = "Failed to encrypt and save API key securely.",
                        technicalDetail = SecretRedactor.redact(t.message ?: t.toString(), listOf(trimmed)),
                        causeThrowable = t,
                    )
                },
            ) {
                val encrypted = cipher.encrypt(trimmed)
                val preview = SecretMasker.mask(trimmed)
                prefs.edit()
                    .putString(cipherKey(keyId), encrypted)
                    .putString(previewKey(keyId), preview)
                    .apply()
            }
        }

    override suspend fun getSecret(keyId: String): AppResult<String?> =
        withContext(dispatchers.io) {
            runCatchingResult(
                errorMapper = { t ->
                    AppError.Security(
                        userMessage = "Failed to decrypt saved API key.",
                        technicalDetail = SecretRedactor.redact(t.message ?: t.toString()),
                        causeThrowable = t,
                    )
                },
            ) {
                val payload = prefs.getString(cipherKey(keyId), null) ?: return@runCatchingResult null
                cipher.decrypt(payload)
            }
        }

    override suspend fun deleteSecret(keyId: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            runCatchingResult(
                errorMapper = { t ->
                    AppError.Security(
                        userMessage = "Failed to remove saved API key.",
                        technicalDetail = SecretRedactor.redact(t.message ?: t.toString()),
                        causeThrowable = t,
                    )
                },
            ) {
                prefs.edit()
                    .remove(cipherKey(keyId))
                    .remove(previewKey(keyId))
                    .apply()
            }
        }

    override suspend fun hasSecret(keyId: String): Boolean =
        withContext(dispatchers.io) {
            prefs.contains(cipherKey(keyId))
        }

    override suspend fun getMaskedPreview(keyId: String): String? =
        withContext(dispatchers.io) {
            prefs.getString(previewKey(keyId), null)
        }

    override suspend fun clearAll(): AppResult<Unit> =
        withContext(dispatchers.io) {
            runCatchingResult {
                prefs.edit().clear().apply()
            }
        }

    private fun cipherKey(keyId: String) = "cipher_$keyId"
    private fun previewKey(keyId: String) = "preview_$keyId"

    private companion object {
        const val PREFS_NAME = "englishflow_secure_secrets"
    }
}
