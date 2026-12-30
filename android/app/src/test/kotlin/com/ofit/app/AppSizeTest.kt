package com.ofit.app

import com.ofit.app.ui.AppSize
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppSizeTest {

    private val sizes = (AppSize.SMALLEST..AppSize.LARGEST step AppSize.STEP).map { it / 100f }

    @Test
    fun `a workout screen always fits, whatever the app size`() {
        val windows = listOf(640f to 360f, 800f to 360f, 915f to 412f, 960f to 540f, 1280f to 800f, 1600f to 720f)
        for ((width, height) in windows) for (size in sizes) {
            val scale = AppSize.workoutScale(size, width, height)
            assertTrue(width / scale >= 959.9f && height / scale >= 539.9f, "$width x $height at $size")
        }
    }

    @Test
    fun `at normal size nothing changes`() {
        assertEquals(1f, AppSize.workoutScale(1f, 960f, 540f), 0.001f)
        assertEquals(1f, AppSize.workoutScale(1f, 1280f, 800f), 0.001f)
        assertEquals(360f / 540f, AppSize.workoutScale(1f, 800f, 360f), 0.001f)
    }

    @Test
    fun `smaller always works, larger only as far as there is room`() {
        assertEquals(0.8f, AppSize.workoutScale(0.8f, 960f, 540f), 0.001f)
        assertEquals(0.8f * 360f / 540f, AppSize.workoutScale(0.8f, 800f, 360f), 0.001f)
        assertEquals(1.2f, AppSize.workoutScale(1.2f, 1280f, 800f), 0.001f)
        assertEquals(1280f / 960f, AppSize.workoutScale(1.4f, 1280f, 800f), 0.001f)
        assertEquals(1f, AppSize.workoutScale(1.4f, 960f, 540f), 0.001f)
    }

    @Test
    fun `only the sizes on offer`() {
        assertEquals(60, AppSize.clean(10))
        assertEquals(140, AppSize.clean(500))
        assertEquals(90, AppSize.clean(88))
        assertEquals(100, AppSize.clean(AppSize.NORMAL))
    }
}
