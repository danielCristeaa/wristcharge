package io.github.danielcristeaa.wristcharge.mobile

import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ThresholdEditorTest {

    @Test
    fun `addThreshold inserts valid threshold in descending order`() {
        val updated = ThresholdEditor.addThreshold(listOf(50, 30, 15), 40)
        assertEquals(listOf(50, 40, 30, 15), updated)
    }

    @Test
    fun `addThreshold ignores duplicates and out-of-range values`() {
        val base = listOf(50, 30, 15)
        assertEquals(base, ThresholdEditor.addThreshold(base, 30))
        assertEquals(base, ThresholdEditor.addThreshold(base, 0))
        assertEquals(base, ThresholdEditor.addThreshold(base, 100))
        assertEquals(base, ThresholdEditor.addThreshold(base, -5))
    }

    @Test
    fun `addThreshold enforces max threshold count`() {
        val six = listOf(60, 50, 40, 30, 20, 10)
        assertFalse(ThresholdEditor.canAdd(six))
        assertEquals(six, ThresholdEditor.addThreshold(six, 5))
    }

    @Test
    fun `removeThreshold removes target when multiple exist and keeps at least one`() {
        val two = ThresholdEditor.removeThreshold(listOf(50, 30, 15), 30)
        assertEquals(listOf(50, 15), two)
        assertTrue(ThresholdEditor.canRemove(two))

        val one = ThresholdEditor.removeThreshold(two, 50)
        assertEquals(listOf(15), one)
        assertFalse(ThresholdEditor.canRemove(one))
        assertEquals(listOf(15), ThresholdEditor.removeThreshold(one, 15))
    }

    @Test
    fun `isDefault matches default thresholds regardless of input order`() {
        assertTrue(ThresholdEditor.isDefault(listOf(15, 50, 30)))
        assertTrue(ThresholdEditor.isDefault(AlertProtocol.DEFAULT_THRESHOLDS))
        assertFalse(ThresholdEditor.isDefault(listOf(50, 25, 15)))
    }

    @Test
    fun `suggestedNextValue never returns an existing threshold`() {
        val current = listOf(40, 25, 20, 60, 10)
        val suggestion = ThresholdEditor.suggestedNextValue(current)
        assertFalse(suggestion in current)
        assertTrue(suggestion in AlertProtocol.MIN_THRESHOLD_PERCENT..AlertProtocol.MAX_THRESHOLD_PERCENT)
    }
}
