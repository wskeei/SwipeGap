package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.util.projectWebsite
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class OfflineReaderTest {
    private val root = File(".").canonicalFile.let {
        if (it.resolve("app/src/main").isDirectory) it else it.parentFile
    }

    @Test fun exactReleaseAndLanguageOnly() {
        val source = """
            ## [Unreleased]
            ### English
            pending
            ## [26.1230.11] - 2026-12-30
            ### English
            other
            ## [26.1230.1] - 2026-12-30
            ### 中文
            本版
            ### English
            current
            ## [26.1229.1] - 2026-12-29
            ### 中文
            旧版
        """.trimIndent()
        assertEquals("current", releaseNotes(source, "26.1230.1", false))
        assertEquals("本版", releaseNotes(source, "26.1230.1-abcdef1", true))
        assertNull(releaseNotes(source, "26.1230.2", true))
        assertNull(releaseNotes(source, "26.1229.1", false))
    }

    @Test fun localDocumentsAndWebsiteUseBothLocales() {
        for (zh in listOf(true, false)) {
            val suffix = if (zh) ".md" else ".en.md"
            assertEquals("PRIVACY$suffix", OfflineDocument.Privacy.path(zh))
            assertEquals("docs/terms$suffix", OfflineDocument.Terms.path(zh))
            for (doc in OfflineDocument.entries) {
                assertTrue(root.resolve(doc.path(zh)).isFile)
            }
            val text = readingLines(root.resolve(OfflineDocument.Privacy.path(zh)).readText())
            assertTrue(text.any { "allowBackup" in it })
            assertTrue(text.any { it.startsWith("### Android") })
            assertFalse(text.any { it.startsWith("<a name=") || it.startsWith("|") })
            val path = if (zh) "" else "en/"
            assertEquals("https://wskeei.github.io/SwipeGap/${path}start/", projectWebsite(zh) + "start/")
        }
        val folder = root.resolve("app/src/main/assets/licenses")
        assertTrue(folder.resolve("shizuku-api-MIT.txt").readText().contains("RikkaW"))
        assertTrue(folder.resolve("androidx-material-icons-Apache-2.0.txt").readText().contains("Apache License"))
    }
}
