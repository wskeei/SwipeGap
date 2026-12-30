package io.github.wskeei.swipegap.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.RELEASES_PAGE_URL
import io.github.wskeei.swipegap.util.REPOSITORY_URL
import io.github.wskeei.swipegap.util.copyText
import io.github.wskeei.swipegap.util.openUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

internal enum class OfflineDocument(val title: Int) {
    Privacy(R.string.i18n_pages_privacy_policy),
    Terms(R.string.i18n_pages_terms_of_use),
    Changes(R.string.offline_changes),
    Licenses(R.string.offline_licenses);

    fun path(zh: Boolean): String {
        val suffix = if (zh) ".md" else ".en.md"
        return when (this) {
            Privacy -> "PRIVACY$suffix"
            Terms -> "docs/terms$suffix"
            Changes -> "CHANGELOG.md"
            Licenses -> "LICENSE"
        }
    }
}

internal fun releaseNotes(source: String, version: String, zh: Boolean): String? {
    val name = version.replace(Regex("-[a-f0-9]{7}$"), "")
    val section = source.lineSequence().dropWhile { !it.startsWith("## [$name] ") }
        .drop(1).takeWhile { !it.startsWith("## ") }
    val heading = if (zh) "### 中文" else "### English"
    return section.dropWhile { it.trim() != heading }.drop(1)
        .takeWhile { !it.startsWith("### ") }.joinToString("\n").trim().ifEmpty { null }
}

internal fun readingLines(source: String): List<String> {
    val link = Regex("""\[([^]]+)]\([^)]+\)""")
    val lines = mutableListOf<String>()
    var columns = emptyList<String>()
    for (raw in source.lines()) {
        val line = raw.trim()
        if (line.isBlank() || line.startsWith("<a name=") || line == "---") continue
        val text = link.replace(line, "$1").replace("**", "").replace("`", "")
        if (line.startsWith('|')) {
            val cells = text.trim('|').split('|').map(String::trim)
            if (columns.isEmpty()) columns = cells
            else if (!cells.first().startsWith("---")) {
                lines.add("### " + cells.first())
                cells.drop(1).forEachIndexed { index, value ->
                    lines.add(columns.getOrNull(index + 1).orEmpty() + " · " + value)
                }
            }
        } else {
            columns = emptyList()
            lines.add(text)
        }
    }
    return lines
}

@Composable
internal fun OfflineReader(document: OfflineDocument, close: () -> Unit) {
    val resources = LocalResources.current
    val assets = LocalContext.current.assets
    val zh = resources.configuration.locales[0].language == "zh"
    val path = document.path(zh)
    val version = META.versionName
    val missing = resources.getString(R.string.offline_missing)
    val disclaimer = resources.getString(R.string.offline_disclaimer)
    val credits = resources.getString(R.string.offline_credits)
    val lines by produceState<List<String>?>(null, document, zh) {
        value = withContext(Dispatchers.IO) {
            fun read(name: String) = assets.open(name).bufferedReader().use { it.readText() }
            try {
                val source = read("offline/$path")
                when (document) {
                    OfflineDocument.Changes -> readingLines(releaseNotes(source, version, zh) ?: missing)
                    OfflineDocument.Licenses -> listOf(credits, "## Shizuku API · MIT") +
                        read("licenses/shizuku-api-MIT.txt").lines() +
                        "## Apache License 2.0" +
                        read("licenses/androidx-material-icons-Apache-2.0.txt").lines() +
                        "## SwipeGap · GPL v3" + source.lines()
                    OfflineDocument.Terms -> readingLines(source) + disclaimer
                    OfflineDocument.Privacy -> readingLines(source)
                }
            } catch (_: IOException) {
                listOf(missing)
            }
        }
    }
    val url = when {
        document == OfflineDocument.Changes && lines == listOf(missing) -> RELEASES_PAGE_URL
        META.tagName != null -> "$REPOSITORY_URL/blob/${META.tagName}/$path"
        else -> "$REPOSITORY_URL/blob/main/$path"
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.padding(20.dp)) {
                TextButton(onClick = close) { Text(resources.getString(R.string.i18n_pages_close)) }
                Text(resources.getString(document.title), style = MaterialTheme.typography.titleLarge)
                Text(resources.getString(R.string.offline_version, version), style = MaterialTheme.typography.labelMedium)
                if (lines == null) Text(resources.getString(R.string.offline_loading))
                LazyColumn(Modifier.weight(1f)) {
                    items(lines.orEmpty()) { line ->
                        val heading = line.startsWith("#")
                        Text(
                            line.trimStart('#').trimStart(),
                            modifier = Modifier.padding(vertical = 5.dp).semantics { if (heading) heading() },
                            style = if (heading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                TextButton(onClick = { copyText(url) }) { Text(resources.getString(R.string.offline_copy)) }
                TextButton(onClick = { openUri(url) }) {
                    Text(resources.getString(if (url == RELEASES_PAGE_URL) R.string.i18n_pages_swipegap_releases else R.string.offline_open))
                }
            }
        }
    }
}
