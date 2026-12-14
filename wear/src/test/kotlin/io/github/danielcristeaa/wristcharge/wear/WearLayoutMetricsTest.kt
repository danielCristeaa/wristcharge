package io.github.danielcristeaa.wristcharge.wear

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WearLayoutMetricsTest {

    @Test
    fun `small round screen uses compact metrics`() {
        val metrics = wearLayoutMetrics(screenWidthDp = 192, screenHeightDp = 192)

        assertEquals(192, metrics.screenDiameterDp)
        assertTrue(metrics.isCompact)
        assertEquals(2, metrics.maxVisibleThresholds)
        assertEquals(10f, metrics.listHorizontalPaddingDp)
        assertEquals(38f, metrics.percentFontSp)
    }

    @Test
    fun `large round screen uses standard metrics`() {
        val metrics = wearLayoutMetrics(screenWidthDp = 227, screenHeightDp = 227)

        assertEquals(227, metrics.screenDiameterDp)
        assertFalse(metrics.isCompact)
        assertEquals(3, metrics.maxVisibleThresholds)
        assertEquals(227 * 0.052f, metrics.listHorizontalPaddingDp, 0.001f)
        assertEquals(44f, metrics.percentFontSp)
    }

    @Test
    fun `formatThresholdSummary truncates to maxVisible`() {
        assertEquals(
            "25% · 20% +1",
            formatThresholdSummary(listOf(25, 20, 15), maxVisible = 2),
        )
        assertEquals(
            "25% · 20% · 15%",
            formatThresholdSummary(listOf(25, 20, 15), maxVisible = 3),
        )
        assertEquals(
            "25% · 20% · 15% +1",
            formatThresholdSummary(listOf(25, 20, 15, 10), maxVisible = 3),
        )
    }

    @Test
    fun `dual-gap outer rim arc maintains symmetrical top and bottom gaps`() {
        val rightEnd = HERO_ARC_RIGHT_START_DEG + HERO_ARC_SIDE_SWEEP_DEG
        val leftEnd = HERO_ARC_LEFT_START_DEG + HERO_ARC_SIDE_SWEEP_DEG

        // Top gap centered at -90° (12 o'clock): from leftEnd (244° == -116°) to rightStart (-64°)
        val topGap = (HERO_ARC_RIGHT_START_DEG - (leftEnd - 360f))
        assertEquals(52f, topGap, 0.001f)
        val topMidpoint = ((leftEnd - 360f) + HERO_ARC_RIGHT_START_DEG) / 2f
        assertEquals(-90f, topMidpoint, 0.001f)

        // Bottom gap centered at +90° (6 o'clock): from rightEnd (50°) to leftStart (130°)
        val bottomGap = HERO_ARC_LEFT_START_DEG - rightEnd
        assertEquals(80f, bottomGap, 0.001f)
        val bottomMidpoint = (rightEnd + HERO_ARC_LEFT_START_DEG) / 2f
        assertEquals(90f, bottomMidpoint, 0.001f)
    }
}
