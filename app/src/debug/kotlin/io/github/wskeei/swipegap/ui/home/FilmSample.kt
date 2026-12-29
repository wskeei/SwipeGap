package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.ui.component.PerfIcon
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Clock

// Session-only. No writes to Room, app caches or settings.
private val sampleEnabled = MutableStateFlow(true)

private val samples = listOf(
    FilmSticker("漫游视频", "Orbit", 0xFFFF799D, 0xFFE8316B, PerfIcon.SubscriptionsFilled),
    FilmSticker("青叶阅读", "Leaf", 0xFF45DAB1, 0xFF008E6B, PerfIcon.Eco),
    FilmSticker("脉冲音乐", "Pulse", 0xFF464760, 0xFF0B0B13, PerfIcon.Equalizer),
    FilmSticker("拾光相册", "Prism", 0xFFFFB543, 0xFFFB532C, PerfIcon.Image),
    FilmSticker("星际社区", "Comet", 0xFF8895FF, 0xFF4A37E5, PerfIcon.RocketLaunch),
    FilmSticker("蓝点搜索", "Blue Dot", 0xFF51C9FF, 0xFF0961ED, PerfIcon.Search),
)

private data class FilmSticker(
    val zh: String,
    val en: String,
    val from: Long,
    val to: Long,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

internal fun sampleFilm(week: FilmWeek, clock: Clock): FilmPage.Ready {
    val duration = (minOf(week.end - 1, clock.millis()) - week.start).coerceAtLeast(0L)
    val start = minOf(duration / 2, 7 * 3_600_000L)
    val weights = listOf(0, 5, 9, 17, 18, 26, 35, 38, 54, 55, 59, 69, 74, 86, 88, 91, 98, 100)
    val kinds = listOf(
        FilmRecord.GRANTED, SelfControlAttempt.KIND_APP_BLOCKER,
        SelfControlAttempt.KIND_SELECTOR_INTERCEPT, SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
        SelfControlAttempt.KIND_FOCUS_INTERCEPT, FilmRecord.GRANTED,
        SelfControlAttempt.KIND_URL_INTERCEPT, SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
    )
    val rows = weights.take(weights.size - week.offset).mapIndexed { i, weight ->
        val kind = kinds[(i + week.offset + 2) % kinds.size]
        val index = (i * 5 + i / 4 + week.offset + 1) % samples.size
        FilmRecord(
            id = "sample_$i",
            atMillis = week.start + start + (duration - start) * weight / 100,
            appId = if (kind == SelfControlAttempt.KIND_URL_INTERCEPT) "" else "sample:$index",
            kind = kind,
            minutes = if (kind == FilmRecord.GRANTED) 5 + i % 4 * 5 else 0,
        )
    }
    return FilmPage.Ready(week, FilmStrip(rows))
}

@Composable
internal fun WithFilmSample(page: FilmPage, content: @Composable (FilmPage) -> Unit) {
    if (page !is FilmPage.Ready || page.strip.rows.isNotEmpty()) {
        content(page)
        return
    }
    val enabled by sampleEnabled.collectAsState()
    val zh = LocalConfiguration.current.locales[0].language == "zh"
    TextButton(
        onClick = { sampleEnabled.value = !enabled },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
    ) {
        Text(
            text = if (enabled) {
                if (zh) "模拟数据 · 关闭演示" else "Sample data · Hide demo"
            } else {
                if (zh) "查看模拟数据" else "Show sample data"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (!enabled) {
        content(page)
        return
    }
    val sample = remember(page.week) { sampleFilm(page.week, Clock.systemUTC()) }
    val stickers = remember(zh) {
        samples.mapIndexed { index, sticker ->
            "sample:$index" to FilmBadge(if (zh) sticker.zh else sticker.en) { modifier ->
                Box(
                    modifier.background(
                        Brush.linearGradient(listOf(Color(sticker.from), Color(sticker.to))),
                        RoundedCornerShape(24),
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(sticker.icon, Modifier.fillMaxSize(.63f), tint = Color.White, contentDescription = null)
                }
            }
        }.toMap()
    }
    CompositionLocalProvider(LocalFilmBadges provides stickers) { content(sample) }
}

internal const val PREVIEW_FILM_BEFORE_SETUP = true
