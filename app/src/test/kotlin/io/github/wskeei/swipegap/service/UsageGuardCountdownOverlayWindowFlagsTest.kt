package io.github.wskeei.swipegap.service

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import android.view.WindowManager
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageGuardCountdownOverlayWindowFlagsTest {
    @Test
    fun remindersResizeOnlyTheExistingSecureWindow() {
        val path = "src/main/kotlin/io/github/wskeei/swipegap/service/UsageGuardCountdownOverlayService.kt"
        val source = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
        val resize = source.substringAfter("private fun switchDisplay(").substringBefore("private fun updatePosition(")
        assertTrue(resize.contains("!captureController.isMounted"))
        assertTrue(resize.contains("windowManager.updateViewLayout"))
        assertFalse(resize.contains("params.flags"))
        assertFalse(resize.contains("addView("))
        assertTrue(resize.contains("restorePillLayoutParams(params)"))
    }

    @Test
    fun overlayIsSecureWithoutLosingExistingInteractionFlags() {
        val requiredFlags = listOf(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        )

        requiredFlags.forEach { flag ->
            assertEquals(flag, USAGE_GUARD_COUNTDOWN_OVERLAY_FLAGS and flag)
        }
    }
}
