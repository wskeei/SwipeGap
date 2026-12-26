package io.github.wskeei.swipegap.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.WidgetRhythmPolicy
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Unified visual palette & rendering helpers shared across all SwipeGap desktop widgets.
 * Supports Light/Dark mode, Android 12+ Material You dynamic color, and the in-app
 * Reduce Transparency accessibility setting (high-contrast opaque surfaces).
 */
internal data class WidgetPalette(
    val isDark: Boolean,
    val reduceTransparency: Boolean,
    val surfaceColor: Int,
    val borderColor: Int,
    val pillColor: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val accentPrimary: Int,
    val accentContainer: Int,
    val accentOnContainer: Int,
    val positiveColor: Int,
    val positiveContainer: Int,
    val positiveOnContainer: Int,
    val warnColor: Int,
    val warnContainer: Int,
    val warnOnContainer: Int,
    val rhythmFocusColor: Int,
    val rhythmUsageColor: Int,
    val rhythmInterceptColor: Int,
    val rhythmProtectedColor: Int,
    val rhythmEmptyColor: Int,
)

internal object WidgetVisualTheme {
    fun resolve(
        context: Context,
        enableDarkTheme: Boolean?,
        enableDynamicColor: Boolean,
        reduceTransparency: Boolean,
    ): WidgetPalette {
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = enableDarkTheme ?: systemDark
        val useDynamic = enableDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        val accentPrimary = if (useDynamic) {
            ContextCompat.getColor(
                context,
                if (isDark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600,
            )
        } else {
            if (isDark) 0xFF50E4BC.toInt() else 0xFF007D67.toInt()
        }

        val accentContainer = if (useDynamic) {
            ContextCompat.getColor(
                context,
                if (isDark) android.R.color.system_accent1_800 else android.R.color.system_accent1_100,
            )
        } else {
            if (isDark) 0xFF14352E.toInt() else 0xFFE2F7F1.toInt()
        }

        val accentOnContainer = if (useDynamic) {
            ContextCompat.getColor(
                context,
                if (isDark) android.R.color.system_accent1_100 else android.R.color.system_accent1_900,
            )
        } else {
            if (isDark) 0xFFA4F5DF.toInt() else 0xFF0B3438.toInt()
        }

        val baseSurfaceRgb = if (useDynamic) {
            ContextCompat.getColor(
                context,
                if (isDark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_10,
            )
        } else {
            if (isDark) 0xFF181A1C.toInt() else 0xFFFAFDFC.toInt()
        }

        val surfaceAlpha = if (reduceTransparency) 255 else if (isDark) 232 else 238
        val surfaceColor = withAlpha(baseSurfaceRgb, surfaceAlpha)

        val pillBase = if (useDynamic) {
            ContextCompat.getColor(
                context,
                if (isDark) android.R.color.system_neutral1_800 else android.R.color.system_neutral2_50,
            )
        } else {
            if (isDark) 0xFF262A2E.toInt() else 0xFFEEF3F2.toInt()
        }
        val pillColor = withAlpha(pillBase, if (reduceTransparency) 255 else 242)

        val borderColor = if (isDark) {
            if (reduceTransparency) 0xFF5A6066.toInt() else 0x4DFFFFFF
        } else {
            if (reduceTransparency) 0xFF8C949C.toInt() else 0x260B3438
        }

        val textPrimary = if (isDark) 0xFFF5F7F7.toInt() else 0xFF121C1D.toInt()
        val textSecondary = if (isDark) {
            if (reduceTransparency) 0xFFC5CDD1.toInt() else 0xFFA6B0B5.toInt()
        } else {
            if (reduceTransparency) 0xFF3E4A4D.toInt() else 0xFF546366.toInt()
        }

        val positiveColor = if (isDark) 0xFF34D399.toInt() else 0xFF168A5B.toInt()
        val positiveContainer = if (isDark) 0xFF123326.toInt() else 0xFFE3F7EE.toInt()
        val positiveOnContainer = if (isDark) 0xFF9DF0CD.toInt() else 0xFF0E5338.toInt()

        val warnColor = if (isDark) 0xFFFF9F0A.toInt() else 0xFFD96B00.toInt()
        val warnContainer = if (isDark) 0xFF3D2508.toInt() else 0xFFFFEFE0.toInt()
        val warnOnContainer = if (isDark) 0xFFFFD089.toInt() else 0xFF8A3E00.toInt()

        return WidgetPalette(
            isDark = isDark,
            reduceTransparency = reduceTransparency,
            surfaceColor = surfaceColor,
            borderColor = borderColor,
            pillColor = pillColor,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            accentPrimary = accentPrimary,
            accentContainer = accentContainer,
            accentOnContainer = accentOnContainer,
            positiveColor = positiveColor,
            positiveContainer = positiveContainer,
            positiveOnContainer = positiveOnContainer,
            warnColor = warnColor,
            warnContainer = warnContainer,
            warnOnContainer = warnOnContainer,
            rhythmFocusColor = accentPrimary,
            rhythmUsageColor = if (isDark) 0xFF60A5FA.toInt() else 0xFF2563EB.toInt(),
            rhythmInterceptColor = if (isDark) 0xFFFF8A65.toInt() else 0xFFE05A2B.toInt(),
            rhythmProtectedColor = positiveColor,
            rhythmEmptyColor = if (isDark) 0x33FFFFFF else 0x1F0B3438,
        )
    }

    fun applyTintedDrawable(views: RemoteViews, imageViewId: Int, color: Int) {
        views.setInt(imageViewId, "setColorFilter", color or 0xFF000000.toInt())
        views.setInt(imageViewId, "setImageAlpha", Color.alpha(color))
    }

    fun applyCardChrome(
        views: RemoteViews,
        bgLayerId: Int,
        borderLayerId: Int,
        palette: WidgetPalette,
    ) {
        applyTintedDrawable(views, bgLayerId, palette.surfaceColor)
        applyTintedDrawable(views, borderLayerId, palette.borderColor)
    }

    fun formatCompactDuration(context: Context, durationMs: Long): String {
        val safeMs = durationMs.coerceAtLeast(0L)
        val totalMinutes = safeMs / 60_000L
        if (totalMinutes <= 0L) return context.getString(R.string.widget_dur_lt_m)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> context.getString(R.string.widget_dur_hm, hours, minutes)
            hours > 0L -> context.getString(R.string.widget_dur_h, hours)
            else -> context.getString(R.string.widget_dur_m, minutes)
        }
    }

    fun formatCompactMinutes(context: Context, minutes: Long): String =
        formatCompactDuration(context, minutes.coerceAtLeast(0L) * 60_000L)

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val clamped = Math.floorMod(minuteOfDay, 1440)
        return LocalTime.of(clamped / 60, clamped % 60).format(HH_MM_FORMATTER)
    }

