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
}
