package io.github.wskeei.swipegap.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.util.WidgetRhythmPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalTime

class DailyRhythmWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        appScope.launch(Dispatchers.IO) {
            try {
                runCatching {
                    updateDailyRhythmWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pending = goAsync()
        appScope.launch(Dispatchers.IO) {
            try {
                runCatching {
                    updateDailyRhythmWidgets(context.applicationContext, appWidgetManager, intArrayOf(appWidgetId))
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DailyRhythmWidget::class.java))
            if (ids.isNotEmpty()) {
                updateDailyRhythmWidgets(context.applicationContext, manager, ids)
            }
        }
    }
}

private val dailyRhythmUpdateMutex = Mutex()

private suspend fun updateDailyRhythmWidgets(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
) = dailyRhythmUpdateMutex.withLock {
    if (appWidgetIds.isEmpty()) return@withLock
    val snapshot = WidgetSnapshotRepository.loadDailyRhythm()
    val palette = WidgetVisualTheme.resolve(
        context = context,
        enableDarkTheme = snapshot.enableDarkTheme,
        enableDynamicColor = snapshot.enableDynamicColor,
        reduceTransparency = snapshot.reduceTransparency,
    )
    val metrics = snapshot.metrics
    val currentHour = LocalTime.now().hour
    val barBitmap = WidgetVisualTheme.renderRhythmBarBitmap(
        slots = metrics.slots,
        palette = palette,
        currentHour = currentHour,
    )

    val (metricLabel, metricValue) = when (metrics.highlightKind) {
        WidgetRhythmPolicy.RhythmHighlightKind.SAVED_TIME ->
            context.getString(R.string.widget_rhythm_metric_saved_label) to
                WidgetVisualTheme.formatCompactDuration(context, metrics.savedDurationMs)

        WidgetRhythmPolicy.RhythmHighlightKind.USAGE_RATIO ->
            context.getString(R.string.widget_rhythm_metric_ratio_label) to
                (metrics.formattedUsageRatio ?: "--")

        WidgetRhythmPolicy.RhythmHighlightKind.VOLUNTARY_WINS ->
            context.getString(R.string.widget_rhythm_metric_wins_label) to
                context.getString(R.string.widget_rhythm_wins_value, metrics.voluntaryWins)

        WidgetRhythmPolicy.RhythmHighlightKind.FOCUS_TIME ->
            context.getString(R.string.widget_rhythm_metric_focus_label) to
                WidgetVisualTheme.formatCompactMinutes(context, metrics.focusMinutes.toLong())

        WidgetRhythmPolicy.RhythmHighlightKind.QUIET_DAY ->
            context.getString(R.string.widget_rhythm_metric_quiet_label) to
                context.getString(R.string.widget_rhythm_metric_quiet_value)
    }

    val focusText = WidgetVisualTheme.formatCompactMinutes(context, metrics.focusMinutes.toLong())
    val usageText = WidgetVisualTheme.formatCompactMinutes(context, metrics.usageMinutes.toLong())
    val subSummary = when {
        metrics.formattedUsageRatio != null && metrics.highlightKind != WidgetRhythmPolicy.RhythmHighlightKind.USAGE_RATIO ->
            context.getString(R.string.widget_rhythm_sub_ratio, metrics.formattedUsageRatio, focusText)

        metrics.voluntaryWins > 0 || metrics.interruptionCount > 0 ->
            context.getString(R.string.widget_rhythm_sub_wins, metrics.voluntaryWins, metrics.interruptionCount)

        else ->
            context.getString(R.string.widget_rhythm_sub_summary, focusText, usageText)
    }

    val barCd = context.getString(
        R.string.widget_rhythm_bar_cd,
        metrics.focusMinutes,
        metrics.usageMinutes,
        metrics.interruptionCount,
        metrics.voluntaryWins,
    )

    val warnText = when (snapshot.runtime.issue) {
        WidgetRuntimeIssue.NONE -> null
        WidgetRuntimeIssue.APP_OPS_RESTRICTED -> context.getString(R.string.widget_status_repair_restricted)
        WidgetRuntimeIssue.SHIZUKU_DISCONNECTED -> context.getString(R.string.widget_status_repair_shizuku)
        WidgetRuntimeIssue.OVERLAY_PERMISSION_MISSING -> context.getString(R.string.widget_status_repair_overlay)
        WidgetRuntimeIssue.SERVICE_STOPPED -> context.getString(R.string.widget_status_repair_a11y)
        WidgetRuntimeIssue.MATCH_PAUSED -> context.getString(R.string.widget_status_paused)
    }

    try {
        appWidgetIds.forEach { widgetId ->
            val minWidthDp = appWidgetManager.getAppWidgetOptions(widgetId)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val isCompact = minWidthDp < 185

            val views = RemoteViews(context.packageName, R.layout.widget_daily_rhythm)
            WidgetVisualTheme.applyCardChrome(views, R.id.daily_rhythm_bg, R.id.daily_rhythm_border, palette)

            views.setTextColor(R.id.daily_rhythm_title, palette.textSecondary)
            views.setTextColor(R.id.daily_rhythm_metric_label, palette.textSecondary)
            views.setTextColor(R.id.daily_rhythm_metric_value, palette.textPrimary)
            views.setTextColor(R.id.daily_rhythm_sub_summary, palette.textSecondary)
            views.setTextColor(R.id.daily_rhythm_axis_0, palette.textSecondary)
            views.setTextColor(R.id.daily_rhythm_axis_12, palette.textSecondary)
            views.setTextColor(R.id.daily_rhythm_axis_24, palette.textSecondary)

            views.setTextViewText(R.id.daily_rhythm_metric_label, metricLabel)
            views.setTextViewText(R.id.daily_rhythm_metric_value, metricValue)
            views.setTextViewText(R.id.daily_rhythm_sub_summary, subSummary)
            views.setViewVisibility(R.id.daily_rhythm_sub_summary, if (isCompact) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.daily_rhythm_axis_row, if (isCompact) View.GONE else View.VISIBLE)

            views.setImageViewBitmap(R.id.daily_rhythm_bar_image, barBitmap)
            views.setContentDescription(R.id.daily_rhythm_bar_image, barCd)

            if (snapshot.runtime.health == WidgetRuntimeHealth.HEALTHY || warnText == null) {
                views.setViewVisibility(R.id.daily_rhythm_status_ok_group, View.VISIBLE)
                views.setViewVisibility(R.id.daily_rhythm_status_warn_pill, View.GONE)
                WidgetVisualTheme.applyTintedDrawable(views, R.id.daily_rhythm_status_dot, palette.positiveColor)
                views.setTextColor(R.id.daily_rhythm_status_ok_text, palette.textSecondary)
                views.setViewVisibility(
                    R.id.daily_rhythm_status_ok_text,
                    if (isCompact) View.GONE else View.VISIBLE,
                )
            } else {
                views.setViewVisibility(R.id.daily_rhythm_status_ok_group, View.GONE)
                views.setViewVisibility(R.id.daily_rhythm_status_warn_pill, View.VISIBLE)
                WidgetVisualTheme.applyTintedDrawable(views, R.id.daily_rhythm_status_warn_bg, palette.warnContainer)
                views.setTextColor(R.id.daily_rhythm_status_warn_text, palette.warnOnContainer)
                views.setTextViewText(R.id.daily_rhythm_status_warn_text, warnText)
                views.setContentDescription(R.id.daily_rhythm_status_warn_pill, warnText)
                views.setOnClickPendingIntent(
                    R.id.daily_rhythm_status_warn_pill,
                    deepLinkPendingIntent(context, widgetId * 10 + 1, snapshot.runtime.repairRouteUri),
                )
            }

            val rootCd = "$metricLabel $metricValue. $barCd"
            views.setContentDescription(R.id.daily_rhythm_root, rootCd)
            val analyticsIntent = deepLinkPendingIntent(
                context,
                widgetId * 10 + 2,
                "swipegap://page/analytics?range=today",
            )
            views.setOnClickPendingIntent(R.id.daily_rhythm_root, analyticsIntent)
            views.setOnClickPendingIntent(R.id.daily_rhythm_body, analyticsIntent)

            appWidgetManager.updateAppWidget(widgetId, views)
        }
    } finally {
        barBitmap.recycle()
    }
}

private fun deepLinkPendingIntent(context: Context, requestCode: Int, uri: String): PendingIntent =
    PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java).apply {
            data = Uri.parse(uri)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