    /**
     * Renders a crisp, compact 24-hour minimalist rhythm strip bitmap for DailyRhythmWidget.
     * Kept small (~480x56 px) so RemoteViews Binder transactions stay tiny.
     */
    fun renderRhythmBarBitmap(
        slots: List<WidgetRhythmPolicy.RhythmBarSlot>,
        palette: WidgetPalette,
        currentHour: Int,
        widthPx: Int = 480,
        heightPx: Int = 56,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val count = 24
        val gap = 5f
        val barWidth = (widthPx - gap * (count - 1)) / count.toFloat()
        val maxBarHeight = heightPx - 12f
        val minBarHeight = 7f
        val bottomY = heightPx - 6f
        val rect = RectF()
        val radius = (barWidth * 0.45f).coerceAtLeast(3f)

        val slotByHour = slots.associateBy { it.hour }
        for (hour in 0 until count) {
            val slot = slotByHour[hour]
            val kind = slot?.kind ?: WidgetRhythmPolicy.RhythmBarKind.EMPTY
            val intensity = (slot?.intensity ?: 0f).coerceIn(0f, 1f)
            val left = hour * (barWidth + gap)
            val right = left + barWidth

            val barHeight = if (kind == WidgetRhythmPolicy.RhythmBarKind.EMPTY) {
                minBarHeight
            } else {
                minBarHeight + (maxBarHeight - minBarHeight) * (0.28f + 0.72f * intensity)
            }
            paint.color = when (kind) {
                WidgetRhythmPolicy.RhythmBarKind.EMPTY -> palette.rhythmEmptyColor
                WidgetRhythmPolicy.RhythmBarKind.FOCUS -> palette.rhythmFocusColor
                WidgetRhythmPolicy.RhythmBarKind.USAGE -> palette.rhythmUsageColor
                WidgetRhythmPolicy.RhythmBarKind.INTERCEPT -> palette.rhythmInterceptColor
                WidgetRhythmPolicy.RhythmBarKind.PROTECTED_MIX -> palette.rhythmProtectedColor
            }
            rect.set(left, bottomY - barHeight, right, bottomY)
            canvas.drawRoundRect(rect, radius, radius, paint)

            if (hour == currentHour) {
                paint.color = palette.textPrimary
                canvas.drawCircle((left + right) / 2f, heightPx - 2.5f, 2.2f, paint)
            }
        }
        return bitmap
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    private val HH_MM_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
}
