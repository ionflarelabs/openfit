package com.ofit.app.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt

/**
 * How large OpenFit draws itself, in per cent of its normal size (issue #9: a phone mirrored to a
 * treadmill's screen came out at an awkward size).
 */
object AppSize {
    const val NORMAL = 100
    const val SMALLEST = 60
    const val LARGEST = 140
    const val STEP = 10

    /** The nearest size on offer. */
    fun clean(percent: Int): Int =
        ((percent.toFloat() / STEP).roundToInt() * STEP).coerceIn(SMALLEST, LARGEST)

    /**
     * The scale of a workout screen, for a window of this size at normal scale. These screens are laid
     * out for at least 960 x 540 dp and do not scroll, so on a phone they start out smaller, and
     * however large the runner sets the app, they never grow past what fits: End and E-STOP must
     * always be on the screen.
     */
    fun workoutScale(appScale: Float, widthDp: Float, heightDp: Float): Float {
        val fits = if (widthDp > heightDp) minOf(widthDp / 960f, heightDp / 540f) else widthDp / 640f
        return minOf(appScale * minOf(1f, fits), fits)
    }
}

/** The scale the runner chose, already applied to everything inside [AppSized]. */
private val LocalAppScale = compositionLocalOf { 1f }

/**
 * Draws [content] at the size chosen in the menu. Pop-ups are windows of their own and keep their
 * normal size.
 */
@Composable
fun AppSized(percent: Int, content: @Composable () -> Unit) {
    val scale = percent / 100f
    CompositionLocalProvider(LocalAppScale provides scale) { Scaled(scale, content) }
}

/**
 * Draws a workout screen so that all of it fits, whatever the phone and the app size: at full size a
 * phone cut the control bar off, and End and E-STOP were not on the screen at all (found with issue
 * #6). Pop-ups opened from the screen keep their normal size.
 */
@Composable
fun FitWorkoutScreen(content: @Composable () -> Unit) {
    val window = LocalConfiguration.current
    val app = LocalAppScale.current
    // The window at normal scale: the size here is already divided by the app's scale.
    val scale = AppSize.workoutScale(app, window.screenWidthDp * app, window.screenHeightDp * app)
    Scaled(scale / app, content)
}

/** Scales dp and text, and tells the layouts inside how many of the new dp the window has. */
@Composable
private fun Scaled(scale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val window = LocalConfiguration.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density * scale, density.fontScale),
        LocalConfiguration provides Configuration(window).apply {
            screenWidthDp = (window.screenWidthDp / scale).roundToInt()
            screenHeightDp = (window.screenHeightDp / scale).roundToInt()
        },
        content = content,
    )
}
