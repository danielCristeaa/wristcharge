package io.github.danielcristeaa.wristcharge.wear

import android.os.BatteryManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BatteryReaderTest {

    @Test
    fun `uses capacityProperty when in valid range`() {
        val snapshot = BatteryReader.parseSnapshot(
            capacityProperty = 42,
            intentLevel = 10,
            intentScale = 100,
            intentStatus = BatteryManager.BATTERY_STATUS_DISCHARGING,
            intentPlugged = 0,
        )

        assertEquals(BatterySnapshot(percent = 42, isCharging = false), snapshot)
    }

    @Test
    fun `falls back to intent level and scale when capacityProperty is unavailable`() {
        val snapshot = BatteryReader.parseSnapshot(
            capacityProperty = -1,
            intentLevel = 3,
            intentScale = 4,
            intentStatus = BatteryManager.BATTERY_STATUS_DISCHARGING,
            intentPlugged = 0,
        )

        assertEquals(BatterySnapshot(percent = 75, isCharging = false), snapshot)
    }

    @Test
    fun `returns null when both capacityProperty and intent level or scale are invalid`() {
        assertNull(
            BatteryReader.parseSnapshot(
                capacityProperty = -1,
                intentLevel = -1,
                intentScale = -1,
                intentStatus = -1,
                intentPlugged = 0,
            ),
        )
        assertNull(
            BatteryReader.parseSnapshot(
                capacityProperty = 101,
                intentLevel = 50,
                intentScale = 0,
                intentStatus = BatteryManager.BATTERY_STATUS_UNKNOWN,
                intentPlugged = 0,
            ),
        )
    }

    @Test
    fun `treats BATTERY_STATUS_FULL without plugged power as not charging`() {
        val snapshot = BatteryReader.parseSnapshot(
            capacityProperty = 100,
            intentLevel = 100,
            intentScale = 100,
            intentStatus = BatteryManager.BATTERY_STATUS_FULL,
            intentPlugged = 0,
        )

        assertEquals(100, snapshot?.percent)
        assertFalse(snapshot?.isCharging ?: true)
    }

    @Test
    fun `treats BATTERY_STATUS_FULL with plugged power as charging`() {
        val snapshot = BatteryReader.parseSnapshot(
            capacityProperty = 100,
            intentLevel = 100,
            intentScale = 100,
            intentStatus = BatteryManager.BATTERY_STATUS_FULL,
            intentPlugged = BatteryManager.BATTERY_PLUGGED_WIRELESS,
        )

        assertEquals(100, snapshot?.percent)
        assertTrue(snapshot?.isCharging ?: false)
    }

    @Test
    fun `treats BATTERY_STATUS_CHARGING or non-zero plugged as charging`() {
        val chargingByStatus = BatteryReader.parseSnapshot(
            capacityProperty = 55,
            intentLevel = -1,
            intentScale = -1,
            intentStatus = BatteryManager.BATTERY_STATUS_CHARGING,
            intentPlugged = 0,
        )
        assertTrue(chargingByStatus?.isCharging ?: false)

        val chargingByPlugged = BatteryReader.parseSnapshot(
            capacityProperty = 55,
            intentLevel = -1,
            intentScale = -1,
            intentStatus = BatteryManager.BATTERY_STATUS_DISCHARGING,
            intentPlugged = BatteryManager.BATTERY_PLUGGED_AC,
        )
        assertTrue(chargingByPlugged?.isCharging ?: false)
    }
}
