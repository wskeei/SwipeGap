package io.github.wskeei.swipegap.ui.style

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.preferredFrameRate

// A Compose vote only participates while the node is drawing. Avoid window-wide display
// mode changes, including on Android 11–14 where the system already boosts touch scrolling.
@Composable
internal fun Modifier.glassMotionFrameRate(): Modifier {
    val accessibility = LocalLiquidGlassAccessibility.current
    return if (Build.VERSION.SDK_INT >= 35 && !accessibility.powerSaveMode && !accessibility.reduceMotion) {
        preferredFrameRate(FrameRateCategory.High)
    } else this
}
