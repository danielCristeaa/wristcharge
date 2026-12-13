package io.github.danielcristeaa.wristcharge.mobile

import io.github.danielcristeaa.wristcharge.shared.AlertProtocol

/**
 * Pure validation and state transitions for customizing low-battery thresholds.
 */
object ThresholdEditor {
    private val SUGGESTED_CANDIDATES = listOf(40, 25, 20, 60, 10, 35, 45, 5)

    fun canAdd(current: List<Int>): Boolean =
        AlertProtocol.normalizeThresholds(current).size < AlertProtocol.MAX_THRESHOLD_COUNT

    fun canRemove(current: List<Int>): Boolean =
        AlertProtocol.normalizeThresholds(current).size > 1

    fun isDuplicate(current: List<Int>, candidate: Int): Boolean =
        candidate in AlertProtocol.normalizeThresholds(current)

    fun isDefault(current: List<Int>): Boolean =
        AlertProtocol.normalizeThresholds(current) == AlertProtocol.DEFAULT_THRESHOLDS

    fun addThreshold(current: List<Int>, candidate: Int): List<Int> {
        val normalized = AlertProtocol.normalizeThresholds(current)
        if (candidate !in AlertProtocol.MIN_THRESHOLD_PERCENT..AlertProtocol.MAX_THRESHOLD_PERCENT ||
            candidate in normalized ||
            normalized.size >= AlertProtocol.MAX_THRESHOLD_COUNT
        ) {
            return normalized
        }
        return AlertProtocol.normalizeThresholds(normalized + candidate)
    }

    fun removeThreshold(current: List<Int>, target: Int): List<Int> {
        val normalized = AlertProtocol.normalizeThresholds(current)
        if (normalized.size <= 1 || target !in normalized) {
            return normalized
        }
        return AlertProtocol.normalizeThresholds(normalized - target)
    }

    fun suggestedNextValue(current: List<Int>): Int {
        val normalized = AlertProtocol.normalizeThresholds(current)
        return SUGGESTED_CANDIDATES.firstOrNull { it !in normalized }
            ?: (AlertProtocol.MIN_THRESHOLD_PERCENT..AlertProtocol.MAX_THRESHOLD_PERCENT)
                .firstOrNull { it !in normalized }
            ?: 20
    }
}
