package cc.xdan.frontend.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.IntOffset

/** Expressive vs Calm motion feel, aligned with Material 3 Expressive spring tokens. */
enum class MotionFeel { EXPRESSIVE, CALM }

val LocalMotionFeel = compositionLocalOf { MotionFeel.EXPRESSIVE }

/**
 * Shared Material 3 Expressive motion vocabulary.
 * Spatial springs bounce slightly to convey physical weight; effects springs never overshoot (damping 1.0).
 */
object FrontendMotion {
    /** Small, quick interactions: hover lift, press bounce, chips, pills, toggles. */
    fun <T> fastSpatial(feel: MotionFeel = MotionFeel.EXPRESSIVE): FiniteAnimationSpec<T> = when (feel) {
        MotionFeel.EXPRESSIVE -> spring(dampingRatio = 0.6f, stiffness = 800f)
        MotionFeel.CALM -> spring(dampingRatio = 0.9f, stiffness = 1400f)
    }

    /** Default movement for content changing place: detail sheets, cards, segmented bars, drawers. */
    fun <T> spatial(feel: MotionFeel = MotionFeel.EXPRESSIVE): FiniteAnimationSpec<T> = when (feel) {
        MotionFeel.EXPRESSIVE -> spring(dampingRatio = 0.8f, stiffness = 380f)
        MotionFeel.CALM -> spring(dampingRatio = 0.9f, stiffness = 700f)
    }

    /** Large movements across the canvas: mode transitions, spotlight carousels, XMB scrolling. */
    fun <T> slowSpatial(feel: MotionFeel = MotionFeel.EXPRESSIVE): FiniteAnimationSpec<T> = when (feel) {
        MotionFeel.EXPRESSIVE -> spring(dampingRatio = 0.8f, stiffness = 200f)
        MotionFeel.CALM -> spring(dampingRatio = 0.9f, stiffness = 300f)
    }

    /** Colour and opacity transitions — never overshoot (damping 1.0 in both Expressive & Calm). */
    fun <T> effects(): FiniteAnimationSpec<T> = spring(dampingRatio = 1.0f, stiffness = 1600f)

    /** Fast exit fades so incoming content arrives crisply without dead space. */
    fun <T> exit(): FiniteAnimationSpec<T> = tween(durationMillis = 120)

    /** Slide spring for horizontal/vertical AnimatedContent transitions. */
    fun slide(feel: MotionFeel = MotionFeel.EXPRESSIVE): FiniteAnimationSpec<IntOffset> = spatial(feel)

    const val PressedScale = 0.96f
}
