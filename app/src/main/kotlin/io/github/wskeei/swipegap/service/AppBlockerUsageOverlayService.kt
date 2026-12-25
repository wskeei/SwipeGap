package io.github.wskeei.swipegap.service

import android.content.Intent
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.ui.component.LiquidGlassButtonHaptic
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayAppIdentityHeader
import io.github.wskeei.swipegap.ui.component.OverlayDesignPolicy
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.AppBlockerUsageOverlayPolicy
import io.github.wskeei.swipegap.util.BarUtils
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.ScreenUtils
import io.github.wskeei.swipegap.util.px
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

internal val APP_BLOCKER_USAGE_OVERLAY_FLAGS =
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_SECURE

class AppBlockerUsageOverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isMounted = false
    private var savedPillPosition: AppBlockerUsageOverlayPolicy.Position? = null

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    internal val windowFlags: Int = APP_BLOCKER_USAGE_OVERLAY_FLAGS

    private var payloadState by mutableStateOf<AppBlockerUsageOverlayContract.OverlayPayload?>(null)
    private var showEndConfirm by mutableStateOf(false)

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val next = AppBlockerUsageOverlayContract.fromIntent(intent)
        val current = AppBlockerEngine.activeUsageSessionFlow.value
        if (next == null || current == null || next.sessionToken != current.sessionToken ||
            next.packageName != current.packageName || next.runtimeGeneration != current.runtimeGeneration ||
            next.runtimeGeneration != sdpRuntimeFeatureCoordinator.currentOwner()?.generation ||
            next.windowEndEpochMs <= System.currentTimeMillis()
        ) {
            if (!isMounted) stopSelfResult(startId)
            return START_NOT_STICKY
        }

        val previous = payloadState
        val isNewTarget = previous == null ||
            previous.targetType != next.targetType ||
            previous.targetId != next.targetId
        payloadState = next
        if (isNewTarget) {
            showEndConfirm = false
            savedPillPosition = null
        }

        if (view == null) {
            mountOverlay(next)
        } else if (isNewTarget && !showEndConfirm) {
            resetPillPosition()
        }
        return START_NOT_STICKY
    }

    private fun mountOverlay(initialPayload: AppBlockerUsageOverlayContract.OverlayPayload) {
        if (view != null) return

        val overlayView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@AppBlockerUsageOverlayService)
            setViewTreeSavedStateRegistryOwner(this@AppBlockerUsageOverlayService)
            setContent {
                AppTheme {
                    val activePayload = payloadState ?: return@AppTheme
                    val horizontalMarginPx = 12.dp.px.roundToInt()
                    val maxPillWidthPx = AppBlockerUsageOverlayPolicy.maxPillWidthPx(
                        screenWidthPx = ScreenUtils.getScreenWidth(),
                        horizontalMarginPx = horizontalMarginPx,
                    )
                    AppBlockerUsageOverlayContent(
                        payload = activePayload,
                        maxPillWidthPx = maxPillWidthPx,
                        showEndConfirm = showEndConfirm,
                        onPillTap = { openEndConfirmScreen() },
                        onDrag = { dx, dy -> updatePillPosition(dx, dy) },
                        onDismissEndConfirm = { closeEndConfirmScreen() },
                        onConfirmEndWindow = {
                            val token = activePayload.sessionToken
                            AppBlockerEngine.endAllowedWindowEarly(token)
                            stopSelf()
                        },
                    )
                }
            }
        }

        val initialPos = getInitialPosition()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            APP_BLOCKER_USAGE_OVERLAY_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            x = initialPos.x
            y = initialPos.y
        }
        view = overlayView
        layoutParams = params
        runCatching {
            windowManager.addView(overlayView, params)
            isMounted = true
        }.onFailure { error ->
            runCatching { windowManager.removeViewImmediate(overlayView) }
            view = null
            layoutParams = null
            isMounted = false
            LogUtils.d("app blocker usage overlay mount rejected", error::class.java.simpleName)
            AppBlockerEngine.onUsageOverlayMountFailed(initialPayload.sessionToken)
            stopSelf()
        }
    }

    private fun openEndConfirmScreen() {
        if (!isMounted || showEndConfirm) return
        val params = layoutParams ?: return
        val overlayView = view ?: return
        savedPillPosition = AppBlockerUsageOverlayPolicy.Position(x = params.x, y = params.y)
        params.width = WindowManager.LayoutParams.MATCH_PARENT
        params.height = WindowManager.LayoutParams.MATCH_PARENT
        params.x = 0
        params.y = 0
        showEndConfirm = true
        runCatching {
            windowManager.updateViewLayout(overlayView, params)
        }.onFailure {
            stopSelf()
        }
    }

    private fun closeEndConfirmScreen() {
        if (!isMounted || !showEndConfirm) return
        showEndConfirm = false
        val params = layoutParams ?: return
        val overlayView = view ?: return
        val target = savedPillPosition ?: getInitialPosition()
        params.width = WindowManager.LayoutParams.WRAP_CONTENT
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        params.x = target.x
        params.y = target.y
        runCatching {
            windowManager.updateViewLayout(overlayView, params)
        }.onFailure {
            stopSelf()
        }
    }

    private fun updatePillPosition(dx: Float, dy: Float) {
        if (showEndConfirm || !isMounted) return
        val params = layoutParams ?: return
        val overlayView = view ?: return
        val screenWidth = ScreenUtils.getScreenWidth()
        val screenHeight = ScreenUtils.getScreenHeight()
        val maxX = (screenWidth - overlayView.width).coerceAtLeast(0)
        val maxY = (screenHeight - overlayView.height).coerceAtLeast(0)
        params.x = (params.x + dx).roundToInt().coerceIn(0, maxX)
        params.y = (params.y + dy).roundToInt().coerceIn(0, maxY)
        savedPillPosition = AppBlockerUsageOverlayPolicy.Position(x = params.x, y = params.y)
        runCatching {
            windowManager.updateViewLayout(overlayView, params)
        }.onFailure {
            stopSelf()
        }
    }

    private fun resetPillPosition() {
        if (!isMounted) return
        val params = layoutParams ?: return
        val overlayView = view ?: return
        val initial = getInitialPosition()
        params.width = WindowManager.LayoutParams.WRAP_CONTENT
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        params.x = initial.x
        params.y = initial.y
        runCatching {
            windowManager.updateViewLayout(overlayView, params)
        }.onFailure {
            stopSelf()
        }
    }

    private fun getInitialPosition(): AppBlockerUsageOverlayPolicy.Position {
        return AppBlockerUsageOverlayPolicy.initialPosition(
            marginPx = 12.dp.px.toInt(),
            statusBarHeightPx = BarUtils.getStatusBarHeight(),
        )
    }

    override fun onDestroy() {
        val token = payloadState?.sessionToken
        if (isMounted) {
            view?.let { runCatching { windowManager.removeView(it) } }
        }
        isMounted = false
        view = null
        layoutParams = null
        savedPillPosition = null
        showEndConfirm = false
        payloadState = null
        token?.let { AppBlockerEngine.onUsageOverlayStopped(it) }
        super.onDestroy()
    }
}

