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
import io.github.wskeei.swipegap.util.SleepGuardWidgetPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class SleepGuardWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        appScope.launch(Dispatchers.IO) {
            try {
                runCatching {
                    updateSleepGuardWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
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
                    updateSleepGuardWidgets(context.applicationContext, appWidgetManager, intArrayOf(appWidgetId))
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, SleepGuardWidget::class.java))
            if (ids.isNotEmpty()) {
                updateSleepGuardWidgets(context.applicationContext, manager, ids)
            }
        }
    }
}

private val sleepGuardUpdateMutex = Mutex()
private val SLEEP_HH_MM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private suspend fun updateSleepGuardWidgets(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
) = sleepGuardUpdateMutex.withLock {
    if (appWidgetIds.isEmpty()) return@withLock
    val snapshot = WidgetSnapshotRepository.loadSleepGuard()
    val eval = snapshot.evaluation
    val palette = WidgetVisualTheme.resolve(
        context = context,
        enableDarkTheme = snapshot.enableDarkTheme,
        enableDynamicColor = snapshot.enableDynamicColor,
        reduceTransparency = snapshot.reduceTransparency,
    )
    val autoExitLabel = eval.activeEndEpochMs?.let {
        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(SLEEP_HH_MM)
    } ?: WidgetVisualTheme.formatMinuteOfDay(eval.autoExitMinuteOfDay)

    val nightTextPrimary = 0xFFF4F6FF.toInt()
    val nightTextSecondary = if (snapshot.reduceTransparency) 0xFFD0D8F5.toInt() else 0xFFB8C4EC.toInt()
    val nightAccent = 0xFFA5B4FC.toInt()
    val nightBtnBg = 0xFF6366F1.toInt()

    appWidgetIds.forEach { widgetId ->
        val views = RemoteViews(context.packageName, R.layout.widget_sleep_guard)

        val openSleepPage = PendingIntent.getActivity(
            context,
            widgetId * 10 + 1,
            Intent(context, MainActivity::class.java).apply {
                data = Uri.parse("swipegap://page/sleep")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openSleepConfirm = PendingIntent.getActivity(
            context,
            widgetId * 10 + 2,
            Intent(context, MainActivity::class.java).apply {
                data = Uri.parse("swipegap://page/sleep?confirm=1")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        when (eval.mode) {
            SleepGuardWidgetPolicy.SleepGuardVisualMode.SLEEPING -> {
                views.setViewVisibility(R.id.sleep_guard_bg, View.GONE)
                views.setViewVisibility(R.id.sleep_guard_border, View.GONE)
                views.setViewVisibility(R.id.sleep_guard_night_bg, View.VISIBLE)
                views.setImageViewResource(
                    R.id.sleep_guard_night_bg,
                    if (snapshot.reduceTransparency) R.drawable.widget_card_bg_night_sky_opaque
                    else R.drawable.widget_card_bg_night_sky,
                )
                WidgetVisualTheme.applyTintedDrawable(views, R.id.sleep_guard_icon, nightAccent)
                views.setTextColor(R.id.sleep_guard_title, nightAccent)
                views.setTextColor(R.id.sleep_guard_primary, nightTextPrimary)
                views.setTextColor(R.id.sleep_guard_secondary, nightTextSecondary)

                views.setTextViewText(R.id.sleep_guard_title, context.getString(R.string.widget_sleep_active_title))
                views.setTextViewText(
                    R.id.sleep_guard_primary,
                    context.getString(R.string.widget_sleep_until_label, autoExitLabel),
                )
                views.setTextViewText(R.id.sleep_guard_secondary, context.getString(R.string.widget_sleep_locked_note))
                // Sleep Mode is strictly one-way; never show an exit control while sleeping.
                views.setViewVisibility(R.id.sleep_guard_enter_btn, View.GONE)
                views.setContentDescription(
                    R.id.sleep_guard_root,
                    context.getString(R.string.widget_sleep_cd_sleeping, autoExitLabel),
                )
                views.setOnClickPendingIntent(R.id.sleep_guard_root, openSleepPage)
            }

            SleepGuardWidgetPolicy.SleepGuardVisualMode.REMINDER_WINDOW -> {
                views.setViewVisibility(R.id.sleep_guard_bg, View.GONE)
                views.setViewVisibility(R.id.sleep_guard_border, View.GONE)
                views.setViewVisibility(R.id.sleep_guard_night_bg, View.VISIBLE)
                views.setImageViewResource(
                    R.id.sleep_guard_night_bg,
                    if (snapshot.reduceTransparency) R.drawable.widget_card_bg_night_sky_opaque
                    else R.drawable.widget_card_bg_night_sky,
                )
                WidgetVisualTheme.applyTintedDrawable(views, R.id.sleep_guard_icon, nightAccent)
                views.setTextColor(R.id.sleep_guard_title, nightAccent)
                views.setTextColor(R.id.sleep_guard_primary, nightTextPrimary)
                views.setTextColor(R.id.sleep_guard_secondary, nightTextSecondary)

                views.setTextViewText(R.id.sleep_guard_title, context.getString(R.string.widget_sleep_night_title))
                views.setTextViewText(
                    R.id.sleep_guard_primary,
                    context.getString(R.string.widget_sleep_until_label, autoExitLabel),
                )
                views.setTextViewText(R.id.sleep_guard_secondary, context.getString(R.string.widget_sleep_locked_note))

                views.setViewVisibility(R.id.sleep_guard_enter_btn, View.VISIBLE)
                WidgetVisualTheme.applyTintedDrawable(views, R.id.sleep_guard_enter_btn_bg, nightBtnBg)
                views.setTextColor(R.id.sleep_guard_enter_btn_text, 0xFFFFFFFF.toInt())
                views.setOnClickPendingIntent(R.id.sleep_guard_enter_btn, openSleepConfirm)
                views.setOnClickPendingIntent(R.id.sleep_guard_root, openSleepConfirm)
                views.setContentDescription(
                    R.id.sleep_guard_root,
                    context.getString(R.string.widget_sleep_cd_reminder, autoExitLabel),
                )
            }

            SleepGuardWidgetPolicy.SleepGuardVisualMode.DAYTIME -> {
                views.setViewVisibility(R.id.sleep_guard_bg, View.VISIBLE)
                views.setViewVisibility(R.id.sleep_guard_border, View.VISIBLE)
                views.setViewVisibility(R.id.sleep_guard_night_bg, View.GONE)
                WidgetVisualTheme.applyCardChrome(views, R.id.sleep_guard_bg, R.id.sleep_guard_border, palette)

                WidgetVisualTheme.applyTintedDrawable(views, R.id.sleep_guard_icon, palette.accentPrimary)
                views.setTextColor(R.id.sleep_guard_title, palette.textSecondary)
                views.setTextColor(R.id.sleep_guard_primary, palette.textPrimary)
                views.setTextColor(R.id.sleep_guard_secondary, palette.textSecondary)

                views.setTextViewText(R.id.sleep_guard_title, context.getString(R.string.widget_sleep_day_title))
                val lastNightMinutes = eval.lastNightDurationMinutes?.takeIf { it > 0L }
                val untilBedtimeMs = eval.millisUntilTargetBedtime
                val targetBedtimeMin = eval.targetBedtimeMinuteOfDay

                val primaryText = lastNightMinutes?.let { mins ->
                    context.getString(
                        R.string.widget_sleep_last_night,
                        WidgetVisualTheme.formatCompactMinutes(context, mins),
                    )
                } ?: untilBedtimeMs?.let { until ->
                    context.getString(
                        R.string.widget_sleep_bedtime_in,
                        WidgetVisualTheme.formatCompactDuration(context, until),
                    )
                } ?: context.getString(R.string.widget_sleep_no_record)

                val secondaryText = when {
                    lastNightMinutes != null && untilBedtimeMs != null ->
                        context.getString(
                            R.string.widget_sleep_bedtime_in,
                            WidgetVisualTheme.formatCompactDuration(context, untilBedtimeMs),
                        )

                    targetBedtimeMin != null ->
                        context.getString(
                            R.string.widget_sleep_target_at,
                            WidgetVisualTheme.formatMinuteOfDay(targetBedtimeMin),
                        )

                    else -> context.getString(R.string.widget_sleep_set_schedule)
                }

                views.setTextViewText(R.id.sleep_guard_primary, primaryText)
                views.setTextViewText(R.id.sleep_guard_secondary, secondaryText)
                views.setViewVisibility(R.id.sleep_guard_enter_btn, View.GONE)
                views.setContentDescription(
                    R.id.sleep_guard_root,
                    context.getString(R.string.widget_sleep_cd_daytime, primaryText, secondaryText),
                )
                views.setOnClickPendingIntent(R.id.sleep_guard_root, openSleepPage)
            }
        }

        appWidgetManager.updateAppWidget(widgetId, views)
    }
}
