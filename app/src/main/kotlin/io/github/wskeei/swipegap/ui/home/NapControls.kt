package io.github.wskeei.swipegap.ui.home

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.data.NapRecord
import io.github.wskeei.swipegap.data.NapSettings
import io.github.wskeei.swipegap.data.NapSource
import io.github.wskeei.swipegap.data.SessionKind
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
internal data class SiestaPalette(
    val isDark: Boolean,
    val accent: Color,
    val accentSoft: Color,
    val accentContainer: Color,
    val startTileAccent: Color,
    val startTileContainer: Color,
    val heroWashTop: Color,
    val heroWashMid: Color,
    val heroBorder: Color,
    val primaryBg: Color,
    val primaryFg: Color,
    val pillBg: Color,
    val pillBorder: Color,
    val trayBg: Color,
    val trayBorder: Color,
    val chipUnselectedBg: Color,
    val chipUnselectedBorder: Color,
)

@Composable
internal fun rememberSiestaPalette(): SiestaPalette {
    val isDark = LocalDarkTheme.current
    return remember(isDark) {
        if (isDark) {
            SiestaPalette(
                isDark = true,
                accent = Color(0xFFFCD34D),
                accentSoft = Color(0xFFF5B74F),
                accentContainer = Color(0xFF332510),
                startTileAccent = Color(0xFFFDBA74),
                startTileContainer = Color(0xFF362214),
                heroWashTop = Color(0xFF352611),
                heroWashMid = Color(0xFF211A12),
                heroBorder = Color(0x4DFCD34D),
                primaryBg = Color(0xFFF5B74F),
                primaryFg = Color(0xFF231604),
                pillBg = Color(0x24FCD34D),
                pillBorder = Color(0x45FCD34D),
                trayBg = Color(0x16FCD34D),
                trayBorder = Color(0x2EFCD34D),
                chipUnselectedBg = Color(0x16FFFFFF),
                chipUnselectedBorder = Color(0x24FFFFFF),
            )
        } else {
            SiestaPalette(
                isDark = false,
                accent = Color(0xFFB45309),
                accentSoft = Color(0xFFD97706),
                accentContainer = Color(0xFFFFF1D6),
                startTileAccent = Color(0xFFC25B0A),
                startTileContainer = Color(0xFFFFEDD5),
                heroWashTop = Color(0xFFFFF4DC),
                heroWashMid = Color(0xFFFFFAF0),
                heroBorder = Color(0x3AD97706),
                primaryBg = Color(0xFFB45309),
                primaryFg = Color.White,
                pillBg = Color(0x18D97706),
                pillBorder = Color(0x36D97706),
                trayBg = Color(0x12D97706),
                trayBorder = Color(0x2AD97706),
                chipUnselectedBg = Color(0x0D1C1C1E),
                chipUnselectedBorder = Color(0x18000000),
            )
        }
    }
}

