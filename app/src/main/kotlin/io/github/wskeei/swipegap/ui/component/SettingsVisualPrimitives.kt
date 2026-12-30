package io.github.wskeei.swipegap.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding

/**
 * Semantic accent tones for Liquid Glass grouped-row badges, status pills, and inset callouts.
 * Every dark-mode foreground tint is calibrated for >= 4.5:1 contrast on OLED dark cards.
 */
enum class SettingsTone {
    Blue,
    Indigo,
    Green,
    Teal,
    Orange,
    Red,
    Neutral,
}

@Immutable
data class SettingsToneColors(
    val container: Color,
    val content: Color,
    val border: Color,
    val dot: Color,
)

@Composable
fun rememberSettingsToneColors(tone: SettingsTone): SettingsToneColors {
    val dark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val palette = LocalLiquidGlassPalette.current
    return when (tone) {
        SettingsTone.Blue -> SettingsToneColors(
            container = if (dark) Color(0xFF102A45) else LiquidGlassColors.LightBlueContainer,
            content = if (dark) Color(0xFF8CC5FF) else LiquidGlassColors.LightOnBlueContainer,
            border = if (dark) Color(0xFF285586) else Color(0xFFBBD9FF),
            dot = if (dark) LiquidGlassColors.DarkBlue else LiquidGlassColors.LightBlue,
        )

        SettingsTone.Indigo -> SettingsToneColors(
            container = if (dark) Color(0xFF23224A) else LiquidGlassColors.LightIndigoContainer,
            content = if (dark) Color(0xFFC4C3FF) else LiquidGlassColors.LightOnIndigoContainer,
            border = if (dark) Color(0xFF424085) else Color(0xFFD2D0FA),
            dot = if (dark) Color(0xFF8E8CFF) else LiquidGlassColors.LightIndigo,
        )

        SettingsTone.Green -> SettingsToneColors(
            container = if (dark) Color(0xFF12331E) else LiquidGlassColors.LightGreenContainer,
            content = if (dark) Color(0xFF8CE8A3) else LiquidGlassColors.LightOnGreenContainer,
            border = if (dark) Color(0xFF25633B) else Color(0xFFB8EBC7),
            dot = if (dark) LiquidGlassColors.DarkGreen else LiquidGlassColors.LightGreen,
        )

        SettingsTone.Teal -> SettingsToneColors(
            container = if (dark) Color(0xFF0E323A) else Color(0xFFE2F6F9),
            content = if (dark) Color(0xFF7BE4F5) else Color(0xFF0A6170),
            border = if (dark) Color(0xFF1E5D6B) else Color(0xFFB7E7EE),
            dot = if (dark) LiquidGlassColors.DarkTeal else LiquidGlassColors.LightTeal,
        )

        SettingsTone.Orange -> SettingsToneColors(
            container = if (dark) Color(0xFF38250D) else Color(0xFFFFF3E0),
            content = if (dark) Color(0xFFFFCC80) else Color(0xFF9A4600),
            border = if (dark) Color(0xFF6B4717) else Color(0xFFFFD8A3),
            dot = if (dark) LiquidGlassColors.DarkOrange else LiquidGlassColors.LightOrange,
        )

        SettingsTone.Red -> SettingsToneColors(
            container = if (dark) Color(0xFF3D1412) else LiquidGlassColors.LightRedContainer,
            content = if (dark) Color(0xFFFFB4AE) else LiquidGlassColors.LightOnRedContainer,
            border = if (dark) Color(0xFF752925) else Color(0xFFFFC5C0),
            dot = if (dark) LiquidGlassColors.DarkRed else LiquidGlassColors.LightRed,
        )

        SettingsTone.Neutral -> SettingsToneColors(
            container = scheme.surfaceContainerHigh,
            content = scheme.onSurfaceVariant,
            border = palette.cardHairlineBorder,
            dot = scheme.onSurfaceVariant,
        )
    }
}

/**
 * 36.dp rounded squircle tonal icon badge aligned with Apple Liquid Glass Settings rows.
 * Decorative by default (`contentDescription = null`) so TalkBack announces the row text cleanly.
 */
@Composable
fun SettingsIconBadge(
    imageVector: ImageVector,
    tone: SettingsTone,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 19.dp,
) {
    val colors = rememberSettingsToneColors(tone)
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(colors.container)
            .border(width = 0.5.dp, color = colors.border.copy(alpha = 0.55f), shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        PerfIcon(
            imageVector = imageVector,
            modifier = Modifier.size(iconSize),
            tint = colors.content,
            contentDescription = null,
        )
    }
}

/**
 * Compact high-contrast status capsule with optional indicator dot or leading icon.
 * Supports tabular numerals (`tnum`) for versions, ports, and counts.
 */
@Composable
fun SettingsStatusPill(
    text: String,
    tone: SettingsTone,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
    leadingIcon: ImageVector? = null,
    tabularNumbers: Boolean = false,
) {
    val colors = rememberSettingsToneColors(tone)
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.container,
        border = BorderStroke(0.5.dp, colors.border.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leadingIcon != null) {
                PerfIcon(
                    imageVector = leadingIcon,
                    modifier = Modifier.size(13.dp),
                    tint = colors.content,
                    contentDescription = null,
                )
            } else if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.dot),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.let { base ->
                    if (tabularNumbers) base.copy(fontFeatureSettings = "tnum") else base
                },
                fontWeight = FontWeight.SemiBold,
                color = colors.content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Section header with TalkBack heading semantics and optional trailing action slot.
 */
@Composable
fun SettingsSectionHeaderRow(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = itemHorizontalPadding + 4.dp,
                end = itemHorizontalPadding + 4.dp,
                top = 16.dp,
                bottom = 6.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = trailing,
            )
        }
    }
}

/**
 * Restrained inset callout banner for privacy notes, runtime highlights, or safety reminders.
 */
@Composable
fun SettingsCalloutBanner(
    text: String,
    tone: SettingsTone,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val colors = rememberSettingsToneColors(tone)
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.container)
            .border(width = 0.75.dp, color = colors.border.copy(alpha = 0.75f), shape = shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PerfIcon(
            imageVector = icon,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(17.dp),
            tint = colors.content,
            contentDescription = null,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.content,
            modifier = Modifier.weight(1f),
        )
    }
}
