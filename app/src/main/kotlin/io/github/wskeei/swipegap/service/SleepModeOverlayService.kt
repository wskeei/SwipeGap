package io.github.wskeei.swipegap.service

import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wskeei.swipegap.store.storeFlow
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.InterventionExecutor
import io.github.wskeei.swipegap.data.SessionKind
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.a11y.SleepNativeShield
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.LogUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Full-screen sleep mode overlay that blocks interaction until the scheduled auto-exit time.
 * Only unlocked sessions offer a confirmed early exit. The engine rechecks the lock.
 */
class SleepModeOverlayService : LifecycleService(), SavedStateRegistryOwner {

    companion object {
        const val EXTRA_START_EPOCH_MS = "sleep_start_epoch_ms"
        const val EXTRA_END_EPOCH_MS = "sleep_end_epoch_ms"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }

    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var rootContainer: FrameLayout? = null
    private var composeView: ComposeView? = null
    private var launchToken: Long = 0L

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (rootContainer != null) return START_NOT_STICKY
        launchToken = intent?.getLongExtra(InterventionExecutor.EXTRA_LAUNCH_TOKEN, 0L) ?: 0L
        val session = SleepModeEngine.takeLaunch(
            intent?.getLongExtra(EXTRA_START_EPOCH_MS, 0L) ?: 0L,
            intent?.getLongExtra(EXTRA_END_EPOCH_MS, 0L) ?: 0L,
        )
        if (session == null) {
            SleepModeEngine.checkAndFinishIfExpired()
            stopSelf(startId)
            return START_NOT_STICKY
        }

        showOverlay(session.activeStartEpochMs, session.activeEndEpochMs, session.sessionKind)
        if (rootContainer == null || !SleepModeEngine.commitMount(session)) {
            if (!SleepModeEngine.isActiveNow()) toast(getString(R.string.sleep_mode_toast_launch_failed))
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun showOverlay(
        startEpochMs: Long,
        endEpochMs: Long,
        kind: SessionKind,
    ) {
        if (!Settings.canDrawOverlays(this)) {
            LogUtils.d("SleepModeOverlayService skipped: overlay permission missing")
            return
        }

        val innerCompose = ComposeView(this).apply {
            setContent {
                AppTheme {
                    SleepModeOverlayScreen(
                        startEpochMs = startEpochMs,
                        endEpochMs = endEpochMs,
                        onExpired = {
                            SleepModeEngine.checkAndFinishIfExpired()
                        },
                        initialKind = kind,
                    )
                }
            }
        }

        val blockerFrame = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                return when (event.keyCode) {
                    KeyEvent.KEYCODE_BACK,
                    KeyEvent.KEYCODE_APP_SWITCH,
                    KeyEvent.KEYCODE_MENU,
                    KeyEvent.KEYCODE_SEARCH -> true
                    else -> super.dispatchKeyEvent(event)
                }
            }
        }.apply {
            // WindowRecomposer resolves ViewTree owners from the window root view.
            setViewTreeLifecycleOwner(this@SleepModeOverlayService)
            setViewTreeSavedStateRegistryOwner(this@SleepModeOverlayService)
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
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                (if (kind == SessionKind.NAP) WindowManager.LayoutParams.FLAG_SECURE else 0),
            PixelFormat.OPAQUE,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            windowManager.addView(blockerFrame, params)
            blockerFrame.requestFocus()
        }.onSuccess {
            rootContainer = blockerFrame
            composeView = innerCompose
            _isRunning.value = true
        }.onFailure { error ->
            innerCompose.disposeComposition()
            runCatching { windowManager.removeViewImmediate(blockerFrame) }
            LogUtils.d("sleep mode overlay mount rejected", error::class.java.simpleName)
            _isRunning.value = false
            InterventionExecutor.release(InterventionVerdict.Sleep, launchToken, mountFailed = true)
            // Active sessions already have one process-wide reconciliation loop.
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        val token = launchToken
        launchToken = 0L
        InterventionExecutor.release(InterventionVerdict.Sleep, token)
        val container = rootContainer
        val view = composeView
        rootContainer = null
        composeView = null
        if (container != null) {
            runCatching { windowManager.removeView(container) }
        }
        view?.disposeComposition()
        super.onDestroy()
    }
}

private data class StarSpec(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val phaseOffset: Float,
    val driftAmplitude: Float,
)

