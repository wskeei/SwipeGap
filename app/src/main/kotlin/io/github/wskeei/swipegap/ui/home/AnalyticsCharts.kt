package io.github.wskeei.swipegap.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme

/**
 * Unified 4-color semantic palette for SwipeGap analytics, aligned with HomeFilm:
 * Midnight Indigo = Sleep, Calm Green/Teal = Focus & Voluntary Restraint,
 * Warm Amber = Managed Usage / Requests, Restrained Coral-Red = Rule Interceptions.
 */
internal data class AnalyticsPalette(
    val intercept: Color,
    val request: Color,
    val resist: Color,
    val ratio: Color,
    val warning: Color,
    val gridLine: Color,
    val sliceColors: Map<HomeDashboardPolicy.SliceAccent, Color>,
    val sleep: Color = Color(0xFF4F62B5),
    val focus: Color = Color(0xFF0D9488),
)

@Composable
internal fun rememberAnalyticsPalette(): AnalyticsPalette {
    val isDark = LocalDarkTheme.current
    val cs = MaterialTheme.colorScheme
    return remember(isDark, cs) {
        val indigo = if (isDark) Color(0xFF8C9EFF) else Color(0xFF4F62B5)
        val green = if (isDark) Color(0xFF4CD98B) else Color(0xFF1F9D55)
        val teal = if (isDark) Color(0xFF38D4B2) else Color(0xFF0D9488)
        val amber = if (isDark) Color(0xFFF0BC62) else Color(0xFFC27A14)
        val coral = if (isDark) Color(0xFFFF7256) else Color(0xFFD94A2B)
        val blue = if (isDark) Color(0xFF5FA8FF) else Color(0xFF2B6CB0)
        val neutral = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)

        AnalyticsPalette(
            intercept = coral,
            request = amber,
            resist = green,
            ratio = teal,
            warning = amber,
            gridLine = cs.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.55f),
            sliceColors = mapOf(
                HomeDashboardPolicy.SliceAccent.Primary to amber,
                HomeDashboardPolicy.SliceAccent.Violet to indigo,
                HomeDashboardPolicy.SliceAccent.Secondary to green,
                HomeDashboardPolicy.SliceAccent.Tertiary to coral,
                HomeDashboardPolicy.SliceAccent.Amber to blue,
                HomeDashboardPolicy.SliceAccent.Neutral to neutral,
            ),
            sleep = indigo,
            focus = teal,
        )
    }
}
