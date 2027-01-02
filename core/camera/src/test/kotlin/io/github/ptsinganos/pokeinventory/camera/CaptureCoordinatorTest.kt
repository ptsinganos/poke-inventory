package io.github.ptsinganos.pokeinventory.camera

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureCoordinatorTest {
    private val card = listOf(Corner(.2, .2), Corner(.8, .2), Corner(.8, .8), Corner(.2, .8))

    @Test
    fun stableCardCapturesOnceUntilContinuouslyMissing() {
        val coordinator = CaptureCoordinator()
        for (t in 0L..400L step 100) assertFalse(coordinator.observe(card, t))
        assertTrue(coordinator.observe(card, 500))
        coordinator.captured()
        for (t in 600L..1100L step 100) assertFalse(coordinator.observe(card, t))
        assertFalse(coordinator.observe(null, 1200))
        for (t in 1300L..1900L step 100) assertFalse(coordinator.observe(card, t))
        for (t in 2000L..2400L step 100) assertFalse(coordinator.observe(null, t))
        for (t in 2500L..2900L step 100) assertFalse(coordinator.observe(card, t))
        assertTrue(coordinator.observe(card, 3000))
    }

    @Test
    fun largeDriftAndFrameGapsResetStability() {
        val coordinator = CaptureCoordinator()
        for (i in 0..10) {
            val jitter = if (i % 2 == 0) card else card.map { it.copy(x = it.x + .05) }
            assertFalse(coordinator.observe(jitter, i * 100L))
        }
        assertFalse(coordinator.observe(card, 2000))
    }

    @Test
    fun manualRequestsCoalesceAndRemainAvailableWhileAutoIsDisarmed() {
        val coordinator = CaptureCoordinator()
        coordinator.requestManual()
        coordinator.requestManual()
        assertTrue(coordinator.beginFrame())
        assertFalse(coordinator.beginFrame())
        coordinator.requestManual()
        coordinator.captured()
        assertFalse(coordinator.beginFrame())
        coordinator.requestManual()
        assertTrue(coordinator.beginFrame())
    }

    @Test
    fun resumedSessionRequiresRemovalBeforeCapturingAgain() {
        val original = CaptureCoordinator()
        original.captured()
        val resumed = CaptureCoordinator(initiallyArmed = original.armed)
        for (t in 0L..800L step 100) assertFalse(resumed.observe(card, t))
        for (t in 900L..1300L step 100) assertFalse(resumed.observe(null, t))
        for (t in 1400L..1800L step 100) assertFalse(resumed.observe(card, t))
        assertTrue(resumed.observe(card, 1900))
    }

    @Test
    fun bothTriggersSelectOneFrameEvenWhenDueTogether() {
        val coordinator = CaptureCoordinator()
        assertTrue(coordinator.shouldCapture(card, 0, manual = true))
        for (t in 100L..400L step 100) {
            assertFalse(coordinator.shouldCapture(card, t, manual = false))
        }
        coordinator.requestManual()
        assertTrue(coordinator.shouldCapture(card, 500, coordinator.beginFrame()))
        coordinator.captured()
        assertFalse(coordinator.shouldCapture(null, 600, manual = true))
        assertTrue(coordinator.shouldCapture(card, 700, manual = true))
    }
}
