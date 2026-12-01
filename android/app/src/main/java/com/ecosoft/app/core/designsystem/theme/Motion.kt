package com.ecosoft.app.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

/**
 * DESIGN.md §Motion. Durations are exposed in milliseconds so they can be
 * scaled to zero when the user disables animations.
 */
@Immutable
data class EcoMotionState(
    val reducedMotion: Boolean,
    val animatorScale: Float = if (reducedMotion) 0f else 1f,
) {
    fun duration(baseMs: Int): Int = EcoMotion.scaleDuration(baseMs, animatorScale)
}

object EcoMotion {
    const val StateChangeMs = 100
    const val EnterMs = 250
    const val ExitMs = 150
    const val PulseMs = 1200

    val StateChangeEasing = CubicBezierEasing(0.0f, 0.0f, 0.58f, 1.0f)
    val EnterEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val ExitEasing = CubicBezierEasing(0.3f, 0.0f, 1.0f, 1.0f)
    val PulseEasing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)

    /** Returns 0 when animations are disabled, otherwise the scaled duration. */
    fun scaleDuration(baseMs: Int, animatorScale: Float): Int {
        if (animatorScale <= 0f) return 0
        return (baseMs * animatorScale).roundToInt()
    }
}
