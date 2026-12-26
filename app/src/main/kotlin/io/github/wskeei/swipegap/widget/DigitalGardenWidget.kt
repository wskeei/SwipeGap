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
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.DigitalGardenRenderer
import io.github.wskeei.swipegap.util.DigitalGardenEngine
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Quiet, low-frequency home screen widget that shows this month's botanical artwork
 * without streak pressure, badges, or clickbait prompts.
 */
class DigitalGardenWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateDigitalGardenWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun refreshAll(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, DigitalGardenWidget::class.java))
                updateDigitalGardenWidgets(context, manager, ids)
            }
        }
    }
}

@OptIn(DelicateCoroutinesApi::class)
internal fun updateDigitalGardenWidgets(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
) {
    if (appWidgetIds.isEmpty()) return
    GlobalScope.launch(Dispatchers.IO) {
        val currentMonth = YearMonth.now()
        val enabled = storeFlow.value.enableDigitalGarden
        val events = if (enabled) {
            runCatching { DbSet.positiveReinforcementDao.queryAllFlow().first() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val scene = DigitalGardenEngine.buildMonthScene(
            events = events,
            yearMonth = currentMonth,
            zoneId = ZoneId.systemDefault(),
        )
        val monthText = currentMonth.format(DateTimeFormatter.ofPattern("yyyy · MM", Locale.getDefault()))
        val bitmap = DigitalGardenRenderer.renderMonthBitmap(
            scene = scene,
            widthPx = 640,
            heightPx = 360,
        )

        try {
            appWidgetIds.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_digital_garden)
                views.setImageViewBitmap(R.id.digital_garden_widget_canvas, bitmap)
                views.setTextViewText(R.id.digital_garden_widget_month, monthText)
                views.setOnClickPendingIntent(
                    R.id.digital_garden_widget_root,
                    PendingIntent.getActivity(
                        context,
                        appWidgetId,
                        Intent(context, MainActivity::class.java).apply {
                            data = Uri.parse(if (enabled) "swipegap://page/garden" else "swipegap://page?tab=0")
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        } finally {
            bitmap.recycle()
        }
    }
}
