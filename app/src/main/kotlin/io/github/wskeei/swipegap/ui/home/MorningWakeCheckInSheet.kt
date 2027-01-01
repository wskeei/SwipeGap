package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.MorningWakeCoordinator
import io.github.wskeei.swipegap.data.MorningCheckIn
import io.github.wskeei.swipegap.data.MorningStatus
import io.github.wskeei.swipegap.data.MorningWakePrompt
import io.github.wskeei.swipegap.data.CheckInKind
import io.github.wskeei.swipegap.data.WakeOffset
import io.github.wskeei.swipegap.data.isValidManualSleep
import io.github.wskeei.swipegap.data.isValidNapCheckIn
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassButtonHaptic
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val DawnOdometerEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val DawnArcSweepEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val DawnExitEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

internal enum class MorningWakeExitAction(val visualDurationMs: Long) {
    NONE(0), CONFIRM_AWAKE(260), SNOOZE(220), SKIP(170), DISMISS(170),
}

/** Claim once at the tap, not after a cancellable visual transition. */
internal class MorningWakeExitLatch {
    var action by mutableStateOf(MorningWakeExitAction.NONE)
        private set

    fun submit(next: MorningWakeExitAction, reduceMotion: Boolean, answer: (Long) -> Unit): Boolean {
        if (action != MorningWakeExitAction.NONE || next == MorningWakeExitAction.NONE) return false
        action = next
        answer(if (reduceMotion) 0L else next.visualDurationMs)
        return true
    }
}

@Immutable
internal data class MorningWakeCheckInUiState(
    val greeting: String,
    val estimatedBedtimeAt: Instant,
    val selectedWakeTimeAt: Instant,
    val zone: ZoneId,
    val selectedOffset: WakeOffset,
    val valid: Boolean,
    val autoEstimateEnabled: Boolean,
    val isPreview: Boolean = false,
    val nap: Boolean = false,
) {
    val skipLabelRes get() = if (!nap) {
        R.string.morning_skip_once
    } else if (isPreview || autoEstimateEnabled) {
        R.string.morning_skip
    } else {
        R.string.morning_skip_today
    }
    val sleepDurationMinutes get() = Duration.between(estimatedBedtimeAt, selectedWakeTimeAt).toMinutes()
}

@Immutable
private data class DawnSanctuaryPalette(
    val isDark: Boolean,
    val scrimColor: Color,
    val sleepyVeilColor: Color,
    val cardBase: Color,
    val cardTopTint: Color,
    val cardMidTint: Color,
    val cardBottomTint: Color,
    val sunGlow: Color,
    val twilightGlow: Color,
    val borderTop: Color,
    val borderMid: Color,
    val borderBottom: Color,
    val shadowColor: Color,
    val arcStart: Color,
    val arcMid: Color,
    val arcEnd: Color,
    val sunAccent: Color,
    val bedtimeAccent: Color,
    val summaryPillBg: Color,
    val summaryPillBorder: Color,
    val summaryPillText: Color,
    val chipSelectedBg: Color,
    val chipSelectedFg: Color,
    val chipUnselectedBg: Color,
    val chipUnselectedBorder: Color,
    val trayBg: Color,
    val trayBorder: Color,
    val stepperPodBg: Color,
    val stepperBtnBg: Color,
    val primaryBtnBg: Color,
    val primaryBtnFg: Color,
    val secondaryBtnBg: Color,
    val closeBtnBg: Color,
)

@Composable
private fun rememberDawnPalette(): DawnSanctuaryPalette {
    val isDark = LocalDarkTheme.current
    val glassPalette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val reduceTransparency = a11y.reduceTransparency
    return remember(isDark, reduceTransparency, glassPalette) {
        if (isDark) {
            DawnSanctuaryPalette(
                isDark = true,
                scrimColor = Color(0xFF070812).copy(alpha = if (reduceTransparency) 0.72f else 0.56f),
                sleepyVeilColor = Color(0xFF0C1232),
                cardBase = if (reduceTransparency) Color(0xFF1A1B24) else Color(0xF5151722),
                cardTopTint = Color(0xFF2B222E),
                cardMidTint = Color(0xFF1A1D2B),
                cardBottomTint = Color(0xFF13151E),
                sunGlow = Color(0xFFF4AD42),
                twilightGlow = Color(0xFF6B6AE8),
                borderTop = Color(0x52F6C56E),
                borderMid = Color(0x28FFFFFF),
                borderBottom = Color(0x16FFFFFF),
                shadowColor = Color(0x99000000),
                arcStart = Color(0xFF706EEB),
                arcMid = Color(0xFFE9963A),
                arcEnd = Color(0xFFF8CB72),
                sunAccent = Color(0xFFF5B74F),
                bedtimeAccent = Color(0xFF9C9BF6),
                summaryPillBg = Color(0x24F4AD42),
                summaryPillBorder = Color(0x3DF5B74F),
                summaryPillText = Color(0xFFFBE2B4),
                chipSelectedBg = Color(0xFFE89A2C),
                chipSelectedFg = Color(0xFF1B1204),
                chipUnselectedBg = Color(0x1CFFFFFF),
                chipUnselectedBorder = Color(0x22FFFFFF),
                trayBg = Color(0x14FFFFFF),
                trayBorder = Color(0x1EFFFFFF),
                stepperPodBg = Color(0x18FFFFFF),
                stepperBtnBg = Color(0x24FFFFFF),
                primaryBtnBg = Color(0xFFE89A2C),
                primaryBtnFg = Color(0xFF1B1204),
                secondaryBtnBg = Color(0x22FFFFFF),
                closeBtnBg = Color(0x1EFFFFFF),
            )
        } else {
            DawnSanctuaryPalette(
                isDark = false,
                scrimColor = Color(0xFF1C140C).copy(alpha = if (reduceTransparency) 0.46f else 0.34f),
                sleepyVeilColor = Color(0xFF1C234A),
                cardBase = if (reduceTransparency) Color(0xFFFFFDFB) else Color(0xFAFFFDFB),
                cardTopTint = Color(0xFFFFF2E4),
                cardMidTint = Color(0xFFFFFAF4),
                cardBottomTint = Color(0xFFFFFFFF),
                sunGlow = Color(0xFFF59E0B),
                twilightGlow = Color(0xFF6366F1),
                borderTop = Color(0xFAFFFFFF),
                borderMid = Color(0x3AD97706),
                borderBottom = Color(0x1A000000),
                shadowColor = Color(0x2E3D2205),
                arcStart = Color(0xFF6366F1),
                arcMid = Color(0xFFEA8A24),
                arcEnd = Color(0xFFF5B638),
                sunAccent = Color(0xFFC25B0A),
                bedtimeAccent = Color(0xFF5856D6),
                summaryPillBg = Color(0x18E88B22),
                summaryPillBorder = Color(0x33D97706),
                summaryPillText = Color(0xFF8C4106),
                chipSelectedBg = Color(0xFFC25B0A),
                chipSelectedFg = Color(0xFFFFFFFF),
                chipUnselectedBg = Color(0x0D1C1C1E),
                chipUnselectedBorder = Color(0x16000000),
                trayBg = Color(0x0B8C4106),
                trayBorder = Color(0x1EBF630A),
                stepperPodBg = Color(0xCCFFFFFF),
                stepperBtnBg = Color(0x141C1C1E),
                primaryBtnBg = Color(0xFFC25B0A),
                primaryBtnFg = Color(0xFFFFFFFF),
                secondaryBtnBg = Color(0xFFF2EDE7),
                closeBtnBg = Color(0x0F1C1C1E),
            )
        }
    }
}

