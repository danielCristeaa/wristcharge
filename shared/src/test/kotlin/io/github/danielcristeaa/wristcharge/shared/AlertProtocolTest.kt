package io.github.danielcristeaa.wristcharge.shared

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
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
}
