package io.github.wskeei.swipegap.service

import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import io.github.wskeei.swipegap.data.GardenEvent
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.DigitalGardenRenderer
import io.github.wskeei.swipegap.util.DigitalGardenEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Battery-conscious Android Live Wallpaper service for Digital Garden 2.0.
 *
 * - Renders current month's botanical landscape with live clock-based day/night sky and
 *   gentle wind/particle drift.
 * - Only ticks while the wallpaper surface is visible; pauses completely when hidden.
 * - Respects [storeFlow]'s `enableDigitalGarden` switch so disabling Digital Garden never
 *   discloses stale artwork on the desktop.
 */
class DigitalGardenWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = GardenWallpaperEngine()

    private inner class GardenWallpaperEngine : Engine() {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var phaseFraction = 0f
        private var lastRefreshMs = 0L

        @Volatile
        private var currentScene: DigitalGardenEngine.MonthGardenScene? = null

        @Volatile
        private var gardenEnabled: Boolean = true

        private val drawRunnable = object : Runnable {
            override fun run() {
                if (!visible) return
                val now = System.currentTimeMillis()
                if (now - lastRefreshMs >= REFRESH_INTERVAL_MS || currentScene == null) {
                    refreshSceneAsync()
                }
                phaseFraction = (phaseFraction + PHASE_STEP) % 1f
                drawFrame()
                handler.postDelayed(this, FRAME_DELAY_MS)
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            handler.removeCallbacks(drawRunnable)
            if (visible) {
                refreshSceneAsync()
                handler.post(drawRunnable)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            visible = false
            handler.removeCallbacks(drawRunnable)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawRunnable)
            scope.cancel()
            super.onDestroy()
        }

        private fun refreshSceneAsync() {
            lastRefreshMs = System.currentTimeMillis()
            scope.launch {
                val enabled = storeFlow.value.enableDigitalGarden
                gardenEnabled = enabled
                if (!enabled) {
                    currentScene = null
                    return@launch
                }
                runCatching {
                    val zone = ZoneId.systemDefault()
                    val nowZdt = ZonedDateTime.now(zone)
                    val ym = YearMonth.from(nowZdt)
                    val monthStart = ym.atDay(1).toString()
                    val nextMonthStart = ym.plusMonths(1).atDay(1).toString()
                    val yearStart = "${ym.year}-01-01"
                    val allYearEvents = DbSet.positiveReinforcementDao.queryDateRange(yearStart, nextMonthStart)
                    val priorFocusMs = allYearEvents
                        .filter { it.eventType == GardenEvent.TYPE_FOCUS_SESSION_COMPLETED && it.localDate < monthStart }
                        .sumOf { it.usedDurationMs.coerceAtLeast(0L) }
                    val monthEvents = allYearEvents.filter { it.localDate >= monthStart }
                    val liveAtmosphere = DigitalGardenEngine.resolveHourAtmosphere(nowZdt.hour)
                    currentScene = DigitalGardenEngine.buildMonthScene(
                        events = monthEvents,
                        yearMonth = ym,
                        zoneId = zone,
                        cumulativeFocusBeforeMonthMs = priorFocusMs,
                        atmosphereOverride = liveAtmosphere,
                    )
                }
            }
        }

        private fun drawFrame() {
            val holder = surfaceHolder ?: return
            var canvas: android.graphics.Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    val w = canvas.width.toFloat()
                    val h = canvas.height.toFloat()
                    val scene = currentScene
                    if (!gardenEnabled || scene == null) {
                        canvas.drawColor(Color.rgb(9, 11, 16))
                    } else {
                        DigitalGardenRenderer.drawMonthScene(
                            canvas = canvas,
                            width = w,
                            height = h,
                            scene = scene,
                            selectedDay = null,
                            showDayAxisMarkers = false,
                            footerTitle = null,
                            footerMeta = null,
                            phaseFraction = phaseFraction,
                            isWallpaperLayout = true,
                        )
                    }
                }
            } catch (_: Throwable) {
                // Ignore transient surface detachment errors
            } finally {
                if (canvas != null) {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }
    }

    private companion object {
        const val FRAME_DELAY_MS = 66L // ~15 fps gentle breathing animation
        const val PHASE_STEP = 0.0045f
        const val REFRESH_INTERVAL_MS = 15L * 60_000L
    }
}
