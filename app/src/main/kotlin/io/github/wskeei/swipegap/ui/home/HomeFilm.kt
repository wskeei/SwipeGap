package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.localizedName
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.ruleSummaryFlow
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
    openAnalytics: (FilmWeek) -> Unit,
) {
    if (page == null) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            UnexposedFilm()
            Text(
                stringResource(R.string.film_loading),
                Modifier.padding(horizontal = itemHorizontalPadding, vertical = 14.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val week = page.week
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    var days by remember(week) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Restrained date switcher anchored cleanly above the hero.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = itemHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            IconButton(
                onClick = {
                    LiquidGlassHaptics.selectionChip(view)
                    changeDay(week.offset + 1)
                },
                enabled = week.offset < FilmWeek.LAST_DAY,
            ) {
                PerfIcon(
                    PerfIcon.KeyboardArrowRight,
                    Modifier.rotate(180f),
                    contentDescription = stringResource(R.string.film_previous),
                )
            }
            val date = dateFormat.format(week.date)
            Surface(
                shape = CircleShape,
                color = cs.surfaceContainerLow,
                border = liquidGlassContentBorder(),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        LiquidGlassHaptics.softTap(view)
                        days = true
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (week.offset == 0) stringResource(R.string.film_today, date) else date,
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    PerfIcon(
                        PerfIcon.UnfoldMore,
                        modifier = Modifier.size(15.dp),
                        tint = cs.onSurfaceVariant,
                        contentDescription = null,
                    )
                }
            }
            IconButton(
                onClick = {
                    LiquidGlassHaptics.selectionChip(view)
                    changeDay(week.offset - 1)
                },
                enabled = week.offset > 0,
            ) {
                PerfIcon(
                    PerfIcon.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.film_next),
                )
            }
        }

        WithFilmSample(page) { displayed ->
            when (displayed) {
                is FilmPage.Loading -> {
                    Spacer(Modifier.height(10.dp))
                    UnexposedFilm()
                    Text(
                        stringResource(R.string.film_loading),
                        Modifier.padding(horizontal = itemHorizontalPadding, vertical = 14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }

                is FilmPage.Error -> {
                    Spacer(Modifier.height(10.dp))
                    UnexposedFilm()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = itemHorizontalPadding, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            stringResource(R.string.film_error),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = retry,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.home_overview_briefing_retry))
                        }
                    }
                }

                is FilmPage.Ready -> if (displayed.strip.rows.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    UnexposedFilm()
                    Text(
                        stringResource(R.string.film_empty),
                        Modifier.padding(horizontal = itemHorizontalPadding, vertical = 18.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                } else {
                    key(week) { FilmPlayer(displayed) }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        val openAnalyticsLabel = if (week.offset == 0) {
            stringResource(R.string.home_overview_briefing_open_today_analytics)
        } else {
            stringResource(R.string.film_open_day_analytics)
        }
        TextButton(
            onClick = { openAnalytics(week) },
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                openAnalyticsLabel,
                style = MaterialTheme.typography.labelLarge,
            )
            PerfIcon(PerfIcon.KeyboardArrowRight, Modifier.size(18.dp), contentDescription = null)
        }
    }

    if (days) {
        LiquidGlassModalBottomSheet(onDismissRequest = { days = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = itemHorizontalPadding)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.film_days_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .semantics { heading() },
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(FilmWeek.LAST_DAY + 1, key = { it }, contentType = { "day" }) { offset ->
                        val isCurrent = week.offset == offset
                        val label = dateFormat.format(week.today.date.minusDays(offset.toLong()))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clip(LiquidGlassShapes.SmallControl)
                                .background(
                                    if (isCurrent) cs.primaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                                )
                                .clickable(role = Role.Button) {
                                    LiquidGlassHaptics.selectionChip(view)
                                    days = false
                                    changeDay(offset)
                                }
                                .semantics { selected = isCurrent }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (offset == 0) stringResource(R.string.film_today, label) else label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCurrent) cs.primary else cs.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                PerfIcon(
                                    PerfIcon.Check,
                                    modifier = Modifier.size(18.dp),
                                    tint = cs.primary,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private class RollTracker(var lastIndex: Int, var direction: Int = 1)

@Composable
private fun FilmPlayer(
    page: FilmPage.Ready,
) {
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val strip = page.strip
    val rows = strip.rows
    val view = LocalView.current
    val isDark = LocalDarkTheme.current
    val reduced = LocalLiquidGlassAccessibility.current.reduceMotion

    // Stay on a historical frame when new events arrive. Follow the live end only when parked there.
    var pinned by remember { mutableStateOf<FilmFrameKey?>(null) }
    var sheet by remember { mutableStateOf<FilmSheet?>(null) }
    var detailsKey by remember { mutableStateOf<FilmFrameKey?>(null) }
    val scope = rememberCoroutineScope()
    val transport = remember(strip, reduced) {
        val anchor = if (sheet == FilmSheet.Details) detailsKey else pinned
        FilmTransport(strip, strip.initialIndex(anchor), scope, reduced)
    }
    DisposableEffect(transport) { onDispose { transport.stop() } }
    LaunchedEffect(transport) {
        snapshotFlow { transport.selected to sheet }.collect { (index, activeSheet) ->
            pinned = if (index == rows.lastIndex && activeSheet != FilmSheet.Details) null else rows[index].frameKey
        }
    }
    // The selected event may disappear because of retention; never silently show another detail.
    LaunchedEffect(strip, sheet, detailsKey) {
        if (sheet == FilmSheet.Details && strip.indexOf(detailsKey) < 0) {
            sheet = null
            detailsKey = null
        }
    }

    fun showDetails(index: Int) {
        transport.snapTo(index)
        detailsKey = rows[index].frameKey
        pinned = detailsKey
        sheet = FilmSheet.Details
    }

    fun dismissSheet() {
        sheet = null
        detailsKey = null
        pinned = if (transport.selected == rows.lastIndex) null else rows[transport.selected].frameKey
    }

    val current = transport.selected
    val tracker = remember(strip) { RollTracker(current) }
    if (tracker.lastIndex != current) {
        tracker.direction = FilmPhysics.rollDirection(tracker.lastIndex, current)
        tracker.lastIndex = current
    }
    val rollDirection = tracker.direction

    val clock = remember(page.week) {
        DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withZone(page.week.today.zoneId)
    }
    fun time(i: Int) = clock.format(Instant.ofEpochMilli(rows[i].atMillis))

    val apps = if (LocalInspectionMode.current) emptyMap() else appInfoMapFlow.collectAsState().value
    val ruleSummary = if (LocalInspectionMode.current) null else ruleSummaryFlow.collectAsState().value
    val unknown = stringResource(R.string.film_unknown)
    val nap = stringResource(R.string.nap_label)
    val wake = stringResource(R.string.analytics_timeline_wake_up)
    val bed = stringResource(R.string.analytics_timeline_bedtime)
    val web = stringResource(R.string.film_web)
    val ruleTarget = stringResource(R.string.film_rule_target)
    val badges = LocalFilmBadges.current
    val appNames = remember(apps) { apps.mapValues { it.value.name } }
    val badgeNames = remember(badges) { badges.mapValues { it.value.name } }
    val ruleGroupNames = remember(ruleSummary, locale) {
        if (ruleSummary == null) {
            emptyMap()
        } else {
            buildMap {
                ruleSummary.globalGroups.forEach { group ->
                    put(Triple(group.subscription.id, "", group.group.key), group.localizedName)
                }
                ruleSummary.appIdToAllGroups.forEach { (appId, groups) ->
                    groups.forEach { group ->
                        put(Triple(group.subscription.id, appId, group.group.key), group.localizedName)
                    }
                }
            }
        }
    }
    val resolvedRows = remember(rows, appNames, badgeNames, ruleGroupNames, web, unknown, ruleTarget, wake, bed, nap) {
        rows.map { record ->
            FilmRecordPresentation.resolve(
                record = record,
                appNames = appNames,
                badgeNames = badgeNames,
                ruleGroupNames = ruleGroupNames,
                napTitle = nap,
                wakeTitle = wake,
                bedTitle = bed,
                webTitle = web,
                unknownTitle = unknown,
                ruleFallbackTitle = ruleTarget,
            )
        }
    }

    val currentRecord = rows[current]
    val currentResolved = resolvedRows[current]
    val label = eventLabel(currentResolved.description, currentRecord, clock)
    val currentToneColor = filmRecordToneColor(currentRecord.kind, isDark)
    val frameIndexText = stringResource(R.string.film_frame_index, current + 1, rows.size)
    val description = "${currentResolved.title} · $label"
    val cs = MaterialTheme.colorScheme
    val inset = Modifier.padding(horizontal = itemHorizontalPadding)
    val daySummary = remember(rows) { FilmDaySummary.from(rows) }

    @Composable
    fun RecordRow(i: Int, highlightActive: Boolean, select: () -> Unit) {
        val isActive = current == i
        val resolved = resolvedRows[i]
        val rowBg by animateColorAsState(
            targetValue = if (highlightActive && isActive) {
                cs.primary.copy(alpha = if (isDark) 0.14f else 0.08f)
            } else {
                Color.Transparent
            },
            animationSpec = LiquidGlassMotion.colorTween(reduced, durationMillis = 150),
            label = "filmRowBg",
        )
        val toneDot = filmRecordToneColor(rows[i].kind, isDark)
        Row(
            modifier = inset
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clip(LiquidGlassShapes.SmallControl)
                .background(rowBg)
                .clickable(onClick = select)
                .semantics { selected = isActive }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFFFFFDF9))
                    .padding(2.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .border(0.5.dp, Color(0x16000000), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                FilmIcon(resolved, Modifier.size(36.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    resolved.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(toneDot),
                    )
                    Text(
                        eventLabel(resolved.description, rows[i], clock),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = if (isActive) "•  ${time(i)}" else time(i),
                color = if (isActive) cs.primary else cs.onSurfaceVariant,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            )
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(10.dp))

        // Synchronized mechanical odometer clock.
        Row(
            modifier = Modifier.clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val density = LocalDensity.current
            val font = MaterialTheme.typography.displayLarge.copy(
                fontSize = with(density) { 62.dp.toSp() },
                lineHeight = with(density) { 68.dp.toSp() },
                letterSpacing = (-1.5).sp,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold,
            )
            time(current).forEach { ch ->
                if (ch == ':') {
                    Text(
                        text = ":",
                        style = font,
                        color = cs.onSurface.copy(alpha = 0.42f),
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                } else if (reduced) {
                    Text(ch.toString(), style = font, color = cs.onSurface)
                } else {
                    AnimatedContent(
                        targetState = ch,
                        modifier = Modifier.clipToBounds(),
                        transitionSpec = {
                            val dir = rollDirection
                            (slideInVertically(LiquidGlassMotion.wheelSpring(reduced)) { it * dir } +
                                fadeIn(LiquidGlassMotion.colorTween(reduced, 130))) togetherWith
                                (slideOutVertically(LiquidGlassMotion.wheelSpring(reduced)) { -it * dir } +
                                    fadeOut(LiquidGlassMotion.colorTween(reduced, 110)))
                        },
                        label = "filmDigit",
                    ) { digit ->
                        Text(digit.toString(), style = font, color = cs.onSurface)
                    }
                }
            }
        }

        // Active frame caption: app name + event kind tone indicator. Tapping opens details.
        val captionInteraction = remember { MutableInteractionSource() }
        val captionPressed by captionInteraction.collectIsPressedAsState()
        val captionScale by animateFloatAsState(
            targetValue = if (captionPressed && !reduced) 0.978f else 1f,
            animationSpec = LiquidGlassMotion.pressSpring(reduced),
            label = "filmCaptionPress",
        )
        Row(
            modifier = inset
                .padding(top = 4.dp, bottom = 6.dp)
                .heightIn(min = 48.dp)
                .graphicsLayer {
                    scaleX = captionScale
                    scaleY = captionScale
                }
                .clip(RoundedCornerShape(20.dp))
                .background(currentToneColor.copy(alpha = if (isDark) 0.10f else 0.06f))
                .border(
                    width = 0.6.dp,
                    color = currentToneColor.copy(alpha = if (isDark) 0.24f else 0.16f),
                    shape = RoundedCornerShape(20.dp),
                )
                .clickable(
                    interactionSource = captionInteraction,
                    indication = null,
                    role = Role.Button,
                ) {
                    LiquidGlassHaptics.softTap(view)
                    showDetails(transport.selected)
                }
                .padding(horizontal = 13.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(currentToneColor),
            )
            Text(
                text = currentResolved.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp),
            )
            Text(
                text = "·",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant.copy(alpha = 0.6f),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // The 35mm interactive time filmstrip (sole visual hero).
        FilmReel(transport, resolvedRows, "${time(current)} · $description · $frameIndexText") {
            showDetails(transport.selected)
        }

        // Quiet mechanical guidance & quick jump to latest exposure.
        Row(
            modifier = inset.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val hint = stringResource(if (rows.size == 1) R.string.film_tap else R.string.film_drag)
            Text(
                text = "$frameIndexText  ·  $hint",
                modifier = Modifier.weight(1f),
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(
                onClick = {
                    LiquidGlassHaptics.softTap(view)
                    transport.seek(rows.lastIndex)
                },
                enabled = current != rows.lastIndex,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.film_latest))
            }
        }

        Spacer(Modifier.height(6.dp))

        // Quiet secondary list synced with the active exposure.
        Row(inset.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.film_records),
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(
                onClick = {
                    LiquidGlassHaptics.softTap(view)
                    sheet = FilmSheet.Records
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.film_all, rows.size))
                PerfIcon(PerfIcon.KeyboardArrowRight, Modifier.size(18.dp), contentDescription = null)
            }
        }

        val newest = maxOf(current, minOf(2, rows.lastIndex))
        val oldest = maxOf(newest - 2, 0)
        for (i in newest downTo oldest) {
            RecordRow(i, highlightActive = true) {
                if (current == i) {
                    LiquidGlassHaptics.softTap(view)
                    showDetails(i)
                } else {
                    transport.seek(i)
                }
            }
            val next = i - 1
            if (next >= oldest && current != i && current != next) {
                HorizontalDivider(
                    modifier = inset.padding(horizontal = 10.dp),
                    color = cs.outlineVariant.copy(alpha = 0.34f),
                )
            }
        }
    }

    if (sheet != null) {
        LiquidGlassModalBottomSheet(onDismissRequest = { dismissSheet() }) {
            if (sheet == FilmSheet.Records) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                ) {
                    Column(
                        modifier = inset.padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "${dateFormat.format(page.week.date)} · ${stringResource(R.string.film_records)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = if (daySummary.granted + daySummary.cancelled + daySummary.blocked == 0) {
                                stringResource(R.string.film_all, daySummary.total)
                            } else stringResource(
                                R.string.film_summary_counts,
                                daySummary.granted,
                                daySummary.cancelled,
                                daySummary.blocked,
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                        items(
                            count = rows.size,
                            key = { rows[rows.lastIndex - it].frameKey.toString() },
                            contentType = { "film_record" },
                        ) { offset ->
                            val i = rows.lastIndex - offset
                            RecordRow(i, highlightActive = true) {
                                transport.snapTo(i)
                                dismissSheet()
                            }
                            if (offset < rows.lastIndex) {
                                HorizontalDivider(
                                    modifier = inset.padding(horizontal = 10.dp),
                                    color = cs.outlineVariant.copy(alpha = 0.28f),
                                )
                            }
                        }
                    }
                }
            } else if (strip.indexOf(detailsKey) == current) {
                val toneColor = filmRecordToneColor(rows[current].kind, isDark)
                Column(
                    modifier = inset
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFFFFDF9))
                                .padding(2.5.dp)
                                .clip(RoundedCornerShape(11.5.dp))
                                .border(0.5.dp, Color(0x16000000), RoundedCornerShape(11.5.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            FilmIcon(currentResolved, Modifier.size(45.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = currentResolved.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${dateFormat.format(page.week.date)} · $frameIndexText",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = cs.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = time(current),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(toneColor.copy(alpha = if (isDark) 0.16f else 0.10f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(toneColor),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = toneColor,
                        )
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (current > 0) {
                                val gap = FilmGap.between(rows[current - 1].atMillis, rows[current].atMillis)
                                if (gap.hours > 0) {
                                    stringResource(R.string.film_gap_hours, gap.hours, gap.minutes)
                                } else {
                                    stringResource(R.string.film_gap, gap.minutes, gap.seconds)
                                }
                            } else {
                                stringResource(R.string.film_first)
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.film_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }

                    if (rows.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(
                                onClick = { showDetails(current - 1) },
                                enabled = current > 0,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                PerfIcon(
                                    PerfIcon.KeyboardArrowRight,
                                    Modifier.size(18.dp).rotate(180f),
                                    contentDescription = null,
                                )
                                Text(stringResource(R.string.film_detail_prev))
                            }
                            TextButton(
                                onClick = { showDetails(current + 1) },
                                enabled = current < rows.lastIndex,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.film_detail_next))
                                PerfIcon(
                                    PerfIcon.KeyboardArrowRight,
                                    Modifier.size(18.dp),
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun eventLabel(
    description: FilmEventDescription,
    record: FilmRecord,
    clock: DateTimeFormatter,
): String {
    val base = eventName(description, record, clock)
    return buildList {
        add(if (record.count > 1) "$base ×${record.count}" else base)
        if (record.kind == FilmRecord.GRANTED && record.durationMs > 0L) {
            add(stringResource(R.string.analytics_timeline_summary_usage, formatCompactDuration(record.durationMs)))
        }
        if (record.active) add(stringResource(R.string.analytics_timeline_active_now))
        if (record.savedDurationMs > 0L) {
            if (record.kind == FilmRecord.GRANTED) add(stringResource(R.string.analytics_timeline_early_exit_tag))
            add(stringResource(R.string.analytics_timeline_saved_short, formatCompactDuration(record.savedDurationMs)))
        }
    }.joinToString(" · ")
}

@Composable
private fun eventName(
    description: FilmEventDescription,
    record: FilmRecord,
    clock: DateTimeFormatter,
): String = when (description) {
    FilmEventDescription.Sleep -> if (record.kind == FilmRecord.NAP) {
        if (record.durationMs > 0L) {
            val startText = clock.format(Instant.ofEpochMilli(record.atMillis))
            val endText = clock.format(Instant.ofEpochMilli(record.atMillis + record.durationMs))
            stringResource(
                R.string.nap_film_span,
                startText,
                endText,
                sleepCompactDurationLabel(record.durationMs / 60_000L),
            )
        } else {
            stringResource(R.string.nap_label)
        }
    } else if (record.durationMs > 0L) {
        stringResource(R.string.analytics_timeline_sleep_duration, formatCompactDuration(record.durationMs))
    } else {
        stringResource(R.string.viz2_river_kind_sleep)
    }
    FilmEventDescription.Focus -> if (record.entryOnly) {
        stringResource(R.string.analytics_focus_entry_only)
    } else stringResource(R.string.analytics_timeline_summary_focus, formatCompactDuration(record.durationMs))
    FilmEventDescription.ManagedUse -> stringResource(R.string.analytics_timeline_summary_usage, formatCompactDuration(record.durationMs))
    FilmEventDescription.EarlyExit -> stringResource(R.string.analytics_timeline_early_exit_tag)
    is FilmEventDescription.RuleCancelled -> "${description.ruleName} · ${stringResource(R.string.film_cancel)}"
    is FilmEventDescription.Granted -> stringResource(R.string.film_grant, description.minutes)
    is FilmEventDescription.RuleGranted -> stringResource(R.string.film_rule_grant, description.ruleName, description.minutes)
    FilmEventDescription.Cancelled -> stringResource(R.string.film_cancel)
    FilmEventDescription.AppBlocked -> stringResource(R.string.film_app)
    FilmEventDescription.FocusBlocked -> stringResource(R.string.film_focus)
    FilmEventDescription.UrlBlocked -> stringResource(R.string.film_url)
    is FilmEventDescription.RuleBlocked -> stringResource(R.string.film_rule_blocked, description.ruleName)
    FilmEventDescription.SelectorBlocked -> stringResource(R.string.film_selector)
}
