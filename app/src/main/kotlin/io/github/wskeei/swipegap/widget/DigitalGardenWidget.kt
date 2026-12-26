package io.github.wskeei.swipegap.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.GardenEvent
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.DigitalGardenRenderer
import io.github.wskeei.swipegap.util.DigitalGardenEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A quiet home-screen widget; no alarms or additional data collection. */
class DigitalGardenWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        appScope.launch(Dispatchers.IO) {
            try {
                runCatching { updateDigitalGardenWidgets(context.applicationContext, appWidgetManager, appWidgetIds) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val refreshRequests = Channel<Context>(Channel.CONFLATED)

        init {
            appScope.launch(Dispatchers.IO) {
                for (context in refreshRequests) {
                    delay(150L)
                    runCatching {
                        val manager = AppWidgetManager.getInstance(context)
                        val ids = manager.getAppWidgetIds(ComponentName(context, DigitalGardenWidget::class.java))
                        updateDigitalGardenWidgets(context, manager, ids)
                    }
                }
            }
        }

        fun refreshAll(context: Context) {
            refreshRequests.trySend(context.applicationContext)
        }
    }
}

private val gardenWidgetUpdateMutex = Mutex()

private suspend fun updateDigitalGardenWidgets(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
) = gardenWidgetUpdateMutex.withLock {
    if (appWidgetIds.isEmpty()) return@withLock
    val zone = ZoneId.systemDefault()
    val nowZdt = ZonedDateTime.now(zone)
    val currentMonth = YearMonth.from(nowZdt)
    val store = storeFlow.value
    val enabled = store.enableDigitalGarden
    val monthStart = currentMonth.atDay(1).toString()
    val nextMonthStart = currentMonth.plusMonths(1).atDay(1).toString()
    val yearStart = "${currentMonth.year}-01-01"
    val yearEvents = if (enabled) {
        DbSet.positiveReinforcementDao.queryDateRange(yearStart, nextMonthStart)
    } else {
        emptyList()
    }
    val stillEnabled = enabled && storeFlow.value.enableDigitalGarden
    val priorFocusMs = if (stillEnabled) {
        yearEvents
            .filter { it.eventType == GardenEvent.TYPE_FOCUS_SESSION_COMPLETED && it.localDate < monthStart }
            .sumOf { it.usedDurationMs.coerceAtLeast(0L) }
    } else 0L
    val monthEvents = if (stillEnabled) yearEvents.filter { it.localDate >= monthStart } else emptyList()
    val liveAtmosphere = DigitalGardenEngine.resolveHourAtmosphere(nowZdt.hour)
    val scene = DigitalGardenEngine.buildMonthScene(
        events = monthEvents,
        yearMonth = currentMonth,
        zoneId = zone,
        cumulativeFocusBeforeMonthMs = priorFocusMs,
        atmosphereOverride = liveAtmosphere,
    )
    val monthText = currentMonth.format(DateTimeFormatter.ofPattern("yyyy · MM", Locale.getDefault()))
    val palette = WidgetVisualTheme.resolve(
        context = context,
        enableDarkTheme = store.enableDarkTheme,
        enableDynamicColor = store.enableDynamicColor,
        reduceTransparency = store.reduceTransparency,
    )
    val badgeBgColor = if (palette.reduceTransparency) 0xFF0E1618.toInt() else 0xB30B1416.toInt()
    val borderColor = if (palette.reduceTransparency) 0xFF607478.toInt() else 0x45FFFFFF
    val cdText = context.getString(R.string.digital_garden_widget_cd, monthText)
    val bitmap = DigitalGardenRenderer.renderMonthBitmap(scene, widthPx = 720, heightPx = 400)
    try {
        // If disabled while drawing, queue another blank update rather than disclose stale artwork.
        if (stillEnabled && !storeFlow.value.enableDigitalGarden) {
            DigitalGardenWidget.refreshAll(context)
            return@withLock
        }
        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_digital_garden)
            views.setImageViewBitmap(R.id.digital_garden_widget_canvas, bitmap)
            views.setTextViewText(R.id.digital_garden_widget_month, monthText)
            views.setContentDescription(R.id.digital_garden_widget_root, cdText)
            views.setContentDescription(R.id.digital_garden_widget_canvas, cdText)
            WidgetVisualTheme.applyTintedDrawable(views, R.id.digital_garden_widget_border, borderColor)
            WidgetVisualTheme.applyTintedDrawable(views, R.id.digital_garden_widget_badge_bg, badgeBgColor)
            views.setOnClickPendingIntent(
                R.id.digital_garden_widget_root,
                PendingIntent.getActivity(
                    context,
                    id,
                    Intent(context, MainActivity::class.java).apply {
                        data = Uri.parse(if (stillEnabled) "swipegap://page/garden" else "swipegap://page?tab=0")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            appWidgetManager.updateAppWidget(id, views)
        }
    } finally {
        bitmap.recycle()
    }
}