@Composable
internal fun AppBlockerUsageOverlayContent(
    payload: AppBlockerUsageOverlayContract.OverlayPayload,
    maxPillWidthPx: Int,
    showEndConfirm: Boolean,
    initialElapsedMs: Long? = null,
    enableTicker: Boolean = true,
    onPillTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDismissEndConfirm: () -> Unit,
    onConfirmEndWindow: () -> Unit,
) {
    var nowElapsed by remember(payload.sessionToken, initialElapsedMs) {
        mutableLongStateOf(initialElapsedMs ?: SystemClock.elapsedRealtime())
    }
    if (enableTicker) {
        LaunchedEffect(payload.sessionToken) {
            while (true) {
                nowElapsed = SystemClock.elapsedRealtime()
                delay(1_000L)
            }
        }
    }

    val usedMs = AppBlockerUsageOverlayPolicy.elapsedAt(
        baseUsedMs = payload.baseUsedMs,
        segmentStartedElapsedMs = payload.segmentStartedElapsedMs,
        nowElapsedMs = nowElapsed,
        allowedDurationMs = payload.allowedDurationMs,
    )
    val elapsedText = AppBlockerUsageOverlayPolicy.formatElapsedText(usedMs)
    val capText = AppBlockerUsageOverlayPolicy.formatCapText(payload.allowedDurationMs)
    val progress = AppBlockerUsageOverlayPolicy.progressFraction(usedMs, payload.allowedDurationMs)
    val urgency = AppBlockerUsageOverlayPolicy.urgency(usedMs, payload.allowedDurationMs)

    if (showEndConfirm) {
        AppBlockerEndWindowConfirmScreen(
            payload = payload,
            elapsedText = elapsedText,
            capText = capText,
            progress = progress,
            urgency = urgency,
            onDismiss = onDismissEndConfirm,
            onConfirm = onConfirmEndWindow,
        )
    } else {
        AppBlockerElapsedPill(
            targetLabel = payload.targetLabel,
            isGroup = payload.targetType == BlockTimeRule.TARGET_TYPE_GROUP,
            elapsedText = elapsedText,
            capText = capText,
            progress = progress,
            urgency = urgency,
            maxPillWidthPx = maxPillWidthPx,
            onTap = onPillTap,
            onDrag = onDrag,
        )
    }
}

