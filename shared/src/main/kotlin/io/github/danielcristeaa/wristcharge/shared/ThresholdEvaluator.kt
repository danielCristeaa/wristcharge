package io.github.danielcristeaa.wristcharge.shared

/**
 * Pure Kotlin battery threshold evaluator with charging and hysteresis reset rules.
 */
object ThresholdEvaluator {

    data class EvaluationResult(
        val alertThreshold: Int?,
        val newLastNotifiedThreshold: Int?,
    )

    /**
     * Evaluates whether an alert should fire for [currentPercent] given [isCharging] and [lastNotifiedThreshold].
     *
     * Trigger rule: finds the lowest threshold `T` where `currentPercent <= T`. Emits an alert if
     * `lastNotifiedThreshold == null` or `T < lastNotifiedThreshold`.
     *
     * Reset rule (hysteresis): while charging, or when `currentPercent >= lastNotifiedThreshold + hysteresisPercent`,
     * resets `lastNotifiedThreshold` to the lowest threshold strictly above `currentPercent` (or `null` if above all).
     */
    fun evaluate(
        currentPercent: Int,
        isCharging: Boolean,
        lastNotifiedThreshold: Int?,
        thresholds: List<Int> = AlertProtocol.DEFAULT_THRESHOLDS,
        hysteresisPercent: Int = AlertProtocol.HYSTERESIS_PERCENT,
    ): EvaluationResult {
        val sortedThresholds = thresholds
            .filter { it in 1..99 }
            .distinct()
            .sortedDescending()

        if (sortedThresholds.isEmpty()) {
            return EvaluationResult(
                alertThreshold = null,
                newLastNotifiedThreshold = null,
            )
        }

        val percent = currentPercent.coerceIn(0, 100)

        fun resetThresholdFor(level: Int): Int? =
            sortedThresholds.filter { it > level }.minOrNull()

        if (isCharging) {
            return EvaluationResult(
                alertThreshold = null,
                newLastNotifiedThreshold = resetThresholdFor(percent),
            )
        }

        val effectiveLast = if (
            lastNotifiedThreshold != null &&
            percent >= lastNotifiedThreshold + hysteresisPercent
        ) {
            resetThresholdFor(percent)
        } else {
            lastNotifiedThreshold
        }

        val matched = sortedThresholds.filter { percent <= it }.minOrNull()
        return if (matched != null && (effectiveLast == null || matched < effectiveLast)) {
            EvaluationResult(
                alertThreshold = matched,
                newLastNotifiedThreshold = matched,
            )
        } else {
            EvaluationResult(
                alertThreshold = null,
                newLastNotifiedThreshold = effectiveLast,
            )
        }
    }

    /**
     * Evaluates whether a high-charge alert should fire for [currentPercent] given [isCharging] and
     * [lastNotifiedHighThreshold].
     *
     * Trigger rule: while charging, finds the highest threshold `T` where `currentPercent >= T`. Emits an alert if
     * `lastNotifiedHighThreshold == null` or `T > lastNotifiedHighThreshold`.
     *
     * Reset rule (hysteresis): when `currentPercent <= lastNotifiedHighThreshold - hysteresisPercent`, resets
     * `lastNotifiedHighThreshold` to the highest threshold strictly below `currentPercent` (or `null` if below all).
     */
    fun evaluateHighCharge(
        currentPercent: Int,
        isCharging: Boolean,
        lastNotifiedHighThreshold: Int?,
        thresholds: List<Int> = AlertProtocol.DEFAULT_HIGH_THRESHOLDS,
        hysteresisPercent: Int = AlertProtocol.HYSTERESIS_PERCENT,
    ): EvaluationResult {
        val sortedThresholds = thresholds
            .filter { it in 1..100 }
            .distinct()
            .sorted()

        if (sortedThresholds.isEmpty()) {
            return EvaluationResult(
                alertThreshold = null,
                newLastNotifiedThreshold = null,
            )
        }

        val percent = currentPercent.coerceIn(0, 100)

        fun resetThresholdFor(level: Int): Int? =
            sortedThresholds.filter { it < level }.maxOrNull()

        val effectiveLast = if (
            lastNotifiedHighThreshold != null &&
            percent <= lastNotifiedHighThreshold - hysteresisPercent
        ) {
            resetThresholdFor(percent)
        } else {
            lastNotifiedHighThreshold
        }

        if (!isCharging) {
            return EvaluationResult(
                alertThreshold = null,
                newLastNotifiedThreshold = effectiveLast,
            )
        }

        val matched = sortedThresholds.filter { percent >= it }.maxOrNull()
        return if (matched != null && (effectiveLast == null || matched > effectiveLast)) {
            EvaluationResult(
                alertThreshold = matched,
                newLastNotifiedThreshold = matched,
            )
        } else {
            EvaluationResult(
                alertThreshold = null,
                newLastNotifiedThreshold = effectiveLast,
            )
        }
    }
}
