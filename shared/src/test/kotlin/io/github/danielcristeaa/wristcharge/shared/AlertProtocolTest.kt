package io.github.danielcristeaa.wristcharge.shared

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AlertProtocolTest {

    @Test
    fun `encode and decode round-trip preserves values`() {
        val encoded = AlertProtocol.encodePayload(currentPercent = 28, triggeredThreshold = 30)
        val decoded = AlertProtocol.decodePayload(encoded)

        assertEquals(
            AlertProtocol.BatteryAlertPayload(
                currentPercent = 28,
                triggeredThreshold = 30,
                isTest = false,
                type = AlertProtocol.AlertType.LOW_BATTERY,
            ),
            decoded,
        )
    }

    @Test
    fun `decode propagates test flag`() {
        val encoded = AlertProtocol.encodePayload(currentPercent = 82, triggeredThreshold = 50)
        val decoded = AlertProtocol.decodePayload(encoded, isTest = true)

        assertEquals(
            AlertProtocol.BatteryAlertPayload(
                currentPercent = 82,
                triggeredThreshold = 50,
                isTest = true,
                type = AlertProtocol.AlertType.TEST,
            ),
            decoded,
        )
    }

    @Test
    fun `decode propagates high charge alert type`() {
        val encoded = AlertProtocol.encodePayload(currentPercent = 82, triggeredThreshold = 80)
        val decoded = AlertProtocol.decodePayload(encoded, type = AlertProtocol.AlertType.HIGH_CHARGE)

        assertEquals(
            AlertProtocol.BatteryAlertPayload(
                currentPercent = 82,
                triggeredThreshold = 80,
                isTest = false,
                type = AlertProtocol.AlertType.HIGH_CHARGE,
            ),
            decoded,
        )
    }

    @Test
    fun `decode returns null for malformed or out-of-range payloads`() {
        assertNull(AlertProtocol.decodePayload(ByteArray(0)))
        assertNull(AlertProtocol.decodePayload("50".toByteArray()))
        assertNull(AlertProtocol.decodePayload("abc:30".toByteArray()))
        assertNull(AlertProtocol.decodePayload("101:50".toByteArray()))
        assertNull(AlertProtocol.decodePayload("-1:50".toByteArray()))
        assertNull(AlertProtocol.decodePayload("50:30:15".toByteArray()))
    }

    @Test
    fun `normalizeThresholds sorts descending, deduplicates, and filters invalid values`() {
        val result = AlertProtocol.normalizeThresholds(listOf(15, 0, 50, 100, 30, 50, -5))
        assertEquals(listOf(50, 30, 15), result)
    }

    @Test
    fun `normalizeThresholds caps at MAX_THRESHOLD_COUNT keeping highest values`() {
        val result = AlertProtocol.normalizeThresholds(listOf(10, 20, 30, 40, 50, 60, 70, 80))
        assertEquals(listOf(80, 70, 60, 50, 40, 30), result)
    }

    @Test
    fun `normalizeThresholds falls back to DEFAULT_THRESHOLDS when empty or all out of range`() {
        assertEquals(AlertProtocol.DEFAULT_THRESHOLDS, AlertProtocol.normalizeThresholds(emptyList()))
        assertEquals(AlertProtocol.DEFAULT_THRESHOLDS, AlertProtocol.normalizeThresholds(listOf(0, 100, -10)))
    }

    @Test
    fun `encodeThresholds and decodeThresholds round-trip preserves normalized descending order`() {
        val encoded = AlertProtocol.encodeThresholds(listOf(15, 45, 30, 45))
        assertEquals("45,30,15", encoded)
        assertEquals(listOf(45, 30, 15), AlertProtocol.decodeThresholds(encoded))
    }

    @Test
    fun `decodeThresholds falls back to DEFAULT_THRESHOLDS on null, blank, or invalid input and ignores bad tokens`() {
        assertEquals(AlertProtocol.DEFAULT_THRESHOLDS, AlertProtocol.decodeThresholds(null))
        assertEquals(AlertProtocol.DEFAULT_THRESHOLDS, AlertProtocol.decodeThresholds("   "))
        assertEquals(AlertProtocol.DEFAULT_THRESHOLDS, AlertProtocol.decodeThresholds("abc,xyz"))
        assertEquals(listOf(40, 15), AlertProtocol.decodeThresholds("40, bad, 15"))
    }

    @Test
    fun `formatThresholds formats sorted values as percentages`() {
        assertEquals("50%, 30%, 15%", AlertProtocol.formatThresholds(listOf(30, 50, 15)))
    }

    @Test
    fun `charging started path matches expected wearable message path`() {
        assertEquals("/charging_started", AlertProtocol.PATH_CHARGING_STARTED)
    }

    @Test
    fun `watch health and battery ping paths match expected wearable paths`() {
        assertEquals("/battery_ping", AlertProtocol.PATH_BATTERY_PING)
        assertEquals("/watch_health", AlertProtocol.PATH_WATCH_HEALTH)
    }

    @Test
    fun `capability names match wear xml declarations`() {
        assertEquals("wristcharge_mobile_app", AlertProtocol.CAPABILITY_MOBILE_APP)
        assertEquals("wristcharge_wear_app", AlertProtocol.CAPABILITY_WEAR_APP)
    }

    @Test
    fun `shouldApplySyncedSetting enforces last write wins`() {
        assertTrue(
            AlertProtocol.shouldApplySyncedSetting(incomingUpdatedAtMs = 200L, currentUpdatedAtMs = 100L),
        )
        assertFalse(
            AlertProtocol.shouldApplySyncedSetting(incomingUpdatedAtMs = 200L, currentUpdatedAtMs = 200L),
        )
        assertFalse(
            AlertProtocol.shouldApplySyncedSetting(incomingUpdatedAtMs = 100L, currentUpdatedAtMs = 200L),
        )
        assertTrue(
            AlertProtocol.shouldApplySyncedSetting(incomingUpdatedAtMs = 100L, currentUpdatedAtMs = 0L),
        )
        assertTrue(
            AlertProtocol.shouldApplySyncedSetting(incomingUpdatedAtMs = 0L, currentUpdatedAtMs = 0L),
        )
        assertFalse(
            AlertProtocol.shouldApplySyncedSetting(incomingUpdatedAtMs = 0L, currentUpdatedAtMs = 100L),
        )
    }
}
