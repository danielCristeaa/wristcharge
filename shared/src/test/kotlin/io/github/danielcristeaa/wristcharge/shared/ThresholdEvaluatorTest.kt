package io.github.danielcristeaa.wristcharge.shared

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ThresholdEvaluatorTest {

    @Test
    fun `normal drain sequence triggers each threshold once`() {
        val at60 = ThresholdEvaluator.evaluate(60, isCharging = false, lastNotifiedThreshold = null)
        assertNull(at60.alertThreshold)
        assertNull(at60.newLastNotifiedThreshold)

        val at50 = ThresholdEvaluator.evaluate(50, isCharging = false, lastNotifiedThreshold = at60.newLastNotifiedThreshold)
        assertEquals(50, at50.alertThreshold)
        assertEquals(50, at50.newLastNotifiedThreshold)

        val at48 = ThresholdEvaluator.evaluate(48, isCharging = false, lastNotifiedThreshold = at50.newLastNotifiedThreshold)
        assertNull(at48.alertThreshold)
        assertEquals(50, at48.newLastNotifiedThreshold)

        val at30 = ThresholdEvaluator.evaluate(30, isCharging = false, lastNotifiedThreshold = at48.newLastNotifiedThreshold)
        assertEquals(30, at30.alertThreshold)
        assertEquals(30, at30.newLastNotifiedThreshold)

        val at25 = ThresholdEvaluator.evaluate(25, isCharging = false, lastNotifiedThreshold = at30.newLastNotifiedThreshold)
        assertNull(at25.alertThreshold)
        assertEquals(30, at25.newLastNotifiedThreshold)

        val at15 = ThresholdEvaluator.evaluate(15, isCharging = false, lastNotifiedThreshold = at25.newLastNotifiedThreshold)
        assertEquals(15, at15.alertThreshold)
        assertEquals(15, at15.newLastNotifiedThreshold)

        val at10 = ThresholdEvaluator.evaluate(10, isCharging = false, lastNotifiedThreshold = at15.newLastNotifiedThreshold)
        assertNull(at10.alertThreshold)
        assertEquals(15, at10.newLastNotifiedThreshold)
    }

    @Test
    fun `boundary fluctuation within hysteresis stays silent`() {
        val at48 = ThresholdEvaluator.evaluate(48, isCharging = false, lastNotifiedThreshold = 50)
        assertNull(at48.alertThreshold)
        assertEquals(50, at48.newLastNotifiedThreshold)

        val at52 = ThresholdEvaluator.evaluate(52, isCharging = false, lastNotifiedThreshold = at48.newLastNotifiedThreshold)
        assertNull(at52.alertThreshold)
        assertEquals(50, at52.newLastNotifiedThreshold)

        val at49 = ThresholdEvaluator.evaluate(49, isCharging = false, lastNotifiedThreshold = at52.newLastNotifiedThreshold)
        assertNull(at49.alertThreshold)
        assertEquals(50, at49.newLastNotifiedThreshold)
    }

    @Test
    fun `hysteresis recovery resets threshold so subsequent drop re-alerts`() {
        val at48 = ThresholdEvaluator.evaluate(48, isCharging = false, lastNotifiedThreshold = 50)
        assertNull(at48.alertThreshold)

        val at55 = ThresholdEvaluator.evaluate(55, isCharging = false, lastNotifiedThreshold = at48.newLastNotifiedThreshold)
        assertNull(at55.alertThreshold)
        assertNull(at55.newLastNotifiedThreshold)

        val backAt50 = ThresholdEvaluator.evaluate(50, isCharging = false, lastNotifiedThreshold = at55.newLastNotifiedThreshold)
        assertEquals(50, backAt50.alertThreshold)
        assertEquals(50, backAt50.newLastNotifiedThreshold)
    }

    @Test
    fun `sudden drop from 60 to 10 emits lowest crossed threshold`() {
        val at10 = ThresholdEvaluator.evaluate(10, isCharging = false, lastNotifiedThreshold = null)
        assertEquals(15, at10.alertThreshold)
        assertEquals(15, at10.newLastNotifiedThreshold)
    }

    @Test
    fun `charging reset between thresholds suppresses higher alert and allows lower alert`() {
        val whileCharging36 = ThresholdEvaluator.evaluate(36, isCharging = true, lastNotifiedThreshold = 15)
        assertNull(whileCharging36.alertThreshold)
        assertEquals(50, whileCharging36.newLastNotifiedThreshold)

        val offCharger36 = ThresholdEvaluator.evaluate(36, isCharging = false, lastNotifiedThreshold = whileCharging36.newLastNotifiedThreshold)
        assertNull(offCharger36.alertThreshold)
        assertEquals(50, offCharger36.newLastNotifiedThreshold)

        val drainTo30 = ThresholdEvaluator.evaluate(30, isCharging = false, lastNotifiedThreshold = offCharger36.newLastNotifiedThreshold)
        assertEquals(30, drainTo30.alertThreshold)
        assertEquals(30, drainTo30.newLastNotifiedThreshold)
    }

    @Test
    fun `charging above highest threshold clears lastNotifiedThreshold`() {
        val whileCharging80 = ThresholdEvaluator.evaluate(80, isCharging = true, lastNotifiedThreshold = 15)
        assertNull(whileCharging80.alertThreshold)
        assertNull(whileCharging80.newLastNotifiedThreshold)
    }

    @Test
    fun `custom thresholds and empty thresholds behave cleanly`() {
        val custom = ThresholdEvaluator.evaluate(
            currentPercent = 40,
            isCharging = false,
            lastNotifiedThreshold = null,
            thresholds = listOf(40, 20),
        )
        assertEquals(40, custom.alertThreshold)
        assertEquals(40, custom.newLastNotifiedThreshold)

        val empty = ThresholdEvaluator.evaluate(
            currentPercent = 10,
            isCharging = false,
            lastNotifiedThreshold = null,
            thresholds = emptyList(),
        )
        assertNull(empty.alertThreshold)
        assertNull(empty.newLastNotifiedThreshold)
    }
}
