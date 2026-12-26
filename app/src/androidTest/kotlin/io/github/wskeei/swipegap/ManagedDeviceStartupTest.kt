package io.github.wskeei.swipegap

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManagedDeviceStartupTest {
    @Test
    fun launcherActivityStartsOnSupportedApiLevels() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val targetContext = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        val intent = targetContext.packageManager.getLaunchIntentForPackage(targetContext.packageName)
            ?: error("No launcher activity registered for ${targetContext.packageName}")

        // Some OEMs deny background activity starts from an instrumentation process.
        // Launch the resolved entry as the test driver, then verify the visible package.
        val launcher = requireNotNull(intent.component)
        assertEquals(targetContext.packageName, launcher.packageName)
        val result = device.executeShellCommand(
            "am start -W -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_LAUNCHER} " +
                "-f ${Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK} " +
                "-n ${launcher.flattenToString()}",
        )
        assertTrue("Launcher start failed", result.lineSequence().any { it.trim() == "Status: ok" })
        assertTrue(
            "Launcher activity did not become visible",
            device.wait(Until.hasObject(By.pkg(targetContext.packageName)), 10_000L),
        )

        assertEquals(targetContext.packageName, device.currentPackageName)
    }
}
