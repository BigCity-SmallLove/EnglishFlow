package com.englishflow.domain.session

import com.englishflow.core.common.ClockProvider
import com.englishflow.core.model.ActiveSessionCheckpoint
import com.englishflow.core.model.LearningModule
import com.englishflow.core.model.LearningSession
import com.englishflow.domain.repository.ActiveSessionRepository
import com.englishflow.domain.repository.LearningSessionRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages study session lifecycles with monotonic clock elapsed measurement,
 * duplicate/recreation protection, background pause/resume, and bounded crash recovery.
 */
@Singleton
class LearningSessionTracker @Inject constructor(
    private val learningSessionRepository: LearningSessionRepository,
    private val activeSessionRepository: ActiveSessionRepository,
    private val clockProvider: ClockProvider,
) {
    private val mutex = Mutex()

    private data class InMemorySession(
        val sessionId: String,
        val module: LearningModule,
        val contentId: String?,
        val contentTitle: String?,
        val startedAtUtc: Long,
        var accumulatedSeconds: Long,
        var segmentStartElapsedMs: Long?,
        var isPaused: Boolean,
    )

    private var active: InMemorySession? = null

    suspend fun recoverStaleCheckpoint() = mutex.withLock {
        if (active != null) return@withLock
        val stale = activeSessionRepository.getActiveSession() ?: return@withLock
        activeSessionRepository.clearActiveSession(stale.sessionId)
        if (stale.accumulatedSeconds >= MIN_RECORDABLE_SECONDS) {
            learningSessionRepository.recordSession(
                LearningSession(
                    sessionId = stale.sessionId,
                    module = stale.module,
                    contentId = stale.contentId,
                    contentTitle = stale.contentTitle,
                    startedAtUtc = stale.startedAtUtc,
                    endedAtUtc = stale.lastHeartbeatUtc,
                    durationSeconds = stale.accumulatedSeconds,
                    completed = false,
                ),
            )
        }
    }

    suspend fun startOrResume(
        module: LearningModule,
        contentId: String? = null,
        contentTitle: String? = null,
    ) = mutex.withLock {
        val nowElapsed = clockProvider.elapsedRealtimeMillis()
        val nowUtc = clockProvider.nowUtcMillis()

        val current = active
        if (current != null && current.module == module && current.contentId == contentId) {
            if (current.isPaused) {
                current.isPaused = false
                current.segmentStartElapsedMs = nowElapsed
                persistCheckpoint(current, nowUtc)
            }
            return@withLock
        }

        if (current != null) {
            finalizeLocked(current, nowElapsed, nowUtc, completed = false)
            active = null
        } else {
            val stale = activeSessionRepository.getActiveSession()
            if (stale != null) {
                activeSessionRepository.clearActiveSession(stale.sessionId)
                if (stale.accumulatedSeconds >= MIN_RECORDABLE_SECONDS) {
                    learningSessionRepository.recordSession(
                        LearningSession(
                            sessionId = stale.sessionId,
                            module = stale.module,
                            contentId = stale.contentId,
                            contentTitle = stale.contentTitle,
                            startedAtUtc = stale.startedAtUtc,
                            endedAtUtc = stale.lastHeartbeatUtc,
                            durationSeconds = stale.accumulatedSeconds,
                            completed = false,
                        ),
                    )
                }
            }
        }

        val fresh = InMemorySession(
            sessionId = UUID.randomUUID().toString(),
            module = module,
            contentId = contentId,
            contentTitle = contentTitle,
            startedAtUtc = nowUtc,
            accumulatedSeconds = 0L,
            segmentStartElapsedMs = nowElapsed,
            isPaused = false,
        )
        active = fresh
        persistCheckpoint(fresh, nowUtc)
    }

    suspend fun onAppBackgrounded() = mutex.withLock {
        val current = active ?: return@withLock
        if (current.isPaused) return@withLock
        val nowElapsed = clockProvider.elapsedRealtimeMillis()
        val nowUtc = clockProvider.nowUtcMillis()
        flushElapsedLocked(current, nowElapsed)
        current.isPaused = true
        current.segmentStartElapsedMs = null
        persistCheckpoint(current, nowUtc)
    }

    suspend fun onAppForegrounded() = mutex.withLock {
        val current = active ?: return@withLock
        if (!current.isPaused) return@withLock
        current.isPaused = false
        current.segmentStartElapsedMs = clockProvider.elapsedRealtimeMillis()
        persistCheckpoint(current, clockProvider.nowUtcMillis())
    }

    suspend fun heartbeat() = mutex.withLock {
        val current = active ?: return@withLock
        if (current.isPaused) return@withLock
        val nowElapsed = clockProvider.elapsedRealtimeMillis()
        val nowUtc = clockProvider.nowUtcMillis()
        flushElapsedLocked(current, nowElapsed)
        current.segmentStartElapsedMs = nowElapsed
        persistCheckpoint(current, nowUtc)
    }

    suspend fun finishSession(
        module: LearningModule? = null,
        contentId: String? = null,
        completed: Boolean = true,
    ): Long = mutex.withLock {
        val current = active ?: return@withLock 0L
        if (module != null && current.module != module) return@withLock 0L
        if (contentId != null && current.contentId != contentId) return@withLock 0L
        val recordedSeconds = finalizeLocked(
            session = current,
            nowElapsedMs = clockProvider.elapsedRealtimeMillis(),
            nowUtc = clockProvider.nowUtcMillis(),
            completed = completed,
        )
        active = null
        recordedSeconds
    }

    suspend fun currentElapsedSeconds(): Long = mutex.withLock {
        val current = active ?: return@withLock 0L
        val liveDeltaSec = current.segmentStartElapsedMs?.let { start ->
            ((clockProvider.elapsedRealtimeMillis() - start).coerceAtLeast(0L) / 1000L)
        } ?: 0L
        current.accumulatedSeconds + liveDeltaSec
    }

    private suspend fun finalizeLocked(
        session: InMemorySession,
        nowElapsedMs: Long,
        nowUtc: Long,
        completed: Boolean,
    ): Long {
        flushElapsedLocked(session, nowElapsedMs)
        activeSessionRepository.clearActiveSession(session.sessionId)
        val total = session.accumulatedSeconds
        if (total < MIN_RECORDABLE_SECONDS) {
            return 0L
        }
        learningSessionRepository.recordSession(
            LearningSession(
                sessionId = session.sessionId,
                module = session.module,
                contentId = session.contentId,
                contentTitle = session.contentTitle,
                startedAtUtc = session.startedAtUtc,
                endedAtUtc = nowUtc,
                durationSeconds = total,
                completed = completed,
            ),
        )
        return total
    }

    private fun flushElapsedLocked(session: InMemorySession, nowElapsedMs: Long) {
        val segmentStart = session.segmentStartElapsedMs ?: return
        val deltaSec = ((nowElapsedMs - segmentStart).coerceAtLeast(0L) / 1000L)
        session.accumulatedSeconds += deltaSec
        session.segmentStartElapsedMs = nowElapsedMs
    }

    private suspend fun persistCheckpoint(session: InMemorySession, nowUtc: Long) {
        activeSessionRepository.upsertActiveSession(
            ActiveSessionCheckpoint(
                sessionId = session.sessionId,
                module = session.module,
                contentId = session.contentId,
                contentTitle = session.contentTitle,
                startedAtUtc = session.startedAtUtc,
                lastHeartbeatUtc = nowUtc,
                accumulatedSeconds = session.accumulatedSeconds,
                isPaused = session.isPaused,
            ),
        )
    }

    companion object {
        const val MIN_RECORDABLE_SECONDS = 5L
    }
}
