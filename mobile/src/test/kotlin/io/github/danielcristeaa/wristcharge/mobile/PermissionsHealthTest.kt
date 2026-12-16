package io.github.danielcristeaa.wristcharge.mobile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PermissionsHealthTest {

    @Test
    fun `all granted is healthy with 2 of 2 required ready`() {
        val state = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = true,
            dndAccessGranted = true,
        )

        assertEquals(OverallHealth.HEALTHY, state.overallHealth)
        assertEquals(2, state.requiredReadyCount)
        assertEquals(2, state.requiredTotalCount)
    }

    @Test
    fun `optional dnd missing keeps overall health healthy`() {
        val state = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = true,
            dndAccessGranted = false,
        )

        assertEquals(OverallHealth.HEALTHY, state.overallHealth)
        assertEquals(2, state.requiredReadyCount)
        assertEquals(2, state.requiredTotalCount)
    }

    @Test
    fun `battery restricted with notifications and dnd granted is attention recommended`() {
        val state = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = false,
            dndAccessGranted = true,
        )

        assertEquals(OverallHealth.ATTENTION_RECOMMENDED, state.overallHealth)
        assertEquals(1, state.requiredReadyCount)
    }

    @Test
    fun `battery restricted with dnd missing is attention recommended`() {
        val state = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = false,
            dndAccessGranted = false,
        )

        assertEquals(OverallHealth.ATTENTION_RECOMMENDED, state.overallHealth)
        assertEquals(1, state.requiredReadyCount)
    }

    @Test
    fun `notifications missing with battery and dnd granted is action needed`() {
        val state = PermissionsHealthState(
            notificationsGranted = false,
            batteryUnrestricted = true,
            dndAccessGranted = true,
        )

        assertEquals(OverallHealth.ACTION_NEEDED, state.overallHealth)
        assertEquals(1, state.requiredReadyCount)
    }

    @Test
    fun `all missing is action needed with 0 required ready`() {
        val state = PermissionsHealthState(
            notificationsGranted = false,
            batteryUnrestricted = false,
            dndAccessGranted = false,
        )

        assertEquals(OverallHealth.ACTION_NEEDED, state.overallHealth)
        assertEquals(0, state.requiredReadyCount)
    }

    @Test
    fun `per-item status marks optional dnd as optional when bypass disabled`() {
        val state = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = true,
            dndAccessGranted = false,
        )

        assertEquals(PermissionStatus.GOOD, state.notificationsStatus)
        assertEquals(PermissionStatus.GOOD, state.batteryStatus)
        assertEquals(PermissionStatus.OPTIONAL, state.dndStatus(criticalDndBypassEnabled = false))
        assertEquals(0, state.issuesToFixCount(criticalDndBypassEnabled = false))
        assertEquals(2 to 2, state.readySummary(criticalDndBypassEnabled = false))
    }

    @Test
    fun `per-item status flags dnd as error when bypass enabled and access missing`() {
        val state = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = true,
            dndAccessGranted = false,
        )

        assertEquals(PermissionStatus.ERROR, state.dndStatus(criticalDndBypassEnabled = true))
        assertEquals(1, state.issuesToFixCount(criticalDndBypassEnabled = true))
        assertEquals(2 to 3, state.readySummary(criticalDndBypassEnabled = true))
    }

    @Test
    fun `per-item status reports all good and 3 of 3 when dnd granted`() {
        val state = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = true,
            dndAccessGranted = true,
        )

        assertEquals(PermissionStatus.GOOD, state.notificationsStatus)
        assertEquals(PermissionStatus.GOOD, state.batteryStatus)
        assertEquals(PermissionStatus.GOOD, state.dndStatus(criticalDndBypassEnabled = true))
        assertEquals(0, state.issuesToFixCount(criticalDndBypassEnabled = true))
        assertEquals(3 to 3, state.readySummary(criticalDndBypassEnabled = true))
    }

    @Test
    fun `issuesToFixCount counts notifications error and battery warning`() {
        val state = PermissionsHealthState(
            notificationsGranted = false,
            batteryUnrestricted = false,
            dndAccessGranted = false,
        )

        assertEquals(PermissionStatus.ERROR, state.notificationsStatus)
        assertEquals(PermissionStatus.WARNING, state.batteryStatus)
        assertEquals(2, state.issuesToFixCount(criticalDndBypassEnabled = false))
        assertEquals(3, state.issuesToFixCount(criticalDndBypassEnabled = true))
    }

    @Test
    fun `watch background unrestricted marks watch row good and counts toward readySummary`() {
        val state = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = true,
            dndAccessGranted = false,
            watchBatteryUnrestricted = true,
            isWatchStale = false,
            watchManufacturer = "samsung",
        )

        assertEquals(PermissionStatus.GOOD, state.watchBackgroundStatus)
        assertEquals(OverallHealth.HEALTHY, state.overallHealth)
        assertEquals(0, state.issuesToFixCount(criticalDndBypassEnabled = false))
        assertEquals(3 to 3, state.readySummary(criticalDndBypassEnabled = false))
    }

    @Test
    fun `watch battery optimized or stale sets attention recommended and warning status`() {
        val optimized = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = true,
            dndAccessGranted = true,
            watchBatteryUnrestricted = false,
            isWatchStale = false,
        )
        assertEquals(PermissionStatus.WARNING, optimized.watchBackgroundStatus)
        assertEquals(OverallHealth.ATTENTION_RECOMMENDED, optimized.overallHealth)
        assertEquals(1, optimized.issuesToFixCount(criticalDndBypassEnabled = true))
        assertEquals(3 to 4, optimized.readySummary(criticalDndBypassEnabled = true))

        val stale = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = true,
            dndAccessGranted = false,
            watchBatteryUnrestricted = true,
            isWatchStale = true,
        )
        assertEquals(PermissionStatus.WARNING, stale.watchBackgroundStatus)
        assertEquals(OverallHealth.ATTENTION_RECOMMENDED, stale.overallHealth)
        assertEquals(1, stale.issuesToFixCount(criticalDndBypassEnabled = false))
    }

    @Test
    fun `samsung watch uses liveness instead of battery optimization flag`() {
        val healthySamsung = PermissionsHealthState(
            notificationsGranted = true,
            batteryUnrestricted = true,
            dndAccessGranted = false,
            watchBatteryUnrestricted = false,
            isWatchStale = false,
            watchManufacturer = "samsung",
        )
        assertEquals(PermissionStatus.GOOD, healthySamsung.watchBackgroundStatus)
        assertEquals(OverallHealth.HEALTHY, healthySamsung.overallHealth)
        assertEquals(0, healthySamsung.issuesToFixCount(criticalDndBypassEnabled = false))
        assertEquals(3 to 3, healthySamsung.readySummary(criticalDndBypassEnabled = false))

        val staleSamsung = healthySamsung.copy(isWatchStale = true)
        assertEquals(PermissionStatus.WARNING, staleSamsung.watchBackgroundStatus)
        assertEquals(OverallHealth.ATTENTION_RECOMMENDED, staleSamsung.overallHealth)
        assertEquals(1, staleSamsung.issuesToFixCount(criticalDndBypassEnabled = false))
    }

    @Test
    fun `watchBatteryGuidance tailors instructions for Samsung vs generic Wear OS`() {
        val samsungGuidance = PermissionsHealthChecker.watchBatteryGuidance(
            manufacturer = "samsung",
            isStale = false,
        )
        assertTrue(samsungGuidance.contains("Galaxy Wearable"))
        assertTrue(samsungGuidance.contains("Never sleeping apps"))

        val genericStaleGuidance = PermissionsHealthChecker.watchBatteryGuidance(
            manufacturer = "Google",
            isStale = true,
        )
        assertTrue(genericStaleGuidance.startsWith("Watch hasn't checked in recently."))
        assertTrue(genericStaleGuidance.contains("Settings → Apps → WristCharge"))
    }
}
