package com.cursorforandroid.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * The app's motion vocabulary: springs rather than fixed curves wherever something answers a finger, so a press
 * squishes in quickly and lets go with a little bounce, and what opens pops a touch past its size before it settles.
 * Snappy and short — nothing here takes longer to settle than a tap takes to land again — and Android's animator
 * scale still governs all of it: at 0 ("Remove animations") every spring jumps to its end.
 */
object Motion {
    /** Lets go with one small overshoot: a released press, a menu or sheet opening, a tab's content arriving. */
    fun <T> bouncy(): SpringSpec<T> = spring(dampingRatio = BOUNCY_DAMPING, stiffness = BOUNCY_STIFFNESS)

    /** Quick and nearly flat: a press going in, something leaving, a value that should simply be there. */
    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = SNAPPY_DAMPING, stiffness = SNAPPY_STIFFNESS)

    /** A softer bounce for larger surfaces moving a longer way: a sheet, a panel, a page of a picker. */
    fun <T> gentle(): SpringSpec<T> = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow + 150f)

    /** How far a pressed row, button and icon button shrink: the smaller the control, the more it gives. */
    const val PRESS_ROW = 0.985f
    const val PRESS_BUTTON = 0.95f
    const val PRESS_ICON = 0.86f

    private const val BOUNCY_DAMPING = 0.52f
    private const val BOUNCY_STIFFNESS = 650f
    private const val SNAPPY_DAMPING = 0.9f
    private const val SNAPPY_STIFFNESS = 1400f
}

/**
 * Squishes what it wraps to [pressedScale] while [interaction] is pressed, then springs back with a small bounce.
 * Drawn in a layer, so it moves nothing around it; a control that is never pressed — every screenshot — is untouched.
 */
fun Modifier.pressBounce(interaction: InteractionSource, pressedScale: Float): Modifier = composed {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) Motion.snappy() else Motion.bouncy(),
        label = "press-bounce",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
