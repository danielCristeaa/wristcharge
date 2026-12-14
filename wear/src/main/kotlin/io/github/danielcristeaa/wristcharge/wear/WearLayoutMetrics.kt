package io.github.danielcristeaa.wristcharge.wear

import io.github.danielcristeaa.wristcharge.shared.AlertProtocol

internal const val HERO_ARC_RIGHT_START_DEG = -64f
internal const val HERO_ARC_LEFT_START_DEG = 130f
internal const val HERO_ARC_SIDE_SWEEP_DEG = 114f

internal data class WearLayoutMetrics(
    val screenDiameterDp: Int,
    val isCompact: Boolean,
    val listHorizontalPaddingDp: Float,
    val listBottomPaddingDp: Float,
    val heroCenterHorizontalPaddingDp: Float,
    val arcStrokeDp: Float,
    val arcInsetDp: Float,
    val curvedTextPaddingDp: Float,
    val percentFontSp: Float,
    val percentLineHeightSp: Float,
    val subtitleFontSp: Float,
    val statusPillFontSp: Float,
    val statusPillSpacerDp: Float,
    val curvedThresholdFontSp: Float,
    val maxVisibleThresholds: Int,
)

internal fun wearLayoutMetrics(screenWidthDp: Int, screenHeightDp: Int): WearLayoutMetrics {
    val screenDiameterDp = minOf(screenWidthDp, screenHeightDp).coerceAtLeast(160)
    val isCompact = screenDiameterDp < 210
    return WearLayoutMetrics(
        screenDiameterDp = screenDiameterDp,
        isCompact = isCompact,
        listHorizontalPaddingDp = (screenDiameterDp * 0.052f).coerceIn(10f, 16f),
        listBottomPaddingDp = (screenDiameterDp * 0.22f).coerceIn(42f, 56f),
        heroCenterHorizontalPaddingDp = (screenDiameterDp * 0.14f).coerceIn(22f, 34f),
        arcStrokeDp = if (isCompact) 6f else 7f,
        arcInsetDp = if (isCompact) 6f else 8f,
        curvedTextPaddingDp = if (isCompact) 5f else 6f,
        percentFontSp = if (isCompact) 38f else 44f,
        percentLineHeightSp = if (isCompact) 40f else 46f,
        subtitleFontSp = if (isCompact) 12f else 13f,
        statusPillFontSp = if (isCompact) 10f else 11f,
        statusPillSpacerDp = if (isCompact) 6f else 10f,
        curvedThresholdFontSp = if (isCompact) 11f else 12f,
        maxVisibleThresholds = if (isCompact) 2 else 3,
    )
}

internal fun formatThresholdSummary(thresholds: List<Int>, maxVisible: Int): String {
    val normalized = AlertProtocol.normalizeThresholds(thresholds)
    return if (normalized.size <= maxVisible) {
        normalized.joinToString(" · ") { "$it%" }
    } else {
        normalized.take(maxVisible).joinToString(" · ") { "$it%" } + " +${normalized.size - maxVisible}"
    }
}
