package com.englishflow.core.testing

import com.englishflow.core.common.AppResult
import com.englishflow.core.common.ClockProvider
import com.englishflow.core.common.DispatcherProvider
import com.englishflow.core.security.SecretMasker
import com.englishflow.core.security.SecretStorage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val testDispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class TestDispatcherProvider(
    private val dispatcher: CoroutineDispatcher = StandardTestDispatcher(),
) : DispatcherProvider {
    override val main: CoroutineDispatcher = dispatcher
    override val io: CoroutineDispatcher = dispatcher
    override val default: CoroutineDispatcher = dispatcher
}

class FakeClockProvider(
    var currentMillis: Long = 1_765_440_000_000L, // 2025-12-11T08:00:00Z
    private val zone: ZoneId = ZoneId.of("UTC"),
) : ClockProvider {
    override fun nowUtcMillis(): Long = currentMillis
    override fun zoneId(): ZoneId = zone
}

class FakeSecretStorage : SecretStorage {
    private val store = linkedMapOf<String, String>()

    override suspend fun saveSecret(keyId: String, plainSecret: String): AppResult<Unit> {
        store[keyId] = plainSecret.trim()
        return AppResult.Success(Unit)
    }

    override suspend fun getSecret(keyId: String): AppResult<String?> =
        AppResult.Success(store[keyId])

    override suspend fun deleteSecret(keyId: String): AppResult<Unit> {
        store.remove(keyId)
        return AppResult.Success(Unit)
    }

    override suspend fun hasSecret(keyId: String): Boolean = store.containsKey(keyId)

    override suspend fun getMaskedPreview(keyId: String): String? =
        store[keyId]?.let(SecretMasker::mask)

    override suspend fun clearAll(): AppResult<Unit> {
        store.clear()
        return AppResult.Success(Unit)
    }
}
