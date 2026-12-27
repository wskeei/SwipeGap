package io.github.wskeei.swipegap.service

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepModeOverlayContractTest {
    @Test
    fun modeDeadlineCannotWriteSleepEstimates() {
        val engine = serviceDir().parentFile.resolve("a11y/SleepModeEngine.kt").readText()
        assertTrue("Expiry must leave wake detection to screen signals",
            !engine.contains("SleepEstimateRepository") && !engine.contains("recordSleepModeSession"))
    }


    @Test
    fun sleepModeOverlayInstallsViewTreeOwnersOnWindowRootContainer() {
        val src = serviceDir().resolve("SleepModeOverlayService.kt").readText()
        val blockerFrameBlock = src.substringAfter("val blockerFrame =")
            .substringBefore("val params =")

        assertTrue(
            "SleepModeOverlayService must mount blockerFrame as the window root",
            src.contains("windowManager.addView(blockerFrame, params)"),
        )
        assertTrue(
            "blockerFrame must install ViewTreeLifecycleOwner on the window root for WindowRecomposer",
            blockerFrameBlock.contains("setViewTreeLifecycleOwner(this@SleepModeOverlayService)"),
        )
        assertTrue(
            "blockerFrame must install ViewTreeSavedStateRegistryOwner on the window root",
            blockerFrameBlock.contains("setViewTreeSavedStateRegistryOwner(this@SleepModeOverlayService)"),
        )
    }

    @Test
    fun allComposeOverlayServicesInstallViewTreeOwnersOnWindowRoot() {
        val addViewPattern = Regex("""windowManager\.addView\(\s*(\w+)\s*,""")
        val serviceFiles = serviceDir()
            .listFiles { file -> file.isFile && file.extension == "kt" }
            ?.sortedBy { it.name }
            .orEmpty()

        val composeOverlayFiles = serviceFiles.filter { file ->
            val text = file.readText()
            text.contains("ComposeView(") && text.contains("windowManager.addView(")
        }
        assertTrue("Expected Compose overlay service files", composeOverlayFiles.isNotEmpty())

        composeOverlayFiles.forEach { file ->
            val src = file.readText()
            assertTrue(
                "${file.name} must install ViewTreeLifecycleOwner",
                src.contains("setViewTreeLifecycleOwner("),
            )
            assertTrue(
                "${file.name} must install ViewTreeSavedStateRegistryOwner",
                src.contains("setViewTreeSavedStateRegistryOwner("),
            )
            val rootNames = addViewPattern.findAll(src).map { it.groupValues[1] }.toSet()
            assertTrue("${file.name} should have a windowManager.addView root", rootNames.isNotEmpty())
            rootNames.forEach { rootName ->
                val isDirectComposeView = Regex("""\b$rootName\s*=\s*ComposeView\(""").containsMatchIn(src) ||
                    Regex("""\bval\s+$rootName\s*=\s*ComposeView\(""").containsMatchIn(src) ||
                    Regex("""\bval\s+$rootName\s+by\s+lazy\s*\{\s*ComposeView\(""").containsMatchIn(src) ||
                    Regex("""\bvar\s+$rootName\s*:\s*ComposeView\?""").containsMatchIn(src) ||
                    Regex("""\b$rootName\s*:\s*ComposeView\b""").containsMatchIn(src)
                if (!isDirectComposeView) {
                    val rootDeclIndex = src.indexOf("val $rootName =")
                    assertTrue(
                        "${file.name}: non-ComposeView window root '$rootName' must be declared as val $rootName =",
                        rootDeclIndex >= 0,
                    )
                    val addViewIndex = src.indexOf("windowManager.addView($rootName")
                    val rootSetupBlock = src.substring(rootDeclIndex, addViewIndex)
                    assertTrue(
                        "${file.name}: window root '$rootName' must install ViewTreeLifecycleOwner",
                        rootSetupBlock.contains("setViewTreeLifecycleOwner("),
                    )
                    assertTrue(
                        "${file.name}: window root '$rootName' must install ViewTreeSavedStateRegistryOwner",
                        rootSetupBlock.contains("setViewTreeSavedStateRegistryOwner("),
                    )
                }
            }
        }
    }

    private fun serviceDir(): File {
        val relativePath = "app/src/main/kotlin/io/github/wskeei/swipegap/service"
        var directory = File(System.getProperty("user.dir") ?: ".")
        repeat(6) {
            val candidate = File(directory, relativePath)
            if (candidate.isDirectory) return candidate
            directory = directory.parentFile ?: return File(relativePath)
        }
        return File(relativePath)
    }
}
