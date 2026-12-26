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
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.util.DefaultTileLifeImpl
import io.github.wskeei.swipegap.util.OnTileLife
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.widget.FocusActionResult
import io.github.wskeei.swipegap.widget.WidgetActionCoordinator
import io.github.wskeei.swipegap.widget.WidgetSnapshotRepository
import io.github.wskeei.swipegap.widget.WidgetVisualTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil

class QuickFocusTileService : TileService(), OnTileLife by DefaultTileLifeImpl() {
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
            refreshTile()
        }
        onTileClicked {
            if (isLocked) {
                unlockAndRun { StatusService.autoStart(); handleTileClick() }
            } else {
                StatusService.autoStart()
                handleTileClick()
            }
        }
        scope.launch {
            combine(
                FocusModeEngine.focusFlow,
                FocusModeEngine.allRulesFlow,
                listeningFlow,
            ) { _, _, listening -> listening }.collect { listening ->
                if (listening) refreshTile()
            }
        }
    }

    private var renderedActive: io.github.wskeei.swipegap.widget.ActiveFocusWidgetState? = null
    private var hasRendered = false

    private fun refreshTile() {
        scope.launch(Dispatchers.IO) {
            val snapshot = runCatching { WidgetSnapshotRepository.loadFocusCompanion() }.getOrNull() ?: return@launch
            withContext(Dispatchers.Main) {
                val tile = qsTile ?: return@withContext
                val active = snapshot.active
                renderedActive = active
                hasRendered = true
                if (active != null) {
                    tile.state = Tile.STATE_ACTIVE
                    tile.label = active.label.ifBlank { getString(R.string.tile_quick_focus_label) }
                    val remainingMinutes = ceil(active.remainingMs.coerceAtLeast(1L) / 60_000.0).toInt().coerceAtLeast(1)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        tile.subtitle = if (active.isLocked) {
                            getString(R.string.tile_quick_focus_subtitle_locked, remainingMinutes)
                        } else {
                            getString(R.string.tile_quick_focus_subtitle_remaining, remainingMinutes)
                        }
                    }
                } else {
                    tile.state = Tile.STATE_INACTIVE
                    tile.label = getString(R.string.tile_quick_focus_label)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val recentId = io.github.wskeei.swipegap.store.widgetConfigFlow.value.lastUsedQuickFocusRuleId
                        val nextPreset = snapshot.presets.find { it.ruleId == recentId } ?: snapshot.presets.firstOrNull()
                        tile.subtitle = if (nextPreset != null) {
                            val dur = WidgetVisualTheme.formatCompactMinutes(this@QuickFocusTileService, nextPreset.durationMinutes.toLong())
                            if (nextPreset.name.isNotBlank()) "${nextPreset.name} · $dur" else dur
                        } else {
                            getString(R.string.tile_quick_focus_subtitle_idle)
                        }
                    }
                }
                tile.updateTile()
            }
        }
    }

    private fun handleTileClick() {
        if (!hasRendered) {
            refreshTile()
            return
        }
        val displayedActive = renderedActive
        appScope.launch(Dispatchers.IO) {
            if (displayedActive != null) {
                when (WidgetActionCoordinator.stopManualFocus(displayedActive.manualStartedAt)) {
                    FocusActionResult.Stopped ->
                        toast(getString(R.string.widget_focus_toast_stopped))

                    FocusActionResult.BlockedByLock ->
                        toast(getString(R.string.widget_focus_toast_locked))

                    FocusActionResult.ScheduledRuleCannotStop ->
                        toast(getString(R.string.widget_focus_toast_scheduled))

                    else -> Unit
                }
            } else {
                when (val result = WidgetActionCoordinator.startQuickFocusFromTile()) {
                    is FocusActionResult.Started -> {
                        val dur = WidgetVisualTheme.formatCompactMinutes(
                            this@QuickFocusTileService,
                            result.durationMinutes.toLong(),
                        )
                        toast(
                            getString(
                                R.string.widget_focus_toast_started,
                                result.ruleName.ifBlank { getString(R.string.tile_quick_focus_label) },
                                dur,
                            ),
                        )
                    }

                    FocusActionResult.BlockedByLock ->
                        toast(getString(R.string.widget_focus_toast_locked))

                    FocusActionResult.NoPresetAvailable,
                    FocusActionResult.RuleNotFoundOrInvalid,
                    -> {
                        toast(getString(R.string.widget_focus_toast_no_preset))
                        withContext(Dispatchers.Main) {
                            launchDeepLinkAndCollapse("swipegap://page/focus", 7101)
                        }
                    }

                    else -> Unit
                }
            }
            refreshTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun launchDeepLinkAndCollapse(uri: String, requestCode: Int) {
        val intent = Intent(this, MainActivity::class.java).apply {
            data = Uri.parse(uri)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                requestCode,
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
        fun requestTileRefresh(context: Context) {
            runCatching {
                requestListeningState(context, ComponentName(context, QuickFocusTileService::class.java))
            }
        }
    }
}
