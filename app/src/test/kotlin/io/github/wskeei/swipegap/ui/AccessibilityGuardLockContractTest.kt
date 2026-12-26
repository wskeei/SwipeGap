package io.github.wskeei.swipegap.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityGuardLockContractTest {
    @Test
    fun focusLockPageExposesUnifiedLockPresetsAndControllerLockFlow() {
        val src = listOf("FocusLockPage", "GuardCards", "LockSheets").joinToString("\n") {
            sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/$it.kt").readText()
        }
        assertTrue(src.contains("internal fun AccessibilityGuardLockSheet("))
        assertTrue(src.contains("UsageGuardLockPolicy.LockPreset.TODAY_END"))
        assertTrue(src.contains("UsageGuardLockPolicy.LockPreset.ONE_WEEK"))
        assertTrue(src.contains("UsageGuardLockPolicy.LockPreset.ONE_MONTH"))
        assertTrue(src.contains("UsageGuardLockPolicy.LockPreset.CUSTOM"))
        assertTrue(src.contains("AccessibilityGuardController.lock("))
        assertTrue(src.contains("AccessibilityGuardController.DisableResult.BlockedBySelfLock"))
        assertTrue(src.contains("onLockClick = {"))
    }

    @Test
    fun settingsStorePersistsGuardLockEndTimeWithZeroDefault() {
        val src = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/store/SettingsStore.kt").readText()
        assertTrue(src.contains("val accessibilityGuardLockEndTime: Long = 0L"))
    }

    @Test
    fun mainViewModelGuardsAutomatorModeSwitchAgainstActiveGuardLock() {
        val src = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/MainViewModel.kt").readText()
        assertTrue(src.contains("AccessibilityGuardControlPolicy.canSwitchAutomatorMode("))
        assertTrue(src.contains("i18n_core_accessibility_guard_lock_blocks_mode_switch"))
    }

    private fun sourceFile(relativePath: String): File {
        var directory = File(System.getProperty("user.dir") ?: ".")
        repeat(6) {
            val candidate = File(directory, relativePath)
            if (candidate.isFile) return candidate
            directory = directory.parentFile ?: return File(relativePath)
        }
        return File(relativePath)
    }
}
