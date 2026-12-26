package io.github.wskeei.swipegap.service

import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementFullScreenStage
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.PositiveHaptics
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.Snapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val POSITIVE_REINFORCEMENT_OVERLAY_FLAGS =
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

class PositiveReinforcementOverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val blurController = LiquidGlassOverlayBlurController()
    private var isMounted = false
    private var dismissJob: Job? = null

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    private var snapshotState by mutableStateOf<Snapshot?>(null)
    private var replayKeyState by mutableIntStateOf(0)
    private var dismissingState by mutableStateOf(false)

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val snapshot = PositiveReinforcementOverlayContract.fromIntent(intent)
        if (snapshot == null || !storeFlow.value.enablePositiveReinforcement) {
            if (!isMounted) stopSelfResult(startId)
            return START_NOT_STICKY
        }

        snapshotState = snapshot
        dismissingState = false
        replayKeyState++

        if (!isMounted) {
            if (!mountOverlay()) {
                stopSelfResult(startId)
                return START_NOT_STICKY
            }
        }

        // Play haptics strictly after the window is confirmed mounted.
        PositiveHaptics.play(this, snapshot.hapticTier)
        scheduleAutoDismiss(PositiveReinforcementPresentation.autoDismissDurationMs(snapshot))
        return START_NOT_STICKY
    }

    private fun mountOverlay(): Boolean {
        if (view != null) return isMounted
        val overlayView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@PositiveReinforcementOverlayService)
            setViewTreeSavedStateRegistryOwner(this@PositiveReinforcementOverlayService)
            setContent {
                AppTheme {
                    val activeSnapshot = snapshotState ?: return@AppTheme
                    val replayKey = replayKeyState
                    val dismissing = dismissingState
                    val isWindowBlurActive by blurController.isWindowBlurActiveFlow.collectAsState()
                    val autoDismissMs = remember(activeSnapshot) {
                        PositiveReinforcementPresentation.autoDismissDurationMs(activeSnapshot)
                    }
                    val remainingFraction = remember(replayKey) { Animatable(1f) }
                    val exitAlpha = remember(replayKey) { Animatable(1f) }

                    LaunchedEffect(replayKey, autoDismissMs) {
                        remainingFraction.snapTo(1f)
                        remainingFraction.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = autoDismissMs.toInt().coerceAtLeast(1_000),
                                easing = LinearEasing,
                            ),
                        )
                    }
                    LaunchedEffect(dismissing) {
                        if (dismissing) {
                            exitAlpha.animateTo(0f, tween(220))
                        } else {
                            exitAlpha.snapTo(1f)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = exitAlpha.value },
                    ) {
                        PositiveReinforcementFullScreenStage(
                            snapshot = activeSnapshot,
                            replayKey = replayKey,
                            autoDismissProgress = remainingFraction.value,
                            isWindowBlurActive = isWindowBlurActive,
                            tapBackdropToDismiss = true,
                            showDismissHint = true,
                            showGardenHint = storeFlow.value.enableDigitalGarden,
                            onDismiss = { dismissGracefully() },
                        )
                    }
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            POSITIVE_REINFORCEMENT_OVERLAY_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        blurController.applyToParams(this, windowManager, params)

        view = overlayView
        layoutParams = params
        return runCatching {
            windowManager.addView(overlayView, params)
            blurController.attachListener(this, windowManager, { view }, { layoutParams })
            isMounted = true
            true
        }.onFailure { error ->
            blurController.detach(windowManager)
            runCatching { windowManager.removeViewImmediate(overlayView) }
            view = null
            layoutParams = null
            isMounted = false
            LogUtils.d("positive reinforcement overlay mount rejected", error::class.java.simpleName)
        }.getOrDefault(false)
    }

    private fun scheduleAutoDismiss(durationMs: Long) {
        dismissJob?.cancel()
        dismissJob = lifecycleScope.launch {
            delay(durationMs)
            dismissGracefully()
        }
    }

    private fun dismissGracefully() {
        if (dismissingState) return
        dismissJob?.cancel()
        dismissingState = true
        dismissJob = lifecycleScope.launch {
            delay(230L)
            stopSelf()
        }
    }

    override fun onDestroy() {
        dismissJob?.cancel()
        dismissJob = null
        blurController.detach(windowManager)
        if (isMounted) {
            view?.let { runCatching { windowManager.removeView(it) } }
        }
        isMounted = false
        view = null
        layoutParams = null
        snapshotState = null
        dismissingState = false
        super.onDestroy()
    }
}
