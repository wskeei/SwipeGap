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
import io.github.wskeei.swipegap.store.removeFocusWidgetConfig
import io.github.wskeei.swipegap.util.PauseAnchorPolicy
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FocusCompanionWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        appScope.launch(Dispatchers.IO) {
            try {
                runCatching {
                    updateFocusCompanionWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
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
                    updateFocusCompanionWidgets(context.applicationContext, appWidgetManager, intArrayOf(appWidgetId))
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach(::removeFocusWidgetConfig)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_START_PRESET -> {
                val ruleId = intent.getLongExtra(EXTRA_RULE_ID, -1L)
                if (ruleId <= 0L) return
                val pending = goAsync()
                appScope.launch(Dispatchers.IO) {
                    try {
                        when (val result = WidgetActionCoordinator.startQuickFocusRule(ruleId)) {
                            is FocusActionResult.Started -> {
                                val dur = WidgetVisualTheme.formatCompactMinutes(
                                    context,
                                    result.durationMinutes.toLong(),
                                )
                                toast(
                                    context.getString(
                                        R.string.widget_focus_toast_started,
                                        result.ruleName.ifBlank { context.getString(R.string.widget_focus_idle_title) },
                                        dur,
                                    ),
                                )
                            }

                            FocusActionResult.BlockedByLock ->
                                toast(context.getString(R.string.widget_focus_toast_locked))

                            FocusActionResult.RuleNotFoundOrInvalid,
                            FocusActionResult.NoPresetAvailable,
                            -> toast(context.getString(R.string.widget_focus_toast_no_preset))

                            else -> Unit
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_STOP_FOCUS -> {
                val pending = goAsync()
                appScope.launch(Dispatchers.IO) {
                    try {
                        when (WidgetActionCoordinator.stopManualFocus(intent.getLongExtra(EXTRA_SESSION_START, -1L).takeIf { it > 0L })) {
                            FocusActionResult.Stopped ->
                                toast(context.getString(R.string.widget_focus_toast_stopped))

                            FocusActionResult.BlockedByLock ->
                                toast(context.getString(R.string.widget_focus_toast_locked))

                            FocusActionResult.ScheduledRuleCannotStop ->
                                toast(context.getString(R.string.widget_focus_toast_scheduled))

                            else -> Unit
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_START_PRESET = "io.github.wskeei.swipegap.widget.ACTION_START_FOCUS_PRESET"
        const val ACTION_STOP_FOCUS = "io.github.wskeei.swipegap.widget.ACTION_STOP_FOCUS"
        const val EXTRA_SESSION_START = "io.github.wskeei.swipegap.widget.EXTRA_SESSION_START"
        const val EXTRA_RULE_ID = "io.github.wskeei.swipegap.widget.EXTRA_RULE_ID"

        suspend fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, FocusCompanionWidget::class.java))
            if (ids.isNotEmpty()) {
                updateFocusCompanionWidgets(context.applicationContext, manager, ids)
            }
        }
    }
}

private val focusCompanionUpdateMutex = Mutex()

private data class PresetSlotIds(
    val containerId: Int,
    val bgId: Int,
    val nameId: Int,
    val durationId: Int,
)

private val PRESET_SLOTS = listOf(
    PresetSlotIds(
        R.id.focus_preset_slot_0,
        R.id.focus_preset_bg_0,
        R.id.focus_preset_name_0,
        R.id.focus_preset_dur_0,
    ),
    PresetSlotIds(
        R.id.focus_preset_slot_1,
        R.id.focus_preset_bg_1,
        R.id.focus_preset_name_1,
        R.id.focus_preset_dur_1,
    ),
    PresetSlotIds(
        R.id.focus_preset_slot_2,
        R.id.focus_preset_bg_2,
        R.id.focus_preset_name_2,
        R.id.focus_preset_dur_2,
    ),
)

internal suspend fun updateFocusCompanionWidgets(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
) = focusCompanionUpdateMutex.withLock {
    if (appWidgetIds.isEmpty()) return@withLock
    val nowElapsed = SystemClock.elapsedRealtime()

    appWidgetIds.forEach { widgetId ->
        val snapshot = WidgetSnapshotRepository.loadFocusCompanion(widgetId = widgetId)
        val palette = WidgetVisualTheme.resolve(
            context = context,
            enableDarkTheme = snapshot.enableDarkTheme,
            enableDynamicColor = snapshot.enableDynamicColor,
            reduceTransparency = snapshot.reduceTransparency,
        )
        val views = RemoteViews(context.packageName, R.layout.widget_focus_companion)
        WidgetVisualTheme.applyCardChrome(views, R.id.focus_companion_bg, R.id.focus_companion_border, palette)

        val openFocusIntent = PendingIntent.getActivity(
            context,
            widgetId * 100 + 1,
            Intent(context, MainActivity::class.java).apply {
                data = Uri.parse("swipegap://page/focus")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.focus_companion_root, openFocusIntent)

        val active = snapshot.active
        if (active != null) {
            views.setViewVisibility(R.id.focus_idle_container, View.GONE)
            views.setViewVisibility(R.id.focus_active_container, View.VISIBLE)

            WidgetVisualTheme.applyTintedDrawable(views, R.id.focus_active_dot, palette.accentPrimary)
            views.setTextColor(R.id.focus_active_tag, palette.accentPrimary)
            views.setTextColor(R.id.focus_active_name, palette.textPrimary)
            views.setTextColor(R.id.focus_active_chronometer, palette.textPrimary)
            views.setTextViewText(R.id.focus_active_name, active.label)

            val base = PauseAnchorPolicy.countdownChronometerBase(nowElapsed, active.remainingMs)
            views.setChronometerCountDown(R.id.focus_active_chronometer, true)
            views.setChronometer(R.id.focus_active_chronometer, base, null, active.remainingMs > 0L)

            if (active.isLocked) {
                views.setViewVisibility(R.id.focus_locked_badge, View.VISIBLE)
                views.setViewVisibility(R.id.focus_stop_btn, View.GONE)
                WidgetVisualTheme.applyTintedDrawable(views, R.id.focus_locked_badge_bg, palette.warnContainer)
                WidgetVisualTheme.applyTintedDrawable(views, R.id.focus_locked_icon, palette.warnOnContainer)
                views.setTextColor(R.id.focus_locked_text, palette.warnOnContainer)
            } else if (active.isManual) {
                views.setViewVisibility(R.id.focus_locked_badge, View.GONE)
                views.setViewVisibility(R.id.focus_stop_btn, View.VISIBLE)
                WidgetVisualTheme.applyTintedDrawable(views, R.id.focus_stop_btn_bg, palette.pillColor)
                views.setTextColor(R.id.focus_stop_btn_text, palette.textPrimary)
                val stopIntent = PendingIntent.getBroadcast(
                    context,
                    widgetId * 100 + 2,
                    Intent(context, FocusCompanionWidget::class.java).apply {
                        action = FocusCompanionWidget.ACTION_STOP_FOCUS
                        data = Uri.parse("swipegap://widget/stop/${active.manualStartedAt}")
                        active.manualStartedAt?.let { putExtra(FocusCompanionWidget.EXTRA_SESSION_START, it) }
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.focus_stop_btn, stopIntent)
            } else {
                views.setViewVisibility(R.id.focus_locked_badge, View.GONE)
                views.setViewVisibility(R.id.focus_stop_btn, View.GONE)
            }

            val remainingLabel = WidgetVisualTheme.formatCompactDuration(context, active.remainingMs)
            val lockedSuffix = if (active.isLocked) context.getString(R.string.widget_focus_cd_locked_suffix) else ""
            views.setContentDescription(
                R.id.focus_companion_root,
                context.getString(R.string.widget_focus_cd_active, active.label, remainingLabel, lockedSuffix),
            )
        } else {
            views.setViewVisibility(R.id.focus_active_container, View.GONE)
            views.setViewVisibility(R.id.focus_idle_container, View.VISIBLE)
            views.setChronometer(R.id.focus_active_chronometer, nowElapsed, null, false)

            WidgetVisualTheme.applyTintedDrawable(views, R.id.focus_idle_icon, palette.accentPrimary)
            views.setTextColor(R.id.focus_idle_title, palette.textSecondary)
            views.setOnClickPendingIntent(R.id.focus_idle_header, openFocusIntent)

            val minHeightDp = appWidgetManager.getAppWidgetOptions(widgetId)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
            val maxVisible = if (minHeightDp < 120) 2 else 3
            val visiblePresets = snapshot.presets.take(maxVisible)

            if (visiblePresets.isEmpty()) {
                PRESET_SLOTS.forEach { slot -> views.setViewVisibility(slot.containerId, View.GONE) }
                views.setViewVisibility(R.id.focus_empty_container, View.VISIBLE)
                views.setTextColor(R.id.focus_empty_hint, palette.textSecondary)
                views.setTextColor(R.id.focus_empty_cta, palette.accentPrimary)
                views.setContentDescription(
                    R.id.focus_companion_root,
                    context.getString(R.string.widget_focus_empty_hint),
                )
            } else {
                views.setViewVisibility(R.id.focus_empty_container, View.GONE)
                PRESET_SLOTS.forEachIndexed { index, slot ->
                    val item = visiblePresets.getOrNull(index)
                    if (item == null) {
                        views.setViewVisibility(slot.containerId, View.GONE)
                    } else {
                        views.setViewVisibility(slot.containerId, View.VISIBLE)
                        WidgetVisualTheme.applyTintedDrawable(views, slot.bgId, palette.pillColor)
                        val durText = WidgetVisualTheme.formatCompactMinutes(context, item.durationMinutes.toLong())
                        val title = item.name.ifBlank { context.getString(R.string.widget_focus_idle_title) }
                        views.setTextViewText(slot.nameId, title)
                        views.setTextViewText(slot.durationId, durText)
                        views.setTextColor(slot.nameId, palette.textPrimary)
                        views.setTextColor(slot.durationId, palette.accentPrimary)
                        views.setContentDescription(slot.containerId, "$title $durText")

                        val startIntent = PendingIntent.getBroadcast(
                            context,
                            widgetId * 100 + 10 + index,
                            Intent(context, FocusCompanionWidget::class.java).apply {
                                action = FocusCompanionWidget.ACTION_START_PRESET
                                data = Uri.parse("swipegap://widget/start/${item.ruleId}")
                                putExtra(FocusCompanionWidget.EXTRA_RULE_ID, item.ruleId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                        views.setOnClickPendingIntent(slot.containerId, startIntent)
                    }
                }
                views.setContentDescription(
                    R.id.focus_companion_root,
                    context.getString(R.string.widget_focus_idle_title),
                )
            }
        }

        appWidgetManager.updateAppWidget(widgetId, views)
    }
}
