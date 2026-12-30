package io.github.wskeei.swipegap.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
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

@OptIn(ExperimentalLayoutApi::class)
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
    val openLabelRes = if (url == RELEASES_PAGE_URL) R.string.i18n_pages_swipegap_releases else R.string.offline_open
    val a11y = LocalLiquidGlassAccessibility.current
    val headerBg = MaterialTheme.colorScheme.background.copy(
        alpha = if (a11y.reduceTransparency) 1f else 0.92f,
    )

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        LiquidGlassScaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 1f))
                .navigationBarsPadding(),
            contentWindowInsets = WindowInsets(0),
            topBar = {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = headerBg,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding(),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = Modifier
                                    .liquidGlassContentWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = resources.getString(document.title),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.semantics { heading() },
                                    )
                                    SettingsStatusPill(
                                        text = resources.getString(R.string.offline_version, version),
                                        tone = SettingsTone.Teal,
                                        tabularNumbers = true,
                                    )
                                }
                                LiquidGlassActionCluster {
                                    PerfIconButton(
                                        imageVector = PerfIcon.ContentCopy,
                                        contentDescription = resources.getString(R.string.offline_copy),
                                        onClick = { copyText(url) },
                                    )
                                    PerfIconButton(
                                        imageVector = PerfIcon.OpenInNew,
                                        contentDescription = resources.getString(openLabelRes),
                                        onClick = { openUri(url) },
                                    )
                                    PerfIconButton(
                                        imageVector = PerfIcon.Close,
                                        contentDescription = resources.getString(R.string.i18n_pages_close),
                                        onClick = close,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        )
                    }
                }
            },
        ) { contentPadding ->
            if (lines == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = resources.getString(R.string.offline_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                val docLines = lines.orEmpty()
                val isLicenseDoc = document == OfflineDocument.Licenses
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = contentPadding.calculateTopPadding() + 14.dp,
                        bottom = contentPadding.calculateBottomPadding() + 32.dp,
                    ),
                ) {
                    itemsIndexed(docLines) { index, rawLine ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            OfflineDocumentLine(
                                rawLine = rawLine,
                                isFirst = index == 0,
                                isLicenseDoc = isLicenseDoc,
                                modifier = Modifier
                                    .liquidGlassContentWidth()
                                    .padding(horizontal = 20.dp),
                            )
                        }
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            LiquidGlassGroupedCard(
                                modifier = Modifier
                                    .liquidGlassContentWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LiquidGlassTonalButton(
                                        onClick = { copyText(url) },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    ) {
                                        PerfIcon(
                                            imageVector = PerfIcon.ContentCopy,
                                            modifier = Modifier.size(16.dp),
                                            contentDescription = null,
                                        )
                                        Text(resources.getString(R.string.offline_copy))
                                    }
                                    LiquidGlassTonalButton(
                                        onClick = { openUri(url) },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    ) {
                                        PerfIcon(
                                            imageVector = PerfIcon.OpenInNew,
                                            modifier = Modifier.size(16.dp),
                                            contentDescription = null,
                                        )
                                        Text(resources.getString(openLabelRes))
                                    }
                                    LiquidGlassButton(
                                        onClick = close,
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    ) {
                                        Text(resources.getString(R.string.i18n_pages_close))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineDocumentLine(
    rawLine: String,
    isFirst: Boolean,
    isLicenseDoc: Boolean,
    modifier: Modifier = Modifier,
) {
    val trimmed = rawLine.trim()
    if (trimmed.isEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        return
    }
    when {
        trimmed.startsWith("### ") -> {
            Text(
                text = trimmed.removePrefix("### ").trimStart(),
                modifier = modifier
                    .padding(top = if (isFirst) 4.dp else 14.dp, bottom = 4.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        trimmed.startsWith("## ") -> {
            Column(modifier = modifier) {
                if (!isFirst) {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 14.dp, bottom = 12.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                }
                Text(
                    text = trimmed.removePrefix("## ").trimStart(),
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        trimmed.startsWith("#") -> {
            Text(
                text = trimmed.trimStart('#').trimStart(),
                modifier = modifier
                    .padding(top = if (isFirst) 2.dp else 16.dp, bottom = 8.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
            val itemText = trimmed.drop(2).trimStart()
            Row(
                modifier = modifier.padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 9.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
                Text(
                    text = itemText,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        isLicenseDoc -> {
            Text(
                text = rawLine,
                modifier = modifier.padding(vertical = 1.dp),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 20.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        else -> {
            Text(
                text = trimmed,
                modifier = modifier.padding(vertical = 5.dp),
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