private fun morningGreetingResId(hour: Int): Int = when {
    hour < 6 -> R.string.morning_greeting_early
    hour < 10 -> R.string.morning_greeting
    else -> R.string.morning_greeting_late
}

@Composable
private fun ClearDialogDefaultDim() {
    val view = LocalView.current
    SideEffect {
        runCatching {
            (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
        }
    }
}

@Composable
internal fun MorningWakeDialog() {
    val current by MorningWakeCoordinator.foregroundPrompt.collectAsState()
    val prompt = current ?: return
    var dismissTrigger by remember(prompt) { mutableIntStateOf(0) }
    Dialog(
        onDismissRequest = { dismissTrigger++ },
        properties = DialogProperties(
            securePolicy = SecureFlagPolicy.SecureOn,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        ClearDialogDefaultDim()
        key(prompt) {
            MorningWakeContent(
                prompt = prompt,
                externalDismissTrigger = dismissTrigger,
            )
        }
    }
}

@Composable
internal fun MorningWakePreview(nap: Boolean = false, onDismiss: () -> Unit) {
    val sample = remember(nap) {
        val zone = ZoneId.systemDefault()
        val date = LocalDate.now(zone)
        if (nap) return@remember MorningCheckIn(
            date, zone, date.atTime(13, 0).atZone(zone).toInstant(),
            date.atTime(13, 40).atZone(zone).toInstant(), kind = CheckInKind.NAP_WAKE,
            napDeadline = date.atTime(16, 0).atZone(zone).toInstant(),
        )
        val morning = date.atTime(7, 30).atZone(zone).toInstant()
        MorningCheckIn(date, zone, morning.minusSeconds(8 * 3600), morning)
    }
    var dismissTrigger by remember { mutableIntStateOf(0) }
    Dialog(
        onDismissRequest = { dismissTrigger++ },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        ClearDialogDefaultDim()
        MorningWakeContent(
            prompt = MorningWakePrompt(sample, autoEstimateEnabled = true),
            previewDismiss = onDismiss,
            externalDismissTrigger = dismissTrigger,
        )
    }
}

internal fun dispatchWakeAnswer(
    previewDismiss: (() -> Unit)?,
    dismissAfterAnimation: (() -> Unit) -> Unit,
    save: () -> Unit,
) {
    if (previewDismiss != null) dismissAfterAnimation(previewDismiss) else save()
}

@Composable
internal fun MorningWakeContent(
    prompt: MorningWakePrompt,
    previewDismiss: (() -> Unit)? = null,
    externalDismissTrigger: Int = 0,
    isWindowBlurActive: Boolean = false,
) {
    val check = prompt.check
    val previewScope = rememberCoroutineScope()
    fun answer(status: MorningStatus, keepVisibleMs: Long, wake: Instant? = null) {
        dispatchWakeAnswer(
            previewDismiss,
            dismissAfterAnimation = { dismiss -> previewScope.launch { delay(keepVisibleMs); dismiss() } },
            save = { MorningWakeCoordinator.answer(prompt, status, wake, keepVisibleMs) },
        )
    }
    val now = if (previewDismiss != null) check.observedAt else Instant.now()
    val baseTime = if (check.kind == CheckInKind.NIGHT_WAKE) check.observedAt else now
    var offset by remember(check) { mutableStateOf(WakeOffset.JustNow) }
    var custom by remember(check) { mutableStateOf(baseTime) }
    val wake = offset.resolve(baseTime, custom, check.kind) ?: baseTime
    val greetingHour = remember(check, previewDismiss) {
        baseTime.atZone(check.zone).toLocalTime().hour
    }
    MorningWakeCheckInSheet(
        state = MorningWakeCheckInUiState(
            nap = check.kind == CheckInKind.NAP_WAKE,
            greeting = stringResource(if (check.kind == CheckInKind.NAP_WAKE) R.string.nap_greeting
                else morningGreetingResId(greetingHour)),
            estimatedBedtimeAt = check.bedtimeAt,
            selectedWakeTimeAt = wake,
            zone = check.zone,
            selectedOffset = offset,
            valid = if (check.kind == CheckInKind.NAP_WAKE) isValidNapCheckIn(check, wake, now)
                else isValidManualSleep(check.date, check.bedtimeAt, wake, check.zone, now),
            autoEstimateEnabled = prompt.autoEstimateEnabled,
            isPreview = previewDismiss != null,
        ),
        onSelectOffset = { next ->
            if (next == WakeOffset.Custom && offset != WakeOffset.Custom) {
                custom = wake
            }
            offset = next
        },
        onSelectCustomTime = { custom = check.date.atTime(it).atZone(check.zone).toInstant() },
        onConfirmAwake = {
            answer(MorningStatus.CONFIRMED, it, wake)
        },
        onSnooze = { answer(MorningStatus.SNOOZED, it) },
        onSkip = { answer(MorningStatus.SKIPPED, it) },
        onDismissWithoutAction = { answer(MorningStatus.PENDING, it) },
        externalDismissTrigger = externalDismissTrigger,
        isWindowBlurActive = isWindowBlurActive,
    )
}

private class WakeTimeRollTracker(
    var lastWake: Instant,
    var direction: Int = 1,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MorningWakeCheckInSheet(
    state: MorningWakeCheckInUiState,
    onSelectOffset: (WakeOffset) -> Unit,
    onSelectCustomTime: (LocalTime) -> Unit,
    onConfirmAwake: (Long) -> Unit,
    onSnooze: (Long) -> Unit,
    onSkip: (Long) -> Unit,
    onDismissWithoutAction: (Long) -> Unit,
    externalDismissTrigger: Int = 0,
    isWindowBlurActive: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val a11y = LocalLiquidGlassAccessibility.current
    val reduceMotion = a11y.reduceMotion
    val base = rememberDawnPalette()
    val dawn = if (!state.nap) base else remember(base) {
        if (base.isDark) {
            base.copy(
                sleepyVeilColor = Color(0xFF261A0D),
                cardTopTint = Color(0xFF3A2814),
                cardMidTint = Color(0xFF1F1A14),
                cardBottomTint = Color(0xFF151310),
                sunGlow = Color(0xFFFCD34D),
                twilightGlow = Color(0xFFE8913A),
                borderTop = Color(0x5CFCD34D),
                borderMid = Color(0x2CF5B74F),
                arcStart = Color(0xFFEA8A3C),
                arcMid = Color(0xFFF5B74F),
                arcEnd = Color(0xFFFDE68A),
                sunAccent = Color(0xFFFCD34D),
                bedtimeAccent = Color(0xFFFDBA74),
                summaryPillBg = Color(0x26FCD34D),
                summaryPillBorder = Color(0x48FCD34D),
                summaryPillText = Color(0xFFFEF3C7),
                chipSelectedBg = Color(0xFFF5B74F),
                chipSelectedFg = Color(0xFF231604),
                trayBg = Color(0x16FCD34D),
                trayBorder = Color(0x2CFCD34D),
                primaryBtnBg = Color(0xFFF5B74F),
                primaryBtnFg = Color(0xFF231604),
            )
        } else {
            base.copy(
                sleepyVeilColor = Color(0xFF3A240C),
                cardTopTint = Color(0xFFFFF2D6),
                cardMidTint = Color(0xFFFFFAF0),
                cardBottomTint = Color(0xFFFFFFFF),
                sunGlow = Color(0xFFF59E0B),
                twilightGlow = Color(0xFFFB923C),
                borderMid = Color(0x3ED97706),
                arcStart = Color(0xFFD97706),
                arcMid = Color(0xFFF59E0B),
                arcEnd = Color(0xFFFBBF24),
                sunAccent = Color(0xFFB45309),
                bedtimeAccent = Color(0xFFC25B0A),
                summaryPillBg = Color(0x1AD97706),
                summaryPillBorder = Color(0x3AD97706),
                summaryPillText = Color(0xFF92400E),
                chipSelectedBg = Color(0xFFB45309),
                chipSelectedFg = Color.White,
                trayBg = Color(0x10D97706),
                trayBorder = Color(0x28D97706),
                primaryBtnBg = Color(0xFFB45309),
                primaryBtnFg = Color.White,
            )
        }
    }
    val scope = rememberCoroutineScope()

    val clockFormatter = remember(state.zone) {
        DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withZone(state.zone)
    }

    val wakeZoned = state.selectedWakeTimeAt.atZone(state.zone)
    val bedZoned = state.estimatedBedtimeAt.atZone(state.zone)
    val wakeText = clockFormatter.format(state.selectedWakeTimeAt)
    val hasBedtime = state.estimatedBedtimeAt.epochSecond > 0L &&
        state.estimatedBedtimeAt < state.selectedWakeTimeAt
    val durationMinutes = state.sleepDurationMinutes
    val summaryText = when {
        !state.valid -> stringResource(if (state.nap) R.string.nap_check_invalid else R.string.morning_invalid)
        hasBedtime && durationMinutes > 0L -> {
            val bedText = clockFormatter.format(state.estimatedBedtimeAt)
            val durationText = sleepCompactDurationLabel(durationMinutes)
            if (state.nap) {
                stringResource(R.string.nap_check_summary, bedText, wakeText, durationText)
            } else if (bedZoned.toLocalDate() < wakeZoned.toLocalDate()) {
                stringResource(R.string.morning_sleep_summary_prev_night, bedText, durationText)
            } else {
                stringResource(R.string.morning_sleep_summary, bedText, durationText)
            }
        }
        else -> stringResource(if (state.nap) R.string.nap_check_ready_hint else R.string.morning_ready_hint)
    }

    // Track wake time roll direction: earlier -> roll downward (-1), later -> roll upward (+1)
    val wakeRollTracker = remember { WakeTimeRollTracker(state.selectedWakeTimeAt) }
    if (wakeRollTracker.lastWake != state.selectedWakeTimeAt) {
        wakeRollTracker.direction = if (state.selectedWakeTimeAt.isBefore(wakeRollTracker.lastWake)) -1 else 1
        wakeRollTracker.lastWake = state.selectedWakeTimeAt
    }
    val wakeRollDirection = wakeRollTracker.direction

    // ---- Entrance & Exit Choreography State ----
    val latch = remember { MorningWakeExitLatch() }
    val exitAction = latch.action
    val isExiting = exitAction != MorningWakeExitAction.NONE

    val scrimAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val cardEnter = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val band0 = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val band1 = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val band2 = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val band3 = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val arcSweep = remember { Animatable(if (reduceMotion) 1f else 0f) }

    // Exit choreography animatables
    val exitProgress = remember { Animatable(0f) }
    val confirmBloom = remember { Animatable(0f) }
    val confirmCheckScale = remember { Animatable(1f) }
    val sleepyVeil = remember { Animatable(0f) }

    // Velvet Dawn Entrance + subtle palm-landing entrance haptic
    LaunchedEffect(Unit) {
        if (reduceMotion) {
            scrimAlpha.snapTo(1f)
            cardEnter.snapTo(1f)
            band0.snapTo(1f)
            band1.snapTo(1f)
            band2.snapTo(1f)
            band3.snapTo(1f)
            arcSweep.snapTo(1f)
            MorningWakeHaptics.play(context, view, MorningWakeHapticPolicy.Cue.DAWN_ENTRANCE)
            return@LaunchedEffect
        }

        launch {
            scrimAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            )
        }
        launch {
            cardEnter.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
            )
        }
        // Subtle velvet entrance haptic right as card begins settling into palm
        launch {
            delay(55L)
            if (exitAction == MorningWakeExitAction.NONE) {
                MorningWakeHaptics.play(context, view, MorningWakeHapticPolicy.Cue.DAWN_ENTRANCE)
            }
        }
        // Compact 38ms staggered bands: Greeting -> Arc & Clock -> Offset Chips -> Action CTAs
        launch {
            band0.animateTo(1f, tween(durationMillis = 220, easing = DawnOdometerEasing))
        }
        launch {
            delay(38L)
            band1.animateTo(1f, tween(durationMillis = 240, easing = DawnOdometerEasing))
        }
        launch {
            delay(50L)
            arcSweep.animateTo(1f, tween(durationMillis = 560, easing = DawnArcSweepEasing))
        }
        launch {
            delay(76L)
            band2.animateTo(1f, tween(durationMillis = 230, easing = DawnOdometerEasing))
        }
        launch {
            delay(114L)
            band3.animateTo(1f, tween(durationMillis = 240, easing = DawnOdometerEasing))
        }
    }

    fun triggerExit(action: MorningWakeExitAction, callback: (Long) -> Unit) {
        if (!latch.submit(action, reduceMotion, callback)) return
        val cue = when (action) {
            MorningWakeExitAction.CONFIRM_AWAKE -> MorningWakeHapticPolicy.Cue.SUNRISE_CONFIRM
            MorningWakeExitAction.SNOOZE -> MorningWakeHapticPolicy.Cue.SLEEPY_LULLABY
            MorningWakeExitAction.SKIP,
            MorningWakeExitAction.DISMISS,
            MorningWakeExitAction.NONE,
            -> MorningWakeHapticPolicy.Cue.DISMISS_SOFT
        }
        MorningWakeHaptics.play(context, view, cue)

        if (reduceMotion) return

        scope.launch {
            when (action) {
                MorningWakeExitAction.CONFIRM_AWAKE -> {
                    // Phase-locked to SUNRISE_CONFIRM rising double-beat (0ms tap -> 65ms full beat)
                    launch {
                        confirmBloom.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 240, easing = DawnArcSweepEasing),
                        )
                    }
                    launch {
                        confirmCheckScale.animateTo(1.28f, spring(dampingRatio = 0.56f, stiffness = 620f))
                        confirmCheckScale.animateTo(1.06f, tween(durationMillis = 90))
                    }
                    delay(105L)
                    launch {
                        scrimAlpha.animateTo(0f, tween(durationMillis = 155, easing = DawnExitEasing))
                    }
                    exitProgress.animateTo(1f, tween(durationMillis = 155, easing = DawnExitEasing))
                }

                MorningWakeExitAction.SNOOZE -> {
                    // Phase-locked to SLEEPY_LULLABY descending double-breath (0ms -> 88ms)
                    launch {
                        sleepyVeil.animateTo(1f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
                    }
                    launch {
                        scrimAlpha.animateTo(0f, tween(durationMillis = 220, easing = DawnExitEasing))
                    }
                    exitProgress.animateTo(1f, tween(durationMillis = 220, easing = DawnExitEasing))
                }

                MorningWakeExitAction.SKIP,
                MorningWakeExitAction.DISMISS,
                MorningWakeExitAction.NONE,
                -> {
                    launch {
                        scrimAlpha.animateTo(0f, tween(durationMillis = 170, easing = DawnExitEasing))
                    }
                    exitProgress.animateTo(1f, tween(durationMillis = 170, easing = DawnExitEasing))
                }
            }
        }
    }

    // Handle external dismiss requests (hardware Back in Overlay Service or Dialog onDismissRequest)
    var lastHandledDismissTrigger by remember { mutableIntStateOf(externalDismissTrigger) }
    LaunchedEffect(externalDismissTrigger) {
        if (externalDismissTrigger != lastHandledDismissTrigger) {
            lastHandledDismissTrigger = externalDismissTrigger
            triggerExit(MorningWakeExitAction.DISMISS, onDismissWithoutAction)
        }
    }

    // Subtle calm dawn ambient breathing (strictly disabled when reduceMotion == true)
    val ambientBreath = if (reduceMotion) {
        null
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "dawn_ambient_breath")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dawn_breath_phase",
        )
    }

    val cardShape = RoundedCornerShape(28.dp)
    val cardGradient = Brush.verticalGradient(
        colors = listOf(dawn.cardTopTint, dawn.cardMidTint, dawn.cardBottomTint),
    )
    val cardBorder = BorderStroke(
        width = 0.9.dp,
        brush = Brush.verticalGradient(
            colors = listOf(dawn.borderTop, dawn.borderMid, dawn.borderBottom),
        ),
    )
    val effectiveScrimColor = if (isWindowBlurActive && !a11y.reduceTransparency) {
        dawn.scrimColor.copy(alpha = dawn.scrimColor.alpha * 0.72f)
    } else {
        dawn.scrimColor
    }

    val enterRisePx = with(density) { 36.dp.toPx() }
    val confirmLiftPx = with(density) { 22.dp.toPx() }
    val snoozeSinkPx = with(density) { 26.dp.toPx() }
    val dismissDriftPx = with(density) { 12.dp.toPx() }
    val bandRisePx = with(density) { 11.dp.toPx() }

    val backdropInteraction = remember { MutableInteractionSource() }
    val cardTapSwallow = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(effectiveScrimColor.copy(alpha = effectiveScrimColor.alpha * scrimAlpha.value)) }
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                enabled = !isExiting,
                onClick = { triggerExit(MorningWakeExitAction.DISMISS, onDismissWithoutAction) },
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val compactViewport = maxHeight < 660.dp
        val isCustomExpanded = state.selectedOffset == WakeOffset.Custom
        Box(
            modifier = Modifier
                .widthIn(max = 404.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val enterP = cardEnter.value
                    val exitP = exitProgress.value
                    val enterScale = 0.94f + 0.06f * enterP
                    val exitScale = when (exitAction) {
                        MorningWakeExitAction.CONFIRM_AWAKE -> 1f + 0.024f * exitP
                        MorningWakeExitAction.SNOOZE -> 1f - 0.042f * exitP
                        MorningWakeExitAction.SKIP,
                        MorningWakeExitAction.DISMISS,
                        -> 1f - 0.032f * exitP
                        MorningWakeExitAction.NONE -> 1f
                    }
                    val exitTranslateY = when (exitAction) {
                        MorningWakeExitAction.CONFIRM_AWAKE -> -confirmLiftPx * exitP
                        MorningWakeExitAction.SNOOZE -> snoozeSinkPx * exitP
                        MorningWakeExitAction.SKIP,
                        MorningWakeExitAction.DISMISS,
                        -> dismissDriftPx * exitP
                        MorningWakeExitAction.NONE -> 0f
                    }
                    val enterAlpha = (enterP * 1.45f).coerceIn(0f, 1f)
                    scaleX = enterScale * exitScale
                    scaleY = enterScale * exitScale
                    translationY = enterRisePx * (1f - enterP) + exitTranslateY
                    alpha = (enterAlpha * (1f - exitP)).coerceIn(0f, 1f)
                }
                .shadow(
                    elevation = if (dawn.isDark) 22.dp else 16.dp,
                    shape = cardShape,
                    clip = false,
                    ambientColor = dawn.shadowColor,
                    spotColor = dawn.shadowColor,
                )
                .clip(cardShape)
                .background(dawn.cardBase)
                .then(if (a11y.reduceTransparency) Modifier else Modifier.background(cardGradient))
                .border(cardBorder, cardShape)
                .clickable(
                    interactionSource = cardTapSwallow,
                    indication = null,
                    onClick = {},
                ),
        ) {
            if (!a11y.reduceTransparency) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val bloomBoost = confirmBloom.value
                    val glowBreath = (ambientBreath?.value ?: 0f) * 0.035f
                    // Warm dawn horizon glow in upper center (gently breathes & blooms on confirm)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                dawn.sunGlow.copy(
                                    alpha = ((if (dawn.isDark) 0.16f else 0.15f) + glowBreath + bloomBoost * 0.20f)
                                        .coerceIn(0f, 0.42f),
                                ),
                                dawn.sunGlow.copy(
                                    alpha = ((if (dawn.isDark) 0.05f else 0.04f) + bloomBoost * 0.08f)
                                        .coerceIn(0f, 0.20f),
                                ),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.15f),
                            radius = size.width * (0.72f + bloomBoost * 0.18f),
                        ),
                        radius = size.width * (0.72f + bloomBoost * 0.18f),
                        center = Offset(size.width * 0.5f, size.height * 0.15f),
                    )
                    // Whisper of nocturnal twilight at top-left to mirror SleepGuardPage
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                dawn.twilightGlow.copy(alpha = if (dawn.isDark) 0.10f else 0.05f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.08f, size.height * 0.06f),
                            radius = size.width * 0.48f,
                        ),
                        radius = size.width * 0.48f,
                        center = Offset(size.width * 0.08f, size.height * 0.06f),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = if (reduceMotion) {
                            LiquidGlassMotion.gentleSpring(reduceMotion = true)
                        } else {
                            spring<IntSize>(dampingRatio = 0.84f, stiffness = 360f)
                        },
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = 20.dp,
                        vertical = if (compactViewport && isCustomExpanded) 14.dp else 18.dp,
                    ),
            ) {
                // Band 0: Header — preview badge, warm time-of-day greeting, and tactile close pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = band0.value
                            alpha = p
                            translationY = bandRisePx * (1f - p)
                        },
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.isPreview) {
                            Surface(
                                shape = CircleShape,
                                color = dawn.summaryPillBg,
                                border = BorderStroke(0.6.dp, dawn.summaryPillBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.5.dp)
                                            .clip(CircleShape)
                                            .background(dawn.sunAccent),
                                    )
                                    Text(
                                        text = stringResource(R.string.morning_preview_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = dawn.summaryPillText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                        }
                        Text(
                            text = state.greeting,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                            ),
                            color = cs.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = stringResource(if (state.nap) R.string.nap_subtitle else R.string.morning_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val closeDesc = stringResource(R.string.morning_close)
                    val closeInteraction = remember { MutableInteractionSource() }
                    val closePressed by closeInteraction.collectIsPressedAsState()
                    val closeScale by animateFloatAsState(
                        targetValue = LiquidGlassPolicy.pressScaleTarget(
                            pressed = closePressed && !isExiting,
                            reduceMotion = reduceMotion,
                        ),
                        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
                        label = "dawn_close_scale",
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .graphicsLayer {
                                scaleX = closeScale
                                scaleY = closeScale
                            }
                            .clip(CircleShape)
                            .background(dawn.closeBtnBg)
                            .border(0.6.dp, dawn.chipUnselectedBorder, CircleShape)
                            .clickable(
                                interactionSource = closeInteraction,
                                indication = null,
                                enabled = !isExiting,
                                role = Role.Button,
                            ) {
                                triggerExit(MorningWakeExitAction.DISMISS, onDismissWithoutAction)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Close,
                            modifier = Modifier.size(16.dp),
                            tint = cs.onSurfaceVariant,
                            contentDescription = closeDesc,
                        )
                    }
                }

                Spacer(Modifier.height(if (compactViewport && isCustomExpanded) 4.dp else 8.dp))

                // Band 1: Centerpiece Sunrise / Warm Afternoon Horizon Arc Stage + Mechanical Odometer Clock + Summary Pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = band1.value
                            alpha = p
                            translationY = bandRisePx * (1f - p)
                        },
                ) {
                    DawnSunriseArcHero(
                        wakeText = wakeText,
                        rollDirection = wakeRollDirection,
                        summaryText = summaryText,
                        valid = state.valid,
                        hasBedtimeSummary = state.valid && hasBedtime && durationMinutes > 0L,
                        sleepDurationMinutes = durationMinutes,
                        isNap = state.nap,
                        compact = compactViewport && isCustomExpanded,
                        readArcEntrance = { arcSweep.value },
                        readAmbientBreath = { ambientBreath?.value ?: 0f },
                        readConfirmBloom = { confirmBloom.value },
                        dawn = dawn,
                        reduceMotion = reduceMotion,
                    )
                }

                Spacer(Modifier.height(if (compactViewport && isCustomExpanded) 10.dp else 14.dp))

                // Band 2: Zero-friction 4-chip quick wake offset row + smooth inline custom time adjuster
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = band2.value
                            alpha = p
                            translationY = bandRisePx * (1f - p)
                        },
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        WakeOffset.entries.forEach { option ->
                            val labelRes = when (option) {
                                WakeOffset.JustNow -> R.string.morning_now
                                WakeOffset.Minus15m -> if (state.nap) R.string.nap_10 else R.string.morning_15
                                WakeOffset.Minus30m -> if (state.nap) R.string.nap_20 else R.string.morning_30
                                WakeOffset.Custom -> R.string.morning_custom
                            }
                            DawnOffsetChip(
                                label = stringResource(labelRes),
                                selected = state.selectedOffset == option,
                                showClockIcon = option == WakeOffset.Custom,
                                enabled = !isExiting,
                                dawn = dawn,
                                reduceMotion = reduceMotion,
                                onClick = {
                                    MorningWakeHaptics.play(
                                        context = context,
                                        view = view,
                                        cue = MorningWakeHapticPolicy.Cue.OFFSET_CHIP,
                                    )
                                    onSelectOffset(option)
                                },
                            )
                        }
                    }

                    // Pure inline custom wake time adjuster (safe inside Overlay Service & Dialog)
                    AnimatedVisibility(
                        visible = state.selectedOffset == WakeOffset.Custom,
                        enter = if (reduceMotion) {
                            fadeIn()
                        } else {
                            expandVertically(
                                animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
                            ) + fadeIn(tween(durationMillis = 200))
                        },
                        exit = if (reduceMotion) {
                            fadeOut()
                        } else {
                            shrinkVertically(
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
                            ) + fadeOut(tween(durationMillis = 150))
                        },
                    ) {
                        DawnInlineTimeAdjuster(
                            currentTime = wakeZoned.toLocalTime(),
                            enabled = !isExiting,
                            dawn = dawn,
                            reduceMotion = reduceMotion,
                            onSelectTime = onSelectCustomTime,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }

                Spacer(Modifier.height(if (compactViewport && isCustomExpanded) 12.dp else 18.dp))

                // Band 3: Action buttons — Sunrise Confirm, Sleepy Lullaby, Quiet Skip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = band3.value
                            alpha = p
                            translationY = bandRisePx * (1f - p)
                        },
                ) {
                    // Tier 1: Primary warm tactile CTA (custom SUNRISE_CONFIRM haptic & bloom choreography)
                    LiquidGlassButton(
                        onClick = {
                            triggerExit(MorningWakeExitAction.CONFIRM_AWAKE, onConfirmAwake)
                        },
                        enabled = state.valid && !isExiting,
                        containerColor = dawn.primaryBtnBg,
                        contentColor = dawn.primaryBtnFg,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
                        hapticStyle = LiquidGlassButtonHaptic.NONE,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Check,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer {
                                    scaleX = confirmCheckScale.value
                                    scaleY = confirmCheckScale.value
                                },
                            contentDescription = null,
                        )
                        Text(
                            text = stringResource(if (state.nap) R.string.nap_confirm else R.string.morning_confirm),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(9.dp))

                    // Tier 2: Gentle snooze glass CTA (custom SLEEPY_LULLABY haptic & twilight sink)
                    LiquidGlassButton(
                        onClick = {
                            triggerExit(MorningWakeExitAction.SNOOZE, onSnooze)
                        },
                        enabled = !isExiting,
                        containerColor = dawn.secondaryBtnBg,
                        contentColor = cs.onSurface,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        hapticStyle = LiquidGlassButtonHaptic.NONE,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PerfIcon(
                            imageVector = if (state.nap) PerfIcon.Schedule else PerfIcon.DarkMode,
                            modifier = Modifier.size(16.dp),
                            tint = dawn.bedtimeAccent,
                            contentDescription = null,
                        )
                        Text(
                            text = stringResource(if (state.nap) R.string.nap_snooze else R.string.morning_snooze),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    // Tier 3: Quiet text escape to automatic estimation
                    val skipInteraction = remember { MutableInteractionSource() }
                    val skipPressed by skipInteraction.collectIsPressedAsState()
                    val skipScale by animateFloatAsState(
                        targetValue = LiquidGlassPolicy.pressScaleTarget(
                            pressed = skipPressed && !isExiting,
                            reduceMotion = reduceMotion,
                        ),
                        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
                        label = "dawn_skip_scale",
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .defaultMinSize(minHeight = 40.dp)
                            .graphicsLayer {
                                scaleX = skipScale
                                scaleY = skipScale
                            }
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = skipInteraction,
                                indication = null,
                                enabled = !isExiting,
                                role = Role.Button,
                            ) {
                                triggerExit(MorningWakeExitAction.SKIP, onSkip)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(state.skipLabelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Whisper-soft nocturnal indigo veil that gently settles on "Sleep a bit more" exit
            if (sleepyVeil.value > 0.001f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(dawn.sleepyVeilColor.copy(alpha = sleepyVeil.value * 0.24f)),
                )
            }
        }
    }
}

@Composable
private fun DawnSunriseArcHero(
    wakeText: String,
    rollDirection: Int,
    summaryText: String,
    valid: Boolean,
    hasBedtimeSummary: Boolean,
    sleepDurationMinutes: Long,
    isNap: Boolean,
    compact: Boolean,
    readArcEntrance: () -> Float,
    readAmbientBreath: () -> Float,
    readConfirmBloom: () -> Float,
    dawn: DawnSanctuaryPalette,
    reduceMotion: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val trackColor = cs.onSurface.copy(alpha = if (dawn.isDark) 0.12f else 0.08f)
    val tickColor = cs.onSurfaceVariant.copy(alpha = if (dawn.isDark) 0.28f else 0.20f)
    val horizonColor = dawn.sunAccent.copy(alpha = if (dawn.isDark) 0.24f else 0.18f)
    val errorAccent = cs.error

    val targetProgress = when {
        !valid -> 0.22f
        hasBedtimeSummary && isNap -> (sleepDurationMinutes / 120f).coerceIn(0.28f, 0.92f)
        hasBedtimeSummary -> (sleepDurationMinutes / 540f).coerceIn(0.30f, 0.94f)
        else -> 0.62f
    }
    val animatedTargetProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (reduceMotion) {
            LiquidGlassMotion.fluidSpring(reduceMotion = true)
        } else {
            spring(dampingRatio = 0.78f, stiffness = 360f)
        },
        label = "dawn_arc_progress",
    )
    val heroA11y = stringResource(
        if (isNap) R.string.nap_hero_a11y else R.string.morning_hero_a11y,
        wakeText,
        summaryText,
    )
    val stageHeight = if (compact) 128.dp else 148.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = heroA11y },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stageHeight),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeight),
            ) {
                val arcEntranceProgress = readArcEntrance()
                val ambientBreath = readAmbientBreath()
                val confirmBloom = readConfirmBloom()
                val drawnProgress = (animatedTargetProgress * arcEntranceProgress).coerceIn(0f, 1f)
                val strokePx = if (compact) 8.dp.toPx() else 9.dp.toPx()
                val horizonY = size.height - 6.dp.toPx()
                val radius = minOf(
                    (size.width - 36.dp.toPx()) / 2f,
                    horizonY - 18.dp.toPx(),
                ).coerceAtLeast(52.dp.toPx())
                val center = Offset(size.width / 2f, horizonY)
                val arcTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                val startAngle = 180f
                val totalSweep = 180f

                // Warm afternoon sunlit zenith dome glow behind the arch (for naps)
                if (isNap && valid) {
                    val domeRadius = radius * (1.12f + 0.08f * ambientBreath + 0.14f * confirmBloom)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                dawn.sunGlow.copy(
                                    alpha = ((if (dawn.isDark) 0.14f else 0.12f) +
                                        0.04f * ambientBreath + 0.10f * confirmBloom).coerceIn(0f, 0.34f),
                                ),
                                Color.Transparent,
                            ),
                            center = Offset(center.x, center.y - radius * 0.25f),
                            radius = domeRadius,
                        ),
                        radius = domeRadius,
                        center = Offset(center.x, center.y - radius * 0.25f),
                    )
                }

                // Delicate horizon whisper line beneath the sunrise / afternoon arch
                val horizonHalfSpan = (radius + 18.dp.toPx()).coerceAtMost(size.width * 0.48f)
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, horizonColor, Color.Transparent),
                        startX = center.x - horizonHalfSpan,
                        endX = center.x + horizonHalfSpan,
                    ),
                    start = Offset(center.x - horizonHalfSpan, horizonY),
                    end = Offset(center.x + horizonHalfSpan, horizonY),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Outer watch-dial tick marks echoing SleepGuardPage's NocturnalWindowArcHero
                val tickCount = 12
                for (i in 0..tickCount) {
                    val deg = startAngle + (totalSweep * i / tickCount.toFloat())
                    val rad = Math.toRadians(deg.toDouble())
                    val innerR = radius + strokePx * 0.72f
                    val outerR = innerR + if (i % 3 == 0) 4.5.dp.toPx() else 2.2.dp.toPx()
                    drawLine(
                        color = tickColor,
                        start = Offset(
                            center.x + (innerR * cos(rad)).toFloat(),
                            center.y + (innerR * sin(rad)).toFloat(),
                        ),
                        end = Offset(
                            center.x + (outerR * cos(rad)).toFloat(),
                            center.y + (outerR * sin(rad)).toFloat(),
                        ),
                        strokeWidth = if (i % 3 == 0) 1.3.dp.toPx() else 0.9.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Full semicircle track
                drawArc(
                    color = trackColor,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                // Rising dawn / afternoon arc sweep (smoothly paints from start anchor on entrance)
                val activeSweep = (totalSweep * drawnProgress).coerceIn(0f, totalSweep)
                val arcBrush = if (valid) {
                    Brush.horizontalGradient(
                        colors = listOf(dawn.arcStart, dawn.arcMid, dawn.arcEnd),
                        startX = center.x - radius,
                        endX = center.x + radius,
                    )
                } else {
                    Brush.horizontalGradient(
                        colors = listOf(errorAccent.copy(alpha = 0.7f), errorAccent),
                        startX = center.x - radius,
                        endX = center.x + radius,
                    )
                }

                if (activeSweep > 1f) {
                    // Soft luminous halo behind rising arc
                    drawArc(
                        brush = arcBrush,
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        alpha = ((if (dawn.isDark) 0.25f else 0.17f) + confirmBloom * 0.22f)
                            .coerceIn(0f, 0.55f),
                        style = Stroke(width = strokePx * (2.15f + confirmBloom * 0.45f), cap = StrokeCap.Round),
                    )

                    // Main arc
                    drawArc(
                        brush = arcBrush,
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }

                fun pointOnArc(angleDeg: Float): Offset {
                    val rad = Math.toRadians(angleDeg.toDouble())
                    return Offset(
                        center.x + (radius * cos(rad)).toFloat(),
                        center.y + (radius * sin(rad)).toFloat(),
                    )
                }

                // Left start anchor bead
                val startPt = pointOnArc(startAngle)
                drawCircle(color = Color.White, radius = 3.2.dp.toPx(), center = startPt)
                drawCircle(
                    color = if (valid) dawn.arcStart else errorAccent,
                    radius = 1.9.dp.toPx(),
                    center = startPt,
                )

                // Right luminous sun beacon at wake endpoint with calm breathing glow & sunrise confirm bloom
                val sunPt = pointOnArc(startAngle + activeSweep)
                val sunColor = if (valid) dawn.arcEnd else errorAccent
                val beaconPresence = (arcEntranceProgress * 1.4f).coerceIn(0f, 1f)
                val haloRadius = (14.dp.toPx() + 4.5.dp.toPx() * ambientBreath + 16.dp.toPx() * confirmBloom) *
                    (0.75f + 0.25f * beaconPresence)
                val haloAlpha = (((if (dawn.isDark) 0.48f else 0.36f) + 0.14f * ambientBreath + 0.32f * confirmBloom) *
                    beaconPresence).coerceIn(0f, 0.88f)
                if (haloRadius > 1f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                sunColor.copy(alpha = haloAlpha),
                                sunColor.copy(alpha = haloAlpha * 0.30f),
                                Color.Transparent,
                            ),
                            center = sunPt,
                            radius = haloRadius,
                        ),
                        radius = haloRadius,
                        center = sunPt,
                    )
                }
                // Delicate warm afternoon sun rays radiating around the beacon for naps
                if (isNap && valid && beaconPresence > 0.2f) {
                    val rayCount = 6
                    val rayInner = 7.8.dp.toPx() + 1.0.dp.toPx() * confirmBloom
                    val rayOuter = rayInner + (3.2.dp.toPx() + 1.2.dp.toPx() * ambientBreath + 2.4.dp.toPx() * confirmBloom)
                    val rayAlpha = ((if (dawn.isDark) 0.45f else 0.38f) + 0.20f * confirmBloom) * beaconPresence
                    for (r in 0 until rayCount) {
                        val rad = Math.toRadians((r * 60.0) + 15.0)
                        drawLine(
                            color = sunColor.copy(alpha = rayAlpha.coerceIn(0f, 0.85f)),
                            start = Offset(
                                sunPt.x + (rayInner * cos(rad)).toFloat(),
                                sunPt.y + (rayInner * sin(rad)).toFloat(),
                            ),
                            end = Offset(
                                sunPt.x + (rayOuter * cos(rad)).toFloat(),
                                sunPt.y + (rayOuter * sin(rad)).toFloat(),
                            ),
                            strokeWidth = 1.25.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
                val outerSunR = (5.5.dp.toPx() + 1.4.dp.toPx() * confirmBloom) * (0.65f + 0.35f * beaconPresence)
                val innerSunR = (3.4.dp.toPx() + 0.9.dp.toPx() * confirmBloom) * (0.65f + 0.35f * beaconPresence)
                drawCircle(color = Color.White, radius = outerSunR, center = sunPt)
                drawCircle(color = sunColor, radius = innerSunR, center = sunPt)
            }

            // Centered directional mechanical odometer wake clock (echoes HomeFilm)
            Column(
                modifier = Modifier.padding(bottom = if (compact) 12.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.LightMode,
                        modifier = Modifier.size(13.dp),
                        tint = if (valid) dawn.sunAccent else cs.error,
                        contentDescription = null,
                    )
                    Text(
                        text = stringResource(if (isNap) R.string.nap_wake_label else R.string.morning_wake_label),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                val clockStyle = MaterialTheme.typography.displaySmall.copy(
                    fontSize = if (compact) 34.sp else 38.sp,
                    lineHeight = if (compact) 38.sp else 42.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-1.1).sp,
                )
                val clockColor = if (valid) cs.onSurface else cs.error
                Row(verticalAlignment = Alignment.CenterVertically) {
                    wakeText.forEach { ch ->
                        if (ch == ':') {
                            Text(
                                text = ":",
                                style = clockStyle,
                                color = clockColor.copy(alpha = 0.62f),
                                maxLines = 1,
                            )
                        } else if (reduceMotion) {
                            Text(
                                text = ch.toString(),
                                style = clockStyle,
                                color = clockColor,
                                maxLines = 1,
                            )
                        } else {
                            AnimatedContent(
                                targetState = ch,
                                modifier = Modifier.clipToBounds(),
                                transitionSpec = {
                                    val dir = rollDirection
                                    (slideInVertically(tween(190, easing = DawnOdometerEasing)) { it * dir } +
                                        fadeIn(tween(140))) togetherWith
                                        (slideOutVertically(tween(155, easing = DawnOdometerEasing)) { -it * dir } +
                                            fadeOut(tween(115)))
                                },
                                label = "morning_wake_digit",
                            ) { digit ->
                                Text(
                                    text = digit.toString(),
                                    style = clockStyle,
                                    color = clockColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Warm linked sleep summary pill with smooth transition on wake-time adjustments
        val pillBg by animateColorAsState(
            targetValue = if (valid) dawn.summaryPillBg else cs.errorContainer.copy(alpha = 0.78f),
            animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 180),
            label = "morning_pill_bg",
        )
        val pillBorder by animateColorAsState(
            targetValue = if (valid) dawn.summaryPillBorder else cs.error.copy(alpha = 0.35f),
            animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 180),
            label = "morning_pill_border",
        )
        Surface(
            shape = CircleShape,
            color = pillBg,
            border = BorderStroke(0.65.dp, pillBorder),
            modifier = Modifier.animateContentSize(
                animationSpec = LiquidGlassMotion.gentleSpring(reduceMotion),
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PerfIcon(
                    imageVector = when {
                        !valid -> PerfIcon.WarningAmber
                        isNap -> PerfIcon.LightMode
                        hasBedtimeSummary -> PerfIcon.DarkMode
                        else -> PerfIcon.LightMode
                    },
                    modifier = Modifier.size(13.dp),
                    tint = when {
                        !valid -> cs.error
                        isNap -> dawn.sunAccent
                        hasBedtimeSummary -> dawn.bedtimeAccent
                        else -> dawn.sunAccent
                    },
                    contentDescription = null,
                )
                AnimatedContent(
                    targetState = summaryText,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (fadeIn(tween(180)) + slideInVertically(tween(180, easing = DawnOdometerEasing)) { it / 5 }) togetherWith
                                (fadeOut(tween(130)) + slideOutVertically(tween(130)) { -it / 5 })
                        }
                    },
                    label = "morning_summary_text",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Medium,
                        ),
                        color = if (valid) dawn.summaryPillText else cs.onErrorContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DawnOffsetChip(
    label: String,
    selected: Boolean,
    showClockIcon: Boolean,
    enabled: Boolean,
    dawn: DawnSanctuaryPalette,
    reduceMotion: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = LiquidGlassPolicy.pressScaleTarget(
            pressed = pressed && enabled,
            reduceMotion = reduceMotion,
        ),
        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
        label = "dawn_chip_scale",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) dawn.chipSelectedBg else dawn.chipUnselectedBg,
        animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 160),
        label = "dawn_chip_bg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) dawn.chipSelectedFg else cs.onSurface,
        animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 160),
        label = "dawn_chip_fg",
    )

    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = if (selected) 0.75.dp else 0.6.dp,
                color = if (selected) Color.White.copy(alpha = 0.28f) else dawn.chipUnselectedBorder,
                shape = CircleShape,
            )
            .semantics { this.selected = selected }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showClockIcon) {
            PerfIcon(
                imageVector = PerfIcon.Schedule,
                modifier = Modifier.size(13.dp),
                tint = fgColor.copy(alpha = 0.9f),
                contentDescription = null,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private class IntRollTracker(
    var lastValue: Int,
    var direction: Int = 1,
)

@Composable
private fun DawnInlineTimeAdjuster(
    currentTime: LocalTime,
    enabled: Boolean,
    dawn: DawnSanctuaryPalette,
    reduceMotion: Boolean,
    onSelectTime: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale

    fun shiftMinutes(delta: Int) {
        val currentMin = currentTime.hour * 60 + currentTime.minute
        val nextMin = (currentMin + delta).coerceIn(0, 1439)
        if (nextMin == currentMin) {
            MorningWakeHaptics.play(context, view, MorningWakeHapticPolicy.Cue.TIME_BOUNDARY)
            return
        }
        MorningWakeHaptics.play(context, view, MorningWakeHapticPolicy.Cue.TIME_STEP)
        onSelectTime(LocalTime.of(nextMin / 60, nextMin % 60))
    }

    fun shiftHour(delta: Int) {
        val nextHour = (currentTime.hour + delta).coerceIn(0, 23)
        if (nextHour == currentTime.hour) {
            MorningWakeHaptics.play(context, view, MorningWakeHapticPolicy.Cue.TIME_BOUNDARY)
            return
        }
        MorningWakeHaptics.play(context, view, MorningWakeHapticPolicy.Cue.TIME_STEP)
        onSelectTime(LocalTime.of(nextHour, currentTime.minute))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(dawn.trayBg)
            .border(0.65.dp, dawn.trayBorder, RoundedCornerShape(18.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        // Hour & Minute precision stepper pods
        val hourPod: @Composable (Modifier) -> Unit = { mod ->
            DawnUnitStepperPod(
                label = stringResource(R.string.morning_custom_hour),
                value = currentTime.hour,
                decDesc = stringResource(R.string.morning_custom_hour_dec_desc),
                incDesc = stringResource(R.string.morning_custom_hour_inc_desc),
                canDecrease = currentTime.hour > 0,
                canIncrease = currentTime.hour < 23,
                interactive = enabled,
                dawn = dawn,
                reduceMotion = reduceMotion,
                onDecrease = { shiftHour(-1) },
                onIncrease = { shiftHour(1) },
                onBoundaryHit = {
                    MorningWakeHaptics.play(context, view, MorningWakeHapticPolicy.Cue.TIME_BOUNDARY)
                },
                modifier = mod,
            )
        }
        val minutePod: @Composable (Modifier) -> Unit = { mod ->
            DawnUnitStepperPod(
                label = stringResource(R.string.morning_custom_minute),
                value = currentTime.minute,
                decDesc = stringResource(R.string.morning_custom_minute_dec_desc),
                incDesc = stringResource(R.string.morning_custom_minute_inc_desc),
                canDecrease = currentTime.hour > 0 || currentTime.minute > 0,
                canIncrease = currentTime.hour < 23 || currentTime.minute < 59,
                interactive = enabled,
                dawn = dawn,
                reduceMotion = reduceMotion,
                onDecrease = { shiftMinutes(-1) },
                onIncrease = { shiftMinutes(1) },
                onBoundaryHit = {
                    MorningWakeHaptics.play(context, view, MorningWakeHapticPolicy.Cue.TIME_BOUNDARY)
                },
                modifier = mod,
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth < 250.dp || fontScale >= 1.45f) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    hourPod(Modifier.fillMaxWidth())
                    minutePod(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    hourPod(Modifier.weight(1f))
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                    minutePod(Modifier.weight(1f))
                }
            }
        }

        // Quick +/-15m / +/-5m nudge bar for half-awake effortless adjustments
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DawnQuickNudgePill(
                label = stringResource(R.string.morning_custom_minus_15m),
                enabled = enabled,
                dawn = dawn,
                reduceMotion = reduceMotion,
                onClick = { shiftMinutes(-15) },
                modifier = Modifier.weight(1f),
            )
            DawnQuickNudgePill(
                label = stringResource(R.string.morning_custom_minus_5m),
                enabled = enabled,
                dawn = dawn,
                reduceMotion = reduceMotion,
                onClick = { shiftMinutes(-5) },
                modifier = Modifier.weight(1f),
            )
            DawnQuickNudgePill(
                label = stringResource(R.string.morning_custom_plus_5m),
                enabled = enabled,
                dawn = dawn,
                reduceMotion = reduceMotion,
                onClick = { shiftMinutes(5) },
                modifier = Modifier.weight(1f),
            )
            DawnQuickNudgePill(
                label = stringResource(R.string.morning_custom_plus_15m),
                enabled = enabled,
                dawn = dawn,
                reduceMotion = reduceMotion,
                onClick = { shiftMinutes(15) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DawnUnitStepperPod(
    label: String,
    value: Int,
    decDesc: String,
    incDesc: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    interactive: Boolean,
    dawn: DawnSanctuaryPalette,
    reduceMotion: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onBoundaryHit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tracker = remember { IntRollTracker(value) }
    if (tracker.lastValue != value) {
        tracker.direction = if (value < tracker.lastValue) -1 else 1
        tracker.lastValue = value
    }
    val valueText = String.format(Locale.ROOT, "%02d", value)
    val numeralStyle = MaterialTheme.typography.titleLarge.copy(
        fontFeatureSettings = "tnum",
        fontWeight = FontWeight.Bold,
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(dawn.stepperPodBg)
            .border(0.55.dp, dawn.chipUnselectedBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DawnStepCircleButton(
                isPlus = false,
                visuallyEnabled = canDecrease,
                interactive = interactive,
                contentDesc = decDesc,
                dawn = dawn,
                reduceMotion = reduceMotion,
                onClick = { if (canDecrease) onDecrease() else onBoundaryHit() },
            )
            if (reduceMotion) {
                Text(
                    text = valueText,
                    style = numeralStyle,
                    color = cs.onSurface,
                    maxLines = 1,
                )
            } else {
                AnimatedContent(
                    targetState = valueText,
                    modifier = Modifier.clipToBounds(),
                    transitionSpec = {
                        val dir = tracker.direction
                        (slideInVertically(tween(160, easing = DawnOdometerEasing)) { it * dir } +
                            fadeIn(tween(120))) togetherWith
                            (slideOutVertically(tween(130, easing = DawnOdometerEasing)) { -it * dir } +
                                fadeOut(tween(100)))
                    },
                    label = "dawn_stepper_value",
                ) { text ->
                    Text(
                        text = text,
                        style = numeralStyle,
                        color = cs.onSurface,
                        maxLines = 1,
                    )
                }
            }
            DawnStepCircleButton(
                isPlus = true,
                visuallyEnabled = canIncrease,
                interactive = interactive,
                contentDesc = incDesc,
                dawn = dawn,
                reduceMotion = reduceMotion,
                onClick = { if (canIncrease) onIncrease() else onBoundaryHit() },
            )
        }
    }
}

@Composable
private fun DawnStepCircleButton(
    isPlus: Boolean,
    visuallyEnabled: Boolean,
    interactive: Boolean,
    contentDesc: String,
    dawn: DawnSanctuaryPalette,
    reduceMotion: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && interactive && !reduceMotion) 0.90f else 1f,
        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
        label = "dawn_step_btn_scale",
    )
    val strokeColor = if (visuallyEnabled) cs.onSurface else cs.onSurface.copy(alpha = 0.30f)
    Box(
        modifier = Modifier
            .size(30.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                dawn.stepperBtnBg.copy(alpha = if (visuallyEnabled) dawn.stepperBtnBg.alpha else 0.06f),
            )
            .semantics { contentDescription = contentDesc }
            .clickable(
                enabled = interactive,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(11.dp)) {
            val stroke = 1.8.dp.toPx()
            val midY = size.height / 2f
            drawLine(
                color = strokeColor,
                start = Offset(1.dp.toPx(), midY),
                end = Offset(size.width - 1.dp.toPx(), midY),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            if (isPlus) {
                val midX = size.width / 2f
                drawLine(
                    color = strokeColor,
                    start = Offset(midX, 1.dp.toPx()),
                    end = Offset(midX, size.height - 1.dp.toPx()),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun DawnQuickNudgePill(
    label: String,
    enabled: Boolean,
    dawn: DawnSanctuaryPalette,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = LiquidGlassPolicy.pressScaleTarget(
            pressed = pressed && enabled,
            reduceMotion = reduceMotion,
        ),
        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
        label = "dawn_nudge_scale",
    )
    Box(
        modifier = modifier
            .heightIn(min = 32.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(dawn.stepperPodBg)
            .border(0.55.dp, dawn.chipUnselectedBorder, CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold,
            ),
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
