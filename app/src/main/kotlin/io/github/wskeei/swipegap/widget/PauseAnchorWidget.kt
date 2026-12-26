package io.github.wskeei.swipegap.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.store.removePauseAnchorConfig
import io.github.wskeei.swipegap.util.PauseAnchorPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PauseAnchorWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        appScope.launch(Dispatchers.IO) {
            try {
                runCatching {
                    updatePauseAnchorWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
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
                    updatePauseAnchorWidgets(context.applicationContext, appWidgetManager, intArrayOf(appWidgetId))
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach(::removePauseAnchorConfig)
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PauseAnchorWidget::class.java))
            if (ids.isNotEmpty()) {
                updatePauseAnchorWidgets(context.applicationContext, manager, ids)
            }
        }
    }
}

private val pauseAnchorUpdateMutex = Mutex()
private const val ONE_DAY_MS = 24L * 60L * 60L * 1_000L

internal suspend fun updatePauseAnchorWidgets(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
) = pauseAnchorUpdateMutex.withLock {
    if (appWidgetIds.isEmpty()) return@withLock
    val nowElapsed = SystemClock.elapsedRealtime()

    appWidgetIds.forEach { widgetId ->
        val snapshot = WidgetSnapshotRepository.loadPauseAnchor(widgetId = widgetId)
        val palette = WidgetVisualTheme.resolve(
            context = context,
            enableDarkTheme = snapshot.enableDarkTheme,
            enableDynamicColor = snapshot.enableDynamicColor,
            reduceTransparency = snapshot.reduceTransparency,
        )
        val views = RemoteViews(context.packageName, R.layout.widget_pause_anchor)
        WidgetVisualTheme.applyCardChrome(views, R.id.pause_anchor_bg, R.id.pause_anchor_border, palette)

        if (!snapshot.configured || snapshot.evaluation == null) {
            views.setViewVisibility(R.id.pause_anchor_unconfigured, View.VISIBLE)
            views.setViewVisibility(R.id.pause_anchor_content, View.GONE)
            views.setChronometer(R.id.pause_anchor_chronometer, nowElapsed, null, false)
            WidgetVisualTheme.applyTintedDrawable(views, R.id.pause_anchor_empty_icon, palette.accentPrimary)
            views.setTextColor(R.id.pause_anchor_unconfigured_title, palette.textPrimary)
            views.setTextColor(R.id.pause_anchor_unconfigured_hint, palette.textSecondary)
            views.setContentDescription(
                R.id.pause_anchor_root,
                context.getString(R.string.widget_pause_anchor_unconfigured_hint),
            )
            val configIntent = PendingIntent.getActivity(
                context,
                widgetId * 10 + 1,
                Intent(context, PauseAnchorWidgetConfigActivity::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.pause_anchor_root, configIntent)
            appWidgetManager.updateAppWidget(widgetId, views)
            return@forEach
        }

        views.setViewVisibility(R.id.pause_anchor_unconfigured, View.GONE)
        views.setViewVisibility(R.id.pause_anchor_content, View.VISIBLE)

        val eval = snapshot.evaluation
        WidgetVisualTheme.applyTintedDrawable(views, R.id.pause_anchor_icon, palette.accentPrimary)
        views.setTextColor(R.id.pause_anchor_target_name, palette.textPrimary)
        views.setTextColor(R.id.pause_anchor_group_badge, palette.textSecondary)
        views.setTextColor(R.id.pause_anchor_elapsed_prefix, palette.textSecondary)
        views.setTextColor(R.id.pause_anchor_chronometer, palette.textPrimary)
        views.setTextColor(R.id.pause_anchor_elapsed_static, palette.textPrimary)
        views.setTextColor(R.id.pause_anchor_quota_label, palette.textSecondary)

        views.setTextViewText(R.id.pause_anchor_target_name, snapshot.displayLabel)
        val isGroup = snapshot.target?.targetType == BlockTimeRule.TARGET_TYPE_GROUP
        if (isGroup && snapshot.memberAppCount > 0) {
            views.setViewVisibility(R.id.pause_anchor_group_badge, View.VISIBLE)
            views.setTextViewText(
                R.id.pause_anchor_group_badge,
                context.getString(R.string.widget_pause_anchor_group_badge, snapshot.memberAppCount),
            )
        } else {
            views.setViewVisibility(R.id.pause_anchor_group_badge, View.GONE)
        }

        val elapsedMs = eval.elapsedMs
        val elapsedLabelForCd: String
        when {
            elapsedMs == null -> {
                views.setViewVisibility(R.id.pause_anchor_chronometer, View.GONE)
                views.setChronometer(R.id.pause_anchor_chronometer, nowElapsed, null, false)
                views.setViewVisibility(R.id.pause_anchor_elapsed_static, View.VISIBLE)
                val emptyText = context.getString(R.string.widget_pause_anchor_no_activity)
                views.setTextViewText(R.id.pause_anchor_elapsed_static, emptyText)
                elapsedLabelForCd = emptyText
            }

            elapsedMs < ONE_DAY_MS -> {
                views.setViewVisibility(R.id.pause_anchor_elapsed_static, View.GONE)
                views.setViewVisibility(R.id.pause_anchor_chronometer, View.VISIBLE)
                val base = PauseAnchorPolicy.chronometerBase(nowElapsed, elapsedMs)
                views.setChronometerCountDown(R.id.pause_anchor_chronometer, false)
                views.setChronometer(R.id.pause_anchor_chronometer, base, null, true)
                elapsedLabelForCd = WidgetVisualTheme.formatCompactDuration(context, elapsedMs)
            }

            else -> {
                views.setViewVisibility(R.id.pause_anchor_chronometer, View.GONE)
                views.setChronometer(R.id.pause_anchor_chronometer, nowElapsed, null, false)
                views.setViewVisibility(R.id.pause_anchor_elapsed_static, View.VISIBLE)
                val longText = WidgetVisualTheme.formatCompactDuration(context, elapsedMs)
                views.setTextViewText(R.id.pause_anchor_elapsed_static, longText)
                elapsedLabelForCd = longText
            }
        }

        val (cmpBg, cmpFg, cmpText) = when (eval.comparison) {
            PauseAnchorPolicy.IntervalComparison.ABOVE_AVERAGE -> Triple(
                palette.positiveContainer,
                palette.positiveOnContainer,
                context.getString(R.string.widget_pause_anchor_cmp_above),
            )

            PauseAnchorPolicy.IntervalComparison.NEAR_AVERAGE -> Triple(
                palette.accentContainer,
                palette.accentOnContainer,
                context.getString(R.string.widget_pause_anchor_cmp_near),
            )

            PauseAnchorPolicy.IntervalComparison.BELOW_AVERAGE -> Triple(
                palette.warnContainer,
                palette.warnOnContainer,
                context.getString(R.string.widget_pause_anchor_cmp_below),
            )

            PauseAnchorPolicy.IntervalComparison.NO_BASELINE -> Triple(
                palette.pillColor,
                palette.textSecondary,
                context.getString(R.string.widget_pause_anchor_cmp_none),
            )
        }
        WidgetVisualTheme.applyTintedDrawable(views, R.id.pause_anchor_cmp_bg, cmpBg)
        views.setTextColor(R.id.pause_anchor_cmp_text, cmpFg)
        val avgSuffix = eval.sevenDayAverageGapMs?.let { avg ->
            " · " + context.getString(
                R.string.widget_pause_anchor_avg_short,
                WidgetVisualTheme.formatCompactDuration(context, avg),
            )
        }.orEmpty()
        val minWidthDp = appWidgetManager.getAppWidgetOptions(widgetId)
            .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 140)
        views.setTextViewText(
            R.id.pause_anchor_cmp_text,
            if (minWidthDp >= 180) "$cmpText$avgSuffix" else cmpText,
        )

        val quota = eval.quota
        val quotaLabel: String
        if (quota != null) {
            views.setViewVisibility(R.id.pause_anchor_quota_bar, View.VISIBLE)
            val fraction = (quota.remainingFraction ?: if (quota.isExhausted) 0f else 1f).coerceIn(0f, 1f)
            views.setProgressBar(R.id.pause_anchor_quota_bar, 1000, (fraction * 1000f).toInt(), false)
            quotaLabel = when {
                quota.isExhausted -> context.getString(R.string.widget_pause_anchor_quota_exhausted)
                quota.remainingRequests != null && quota.remainingMinutes != null ->
                    context.getString(
                        R.string.widget_pause_anchor_quota_both,
                        quota.remainingRequests,
                        quota.remainingMinutes,
                    )

                quota.remainingRequests != null && quota.maxRequests != null ->
                    context.getString(
                        R.string.widget_pause_anchor_quota_requests,
                        quota.remainingRequests,
                        quota.maxRequests,
                    )

                quota.remainingMinutes != null && quota.maxMinutes != null ->
                    context.getString(
                        R.string.widget_pause_anchor_quota_minutes,
                        quota.remainingMinutes,
                        quota.maxMinutes,
                    )

                else -> context.getString(R.string.widget_pause_anchor_quota_none)
            }
            if (quota.isExhausted) {
                views.setTextColor(R.id.pause_anchor_quota_label, palette.warnColor)
            }
        } else {
            views.setViewVisibility(R.id.pause_anchor_quota_bar, View.GONE)
            quotaLabel = context.getString(R.string.widget_pause_anchor_quota_none)
        }
        views.setTextViewText(R.id.pause_anchor_quota_label, quotaLabel)

        views.setContentDescription(
            R.id.pause_anchor_root,
            context.getString(
                R.string.widget_pause_anchor_cd,
                snapshot.displayLabel,
                elapsedLabelForCd,
                cmpText,
                quotaLabel,
            ),
        )
        val openIntent = PendingIntent.getActivity(
            context,
            widgetId * 10 + 2,
            Intent(context, MainActivity::class.java).apply {
                data = Uri.parse("swipegap://page/analytics?range=today")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.pause_anchor_root, openIntent)

        appWidgetManager.updateAppWidget(widgetId, views)
    }
}
