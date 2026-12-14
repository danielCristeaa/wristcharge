package io.github.danielcristeaa.wristcharge.mobile

import org.junit.jupiter.api.Assertions.assertEquals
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
}
