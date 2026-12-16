package io.github.danielcristeaa.wristcharge.mobile

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class BatteryAlertListenerServiceTest {

    @Test
    fun `returns watch display name when lookup completes within timeout`() = runBlocking {
        val result = resolveWatchNameWithTimeout(timeoutMs = 200L) {
            "Galaxy Watch7"
        }

        assertEquals("Galaxy Watch7", result)
    }

    @Test
    fun `returns null when lookup exceeds timeout`() = runBlocking {
        val result = withTimeout(250L) {
            resolveWatchNameWithTimeout(timeoutMs = 50L) {
                delay(500L)
                "Galaxy Watch7"
            }
        }

        assertNull(result)
    }

    @Test
    fun `returns null when lookup fails or returns blank`() = runBlocking {
        val failed = resolveWatchNameWithTimeout(timeoutMs = 200L) {
            throw IllegalStateException("Play Services unavailable")
        }
        val blank = resolveWatchNameWithTimeout(timeoutMs = 200L) {
            "   "
        }

        assertNull(failed)
        assertNull(blank)
    }

    @Test
    fun `propagates caller cancellation`() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                resolveWatchNameWithTimeout(timeoutMs = 200L) {
                    throw CancellationException("cancelled")
                }
            }
        }
    }
}
