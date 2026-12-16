package io.github.danielcristeaa.wristcharge.shared

/**
 * Shared Wearable Data Layer paths, defaults, and payload serialization for WristCharge.
 */
object AlertProtocol {
    const val PATH_BATTERY_ALERT = "/battery_alert"
    const val PATH_HIGH_CHARGE_ALERT = "/high_charge_alert"
    const val PATH_CHARGING_STARTED = "/charging_started"
    const val PATH_TEST_ALERT = "/test_alert"
    const val PATH_SETTINGS = "/settings"
    const val PATH_THRESHOLDS = "/thresholds"
    const val PATH_BATTERY_PING = "/battery_ping"
    const val PATH_WATCH_HEALTH = "/watch_health"

    const val CAPABILITY_MOBILE_APP = "wristcharge_mobile_app"
    const val CAPABILITY_WEAR_APP = "wristcharge_wear_app"

    const val KEY_HIGH_CHARGE_ALERT_ENABLED = "high_charge_alert_enabled"
    const val KEY_SETTINGS_UPDATED_AT = "updated_at"
    const val KEY_LOW_BATTERY_THRESHOLDS = "low_battery_thresholds"
    const val KEY_THRESHOLDS_UPDATED_AT = "updated_at"
    const val KEY_WATCH_LAST_CHECK_AT = "watch_last_check_at"
    const val KEY_WATCH_BATTERY_UNRESTRICTED = "watch_battery_unrestricted"
    const val KEY_WATCH_MONITORING_ENABLED = "watch_monitoring_enabled"
    const val KEY_WATCH_BATTERY_PERCENT = "watch_battery_percent"
    const val KEY_WATCH_IS_CHARGING = "watch_is_charging"
    const val KEY_WATCH_MANUFACTURER = "watch_manufacturer"
    const val KEY_WATCH_HEALTH_UPDATED_AT = "updated_at"

    const val MIN_THRESHOLD_PERCENT = 1
    const val MAX_THRESHOLD_PERCENT = 99
    const val MAX_THRESHOLD_COUNT = 6

    val DEFAULT_THRESHOLDS: List<Int> = listOf(50, 30, 15)
    val DEFAULT_HIGH_THRESHOLDS: List<Int> = listOf(80)
    const val HYSTERESIS_PERCENT = 5

    enum class AlertType {
        LOW_BATTERY,
        HIGH_CHARGE,
        TEST,
    }

    data class BatteryAlertPayload(
        val currentPercent: Int,
        val triggeredThreshold: Int,
        val isTest: Boolean = false,
        val type: AlertType = if (isTest) AlertType.TEST else AlertType.LOW_BATTERY,
    )

    /**
     * Encodes battery percentage and triggered threshold into a UTF-8 `"percent:threshold"` payload.
     */
    fun encodePayload(currentPercent: Int, triggeredThreshold: Int): ByteArray {
        val safePercent = currentPercent.coerceIn(0, 100)
        val safeThreshold = triggeredThreshold.coerceIn(0, 100)
        return "$safePercent:$safeThreshold".toByteArray(Charsets.UTF_8)
    }

    /**
     * Decodes a UTF-8 `"percent:threshold"` payload, returning `null` if malformed or out of `0..100`.
     */
    fun decodePayload(
        bytes: ByteArray,
        isTest: Boolean = false,
        type: AlertType = if (isTest) AlertType.TEST else AlertType.LOW_BATTERY,
    ): BatteryAlertPayload? {
        val raw = bytes.toString(Charsets.UTF_8).trim()
        val parts = raw.split(':')
        if (parts.size != 2) return null

        val percent = parts[0].toIntOrNull() ?: return null
        val threshold = parts[1].toIntOrNull() ?: return null
        if (percent !in 0..100 || threshold !in 0..100) return null

        return BatteryAlertPayload(
            currentPercent = percent,
            triggeredThreshold = threshold,
            isTest = type == AlertType.TEST,
            type = type,
        )
    }

    /**
     * Normalizes low-battery thresholds to valid unique percentages (1..99), sorted descending,
     * capped at [MAX_THRESHOLD_COUNT]. Falls back to [DEFAULT_THRESHOLDS] if none are valid.
     */
    fun normalizeThresholds(thresholds: Iterable<Int>): List<Int> =
        thresholds
            .filter { it in MIN_THRESHOLD_PERCENT..MAX_THRESHOLD_PERCENT }
            .distinct()
            .sortedDescending()
            .take(MAX_THRESHOLD_COUNT)
            .ifEmpty { DEFAULT_THRESHOLDS }

    /**
     * Encodes normalized thresholds as a comma-separated string.
     */
    fun encodeThresholds(thresholds: Iterable<Int>): String =
        normalizeThresholds(thresholds).joinToString(",")

    /**
     * Decodes a comma-separated threshold list, falling back to [DEFAULT_THRESHOLDS] when blank or invalid.
     */
    fun decodeThresholds(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return DEFAULT_THRESHOLDS
        val parsed = raw.split(',').mapNotNull { it.trim().toIntOrNull() }
        return normalizeThresholds(parsed)
    }

    /**
     * Formats normalized thresholds for UI display (e.g., `"50%, 30%, 15%"`).
     */
    fun formatThresholds(thresholds: Iterable<Int>): String =
        normalizeThresholds(thresholds).joinToString(", ") { "$it%" }

    /**
     * Enforces last-write-wins semantics for synced settings using timestamps.
     * Legacy payloads without timestamps (both `<= 0L`) are still applied.
     */
    fun shouldApplySyncedSetting(
        incomingUpdatedAtMs: Long,
        currentUpdatedAtMs: Long,
    ): Boolean =
        if (incomingUpdatedAtMs <= 0L && currentUpdatedAtMs <= 0L) {
            true
        } else {
            incomingUpdatedAtMs > currentUpdatedAtMs
        }
}
