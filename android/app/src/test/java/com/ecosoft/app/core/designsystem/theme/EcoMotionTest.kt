package com.ecosoft.app.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class EcoMotionTest {
    @Test
    fun `animations collapse to zero when the animator scale is zero`() {
        assertEquals(0, EcoMotion.scaleDuration(EcoMotion.EnterMs, 0f))
        assertEquals(0, EcoMotion.scaleDuration(EcoMotion.PulseMs, 0f))
    }

    @Test
    fun `durations follow the system animator scale`() {
        assertEquals(100, EcoMotion.scaleDuration(EcoMotion.StateChangeMs, 1f))
        assertEquals(125, EcoMotion.scaleDuration(EcoMotion.EnterMs, 0.5f))
        assertEquals(0, EcoMotion.scaleDuration(EcoMotion.ExitMs, -1f))
    }
}
