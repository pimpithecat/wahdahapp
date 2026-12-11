package world.taqwa.app.design.components

import kotlin.test.Test
import kotlin.test.assertEquals

class RingArcTest {
    @Test
    fun countdownShowsTheTimeRemainingNotTheTimeElapsed() {
        // A quarter of the interval has passed: three quarters of the circle are still ahead.
        assertEquals(0.75f, ringSweepFraction(0.25f, remaining = true))
        assertEquals(1f, ringSweepFraction(0f, remaining = true))
        assertEquals(0f, ringSweepFraction(1f, remaining = true))
    }

    @Test
    fun tasbeehKeepsCountingForward() {
        assertEquals(0.25f, ringSweepFraction(0.25f, remaining = false))
        assertEquals(0f, ringSweepFraction(0f, remaining = false))
        assertEquals(1f, ringSweepFraction(1f, remaining = false))
    }

    @Test
    fun fractionsAreClamped() {
        assertEquals(0f, ringSweepFraction(-1f, remaining = false))
        assertEquals(1f, ringSweepFraction(2f, remaining = false))
        assertEquals(1f, ringSweepFraction(-1f, remaining = true))
        assertEquals(0f, ringSweepFraction(2f, remaining = true))
    }
}
