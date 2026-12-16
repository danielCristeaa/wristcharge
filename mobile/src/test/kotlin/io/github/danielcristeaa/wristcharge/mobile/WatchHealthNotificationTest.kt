package io.github.danielcristeaa.wristcharge.mobile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WatchHealthNotificationTest {

    @Test
    fun `watch health channel id matches expected constant`() {
        assertEquals("watch_monitoring_health", NotificationHelper.WATCH_HEALTH_CHANNEL_ID)
    }

    @Test
    fun `buildWatchStaleNotificationContent formats named watch and hours`() {
        val content = NotificationHelper.buildWatchStaleNotificationContent(
            watchName = "Galaxy Watch6",
            hoursSinceLastCheck = 3,
        )

        assertEquals("Watch monitoring may be asleep", content.title)
        assertTrue(content.body.contains("Galaxy Watch6"))
        assertTrue(content.body.contains("3h"))
        assertFalse(content.showSnoozeActions)
    }

    @Test
    fun `buildWatchStaleNotificationContent falls back for blank watch name and clamps hours`() {
        val content = NotificationHelper.buildWatchStaleNotificationContent(
            watchName = "   ",
            hoursSinceLastCheck = 0,
        )

        assertTrue(content.body.contains("your watch"))
        assertTrue(content.body.contains("1h"))
        assertFalse(content.showSnoozeActions)
    }
}
