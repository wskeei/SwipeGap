package io.github.wskeei.swipegap.service

import android.content.Intent
import android.graphics.PixelFormat
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.wskeei.swipegap.a11y.MorningWakeCoordinator
import io.github.wskeei.swipegap.data.MorningStatus
import io.github.wskeei.swipegap.ui.home.MorningWakeContent
import io.github.wskeei.swipegap.ui.style.AppTheme

class MorningWakeOverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val controller = SavedStateRegistryController.create(this)
    override val savedStateRegistry = controller.savedStateRegistry
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var mounted: ComposeView? = null

    override fun onCreate() {
        super.onCreate()
        controller.performAttach()
        controller.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (mounted != null) return START_NOT_STICKY
        val prompt = MorningWakeCoordinator.prompt.value
        val stamp = intent?.getLongExtra("cycle", -1) ?: -1
        if (prompt == null || !MorningWakeCoordinator.accepts(stamp)) {
            MorningWakeCoordinator.mountRejected(stamp)
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        val root = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@MorningWakeOverlayService)
            setViewTreeSavedStateRegistryOwner(this@MorningWakeOverlayService)
            setOnKeyListener { _, key, event ->
                if (key != KeyEvent.KEYCODE_BACK) return@setOnKeyListener false
                if (event.action == KeyEvent.ACTION_UP) MorningWakeCoordinator.answer(prompt.check, MorningStatus.PENDING)
                true
            }
            setContent { AppTheme { MorningWakeContent(prompt) } }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_SECURE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        )
        try {
            windowManager.addView(root, params)
            mounted = root
        } catch (_: RuntimeException) {
            root.disposeComposition()
            MorningWakeCoordinator.mountFailed()
            stopSelfResult(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        mounted?.let { root ->
            runCatching { windowManager.removeViewImmediate(root) }
            root.disposeComposition()
        }
        mounted = null
        super.onDestroy()
    }
}
