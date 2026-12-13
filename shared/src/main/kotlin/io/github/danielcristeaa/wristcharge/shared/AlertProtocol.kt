package io.github.danielcristeaa.wristcharge.shared

/**
 * Shared Wearable Data Layer paths, defaults, and payload serialization for WristCharge.
 */
object AlertProtocol {
    const val PATH_BATTERY_ALERT = "/battery_alert"
    const val PATH_HIGH_CHARGE_ALERT = "/high_charge_alert"
    const val PATH_TEST_ALERT = "/test_alert"
    const val PATH_SETTINGS = "/settings"

    const val KEY_HIGH_CHARGE_ALERT_ENABLED = "high_charge_alert_enabled"
    const val KEY_SETTINGS_UPDATED_AT = "updated_at"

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
}