private fun clock(minute: Int) = LocalTime.ofSecondOfDay(minute.coerceIn(0, 1439) * 60L)
private fun LocalTime.minuteOfDay() = hour * 60 + minute
private fun NapRecord.time(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalTime()

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NapGuardCard(
    state: SleepEstimateUiState,
    data: SleepScreenData,
    vm: SleepEstimateVm,
    active: Boolean,
    permission: () -> Unit,
) {
    val settings = data.bundle.napSettings
    val siesta = rememberSiestaPalette()
    val palette = rememberSleepPalette()
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val a11y = LocalLiquidGlassAccessibility.current
    val sleepConfig by SleepModeEngine.configFlow.collectAsState()
    val shield by vm.nativeShield.collectAsState()

    val isNapActive = active && sleepConfig.sessionKind == SessionKind.NAP
    val isNightActive = active && sleepConfig.sessionKind != SessionKind.NAP

    val nowMs by produceState(System.currentTimeMillis(), isNapActive) {
        value = System.currentTimeMillis()
        while (isNapActive) {
            delay(15_000L)
            value = System.currentTimeMillis()
        }
    }

    var preview by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableStateOf(false) }
    var window by rememberSaveable { mutableStateOf(false) }
    var confirmExit by remember(sleepConfig.activeStartEpochMs, sleepConfig.activeEndEpochMs) {
        mutableStateOf(false)
    }

    if (preview) MorningWakePreview(nap = true) { preview = false }
    if (start) {
        NapStartSheet(
            settings = settings,
            onDismiss = { start = false },
            permission = permission,
        ) { remembered ->
            vm.setNapSettings(settings.copy(napDefaultDurationMinutes = remembered))
        }
    }
    if (window) {
        NapWindowEditorSheet(
            settings = settings,
            saving = state.saving,
            siesta = siesta,
            onDismiss = { window = false },
            onSave = { updated ->
                vm.setNapSettings(updated)
                window = false
            },
        )
    }

    val activeEndLabel = remember(sleepConfig.activeEndEpochMs, isNapActive) {
        if (!isNapActive) "" else Instant.ofEpochMilli(sleepConfig.activeEndEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT))
    }
    val remainingMinutes = if (isNapActive) {
        ((sleepConfig.activeEndEpochMs - nowMs).coerceAtLeast(0L) / 60_000L).coerceAtLeast(1L)
    } else {
        0L
    }

    val breathingAlpha = if (isNapActive && !a11y.reduceMotion) {
        val transition = rememberInfiniteTransition(label = "nap_card_breath")
        transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "nap_dot_alpha",
        ).value
    } else {
        1f
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Editorial section eyebrow with quick preview capsule
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.nap_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            Surface(
                onClick = {
                    LiquidGlassHaptics.softTap(view)
                    preview = true
                },
                shape = CircleShape,
                color = siesta.pillBg,
                border = BorderStroke(0.65.dp, siesta.pillBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.5.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.LightMode,
                        modifier = Modifier.size(12.dp),
                        tint = siesta.accent,
                        contentDescription = null,
                    )
                    Text(
                        text = stringResource(R.string.nap_preview),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = siesta.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        LiquidGlassGroupedCard {
            // Top Sunlit Siesta Sanctuary Hero & Action Band
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                siesta.heroWashTop.copy(alpha = if (a11y.reduceTransparency) 0.55f else 0.88f),
                                siesta.heroWashMid.copy(alpha = if (a11y.reduceTransparency) 0.20f else 0.36f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            ) {
                if (!a11y.reduceTransparency) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    siesta.accentSoft.copy(alpha = if (siesta.isDark) 0.14f else 0.12f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.88f, size.height * 0.12f),
                                radius = size.width * 0.52f,
                            ),
                            radius = size.width * 0.52f,
                            center = Offset(size.width * 0.88f, size.height * 0.12f),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = LiquidGlassMotion.gentleSpring(a11y.reduceMotion))
                        .padding(horizontal = 15.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(siesta.accentContainer)
                                .border(0.65.dp, siesta.pillBorder, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.LightMode,
                                modifier = Modifier.size(19.dp),
                                tint = siesta.accent,
                                contentDescription = null,
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    if (isNapActive) R.string.nap_card_active_title else R.string.nap_start,
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isNapActive) {
                                    stringResource(
                                        R.string.nap_card_active_meta,
                                        activeEndLabel,
                                        sleepCompactDurationLabel(remainingMinutes),
                                    )
                                } else {
                                    stringResource(
                                        R.string.nap_card_subtitle_idle,
                                        settings.napDefaultDurationMinutes,
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = if (isNapActive) siesta.accent else cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Status / Duration Capsule
                        val capsuleAccent = if (isNightActive) palette.bedtime else siesta.accent
                        Surface(
                            shape = CircleShape,
                            color = capsuleAccent.copy(alpha = if (siesta.isDark) 0.18f else 0.11f),
                            border = BorderStroke(
                                width = 0.65.dp,
                                color = capsuleAccent.copy(alpha = if (siesta.isDark) 0.36f else 0.24f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (isNapActive) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .graphicsLayer { alpha = breathingAlpha }
                                            .clip(CircleShape)
                                            .background(siesta.accent),
                                    )
                                }
                                Text(
                                    text = when {
                                        isNapActive -> stringResource(R.string.nap_until, activeEndLabel)
                                        isNightActive -> stringResource(R.string.nap_card_night_active)
                                        else -> stringResource(R.string.nap_minutes, settings.napDefaultDurationMinutes)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = capsuleAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (isNapActive) {
                        if (shield.activeNativeZen || shield.activeFrozenCount > 0) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (shield.activeNativeZen) {
                                    NapMicroTag(
                                        icon = PerfIcon.DarkMode,
                                        label = stringResource(
                                            if (shield.supportsZenDeviceEffects) {
                                                R.string.sleep_shield_hero_zen_grayscale
                                            } else {
                                                R.string.sleep_shield_hero_zen_dnd
                                            },
                                        ),
                                        accent = siesta.accent,
                                        isDark = siesta.isDark,
                                    )
                                }
                                if (shield.activeFrozenCount > 0) {
                                    NapMicroTag(
                                        icon = PerfIcon.Memory,
                                        label = stringResource(
                                            R.string.sleep_shield_hero_frozen_apps,
                                            shield.activeFrozenCount,
                                        ),
                                        accent = if (siesta.isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                        isDark = siesta.isDark,
                                    )
                                }
                            }
                        }

                        if (SleepModePolicy.canEndManually(
                                sleepConfig,
                                sleepConfig.activeStartEpochMs,
                                sleepConfig.activeEndEpochMs,
                                nowMs,
                            )
                        ) {
                            if (!confirmExit) {
                                LiquidGlassTonalButton(
                                    onClick = {
                                        LiquidGlassHaptics.softTap(view)
                                        confirmExit = true
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(R.string.nap_exit),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LiquidGlassTonalButton(
                                        onClick = {
                                            LiquidGlassHaptics.softTap(view)
                                            confirmExit = false
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.i18n_home_cancel),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    LiquidGlassButton(
                                        onClick = {
                                            LiquidGlassHaptics.confirm(view)
                                            SleepModeEngine.endUnlockedSession(
                                                sleepConfig.activeStartEpochMs,
                                                sleepConfig.activeEndEpochMs,
                                            )
                                            confirmExit = false
                                        },
                                        containerColor = siesta.primaryBg,
                                        contentColor = siesta.primaryFg,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.nap_confirm_exit_btn),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        LiquidGlassButton(
                            onClick = { start = true },
                            enabled = !active && !state.saving,
                            containerColor = siesta.primaryBg,
                            contentColor = siesta.primaryFg,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.LightMode,
                                modifier = Modifier.size(17.dp),
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.nap_start) + " · " +
                                    stringResource(R.string.nap_minutes, settings.napDefaultDurationMinutes),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            LiquidGlassInsetDivider(startIndent = 63.dp)

            // Setting Row 1: Automatic Nap Tracking
            val canToggleTracking = !state.saving && !state.loading &&
                (data.supportsAutomatic || settings.napTrackingEnabled)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canToggleTracking, role = Role.Switch) {
                        val next = !settings.napTrackingEnabled
                        LiquidGlassHaptics.toggle(view, next)
                        vm.setNapSettings(settings.copy(napTrackingEnabled = next))
                    }
                    .padding(horizontal = 15.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (settings.napTrackingEnabled) {
                                siesta.accent.copy(alpha = if (siesta.isDark) 0.20f else 0.13f)
                            } else {
                                cs.surfaceContainerHighest.copy(alpha = 0.8f)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.AutoMode,
                        modifier = Modifier.size(18.dp),
                        tint = if (settings.napTrackingEnabled) siesta.accent else cs.onSurfaceVariant,
                        contentDescription = null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nap_tracking),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(if (data.supportsAutomatic) R.string.nap_hint else R.string.nap_secure),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = settings.napTrackingEnabled,
                    enabled = canToggleTracking,
                    onCheckedChange = { next ->
                        LiquidGlassHaptics.toggle(view, next)
                        vm.setNapSettings(settings.copy(napTrackingEnabled = next))
                    },
                )
            }

            LiquidGlassInsetDivider(startIndent = 63.dp)

            // Setting Row 2: Approximate Nap Window
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !state.saving, role = Role.Button) {
                        LiquidGlassHaptics.softTap(view)
                        window = true
                    }
                    .padding(horizontal = 15.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (settings.napTrackingEnabled) {
                                siesta.accent.copy(alpha = if (siesta.isDark) 0.20f else 0.13f)
                            } else {
                                cs.surfaceContainerHighest.copy(alpha = 0.8f)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Schedule,
                        modifier = Modifier.size(18.dp),
                        tint = if (settings.napTrackingEnabled) siesta.accent else cs.onSurfaceVariant,
                        contentDescription = null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nap_window),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.nap_window_caption),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = siesta.pillBg,
                    border = BorderStroke(0.6.dp, siesta.pillBorder),
                ) {
                    Text(
                        text = sleepTimeLabel(clock(settings.napWindowStartMinute)) + "–" +
                            sleepTimeLabel(clock(settings.napWindowEndMinute)),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = siesta.accent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(18.dp),
                    tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                    contentDescription = null,
                )
            }
        }
    }
}

@Composable
private fun NapMicroTag(
    icon: ImageVector,
    label: String,
    accent: Color,
    isDark: Boolean,
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(0.6.dp, accent.copy(alpha = if (isDark) 0.34f else 0.24f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.5.dp),
        ) {
            PerfIcon(
                imageVector = icon,
                modifier = Modifier.size(12.dp),
                tint = accent,
                contentDescription = null,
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
private fun NapWindowEditorSheet(
    settings: NapSettings,
    saving: Boolean,
    siesta: SiestaPalette,
    onDismiss: () -> Unit,
    onSave: (NapSettings) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    var from by rememberSaveable { mutableIntStateOf(settings.napWindowStartMinute) }
    var to by rememberSaveable { mutableIntStateOf(settings.napWindowEndMinute) }
    val draft = settings.copy(napWindowStartMinute = from, napWindowEndMinute = to)
    val isValid = draft.valid()
    val spanMinutes = (to - from).coerceAtLeast(0)

    NapSheet(
        title = stringResource(R.string.nap_window),
        subtitle = if (isValid) {
            stringResource(R.string.nap_window_duration_badge, sleepCompactDurationLabel(spanMinutes.toLong()))
        } else {
            stringResource(R.string.nap_range)
        },
        subtitleColor = if (isValid) siesta.accent else cs.error,
        siesta = siesta,
        dismiss = onDismiss,
        enabled = !saving,
    ) {
        NapTimes(
            from = from,
            to = to,
            enabled = !saving,
            fromTitle = stringResource(R.string.nap_window_from),
            toTitle = stringResource(R.string.nap_window_to),
            siesta = siesta,
            changeFrom = { from = it },
            changeTo = { to = it },
        )

        Text(
            text = stringResource(R.string.nap_range),
            style = MaterialTheme.typography.bodySmall,
            color = if (isValid) cs.onSurfaceVariant else cs.error,
        )

        LiquidGlassButton(
            onClick = {
                LiquidGlassHaptics.confirm(view)
                onSave(draft)
            },
            enabled = isValid && !saving,
            containerColor = siesta.primaryBg,
            contentColor = siesta.primaryFg,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.nap_save))
        }
    }
}

@Composable
private fun NapSheet(
    title: String,
    subtitle: String? = null,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    siesta: SiestaPalette,
    dismiss: () -> Unit,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    LiquidGlassModalBottomSheet(onDismissRequest = { if (enabled) dismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(siesta.accentContainer)
                        .border(0.65.dp, siesta.pillBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.LightMode,
                        modifier = Modifier.size(18.dp),
                        tint = siesta.accent,
                        contentDescription = null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = subtitleColor,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                TextButton(onClick = dismiss, enabled = enabled) {
                    Text(stringResource(R.string.i18n_home_cancel))
                }
            }
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NapStartSheet(
    settings: NapSettings,
    onDismiss: () -> Unit,
    permission: () -> Unit,
    rememberLength: (Int) -> Unit,
) {
    val siesta = rememberSiestaPalette()
    val cs = MaterialTheme.colorScheme
    val launchFailure = stringResource(R.string.sleep_mode_toast_launch_failed)
    val view = LocalView.current
    val a11y = LocalLiquidGlassAccessibility.current
    val sleepConfig by SleepModeEngine.configFlow.collectAsState()

    var minutes by rememberSaveable { mutableIntStateOf(settings.napDefaultDurationMinutes.coerceIn(15, 180)) }
    val presets = remember { listOf(20, 30, 45, 60) }

    val now by produceState(ZonedDateTime.now()) {
        while (true) {
            value = ZonedDateTime.now()
            delay(1_000L)
        }
    }
    val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
    val secondsLeftToday = Duration.between(now, midnight).seconds
    val maxTodayMinutes = ((secondsLeftToday - 1L).coerceAtLeast(0L) / 60L).toInt().coerceIn(0, 180)
    val end = now.plusMinutes(minutes.toLong())
    val valid = minutes in 15..180 && end.toLocalDate() == now.toLocalDate()

    fun adjustMinutes(delta: Int) {
        val upper = maxTodayMinutes.coerceIn(15, 180)
        val next = (minutes + delta).coerceIn(15, upper)
        if (next == minutes) {
            LiquidGlassHaptics.reject(view)
        } else {
            LiquidGlassHaptics.segmentTick(view)
            minutes = next
        }
    }

    NapSheet(
        title = stringResource(R.string.nap_start),
        siesta = siesta,
        dismiss = onDismiss,
    ) {
        // Live Sunlit End-Time Hero Readout
        val heroShape = RoundedCornerShape(20.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(heroShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            siesta.heroWashTop.copy(alpha = if (a11y.reduceTransparency) 0.72f else 0.95f),
                            siesta.heroWashMid.copy(alpha = if (a11y.reduceTransparency) 0.45f else 0.65f),
                        ),
                    ),
                )
                .border(0.85.dp, if (valid) siesta.heroBorder else cs.error.copy(alpha = 0.45f), heroShape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.nap_sheet_until_eyebrow),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                )
                AnimatedContent(
                    targetState = if (valid) sleepTimeLabel(end.toLocalTime()) else "--:--",
                    transitionSpec = {
                        fadeIn(tween(150)) togetherWith fadeOut(tween(110))
                    },
                    label = "nap_end_clock",
                ) { clockText ->
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-1.0).sp,
                        ),
                        color = if (valid) cs.onSurface else cs.error,
                        maxLines = 1,
                    )
                }
                if (valid) {
                    Surface(
                        shape = CircleShape,
                        color = siesta.pillBg,
                        border = BorderStroke(0.65.dp, siesta.pillBorder),
                    ) {
                        Text(
                            text = stringResource(R.string.nap_sheet_from_now, minutes),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = siesta.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.nap_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.error,
                    )
                }
            }
        }

        // Tactile Quick Duration Capsules (20 / 30 / 45 / 60 min)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { preset ->
                val isSelected = minutes == preset
                val reachable = preset <= maxTodayMinutes
                NapPresetPill(
                    label = stringResource(R.string.nap_minutes, preset),
                    selected = isSelected,
                    enabled = reachable,
                    siesta = siesta,
                    reduceMotion = a11y.reduceMotion,
                    onClick = {
                        LiquidGlassHaptics.selectionChip(view)
                        minutes = preset
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Precision Custom Duration Tray (Slider + Stepper Pills, 15–180 min)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(siesta.trayBg)
                .border(0.65.dp, siesta.trayBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.nap_length),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
                Text(
                    text = if (maxTodayMinutes in 15..179) {
                        stringResource(R.string.nap_sheet_max_today, maxTodayMinutes)
                    } else {
                        stringResource(R.string.nap_minutes, minutes)
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = siesta.accent,
                    maxLines = 1,
                )
            }

            if (maxTodayMinutes > 15) {
                Slider(
                    value = minutes.coerceIn(15, maxTodayMinutes).toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(15, maxTodayMinutes)
                        if (snapped != minutes) {
                            LiquidGlassHaptics.segmentTick(view)
                            minutes = snapped
                        }
                    },
                    valueRange = 15f..maxTodayMinutes.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = siesta.primaryBg,
                        activeTrackColor = siesta.accentSoft,
                        inactiveTrackColor = cs.onSurface.copy(alpha = if (siesta.isDark) 0.14f else 0.10f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NapNudgePill(
                    label = stringResource(R.string.nap_step_minus_15),
                    enabled = maxTodayMinutes >= 15,
                    siesta = siesta,
                    reduceMotion = a11y.reduceMotion,
                    onClick = { adjustMinutes(-15) },
                    modifier = Modifier.weight(1f),
                )
                NapNudgePill(
                    label = stringResource(R.string.nap_step_minus_5),
                    enabled = maxTodayMinutes >= 15,
                    siesta = siesta,
                    reduceMotion = a11y.reduceMotion,
                    onClick = { adjustMinutes(-5) },
                    modifier = Modifier.weight(1f),
                )
                NapNudgePill(
                    label = stringResource(R.string.nap_step_plus_5),
                    enabled = maxTodayMinutes >= 15,
                    siesta = siesta,
                    reduceMotion = a11y.reduceMotion,
                    onClick = { adjustMinutes(5) },
                    modifier = Modifier.weight(1f),
                )
                NapNudgePill(
                    label = stringResource(R.string.nap_step_plus_15),
                    enabled = maxTodayMinutes >= 15,
                    siesta = siesta,
                    reduceMotion = a11y.reduceMotion,
                    onClick = { adjustMinutes(15) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Concise Shield Linkage Capsules (L1 / L2 / L3 + No Alarm)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cs.surfaceContainerLow)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (sleepConfig.nativeZenEnabled) {
                    NapMicroTag(
                        icon = PerfIcon.DarkMode,
                        label = stringResource(R.string.nap_sheet_shield_l1),
                        accent = if (siesta.isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA),
                        isDark = siesta.isDark,
                    )
                }
                if (sleepConfig.shizukuFreezeEnabled) {
                    NapMicroTag(
                        icon = PerfIcon.Memory,
                        label = stringResource(R.string.nap_sheet_shield_l2),
                        accent = if (siesta.isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                        isDark = siesta.isDark,
                    )
                }
                NapMicroTag(
                    icon = PerfIcon.Lock,
                    label = stringResource(R.string.nap_sheet_shield_l3),
                    accent = siesta.accent,
                    isDark = siesta.isDark,
                )
                NapMicroTag(
                    icon = PerfIcon.Notifications,
                    label = stringResource(R.string.nap_sheet_no_alarm),
                    accent = cs.onSurfaceVariant,
                    isDark = siesta.isDark,
                )
            }
            Text(
                text = stringResource(R.string.nap_guard_hint),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        LiquidGlassButton(
            onClick = {
                when (SleepModeEngine.startNap(minutes)) {
                    SleepModeEngine.StartSleepResult.STARTED -> {
                        if (minutes != settings.napDefaultDurationMinutes) rememberLength(minutes)
                        onDismiss()
                    }
                    SleepModeEngine.StartSleepResult.MISSING_OVERLAY_PERMISSION -> {
                        onDismiss()
                        permission()
                    }
                    else -> toast(launchFailure)
                }
            },
            enabled = valid,
            containerColor = siesta.primaryBg,
            contentColor = siesta.primaryFg,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            PerfIcon(
                imageVector = PerfIcon.LightMode,
                modifier = Modifier.size(18.dp),
                contentDescription = null,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.nap_start) + " · " + stringResource(R.string.nap_minutes, minutes),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NapPresetPill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    siesta: SiestaPalette,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = LiquidGlassPolicy.pressScaleTarget(pressed && enabled, reduceMotion),
        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
        label = "nap_preset_scale",
    )
    val bg by animateColorAsState(
        targetValue = if (selected) siesta.primaryBg else siesta.chipUnselectedBg,
        animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 150),
        label = "nap_preset_bg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            !enabled -> cs.onSurface.copy(alpha = 0.34f)
            selected -> siesta.primaryFg
            else -> cs.onSurface
        },
        animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 150),
        label = "nap_preset_fg",
    )

    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (selected) 0.75.dp else 0.6.dp,
                color = if (selected) Color.White.copy(alpha = 0.28f) else siesta.chipUnselectedBorder,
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
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFeatureSettings = "tnum",
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NapNudgePill(
    label: String,
    enabled: Boolean,
    siesta: SiestaPalette,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = LiquidGlassPolicy.pressScaleTarget(pressed && enabled, reduceMotion),
        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
        label = "nap_nudge_scale",
    )
    Box(
        modifier = modifier
            .heightIn(min = 32.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (siesta.isDark) Color(0x1EFFFFFF) else Color(0xCCFFFFFF))
            .border(0.55.dp, siesta.chipUnselectedBorder, CircleShape)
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
            color = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.36f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NapTimes(
    from: Int,
    to: Int,
    enabled: Boolean,
    fromTitle: String,
    toTitle: String,
    siesta: SiestaPalette,
    changeFrom: (Int) -> Unit,
    changeTo: (Int) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current

    @Composable
    fun tile(start: Boolean, modifier: Modifier) {
        val currentMin = if (start) from else to
        val time = clock(currentMin)
        val change = if (start) changeFrom else changeTo
        SleepTimePickerTile(
            icon = if (start) PerfIcon.Schedule else PerfIcon.LightMode,
            accent = if (start) siesta.startTileAccent else siesta.accent,
            accentContainer = if (start) siesta.startTileContainer else siesta.accentContainer,
            title = if (start) fromTitle else toTitle,
            timeText = sleepTimeLabel(time),
            enabled = enabled,
            onPickTime = {
                TimePickerDialog(
                    context,
                    { _, h, m -> change(h * 60 + m) },
                    time.hour,
                    time.minute,
                    true,
                ).show()
            },
            onStepMinus = {
                LiquidGlassHaptics.segmentTick(view)
                change(time.minusMinutes(15).minuteOfDay())
            },
            onStepPlus = {
                LiquidGlassHaptics.segmentTick(view)
                change(time.plusMinutes(15).minuteOfDay())
            },
            modifier = modifier,
        )
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 300.dp || LocalDensity.current.fontScale >= 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tile(true, Modifier.fillMaxWidth())
                tile(false, Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                tile(true, Modifier.weight(1f))
                tile(false, Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NapReviewRow(day: SleepEstimateDay, enabled: Boolean, edit: () -> Unit) {
    val nap = day.nap
    val siesta = rememberSiestaPalette()
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current

    if (nap == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        ) {
            Surface(
                onClick = {
                    LiquidGlassHaptics.softTap(view)
                    edit()
                },
                enabled = enabled,
                shape = CircleShape,
                color = cs.surfaceContainerLow.copy(alpha = if (siesta.isDark) 0.72f else 0.85f),
                border = BorderStroke(0.6.dp, cs.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Add,
                        contentDescription = null,
                        tint = siesta.accent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.nap_add),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        return
    }

    val sourceRes = when (nap.source) {
        NapSource.AUTOMATIC -> R.string.nap_automatic
        NapSource.MANUAL -> R.string.nap_manual
        NapSource.GUARD -> R.string.nap_guard
        NapSource.CONFIRMED -> R.string.nap_confirmed
    }
    val startClock = sleepTimeLabel(nap.time(nap.startAtEpochMs))
    val endClock = sleepTimeLabel(nap.time(nap.endAtEpochMs))
    val durationLabel = sleepCompactDurationLabel(nap.durationMinutes.toLong())

    Surface(
        onClick = {
            LiquidGlassHaptics.softTap(view)
            edit()
        },
        enabled = enabled,
        shape = RoundedCornerShape(13.dp),
        color = siesta.pillBg,
        border = BorderStroke(0.65.dp, siesta.pillBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 11.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(siesta.accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.LightMode,
                    contentDescription = null,
                    tint = siesta.accent,
                    modifier = Modifier.size(13.dp),
                )
            }

            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.nap_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = "$startClock–$endClock",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                )
                Surface(
                    shape = CircleShape,
                    color = siesta.accentContainer.copy(alpha = if (siesta.isDark) 0.85f else 0.92f),
                ) {
                    Text(
                        text = stringResource(sourceRes),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = siesta.accent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.5.dp, vertical = 1.5.dp),
                    )
                }
            }

            Text(
                text = durationLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                ),
                color = siesta.accent,
                maxLines = 1,
            )
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                contentDescription = null,
                tint = siesta.accent.copy(alpha = 0.72f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun NapCorrectionBottomSheet(state: SleepEstimateUiState, vm: SleepEstimateVm) {
    val draft = state.napDraft ?: return
    val date = draft.date
    val row = draft.record
    val context = LocalContext.current
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val siesta = rememberSiestaPalette()

    var from by rememberSaveable(date, row) { mutableIntStateOf(row?.time(row.startAtEpochMs)?.minuteOfDay() ?: 780) }
    var to by rememberSaveable(date, row) { mutableIntStateOf(row?.time(row.endAtEpochMs)?.minuteOfDay() ?: 810) }
    var confirmDelete by remember(date, row) { mutableStateOf(false) }

    val durationMinutes = to - from
    val valid = durationMinutes in 1..180 &&
        date.atTime(clock(to)).atZone(row?.zone ?: ZoneId.systemDefault()).toInstant() <= Instant.now()

    LiquidGlassModalBottomSheet(onDismissRequest = { if (!state.saving) vm.closeNap() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header: Sheet title + live nap duration badge + Cancel
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(siesta.accentContainer)
                        .border(0.65.dp, siesta.pillBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.LightMode,
                        modifier = Modifier.size(18.dp),
                        tint = siesta.accent,
                        contentDescription = null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(if (row == null) R.string.nap_add else R.string.nap_edit),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (valid) {
                            stringResource(
                                R.string.nap_editor_duration_preview,
                                sleepCompactDurationLabel(durationMinutes.toLong()),
                            )
                        } else {
                            stringResource(R.string.nap_invalid_time)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = if (valid) siesta.accent else cs.error,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = vm::closeNap, enabled = !state.saving) {
                    Text(stringResource(R.string.i18n_home_cancel))
                }
            }

            // Date selector pill (supports switching between today & historical dates)
            Surface(
                onClick = {
                    LiquidGlassHaptics.softTap(view)
                    DatePickerDialog(
                        context,
                        { _, y, m, d -> vm.editNap(LocalDate.of(y, m + 1, d)) },
                        date.year,
                        date.monthValue - 1,
                        date.dayOfMonth,
                    ).apply {
                        datePicker.maxDate = System.currentTimeMillis()
                    }.show()
                },
                enabled = !state.saving,
                shape = RoundedCornerShape(14.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(0.65.dp, cs.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Schedule,
                        modifier = Modifier.size(16.dp),
                        tint = siesta.accent,
                        contentDescription = null,
                    )
                    Text(
                        text = "${sleepDayLabel(date)} · ${sleepWeekdayLabel(date)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (valid) {
                        Surface(
                            shape = CircleShape,
                            color = siesta.pillBg,
                            border = BorderStroke(0.6.dp, siesta.pillBorder),
                        ) {
                            Text(
                                text = sleepCompactDurationLabel(durationMinutes.toLong()),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = siesta.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    PerfIcon(
                        imageVector = PerfIcon.UnfoldMore,
                        modifier = Modifier.size(16.dp),
                        tint = cs.onSurfaceVariant,
                        contentDescription = null,
                    )
                }
            }

            // Symmetric Start / End dual time picker tiles
            NapTimes(
                from = from,
                to = to,
                enabled = !state.saving,
                fromTitle = stringResource(R.string.nap_from),
                toTitle = stringResource(R.string.nap_to),
                siesta = siesta,
                changeFrom = { from = it },
                changeTo = { to = it },
            )

            if (!valid || state.editError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.WarningAmber,
                            modifier = Modifier.size(16.dp),
                            tint = cs.error,
                            contentDescription = null,
                        )
                        Text(
                            text = state.editError ?: stringResource(R.string.nap_invalid_time),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onErrorContainer,
                        )
                    }
                }
            }

            LiquidGlassButton(
                onClick = {
                    LiquidGlassHaptics.confirm(view)
                    vm.saveManualNap(date, clock(from), clock(to))
                },
                enabled = valid && !state.saving,
                containerColor = siesta.primaryBg,
                contentColor = siesta.primaryFg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (valid) {
                        stringResource(R.string.nap_save) + " · " +
                            sleepCompactDurationLabel(durationMinutes.toLong())
                    } else {
                        stringResource(R.string.nap_save)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }

            if (row != null) {
                if (confirmDelete) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.nap_confirm_delete),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onErrorContainer,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LiquidGlassTonalButton(
                                    onClick = {
                                        LiquidGlassHaptics.softTap(view)
                                        confirmDelete = false
                                    },
                                    enabled = !state.saving,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(stringResource(R.string.i18n_home_cancel))
                                }
                                LiquidGlassDestructiveButton(
                                    onClick = {
                                        LiquidGlassHaptics.reject(view)
                                        vm.deleteNap(date)
                                    },
                                    enabled = !state.saving,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(stringResource(R.string.nap_editor_delete_confirm_btn))
                                }
                            }
                        }
                    }
                } else {
                    TextButton(
                        onClick = {
                            LiquidGlassHaptics.softTap(view)
                            confirmDelete = true
                        },
                        enabled = !state.saving,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = stringResource(R.string.nap_delete),
                            color = if (siesta.isDark) cs.error else Color(0xFFDC2626),
                        )
                    }
                }
            }
        }
    }
}
