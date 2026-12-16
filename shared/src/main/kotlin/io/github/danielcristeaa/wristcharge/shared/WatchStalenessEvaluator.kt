package io.github.danielcristeaa.wristcharge.shared

/**
 * Evaluates whether a connected Wear OS watch has stopped checking in and whether the phone app
 * should post a rate-limited staleness notification.
 */
object WatchStalenessEvaluator {
    const val STALE_THRESHOLD_MS = 2 * 60 * 60 * 1000L
    const val NOTIFICATION_COOLDOWN_MS = 24 * 60 * 60 * 1000L

    data class StalenessEvaluation(
        val isStale: Boolean,
        val shouldNotify: Boolean,
        val hoursSinceLastCheck: Int?,
    )

    fun evaluate(
        watchConnected: Boolean,
        watchMonitoringEnabled: Boolean,
        watchLastCheckTimestampMs: Long?,
        lastStalenessNotifiedAtMs: Long?,
        nowMs: Long,
        staleThresholdMs: Long = STALE_THRESHOLD_MS,
        notificationCooldownMs: Long = NOTIFICATION_COOLDOWN_MS,
    ): StalenessEvaluation {
        if (!watchConnected ||
            !watchMonitoringEnabled ||
            watchLastCheckTimestampMs == null ||
            watchLastCheckTimestampMs <= 0L
        ) {
            return StalenessEvaluation(
                isStale = false,
                shouldNotify = false,
                hoursSinceLastCheck = null,
            )
        }

        val elapsedMs = (nowMs - watchLastCheckTimestampMs).coerceAtLeast(0L)
        val isStale = elapsedMs >= staleThresholdMs
        val hoursSinceLastCheck = if (isStale) {
            (elapsedMs / (60 * 60 * 1000L)).toInt().coerceAtLeast(1)
        } else {
            null
        }
        val cooldownElapsed = lastStalenessNotifiedAtMs == null ||
            (nowMs - lastStalenessNotifiedAtMs) >= notificationCooldownMs
        val shouldNotify = isStale && cooldownElapsed

        return StalenessEvaluation(
            isStale = isStale,
            shouldNotify = shouldNotify,
            hoursSinceLastCheck = hoursSinceLastCheck,
        )
    }

    fun isSamsungManufacturer(manufacturer: String?): Boolean =
        manufacturer?.trim()?.equals("samsung", ignoreCase = true) == true
}