private val NIGHT_STARS = listOf(
    StarSpec(0.10f, 0.12f, 1.8f, 0.0f, 5f),
    StarSpec(0.22f, 0.08f, 1.2f, 0.9f, 3f),
    StarSpec(0.35f, 0.16f, 2.0f, 1.7f, 6f),
    StarSpec(0.52f, 0.09f, 1.4f, 2.4f, 4f),
    StarSpec(0.68f, 0.14f, 2.1f, 3.1f, 5f),
    StarSpec(0.84f, 0.10f, 1.5f, 4.0f, 4f),
    StarSpec(0.91f, 0.21f, 1.2f, 4.8f, 3f),
    StarSpec(0.14f, 0.28f, 1.6f, 5.4f, 4f),
    StarSpec(0.29f, 0.24f, 1.1f, 0.4f, 3f),
    StarSpec(0.76f, 0.27f, 1.7f, 1.2f, 5f),
    StarSpec(0.88f, 0.36f, 1.3f, 2.1f, 3f),
    StarSpec(0.08f, 0.45f, 1.4f, 2.9f, 4f),
    StarSpec(0.18f, 0.62f, 1.2f, 3.7f, 3f),
    StarSpec(0.82f, 0.58f, 1.6f, 4.5f, 4f),
    StarSpec(0.92f, 0.72f, 1.5f, 5.2f, 5f),
    StarSpec(0.12f, 0.78f, 1.9f, 0.7f, 5f),
    StarSpec(0.30f, 0.84f, 1.3f, 1.9f, 3f),
    StarSpec(0.64f, 0.82f, 1.7f, 2.8f, 4f),
    StarSpec(0.78f, 0.88f, 1.2f, 3.9f, 3f),
    StarSpec(0.46f, 0.90f, 1.4f, 5.0f, 4f),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepModeOverlayScreen(
    startEpochMs: Long,
    endEpochMs: Long,
    onExpired: () -> Unit,
    initialKind: SessionKind = SessionKind.NIGHT,
) {
    val session by SleepModeEngine.configFlow.collectAsState()
    val shield by SleepNativeShield.state.collectAsState()
    val encouragement = storeFlow.collectAsState().value.enablePositiveReinforcement
    val resources = LocalResources.current
    val view = LocalView.current
    val a11y = LocalLiquidGlassAccessibility.current
    val isNap = initialKind == SessionKind.NAP || session.sessionKind == SessionKind.NAP
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(endEpochMs) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            if (current >= endEpochMs) {
                onExpired()
                break
            }
            delay(1_000L)
        }
    }

    val clockFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }
    val zone = ZoneId.systemDefault()
    val currentClockText = remember(nowMs / 60_000L, zone) {
        clockFormatter.format(Instant.ofEpochMilli(nowMs).atZone(zone))
    }
    val autoExitClockText = remember(endEpochMs, zone) {
        clockFormatter.format(Instant.ofEpochMilli(endEpochMs).atZone(zone))
    }
    val remainingSeconds = ((endEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
    val remainingText = formatSleepRemainingText(remainingSeconds)

    val breathProgress: Float
    val twinklePhase: Float
    if (a11y.reduceMotion) {
        breathProgress = 0.45f
        twinklePhase = 0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "sleep_sky_transition")
        breathProgress = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isNap) 5400 else 4800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "breath",
        ).value
        twinklePhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "twinkle",
        ).value
    }

    // Night Sanctuary vs Low-Glare Warm Afternoon Siesta Sanctuary palettes
    val bgTop = if (isNap) Color(0xFF120D08) else Color(0xFF050816)
    val bgMid = if (isNap) Color(0xFF1F160D) else Color(0xFF0C1430)
    val bgBottom = if (isNap) Color(0xFF15100A) else Color(0xFF131D42)
    val primaryInk = if (isNap) Color(0xFFFFF6E9) else Color(0xFFF3F6FF)
    val mutedInk = if (isNap) Color(0xFFD6C0A2) else Color(0xFFB3C0E0)
    val primaryGlow = if (isNap) Color(0xFFF5B74F) else Color(0xFF6E7BF2)
    val secondaryGlow = if (isNap) Color(0xFFE08E45) else Color(0xFF4CC3D9)
    val countdownInk = if (isNap) Color(0xFFFCD34D) else Color(0xFF4CC3D9)
    val cardBase = if (isNap) Color(0xFF241A10) else Color(0xFF162044)

    val skyDescription = resources.getString(
        if (isNap) R.string.nap_accessibility else R.string.sleep_overlay_accessibility_summary,
        autoExitClockText,
        remainingText,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgTop, bgMid, bgBottom),
                ),
            )
            .semantics { contentDescription = skyDescription },
    ) {
        // Animated nocturnal aurora + starfield OR warm low-glare afternoon horizon glow + dust motes
        if (!a11y.reduceTransparency) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val auroraRadius = maxOf(w, h) * (0.58f + 0.08f * breathProgress)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(
                                alpha = (if (isNap) 0.16f else 0.22f) + (if (isNap) 0.06f else 0.08f) * breathProgress,
                            ),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.50f, h * if (isNap) 0.22f else 0.26f),
                        radius = auroraRadius,
                    ),
                    radius = auroraRadius,
                    center = Offset(w * 0.50f, h * if (isNap) 0.22f else 0.26f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryGlow.copy(
                                alpha = (if (isNap) 0.10f else 0.12f) + 0.05f * (1f - breathProgress),
                            ),
                            Color.Transparent,
                        ),
                        center = Offset(w * if (isNap) 0.78f else 0.22f, h * 0.74f),
                        radius = w * 0.70f,
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * if (isNap) 0.78f else 0.22f, h * 0.74f),
                )

                val particles = if (isNap) NIGHT_STARS.take(10) else NIGHT_STARS
                particles.forEach { star ->
                    val wave = (sin(twinklePhase + star.phaseOffset) + 1f) * 0.5f
                    val alpha = if (isNap) (0.08f + 0.26f * wave) else (0.18f + 0.68f * wave)
                    val yShift = sin(twinklePhase * 0.5f + star.phaseOffset) * star.driftAmplitude
                    val particleColor = if (isNap) countdownInk else primaryInk
                    drawCircle(
                        color = particleColor.copy(alpha = alpha),
                        radius = star.radiusDp.dp.toPx() * (if (isNap) 1.05f else 0.85f + 0.30f * wave),
                        center = Offset(w * star.xFraction, h * star.yFraction + yShift),
                    )
                }
            }
        }

        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val compactHeight = maxHeight < 560.dp
            val outerEmblemSize = if (compactHeight) 88.dp else 132.dp
            val ringEmblemSize = if (compactHeight) 82.dp else 124.dp
            val innerEmblemSize = if (compactHeight) 64.dp else 92.dp
            val emblemIconSize = if (compactHeight) 30.dp else 44.dp
            val clockFontSize = if (compactHeight) 44.sp else 58.sp
            val verticalPadding = if (compactHeight) 16.dp else 36.dp
            val stackInfoRows = fontScale >= 1.4f || maxWidth < 300.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Animated emblem with breathing luminous rings (sunlit halo for nap, crescent moon for night)
                Box(
                    modifier = Modifier.size(outerEmblemSize),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(ringEmblemSize)
                            .graphicsLayer {
                                val scale = 0.92f + 0.14f * breathProgress
                                scaleX = scale
                                scaleY = scale
                                alpha = (if (isNap) 0.14f else 0.18f) + (if (isNap) 0.10f else 0.14f) * breathProgress
                            }
                            .clip(CircleShape)
                            .background(primaryGlow),
                    )
                    Box(
                        modifier = Modifier
                            .size(innerEmblemSize)
                            .graphicsLayer {
                                val scale = 0.96f + 0.08f * breathProgress
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(CircleShape)
                            .background(primaryGlow.copy(alpha = if (isNap) 0.20f else 0.28f))
                            .border(
                                width = 1.dp,
                                color = primaryInk.copy(alpha = 0.24f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = if (isNap) PerfIcon.LightMode else PerfIcon.DarkMode,
                            contentDescription = null,
                            tint = if (isNap) countdownInk else primaryInk,
                            modifier = Modifier.size(emblemIconSize),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (compactHeight) 14.dp else 26.dp))

                // Current clock
                Text(
                    text = currentClockText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = clockFontSize,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = "tnum",
                        letterSpacing = 2.sp,
                    ),
                    color = primaryInk,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(if (compactHeight) 10.dp else 16.dp))

                if (isNap) {
                    Surface(
                        shape = CircleShape,
                        color = primaryGlow.copy(alpha = 0.15f),
                        border = BorderStroke(0.7.dp, primaryGlow.copy(alpha = 0.34f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(countdownInk),
                            )
                            Text(
                                text = resources.getString(R.string.nap_active, autoExitClockText),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = countdownInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Primary prompt message
                Text(
                    text = if (isNap) {
                        resources.getString(R.string.nap_overlay_title)
                    } else if (encouragement && session.activeEndEpochMs == endEpochMs && session.sessionCount > 0) {
                        resources.getString(R.string.sleep_mode_encouragement_start, session.sessionCount)
                    } else {
                        resources.getString(R.string.sleep_overlay_prompt)
                    },
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 32.sp,
                    ),
                    color = primaryInk,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(if (compactHeight) 16.dp else 28.dp))

                // Frosted glass info card
                Surface(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = cardBase.copy(alpha = if (a11y.reduceTransparency) 0.96f else 0.74f),
                    border = BorderStroke(1.dp, primaryInk.copy(alpha = 0.16f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SleepOverlayKeyValueRow(
                            label = resources.getString(R.string.sleep_overlay_auto_exit_label),
                            value = autoExitClockText,
                            labelColor = mutedInk,
                            valueColor = primaryInk,
                            valueBold = true,
                            stacked = stackInfoRows,
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(primaryInk.copy(alpha = 0.10f)),
                        )

                        SleepOverlayKeyValueRow(
                            label = resources.getString(R.string.sleep_overlay_remaining_label),
                            value = remainingText,
                            labelColor = mutedInk,
                            valueColor = countdownInk,
                            valueBold = false,
                            stacked = stackInfoRows,
                        )

                        // Active shield layer status capsules for nap session (L1 / L2 / L3)
                        if (isNap) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (shield.activeNativeZen) {
                                    SleepOverlayShieldPill(
                                        icon = PerfIcon.DarkMode,
                                        label = resources.getString(
                                            if (shield.supportsZenDeviceEffects) {
                                                R.string.sleep_shield_hero_zen_grayscale
                                            } else {
                                                R.string.sleep_shield_hero_zen_dnd
                                            },
                                        ),
                                        accent = Color(0xFFA5B4FC),
                                    )
                                }
                                if (shield.activeFrozenCount > 0) {
                                    SleepOverlayShieldPill(
                                        icon = PerfIcon.Memory,
                                        label = resources.getString(
                                            R.string.sleep_shield_hero_frozen_apps,
                                            shield.activeFrozenCount,
                                        ),
                                        accent = Color(0xFF6EE7B7),
                                    )
                                }
                                SleepOverlayShieldPill(
                                    icon = PerfIcon.Lock,
                                    label = resources.getString(R.string.nap_overlay_shield_l3),
                                    accent = countdownInk,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = primaryInk.copy(alpha = 0.09f),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PerfIcon(
                                    imageVector = PerfIcon.Lock,
                                    contentDescription = null,
                                    tint = mutedInk,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = resources.getString(
                                        if (isNap) {
                                            R.string.nap_exit_hint
                                        } else if (session.allowPhoneCalls) {
                                            R.string.sleep_overlay_calls_allowed_hint
                                        } else {
                                            R.string.sleep_overlay_full_lock_hint
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedInk,
                                )
                            }
                        }
                        if (session.allowPhoneCalls) {
                            val context = LocalContext.current
                            val dialAccent = if (isNap) Color(0xFFFDE68A) else Color(0xFF7DD3FC)
                            Surface(
                                onClick = {
                                    LiquidGlassHaptics.softTap(view)
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }.onFailure { toast(resources.getString(R.string.sleep_shield_dial_failed)) }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = dialAccent.copy(alpha = 0.13f),
                                border = BorderStroke(0.75.dp, dialAccent.copy(alpha = 0.30f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                ) {
                                    PerfIcon(
                                        imageVector = PerfIcon.OpenInNew,
                                        contentDescription = null,
                                        tint = dialAccent,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = resources.getString(R.string.sleep_shield_dial),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = dialAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (session.lockEndTime <= nowMs && session.activeStartEpochMs == startEpochMs && session.activeEndEpochMs == endEpochMs) {
                            val callsLabel = resources.getString(R.string.sleep_mode_config_allow_calls_switch)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                                    .height(1.dp)
                                    .background(primaryInk.copy(alpha = 0.10f)),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Switch) {
                                        val next = !session.allowPhoneCalls
                                        LiquidGlassHaptics.toggle(view, next)
                                        SleepModeEngine.updateShield(calls = next, expectedSession = startEpochMs to endEpochMs)
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = callsLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = primaryInk.copy(alpha = 0.90f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = session.allowPhoneCalls,
                                    onCheckedChange = {
                                        LiquidGlassHaptics.toggle(view, it)
                                        SleepModeEngine.updateShield(calls = it, expectedSession = startEpochMs to endEpochMs)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = primaryInk,
                                        checkedTrackColor = primaryGlow.copy(alpha = 0.65f),
                                        checkedBorderColor = primaryGlow.copy(alpha = 0.45f),
                                        uncheckedThumbColor = mutedInk.copy(alpha = 0.85f),
                                        uncheckedTrackColor = primaryInk.copy(alpha = 0.10f),
                                        uncheckedBorderColor = primaryInk.copy(alpha = 0.22f),
                                    ),
                                    modifier = Modifier.semantics {
                                        contentDescription = callsLabel
                                    },
                                )
                            }
                        }
                        if (SleepModePolicy.canEndManually(session, startEpochMs, endEpochMs, nowMs)) {
                            var confirm by remember(endEpochMs) { mutableStateOf(false) }
                            val warmNightAmber = Color(0xFFFCD34D)
                            if (!confirm) {
                                Surface(
                                    onClick = {
                                        LiquidGlassHaptics.softTap(view)
                                        confirm = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = primaryInk.copy(alpha = 0.08f),
                                    border = BorderStroke(0.75.dp, primaryInk.copy(alpha = 0.18f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = resources.getString(
                                                if (isNap) R.string.nap_exit
                                                else R.string.sleep_shield_exit,
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = mutedInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else {
                                val cancelBtn: @Composable (Modifier) -> Unit = { mod ->
                                    Surface(
                                        onClick = {
                                            LiquidGlassHaptics.softTap(view)
                                            confirm = false
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = primaryInk.copy(alpha = 0.08f),
                                        border = BorderStroke(0.75.dp, primaryInk.copy(alpha = 0.18f)),
                                        modifier = mod,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = resources.getString(R.string.i18n_home_cancel),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = mutedInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                val confirmBtn: @Composable (Modifier) -> Unit = { mod ->
                                    Surface(
                                        onClick = {
                                            LiquidGlassHaptics.confirm(view)
                                            SleepModeEngine.endUnlockedSession(startEpochMs, endEpochMs)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = warmNightAmber.copy(alpha = 0.18f),
                                        border = BorderStroke(0.85.dp, warmNightAmber.copy(alpha = 0.46f)),
                                        modifier = mod,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = resources.getString(
                                                    if (isNap) R.string.nap_confirm_exit_btn
                                                    else R.string.sleep_shield_confirm_exit,
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = warmNightAmber,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                if (stackInfoRows) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        confirmBtn(Modifier.fillMaxWidth())
                                        cancelBtn(Modifier.fillMaxWidth())
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        cancelBtn(Modifier.weight(1f))
                                        confirmBtn(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepOverlayShieldPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.65.dp, accent.copy(alpha = 0.34f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.5.dp),
        ) {
            PerfIcon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SleepOverlayKeyValueRow(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    valueBold: Boolean,
    stacked: Boolean,
) {
    val valueStyle = MaterialTheme.typography.titleMedium.copy(
        fontWeight = if (valueBold) FontWeight.Bold else FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )
    if (stacked) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = labelColor,
            )
            Text(
                text = value,
                style = valueStyle,
                color = valueColor,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = labelColor,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = valueStyle,
                color = valueColor,
                maxLines = 1,
            )
        }
    }
}

internal fun formatSleepRemainingText(remainingSeconds: Long): String {
    val isZh = Locale.getDefault().language == "zh"
    val hours = remainingSeconds / 3600L
    val minutes = (remainingSeconds % 3600L) / 60L
    val seconds = remainingSeconds % 60L
    return when {
        hours > 0L && minutes > 0L -> if (isZh) "${hours}小时${minutes}分" else "${hours}h ${minutes}m"
        hours > 0L -> if (isZh) "${hours}小时" else "${hours}h"
        minutes > 0L -> if (isZh) "${minutes}分${seconds}秒" else "${minutes}m ${seconds}s"
        else -> if (isZh) "${seconds}秒" else "${seconds}s"
    }
}
