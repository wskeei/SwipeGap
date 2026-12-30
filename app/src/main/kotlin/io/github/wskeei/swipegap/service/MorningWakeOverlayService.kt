package io.github.wskeei.swipegap.service

import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.wskeei.swipegap.a11y.MorningWakeCoordinator
import io.github.wskeei.swipegap.ui.home.MorningWakeContent
import io.github.wskeei.swipegap.ui.style.AppTheme

class MorningWakeOverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val controller = SavedStateRegistryController.create(this)
    override val savedStateRegistry = controller.savedStateRegistry
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val blurController = LiquidGlassOverlayBlurController()
    private var rootContainer: FrameLayout? = null
    private var composeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var backDismissTrigger by mutableIntStateOf(0)

    override fun onCreate() {
        super.onCreate()
        controller.performAttach()
        controller.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (rootContainer != null) return START_NOT_STICKY
        val prompt = MorningWakeCoordinator.prompt.value
        val stamp = intent?.getLongExtra("cycle", -1) ?: -1
        if (prompt == null || !MorningWakeCoordinator.accepts(stamp)) {
            MorningWakeCoordinator.mountRejected(stamp)
            stopSelfResult(startId)
            return START_NOT_STICKY
        }

        val innerCompose = ComposeView(this).apply {
            setContent {
                AppTheme {
                    val isWindowBlurActive by blurController.isWindowBlurActiveFlow.collectAsState()
                    MorningWakeContent(
                        prompt = prompt,
                        externalDismissTrigger = backDismissTrigger,
                        isWindowBlurActive = isWindowBlurActive,
                    )
                }
            }
        }

        val container = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) {
                        backDismissTrigger++
                    }
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@MorningWakeOverlayService)
            setViewTreeSavedStateRegistryOwner(this@MorningWakeOverlayService)
            isFocusable = true
            isFocusableInTouchMode = true
            addView(
                innerCompose,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_SECURE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        blurController.applyToParams(this, windowManager, params)

        try {
            windowManager.addView(container, params)
            container.requestFocus()
            rootContainer = container
            composeView = innerCompose
            layoutParams = params
            blurController.attachListener(this, windowManager, { rootContainer }, { layoutParams })
        } catch (_: RuntimeException) {
            blurController.detach(windowManager)
            innerCompose.disposeComposition()
            runCatching { windowManager.removeViewImmediate(container) }
            MorningWakeCoordinator.mountFailed()
            stopSelfResult(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        blurController.detach(windowManager)
        val container = rootContainer
        val view = composeView
        rootContainer = null
        composeView = null
        layoutParams = null
        container?.let { runCatching { windowManager.removeViewImmediate(it) } }
        view?.disposeComposition()
        super.onDestroy()
    }
}
