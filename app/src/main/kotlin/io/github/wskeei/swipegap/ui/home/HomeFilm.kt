package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.appInfoMapFlow
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal class FilmBadge(val name: String, val icon: @Composable (Modifier) -> Unit)

internal val LocalFilmBadges = staticCompositionLocalOf { emptyMap<String, FilmBadge>() }

private enum class FilmSheet { Records, Details }

@Composable
internal fun HomeFilm(
    page: FilmPage?,
    changeDay: (Int) -> Unit,
    retry: () -> Unit,
    openToday: () -> Unit,
) {
    if (page == null) {
        Text(stringResource(R.string.film_loading), Modifier.padding(itemHorizontalPadding))
        return
    }
    val week = page.week
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    var days by remember(week) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            IconButton(onClick = { changeDay(week.offset + 1) }, enabled = week.offset < FilmWeek.LAST_DAY) {
                PerfIcon(PerfIcon.KeyboardArrowRight, Modifier.rotate(180f), contentDescription = stringResource(R.string.film_previous))
            }
            TextButton(onClick = { days = true }, modifier = Modifier.weight(1f, fill = false)) {
                val date = dateFormat.format(week.date)
                Text(if (week.offset == 0) stringResource(R.string.film_today, date) else date)
            }
            IconButton(onClick = { changeDay(week.offset - 1) }, enabled = week.offset > 0) {
                PerfIcon(PerfIcon.KeyboardArrowRight, contentDescription = stringResource(R.string.film_next))
            }
        }
        WithFilmSample(page) { displayed ->
            when (displayed) {
                is FilmPage.Loading -> Text(stringResource(R.string.film_loading))
                is FilmPage.Error -> {
                    Text(stringResource(R.string.film_error), textAlign = TextAlign.Center)
                    TextButton(onClick = retry) { Text(stringResource(R.string.home_overview_briefing_retry)) }
                }
                is FilmPage.Ready -> if (displayed.strip.rows.isEmpty()) {
                    UnexposedFilm()
                    Text(
                        stringResource(R.string.film_empty),
                        Modifier.padding(horizontal = itemHorizontalPadding, vertical = 16.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    key(week) { FilmPlayer(displayed) }
                }
            }
        }
        TextButton(onClick = openToday) {
            Text(stringResource(R.string.home_overview_briefing_open_today_analytics))
            PerfIcon(PerfIcon.KeyboardArrowRight, contentDescription = null)
        }
    }
    if (days) {
        LiquidGlassModalBottomSheet(onDismissRequest = { days = false }) {
            LazyColumn {
                items(FilmWeek.LAST_DAY + 1) { offset ->
                    TextButton(
                        modifier = Modifier.fillMaxWidth().semantics { selected = week.offset == offset },
                        onClick = { days = false; changeDay(offset) },
                    ) {
                        Text(dateFormat.format(week.today.date.minusDays(offset.toLong())))
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmPlayer(page: FilmPage.Ready) {
    val strip = page.strip
    val rows = strip.rows
    val reduced = LocalLiquidGlassAccessibility.current.reduceMotion
    // Stay on a historical frame when new events arrive. Follow the live end only when parked there.
    var pinned by remember { mutableStateOf<FilmRecord?>(null) }
    val scope = rememberCoroutineScope()
    val transport = remember(strip, reduced) {
        val index = pinned?.let(rows::indexOf)?.takeIf { it >= 0 } ?: rows.lastIndex
        FilmTransport(strip, index, scope, reduced)
    }
    DisposableEffect(transport) { onDispose { transport.stop() } }
    LaunchedEffect(transport) {
        snapshotFlow { transport.selected }.collect { pinned = if (it == rows.lastIndex) null else rows[it] }
    }
    val current = transport.selected
    var sheet by remember(strip) { mutableStateOf<FilmSheet?>(null) }
    val clock = remember(page.week) { DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withZone(page.week.today.zoneId) }
    fun time(i: Int) = clock.format(Instant.ofEpochMilli(rows[i].atMillis))
    val apps = if (LocalInspectionMode.current) emptyMap() else appInfoMapFlow.collectAsState().value
    val unknown = stringResource(R.string.film_unknown)
    val web = stringResource(R.string.film_web)
    val badges = LocalFilmBadges.current
    fun name(i: Int): String {
        val id = rows[i].appId
        return if (id.isEmpty()) web else badges[id]?.name ?: apps[id]?.name ?: unknown
    }
    val label = eventLabel(rows[current])
    val description = "${name(current)} · $label"
    val cs = MaterialTheme.colorScheme
    val inset = Modifier.padding(horizontal = itemHorizontalPadding)
    @Composable
    fun RecordRow(i: Int, select: () -> Unit) {
        Row(
            modifier = inset.fillMaxWidth().heightIn(min = 62.dp)
                .clip(LiquidGlassShapes.SmallControl).clickable(onClick = select)
                .semantics { selected = current == i }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilmIcon(rows[i], Modifier.size(38.dp))
            Column(Modifier.weight(1f)) {
                Text(name(i), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(eventLabel(rows[i]), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Text(
                if (current == i) "•  ${time(i)}" else time(i),
                color = if (current == i) cs.primary else cs.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.clearAndSetSemantics {}) {
            val density = LocalDensity.current
            val font = MaterialTheme.typography.displayLarge.copy(
                fontSize = with(density) { 66.dp.toSp() },
                lineHeight = with(density) { 76.dp.toSp() },
                fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold,
            )
            time(current).forEach { digit ->
                if (reduced) {
                    Text(digit.toString(), style = font)
                } else {
                    AnimatedContent(
                        targetState = digit,
                        transitionSpec = {
                            slideInVertically(tween(165)) { it } togetherWith slideOutVertically(tween(165)) { -it }
                        },
                        label = "filmDigit",
                    ) { Text(it.toString(), style = font) }
                }
            }
        }
        Text(description, inset, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        FilmReel(transport, "${time(current)} · $description") {
            transport.seek(transport.selected)
            sheet = FilmSheet.Details
        }
        Row(inset.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (rows.size == 1) R.string.film_tap else R.string.film_drag),
                Modifier.weight(1f), color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = { transport.seek(rows.lastIndex) }, enabled = current != rows.lastIndex) {
                Text(stringResource(R.string.film_latest))
            }
        }
        Row(inset.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.film_records), Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            )
            TextButton(onClick = { sheet = FilmSheet.Records }) {
                Text(stringResource(R.string.film_all, rows.size))
                PerfIcon(PerfIcon.KeyboardArrowRight, contentDescription = null)
            }
        }
        val newest = maxOf(current, minOf(2, rows.lastIndex))
        for (i in newest downTo maxOf(newest - 2, 0)) {
            RecordRow(i) { if (current == i) sheet = FilmSheet.Details else transport.seek(i) }
            if (i > newest - 2 && i > 0) HorizontalDivider(inset, color = cs.outlineVariant.copy(alpha = .38f))
        }
    }
    if (sheet != null) {
        LiquidGlassModalBottomSheet(onDismissRequest = { sheet = null }) {
            if (sheet == FilmSheet.Records) {
                LazyColumn {
                    items(rows.size) { offset ->
                        val i = rows.lastIndex - offset
                        RecordRow(i) { sheet = null; transport.seek(i) }
                    }
                }
            } else {
                Column(inset.padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${time(current)} · ${name(current)}", style = MaterialTheme.typography.titleLarge)
                    Text(label)
                    if (current > 0) {
                        val seconds = (rows[current].atMillis - rows[current - 1].atMillis) / 1000
                        Text(stringResource(R.string.film_gap, seconds / 60, seconds % 60))
                    } else {
                        Text(stringResource(R.string.film_first))
                    }
                    Text(stringResource(R.string.film_hint), color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun eventLabel(record: FilmRecord): String = when (record.kind) {
    FilmRecord.GRANTED -> stringResource(R.string.film_grant, record.minutes)
    SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED -> stringResource(R.string.film_cancel)
    SelfControlAttempt.KIND_APP_BLOCKER -> stringResource(R.string.film_app)
    SelfControlAttempt.KIND_FOCUS_INTERCEPT -> stringResource(R.string.film_focus)
    SelfControlAttempt.KIND_URL_INTERCEPT -> stringResource(R.string.film_url)
    else -> stringResource(R.string.film_selector)
}
