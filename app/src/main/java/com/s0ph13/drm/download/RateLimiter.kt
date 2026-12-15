package com.s0ph13.drm.download

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Global token bucket shared by every download and HLS segment. */
class RateLimiter {
    private val mutex = Mutex()
    private var tokens = 0.0
    private var lastNanos = System.nanoTime()

    @Volatile
    private var bytesPerSecond = 0L

    fun setRate(bytesPerSecond: Long) {
        this.bytesPerSecond = bytesPerSecond.coerceAtLeast(0L)
    }

    suspend fun acquire(bytes: Int) {
        if (bytes <= 0) return
        val rate = bytesPerSecond
        if (rate <= 0L) return
        val waitNanos = mutex.withLock {
            refill(rate)
            tokens -= bytes
            if (tokens >= 0.0) {
                0L
            } else {
                ((-tokens / rate) * NANOS_PER_SECOND).toLong().coerceAtLeast(1L)
            }
        }
        if (waitNanos > 0L) delay((waitNanos / 1_000_000L).coerceAtLeast(1L))
    }

    private fun refill(rate: Long) {
        val now = System.nanoTime()
        val elapsed = (now - lastNanos).coerceAtLeast(0L)
        lastNanos = now
        val maxBurst = rate.toDouble()
        tokens = (tokens + elapsed / NANOS_PER_SECOND * rate).coerceAtMost(maxBurst)
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}
