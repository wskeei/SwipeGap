package io.github.wskeei.swipegap.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.util.DefaultTileLifeImpl
import io.github.wskeei.swipegap.util.OnTileLife
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.widget.WidgetVisualTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class SleepModeTileService : TileService(), OnTileLife by DefaultTileLifeImpl() {
    override fun onCreate() = onCreated()
    override fun onStartListening() = onStartListened()
    override fun onClick() = onTileClicked()
    override fun onStopListening() = onStopListened()
    override fun onDestroy() = onDestroyed()

    private val listeningFlow = MutableStateFlow(false).apply {
        onStartListened { value = true }
        onStopListened { value = false }
    }

    init {
        onStartListened {
            updateTileView()
        }
        onTileClicked {
            StatusService.autoStart()
            handleTileClick()
        }
        scope.launch {
            combine(SleepModeEngine.configFlow, listeningFlow) { _, listening -> listening }.collect { listening ->
                if (listening) updateTileView()
            }
        }
    }

    private fun updateTileView() {
        val tile = qsTile ?: return
        val config = SleepModeEngine.configFlow.value
        val now = System.currentTimeMillis()
        val isActive = SleepModePolicy.isSessionActiveAt(config, now)
        tile.label = getString(R.string.tile_sleep_mode_label)
        if (isActive) {
            val endLabel = Instant.ofEpochMilli(config.activeEndEpochMs)
                .atZone(ZoneId.systemDefault())
                .format(HH_MM)
            tile.state = Tile.STATE_ACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.tile_sleep_mode_subtitle_active, endLabel)
            }
        } else {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (config.reminderEnabled) {
                    getString(
                        R.string.widget_sleep_target_at,
                        WidgetVisualTheme.formatMinuteOfDay(config.reminderMinuteOfDay),
                    )
                } else {
                    getString(R.string.tile_sleep_mode_subtitle_idle)
                }
            }
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun handleTileClick() {
        val config = SleepModeEngine.configFlow.value
        val now = System.currentTimeMillis()
        if (SleepModePolicy.isSessionActiveAt(config, now)) {
            val endLabel = Instant.ofEpochMilli(config.activeEndEpochMs)
                .atZone(ZoneId.systemDefault())
                .format(HH_MM)
            toast(getString(R.string.tile_sleep_mode_toast_active, endLabel))
            return
        }
        // One-way trigger into Sleep Mode confirmation from any app.
        val intent = Intent(this, MainActivity::class.java).apply {
            data = Uri.parse("swipegap://page/sleep?confirm=1")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                7102,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        private val HH_MM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun requestTileRefresh(context: Context) {
            runCatching {
                requestListeningState(context, ComponentName(context, SleepModeTileService::class.java))
            }
        }
    }
}