@Composable
private fun AppBlockerElapsedPill(
    targetLabel: String,
    isGroup: Boolean,
    elapsedText: String,
    capText: String?,
    progress: Float?,
    urgency: OverlayDesignPolicy.CountdownUrgency,
    maxPillWidthPx: Int,
    onTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
) {
    val resources = LocalResources.current
    val maxPillWidth = with(LocalDensity.current) { maxPillWidthPx.toDp() }
    val a11y = LocalLiquidGlassAccessibility.current

    val dotColor by animateColorAsState(
        targetValue = when (urgency) {
            OverlayDesignPolicy.CountdownUrgency.Critical -> LiquidGlassColors.DarkRed
            OverlayDesignPolicy.CountdownUrgency.Warning -> LiquidGlassColors.DarkOrange
            OverlayDesignPolicy.CountdownUrgency.Normal -> LiquidGlassColors.DarkGreen
        },
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 250),
        label = "blocker_pill_dot",
    )
    val timeColor by animateColorAsState(
        targetValue = when (urgency) {
            OverlayDesignPolicy.CountdownUrgency.Critical -> Color(0xFFFF8A80)
            OverlayDesignPolicy.CountdownUrgency.Warning -> Color(0xFFFFCA6B)
            OverlayDesignPolicy.CountdownUrgency.Normal -> Color.White
        },
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 250),
        label = "blocker_pill_time",
    )
    val pillFill = if (a11y.reduceTransparency) Color(0xF5141418) else Color(0xD9121216)
    val pillRim = remember {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.44f),
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.26f),
            ),
        )
    }

    // Dynamic Island / Liquid Glass ascending timer pill (FLAG_SECURE on window, no TalkBack live region).
    Surface(
        color = pillFill,
        shape = CircleShape,
        border = BorderStroke(0.75.dp, pillRim),
        shadowElevation = 0.dp,
        modifier = Modifier
            .clickable(
                role = Role.Button,
                onClickLabel = resources.getString(R.string.app_blocker_pill_click_label),
                onClick = onTap,
            )
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            },
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = maxPillWidth)
                .padding(horizontal = 13.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = elapsedText,
                        color = timeColor,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                    )
                    if (capText != null) {
                        Text(
                            text = "/ $capText",
                            color = Color.White.copy(alpha = 0.60f),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(14.dp)
                        .background(Color.White.copy(alpha = 0.24f)),
                )
                if (isGroup) {
                    PerfIcon(
                        imageVector = PerfIcon.Layers,
                        tint = Color.White.copy(alpha = 0.78f),
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = targetLabel,
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (progress != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppBlockerEndWindowConfirmScreen(
    payload: AppBlockerUsageOverlayContract.OverlayPayload,
    elapsedText: String,
    capText: String?,
    progress: Float?,
    urgency: OverlayDesignPolicy.CountdownUrgency,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val resources = LocalResources.current
    val a11y = LocalLiquidGlassAccessibility.current
    val cs = MaterialTheme.colorScheme
    val isGroup = payload.targetType == BlockTimeRule.TARGET_TYPE_GROUP
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    val accentColor = when (urgency) {
        OverlayDesignPolicy.CountdownUrgency.Critical -> cs.error
        OverlayDesignPolicy.CountdownUrgency.Warning -> LiquidGlassColors.DarkOrange
        OverlayDesignPolicy.CountdownUrgency.Normal -> cs.primary
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (a11y.reduceTransparency) 0.76f else 0.54f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onDismiss,
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassOverlayCard(
            modifier = Modifier.clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = {},
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OverlayAppIdentityHeader(
                    title = payload.targetLabel,
                    badgeText = resources.getString(
                        if (isGroup) R.string.app_blocker_pill_group_badge
                        else R.string.app_blocker_pill_app_badge,
                    ),
                    appId = payload.packageName.takeIf { it.isNotBlank() },
                    fallbackIcon = if (isGroup) PerfIcon.Layers else PerfIcon.Schedule,
                    subtitle = resources.getString(R.string.app_blocker_end_window_title),
                    badgeContainerColor = cs.primaryContainer,
                    badgeContentColor = cs.onPrimaryContainer,
                    badgeIcon = if (isGroup) PerfIcon.Layers else PerfIcon.Schedule,
                )

                OverlayInsetPanel(padding = 16.dp) {
                    Text(
                        text = resources.getString(R.string.app_blocker_end_window_elapsed_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = elapsedText,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = cs.onSurface,
                        )
                        Text(
                            text = if (capText != null) {
                                resources.getString(R.string.app_blocker_end_window_cap_label, capText)
                            } else {
                                resources.getString(R.string.app_blocker_end_window_no_cap_label)
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = accentColor,
                            trackColor = cs.surfaceContainerHighest,
                        )
                    }
                    Text(
                        text = resources.getString(
                            R.string.app_blocker_end_window_range_label,
                            payload.windowStartTime,
                            payload.windowEndTime,
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }

                Text(
                    text = if (isGroup && payload.groupMemberCount > 0) {
                        resources.getString(
                            R.string.app_blocker_end_window_group_shared_hint,
                            payload.groupMemberCount,
                            payload.windowEndTime,
                        )
                    } else {
                        resources.getString(
                            R.string.app_blocker_end_window_app_hint,
                            payload.windowEndTime,
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )

                if (payload.activeRuleCount > 1) {
                    Text(
                        text = resources.getString(
                            R.string.app_blocker_end_window_multi_rule_hint,
                            payload.activeRuleCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassTonalButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(resources.getString(R.string.app_blocker_end_window_continue))
                    }
                    LiquidGlassDestructiveButton(
                        onClick = onConfirm,
                        hapticStyle = LiquidGlassButtonHaptic.SOFT_TAP,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(resources.getString(R.string.app_blocker_end_window_confirm))
                    }
                }
            }
        }
    }
}
