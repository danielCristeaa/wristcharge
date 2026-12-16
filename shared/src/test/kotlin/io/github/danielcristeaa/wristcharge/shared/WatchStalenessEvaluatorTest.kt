package io.github.danielcristeaa.wristcharge.shared

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WatchStalenessEvaluatorTest {

    private val hourMs = 60 * 60 * 1000L

    @Test
    fun `disconnected watch is never stale or notified`() {
        val result = WatchStalenessEvaluator.evaluate(
            watchConnected = false,
            watchMonitoringEnabled = true,
            watchLastCheckTimestampMs = 1_000L,
            lastStalenessNotifiedAtMs = null,
            nowMs = 10 * hourMs,
        )

        assertFalse(result.isStale)
        assertFalse(result.shouldNotify)
        assertNull(result.hoursSinceLastCheck)
    }

    @Test
    fun `paused watch monitoring is never stale or notified`() {
        val result = WatchStalenessEvaluator.evaluate(
            watchConnected = true,
            watchMonitoringEnabled = false,
            watchLastCheckTimestampMs = 1_000L,
            lastStalenessNotifiedAtMs = null,
            nowMs = 10 * hourMs,
        )

        assertFalse(result.isStale)
        assertFalse(result.shouldNotify)
        assertNull(result.hoursSinceLastCheck)
    }

    @Test
    fun `null or zero last check timestamp is not stale`() {
        listOf(null, 0L, -5L).forEach { ts ->
            val result = WatchStalenessEvaluator.evaluate(
                watchConnected = true,
                watchMonitoringEnabled = true,
                watchLastCheckTimestampMs = ts,
                lastStalenessNotifiedAtMs = null,
                nowMs = 10 * hourMs,
            )
            assertFalse(result.isStale)
            assertFalse(result.shouldNotify)
            assertNull(result.hoursSinceLastCheck)
        }
    }

    @Test
    fun `recent check under threshold is not stale`() {
        val now = 10 * hourMs
        val result = WatchStalenessEvaluator.evaluate(
            watchConnected = true,
            watchMonitoringEnabled = true,
            watchLastCheckTimestampMs = now - (2 * hourMs - 1L),
            lastStalenessNotifiedAtMs = null,
            nowMs = now,
        )

        assertFalse(result.isStale)
        assertFalse(result.shouldNotify)
        assertNull(result.hoursSinceLastCheck)
    }

    @Test
    fun `stale check at or past threshold triggers notification when never notified`() {
        val now = 10 * hourMs
        val result = WatchStalenessEvaluator.evaluate(
            watchConnected = true,
            watchMonitoringEnabled = true,
            watchLastCheckTimestampMs = now - 3 * hourMs,
            lastStalenessNotifiedAtMs = null,
            nowMs = now,
        )

        assertTrue(result.isStale)
        assertTrue(result.shouldNotify)
        assertEquals(3, result.hoursSinceLastCheck)
    }

    @Test
    fun `stale check within 24h cooldown stays stale but suppresses repeat notification`() {
        val now = 30 * hourMs
        val result = WatchStalenessEvaluator.evaluate(
            watchConnected = true,
            watchMonitoringEnabled = true,
            watchLastCheckTimestampMs = now - 5 * hourMs,
            lastStalenessNotifiedAtMs = now - 12 * hourMs,
            nowMs = now,
        )

        assertTrue(result.isStale)
        assertFalse(result.shouldNotify)
        assertEquals(5, result.hoursSinceLastCheck)
    }

    @Test
    fun `stale check after 24h cooldown allows repeat notification`() {
        val now = 40 * hourMs
        val result = WatchStalenessEvaluator.evaluate(
            watchConnected = true,
            watchMonitoringEnabled = true,
            watchLastCheckTimestampMs = now - 26 * hourMs,
            lastStalenessNotifiedAtMs = now - 24 * hourMs,
            nowMs = now,
        )

        assertTrue(result.isStale)
        assertTrue(result.shouldNotify)
        assertEquals(26, result.hoursSinceLastCheck)
    }

    @Test
    fun `isSamsungManufacturer matches case insensitively with whitespace`() {
        assertTrue(WatchStalenessEvaluator.isSamsungManufacturer("samsung"))
        assertTrue(WatchStalenessEvaluator.isSamsungManufacturer("  Samsung "))
        assertFalse(WatchStalenessEvaluator.isSamsungManufacturer("Google"))
        assertFalse(WatchStalenessEvaluator.isSamsungManufacturer(null))
    }
}
