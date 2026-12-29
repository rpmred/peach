package org.peach.mobile.agent

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/**
 * Spec §3a wall-clock deadline timer that pauses while the person holds control or while awaiting
 * human reply, approval, or presence confirmation (PR #11 Bug 4 fix).
 */
class PausableDeadlineTimer(
    val budgetMs: Long,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val sleepMs: suspend (Long) -> Unit = { delay(it) },
) {
    private var accumulatedMs: Long = 0L
    private var runningSinceMs: Long? = nowMs()
    private var resumeSignal = CompletableDeferred<Unit>().apply { complete(Unit) }

    val isPaused: Boolean get() = runningSinceMs == null

    fun setPaused(paused: Boolean) { if (paused) pause() else resume() }

    fun pause() {
        val started = runningSinceMs ?: return
        accumulatedMs += (nowMs() - started).coerceAtLeast(0L)
        runningSinceMs = null
        if (resumeSignal.isCompleted) resumeSignal = CompletableDeferred()
    }

    fun resume() {
        if (runningSinceMs != null) return
        runningSinceMs = nowMs()
        resumeSignal.complete(Unit)
    }

    fun activeElapsedMs(): Long {
        val started = runningSinceMs
        return accumulatedMs + if (started != null) (nowMs() - started).coerceAtLeast(0L) else 0L
    }

    fun remainingMs(): Long = (budgetMs - activeElapsedMs()).coerceAtLeast(0L)

    suspend fun awaitExpiration() {
        while (true) {
            if (isPaused) { resumeSignal.await(); continue }
            val left = remainingMs()
            if (left <= 0L) return
            sleepMs(left.coerceAtMost(500L))
        }
    }
}
