package com.dps.droidpadmacos.touchpad

import org.junit.Assert.*
import org.junit.Test

class TwoFingerMotionTest {
    @Test fun slowScrollAccumulatesAndPreservesRemainderWhenReversing() {
        val ticks = mutableListOf<Int>()
        val motion = TwoFingerMotion({ ticks.add(it) }, { error("Unexpected zoom") })
        motion.start(50f, 0f, 40f)
        for (y in 1..37) motion.move(50f, y.toFloat(), 40f, 1f)
        assertEquals(listOf(-1, -1, -1), ticks)
        for (y in 36 downTo 20) motion.move(50f, y.toFloat(), 40f, 1f)
        assertEquals(listOf(-1, -1, -1, 1), ticks)
        assertFalse(motion.tapEligible)
    }

    @Test fun halfSpeedProducesWheelTicksInBothDirections() {
        val ticks = mutableListOf<Int>()
        val motion = TwoFingerMotion({ ticks.add(it) }, { error("Unexpected zoom") })
        motion.start(50f, 100f, 40f)
        for (y in 101..120) motion.move(50f, y.toFloat(), 40f, .5f)
        for (y in 119 downTo 100) motion.move(50f, y.toFloat(), 40f, .5f)
        assertEquals(listOf(-1, 1), ticks)
    }

    @Test fun pinchSuppressesBothScrollAndClickUntilNextContact() {
        val scales = mutableListOf<Float>()
        val motion = TwoFingerMotion({ error("Unexpected scroll") }, { scales.add(it) })
        motion.start(50f, 100f, 40f)
        motion.move(50f, 100f, 60f, 1f)
        motion.move(50f, 125f, 65f, 1f)
        assertEquals(listOf(1.5f), scales)
        assertFalse(motion.tapEligible)
        motion.start(50f, 100f, 40f)
        motion.move(50f, 101f, 41f, 1f)
        assertTrue(motion.tapEligible)
    }
}
