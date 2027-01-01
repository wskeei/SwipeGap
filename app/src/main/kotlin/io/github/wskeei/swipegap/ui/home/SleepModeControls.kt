package io.github.wskeei.swipegap.ui.home

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.SleepNativeShieldState
import io.github.wskeei.swipegap.data.SleepModeConfig
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.LockRemainingFormatter
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepModeControlCard(
    config: SleepModeConfig,
    nowEpochMs: Long,
    palette: SleepVisualPalette,
    shield: SleepNativeShieldState = SleepNativeShieldState(),
    hasOverlayPermission: Boolean = true,
    onGrantOverlayPermission: (() -> Unit)? = null,
    onStartClick: () -> Unit,
    onAllowCalls: (Boolean) -> Unit,
) {
    val homeResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val a11y = LocalLiquidGlassAccessibility.current
    val glassPalette = LocalLiquidGlassPalette.current
    val view = LocalView.current

    val isActive = SleepModePolicy.isSessionActiveAt(config, nowEpochMs)
    val isLocked = SleepModePolicy.isLockedAt(config, nowEpochMs)
    val editable = !isLocked

    val reminderTime = LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60)
    val autoExitTime = LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60)
    val windowMinutes = Math.floorMod(config.autoExitMinuteOfDay - config.reminderMinuteOfDay, 1440)
        .takeIf { it > 0 } ?: 480
    val windowDurationLabel = sleepCompactDurationLabel(windowMinutes.toLong())

    val activeEndLabel = if (isActive) {
        Instant.ofEpochMilli(config.activeEndEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(remember { DateTimeFormatter.ofPattern("HH:mm") })
    } else {
        sleepTimeLabel(autoExitTime)
    }
    val remainingMinutes = if (isActive) {
        ((config.activeEndEpochMs - nowEpochMs).coerceAtLeast(0L) / 60_000L)
    } else {
        0L
    }
    val activeProgress = if (isActive) {
        val total = (config.activeEndEpochMs - config.activeStartEpochMs).coerceAtLeast(1L).toFloat()
        ((nowEpochMs - config.activeStartEpochMs).coerceAtLeast(0L) / total).coerceIn(0.03f, 1f)
    } else {
        0f
    }
    val lockRemainingLabel = if (isLocked) formatSleepLockRemaining(config.lockEndTime - nowEpochMs) else null

    val isNapSession = isActive && config.sessionKind == io.github.wskeei.swipegap.data.SessionKind.NAP
    val statusText = when {
        isNapSession -> homeResources.getString(R.string.nap_active, activeEndLabel)
        isActive -> homeResources.getString(R.string.sleep_guard_hero_active, activeEndLabel)
        isLocked && lockRemainingLabel != null -> homeResources.getString(R.string.sleep_guard_hero_locked, lockRemainingLabel)
        config.reminderEnabled -> homeResources.getString(R.string.sleep_guard_hero_scheduled, sleepTimeLabel(reminderTime))
        else -> homeResources.getString(R.string.sleep_guard_hero_ready)
    }
    val indigoInk = if (isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA)
    val emeraldInk = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
    val amberInk = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    val skyInk = if (isDark) Color(0xFF7DD3FC) else Color(0xFF0369A1)

    val statusAccent = when {
        isNapSession -> amberInk
        isActive -> indigoInk
        isLocked -> amberInk
        config.reminderEnabled -> indigoInk
        else -> indigoInk
    }

    val heroShape = RoundedCornerShape(24.dp)
    val heroGradient = if (a11y.reduceTransparency) {
        Brush.verticalGradient(listOf(glassPalette.opaqueAccessibleFill, glassPalette.opaqueAccessibleFill))
    } else if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                if (isActive) Color(0xFF212252) else Color(0xFF1A1B3A),
                Color(0xFF141528),
                surfaceCardColors.containerColor,
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                if (isActive) Color(0xFFE5E6FF) else Color(0xFFEDEEFF),
                Color(0xFFF6F7FF),
                surfaceCardColors.containerColor,
            ),
        )
    }
    val heroBorder = BorderStroke(
        width = if (isActive) 1.25.dp else 0.85.dp,
        color = palette.bedtime.copy(alpha = when {
            isActive && isDark -> 0.56f
            isActive -> 0.42f
            isDark -> 0.28f
            else -> 0.20f
        }),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(surfaceCardColors.containerColor)
            .background(heroGradient)
            .border(heroBorder, heroShape),
    ) {
        // Soft ambient moonlight glow in upper center (smooth 4-stop Gaussian falloff, zero banding)
        if (!a11y.reduceTransparency) {
            Spacer(Modifier.matchParentSize().drawWithCache {
                val center = Offset(size.width * 0.5f, size.height * 0.24f)
                val radius = size.width * 0.62f
                val glow = Brush.radialGradient(
                    0f to palette.bedtime,
                    0.38f to palette.bedtime.copy(alpha = 0.42f),
                    0.72f to palette.bedtime.copy(alpha = 0.10f),
                    1f to Color.Transparent,
                    center = center,
                    radius = radius,
                )
                onDrawBehind {
                    drawCircle(glow, radius, center, alpha = if (isDark) 0.20f else 0.12f)
                }
            })
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar: Status capsule + night count badge
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusAccent.copy(alpha = if (isDark) 0.17f else 0.11f),
                    border = BorderStroke(
                        width = 0.65.dp,
                        color = statusAccent.copy(alpha = if (isDark) 0.34f else 0.22f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isLocked && !isActive) {
                            PerfIcon(
                                imageVector = PerfIcon.Lock,
                                modifier = Modifier.size(12.dp),
                                tint = statusAccent,
                                contentDescription = null,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .clip(CircleShape)
                                    .background(statusAccent),
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = statusAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (config.sessionCount > 0L) {
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHighest.copy(alpha = if (isDark) 0.45f else 0.65f),
                    ) {
                        Text(
                            text = homeResources.getString(R.string.sleep_guard_hero_nights, config.sessionCount),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Centerpiece: Nocturnal Sanctuary Arc + Big Tabular Window Readout
            NocturnalWindowArcHero(
                windowSpanFraction = (windowMinutes / 720f).coerceIn(0.32f, 0.92f),
                isActive = isActive,
                activeProgress = activeProgress,
                palette = palette,
                isDark = isDark,
                eyebrow = if (isActive) {
                    homeResources.getString(R.string.sleep_guard_hero_remaining_label)
                } else {
                    homeResources.getString(R.string.sleep_guard_hero_window_label)
                },
                primaryReadout = if (isActive) {
                    sleepCompactDurationLabel(remainingMinutes)
                } else {
                    "${sleepTimeLabel(reminderTime)} → ${sleepTimeLabel(autoExitTime)}"
                },
                badgeText = if (isActive) {
                    homeResources.getString(R.string.sleep_guard_hero_exit_at, activeEndLabel)
                } else {
                    homeResources.getString(R.string.sleep_guard_hero_duration_badge, windowDurationLabel)
                },
            )

            // Active native shield micro-glass status capsules
            if (isActive && (shield.activeNativeZen || shield.activeFrozenCount > 0)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (shield.activeNativeZen) {
                        SleepHeroShieldCapsule(
                            icon = PerfIcon.DarkMode,
                            label = homeResources.getString(
                                if (shield.supportsZenDeviceEffects) {
                                    R.string.sleep_shield_hero_zen_grayscale
                                } else {
                                    R.string.sleep_shield_hero_zen_dnd
                                },
                            ),
                            accent = indigoInk,
                            isDark = isDark,
                        )
                    }
                    if (shield.activeFrozenCount > 0) {
                        SleepHeroShieldCapsule(
                            icon = PerfIcon.Memory,
                            label = homeResources.getString(
                                R.string.sleep_shield_hero_frozen_apps,
                                shield.activeFrozenCount,
                            ),
                            accent = emeraldInk,
                            isDark = isDark,
                        )
                    }
                    if (config.allowPhoneCalls) {
                        SleepHeroShieldCapsule(
                            icon = PerfIcon.VerifiedUser,
                            label = homeResources.getString(R.string.sleep_shield_hero_calls_allowed),
                            accent = skyInk,
                            isDark = isDark,
                        )
                    }
                }
            }

            // Completion encouragement (only within 12h after finishing a sleep session)
            if (SleepModePolicy.shouldShowCompletionEncouragement(config, nowEpochMs) &&
                storeFlow.collectAsState().value.enablePositiveReinforcement
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.goal.copy(alpha = if (isDark) 0.16f else 0.10f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Check,
                            modifier = Modifier.size(15.dp),
                            tint = palette.goal,
                            contentDescription = null,
                        )
                        Text(
                            text = homeResources.getString(R.string.sleep_mode_encouragement_done, config.sessionCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.goal,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Inline overlay permission guidance ONLY when permission is missing
            if (!hasOverlayPermission && !isActive) {
                val warn = overlaySemanticWarningColor()
                Surface(
                    onClick = {
                        LiquidGlassHaptics.softTap(view)
                        onGrantOverlayPermission?.invoke() ?: onStartClick()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = warn.copy(alpha = if (isDark) 0.16f else 0.11f),
                    border = BorderStroke(0.75.dp, warn.copy(alpha = 0.28f)),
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
                            tint = warn,
                            contentDescription = null,
                        )
                        Text(
                            text = homeResources.getString(R.string.sleep_guard_hero_overlay_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = homeResources.getString(R.string.sleep_mode_overlay_permission_btn),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = warn,
                        )
                    }
                }
            }

            // Primary Action CTA
            LiquidGlassButton(
                onClick = onStartClick,
                enabled = !isActive,
                containerColor = palette.bedtime,
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth(),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.DarkMode,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isActive) {
                        homeResources.getString(R.string.sleep_mode_active_btn, activeEndLabel)
                    } else {
                        homeResources.getString(R.string.sleep_guard_hero_start_now)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Compact inline "Allow phone calls" switch seamlessly anchored in hero footer
            HorizontalDivider(
                thickness = 0.5.dp,
                color = cs.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.55f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = editable, role = Role.Switch) {
                        LiquidGlassHaptics.toggle(view, !config.allowPhoneCalls)
                        onAllowCalls(!config.allowPhoneCalls)
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (config.allowPhoneCalls) {
                                palette.bedtime.copy(alpha = if (isDark) 0.20f else 0.12f)
                            } else {
                                cs.surfaceContainerHighest.copy(alpha = 0.7f)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.VerifiedUser,
                        modifier = Modifier.size(16.dp),
                        tint = if (config.allowPhoneCalls) palette.bedtime else cs.onSurfaceVariant,
                        contentDescription = null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = homeResources.getString(R.string.sleep_mode_config_allow_calls_switch),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (editable) cs.onSurface else cs.onSurface.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isLocked) {
                            homeResources.getString(R.string.sleep_guard_hero_calls_locked)
                        } else {
                            homeResources.getString(R.string.sleep_guard_hero_calls_short)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PerfSwitch(
                    checked = config.allowPhoneCalls,
                    onCheckedChange = onAllowCalls,
                    enabled = editable,
                )
            }
        }
    }
}

@Composable
private fun NocturnalWindowArcHero(
    windowSpanFraction: Float,
    isActive: Boolean,
    activeProgress: Float,
    palette: SleepVisualPalette,
    isDark: Boolean,
    eyebrow: String,
    primaryReadout: String,
    badgeText: String,
) {
    val cs = MaterialTheme.colorScheme
    val trackColor = cs.onSurface.copy(alpha = if (isDark) 0.12f else 0.08f)
    val tickColor = cs.onSurfaceVariant.copy(alpha = if (isDark) 0.28f else 0.22f)
    val startAccent = palette.bedtime
    val endAccent = palette.wake

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Spacer(Modifier.matchParentSize().drawWithCache {
            val strokePx = 10.dp.toPx()
            val maxDiameter = minOf(size.width - 28.dp.toPx(), size.height * 1.62f)
            val radius = (maxDiameter / 2f).coerceAtLeast(60.dp.toPx())
            val center = Offset(size.width / 2f, radius + 16.dp.toPx())
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            val totalStartAngle = 175f
            val totalSweepAngle = 190f
            val arcBrush = Brush.horizontalGradient(
                colors = listOf(startAccent, Color(0xFF7B78F2), endAccent),
                startX = center.x - radius,
                endX = center.x + radius,
            )
            val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val glowStroke1 = Stroke(width = strokePx * 2.1f, cap = StrokeCap.Round)
            val beaconRadius = 14.dp.toPx()
            val beaconHalo = Brush.radialGradient(
                0f to endAccent,
                0.35f to endAccent.copy(alpha = 0.45f),
                0.72f to endAccent.copy(alpha = 0.10f),
                1f to Color.Transparent,
                center = Offset.Zero,
                radius = beaconRadius,
            )
            onDrawBehind {

                // Subtle dial tick marks along the outer perimeter
                val tickCount = 12
                for (i in 0..tickCount) {
                    val deg = totalStartAngle + (totalSweepAngle * i / tickCount.toFloat())
                    val rad = Math.toRadians(deg.toDouble())
                    val innerR = radius + strokePx * 0.72f
                    val outerR = innerR + if (i % 3 == 0) 5.dp.toPx() else 2.5.dp.toPx()
                    drawLine(
                        color = tickColor,
                        start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                        end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                        strokeWidth = if (i % 3 == 0) 1.4.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Full nocturnal track arch
                drawArc(
                    color = trackColor,
                    startAngle = totalStartAngle,
                    sweepAngle = totalSweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = arcStroke,
                )

                // Active configured window arc centered gracefully on the sanctuary arch
                val windowSweep = (totalSweepAngle * windowSpanFraction).coerceIn(58f, totalSweepAngle - 16f)
                val windowStart = totalStartAngle + (totalSweepAngle - windowSweep) / 2f
                // Soft glow halo underneath the active window arc
                drawArc(
                    brush = arcBrush,
                    startAngle = windowStart,
                    sweepAngle = windowSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    alpha = if (isDark) 0.24f else 0.16f,
                    style = glowStroke1,
                )

                // Main luminous window arc
                drawArc(
                    brush = arcBrush,
                    startAngle = windowStart,
                    sweepAngle = windowSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    alpha = if (isActive) 0.45f else 0.96f,
                    style = arcStroke,
                )

                // Elapsed highlight when sleep mode is currently active
                if (isActive && activeProgress > 0f) {
                    drawArc(
                        brush = arcBrush,
                        startAngle = windowStart,
                        sweepAngle = windowSweep * activeProgress,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = arcStroke,
                    )
                }

                // Start (bedtime) & end (auto-exit) glowing anchor beads
                fun pointOnArc(angleDeg: Float): Offset {
                    val rad = Math.toRadians(angleDeg.toDouble())
                    return Offset(
                        center.x + (radius * cos(rad)).toFloat(),
                        center.y + (radius * sin(rad)).toFloat(),
                    )
                }
                val startPt = pointOnArc(windowStart)
                val endPt = pointOnArc(windowStart + windowSweep)
                drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = startPt)
                drawCircle(color = startAccent, radius = 2.dp.toPx(), center = startPt)
                drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = endPt)
                drawCircle(color = endAccent, radius = 2.dp.toPx(), center = endPt)

                if (isActive && activeProgress > 0f) {
                    val elapsedPt = pointOnArc(windowStart + windowSweep * activeProgress)
                    translate(elapsedPt.x, elapsedPt.y) {
                        drawCircle(
                            brush = beaconHalo,
                            radius = beaconRadius,
                            center = Offset.Zero,
                            alpha = if (isDark) 0.56f else 0.40f,
                        )
                    }
                    drawCircle(color = Color.White, radius = 4.4.dp.toPx(), center = elapsedPt)
                    drawCircle(color = endAccent, radius = 2.5.dp.toPx(), center = elapsedPt)
                }
            }
        })

        // Centered typography nestled cleanly inside the arch
        Column(
            modifier = Modifier.padding(bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = primaryReadout,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-0.6).sp,
                ),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val badgeInk = if (isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA)
            Surface(
                shape = CircleShape,
                color = badgeInk.copy(alpha = if (isDark) 0.17f else 0.10f),
                border = BorderStroke(
                    width = 0.65.dp,
                    color = badgeInk.copy(alpha = if (isDark) 0.32f else 0.22f),
                ),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = badgeInk,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SleepHeroShieldCapsule(
    icon: ImageVector,
    label: String,
    accent: Color,
    isDark: Boolean,
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(
            width = 0.65.dp,
            color = accent.copy(alpha = if (isDark) 0.34f else 0.24f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.5.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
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
internal fun SleepScheduleCard(
    config: SleepModeConfig,
    nowEpochMs: Long,
    palette: SleepVisualPalette,
    onConfigClick: () -> Unit,
    onLockClick: () -> Unit,
) {
    val homeResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val a11y = LocalLiquidGlassAccessibility.current
    val glassPalette = LocalLiquidGlassPalette.current
    val view = LocalView.current
    val stacked = LocalDensity.current.fontScale >= 1.4f

    val isActive = SleepModePolicy.isSessionActiveAt(config, nowEpochMs)
    val isLocked = SleepModePolicy.isLockedAt(config, nowEpochMs)
    val reminderTime = LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60)
    val autoExitTime = LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60)
    val lockRemaining = if (isLocked) formatSleepLockRemaining(config.lockEndTime - nowEpochMs) else null

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Section Eyebrow
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = homeResources.getString(R.string.sleep_schedule_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (isLocked) {
                    homeResources.getString(R.string.sleep_mode_tile_locked_hint)
                } else {
                    homeResources.getString(R.string.sleep_guard_schedule_tap_hint)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isLocked) overlaySemanticWarningColor() else cs.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }

        // Symmetric Dual Time Cards
        val reminderTile: @Composable (Modifier) -> Unit = { mod ->
            SleepClockScheduleTile(
                icon = PerfIcon.Notifications,
                accent = palette.bedtime,
                active = config.reminderEnabled,
                label = homeResources.getString(R.string.sleep_mode_tile_reminder),
                clockValue = if (config.reminderEnabled) {
                    sleepTimeLabel(reminderTime)
                } else {
                    homeResources.getString(R.string.sleep_mode_tile_reminder_off)
                },
                isClockNumeric = config.reminderEnabled,
                hint = when {
                    isLocked -> homeResources.getString(R.string.sleep_mode_tile_locked_hint)
                    config.reminderEnabled -> homeResources.getString(R.string.sleep_mode_tile_reminder_hint)
                    else -> homeResources.getString(R.string.sleep_guard_schedule_reminder_off_hint)
                },
                enabled = !isActive,
                isDark = isDark,
                onClick = {
                    LiquidGlassHaptics.softTap(view)
                    onConfigClick()
                },
                modifier = mod,
            )
        }
        val autoExitTile: @Composable (Modifier) -> Unit = { mod ->
            SleepClockScheduleTile(
                icon = PerfIcon.LightMode,
                accent = palette.wake,
                active = true,
                label = homeResources.getString(R.string.sleep_mode_tile_auto_exit),
                clockValue = sleepTimeLabel(autoExitTime),
                isClockNumeric = true,
                hint = if (isLocked) {
                    homeResources.getString(R.string.sleep_mode_tile_locked_hint)
                } else {
                    homeResources.getString(R.string.sleep_mode_tile_auto_exit_hint)
                },
                enabled = !isActive,
                isDark = isDark,
                onClick = {
                    LiquidGlassHaptics.softTap(view)
                    onConfigClick()
                },
                modifier = mod,
            )
        }

        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                reminderTile(Modifier.fillMaxWidth())
                autoExitTile(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                reminderTile(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                autoExitTile(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }

        // Single-row Anti-Bypass Schedule Lock Control Bar
        val lockAccent = if (isLocked) overlaySemanticWarningColor() else palette.bedtime
        val lockShape = RoundedCornerShape(18.dp)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(lockShape)
                .clickable(role = Role.Button) {
                    LiquidGlassHaptics.softTap(view)
                    onLockClick()
                },
            shape = lockShape,
            color = if (isLocked) {
                lockAccent.copy(alpha = if (isDark) 0.14f else 0.08f)
            } else {
                surfaceCardColors.containerColor
            },
            border = if (isLocked) {
                BorderStroke(0.9.dp, lockAccent.copy(alpha = 0.35f))
            } else {
                liquidGlassContentBorder()
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(lockAccent.copy(alpha = if (isDark) 0.22f else 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        modifier = Modifier.size(18.dp),
                        tint = lockAccent,
                        contentDescription = null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = homeResources.getString(R.string.sleep_guard_lock_row_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isLocked && lockRemaining != null) {
                            homeResources.getString(R.string.sleep_guard_lock_row_locked, lockRemaining)
                        } else {
                            homeResources.getString(R.string.sleep_guard_lock_row_unlocked)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = if (isLocked) lockAccent else cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = lockAccent.copy(alpha = if (isDark) 0.22f else 0.12f),
                ) {
                    Text(
                        text = if (isLocked) {
                            homeResources.getString(R.string.sleep_mode_extend_lock_btn)
                        } else {
                            homeResources.getString(R.string.sleep_guard_lock_action_set)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = lockAccent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepClockScheduleTile(
    icon: ImageVector,
    accent: Color,
    active: Boolean,
    label: String,
    clockValue: String,
    isClockNumeric: Boolean,
    hint: String,
    enabled: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = shape,
        color = surfaceCardColors.containerColor,
        border = if (active) {
            BorderStroke(0.8.dp, accent.copy(alpha = if (isDark) 0.26f else 0.16f))
        } else {
            liquidGlassContentBorder()
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (active) accent.copy(alpha = if (isDark) 0.22f else 0.13f)
                                else cs.surfaceContainerHighest.copy(alpha = 0.8f),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = icon,
                            modifier = Modifier.size(14.dp),
                            tint = if (active) accent else cs.onSurfaceVariant,
                            contentDescription = null,
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(6.5.dp)
                        .clip(CircleShape)
                        .background(if (active) accent else cs.outlineVariant),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = clockValue,
                style = if (isClockNumeric) {
                    MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-0.5).sp,
                    )
                } else {
                    MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                color = if (active) cs.onSurface else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SleepModeConfigBottomSheet(
    config: SleepModeConfig,
    nowEpochMs: Long,
    palette: SleepVisualPalette,
    onDismiss: () -> Unit,
    onSave: (reminderEnabled: Boolean, reminderMinuteOfDay: Int, autoExitMinuteOfDay: Int) -> Unit,
) {
    val homeResources = LocalResources.current
    val context = LocalContext.current
    val view = LocalView.current
    val isLocked = SleepModePolicy.isLockedAt(config, nowEpochMs)

    var reminderEnabled by remember(config) { mutableStateOf(config.reminderEnabled) }
    var reminderTime by remember(config) {
        mutableStateOf(LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60))
    }
    var autoExitTime by remember(config) {
        mutableStateOf(LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60))
    }

    fun pickTime(initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
            initial.hour,
            initial.minute,
            true,
        ).show()
    }

    LiquidGlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = homeResources.getString(R.string.sleep_mode_config_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = homeResources.getString(R.string.sleep_mode_config_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(homeResources.getString(R.string.i18n_home_cancel))
                }
            }

            if (isLocked) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.manualContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            modifier = Modifier.size(16.dp),
                            tint = palette.manual,
                            contentDescription = null,
                        )
                        Text(
                            text = homeResources.getString(
                                R.string.sleep_mode_config_locked_banner,
                                formatSleepLockRemaining(config.lockEndTime - nowEpochMs),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.manual,
                        )
                    }
                }
            }

            LiquidGlassGroupedCard {
                TextSwitch(
                    title = homeResources.getString(R.string.sleep_mode_config_reminder_switch),
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it },
                    enabled = !isLocked,
                    onClick = if (!isLocked) ({ reminderEnabled = !reminderEnabled }) else null,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SleepTimePickerTile(
                    icon = PerfIcon.Notifications,
                    accent = palette.bedtime,
                    accentContainer = palette.bedtimeContainer,
                    title = homeResources.getString(R.string.sleep_mode_config_reminder_time),
                    timeText = sleepTimeLabel(reminderTime),
                    enabled = !isLocked && reminderEnabled,
                    onPickTime = { pickTime(reminderTime) { reminderTime = it } },
                    onStepMinus = {
                        LiquidGlassHaptics.segmentTick(view)
                        reminderTime = reminderTime.minusMinutes(15)
                    },
                    onStepPlus = {
                        LiquidGlassHaptics.segmentTick(view)
                        reminderTime = reminderTime.plusMinutes(15)
                    },
                    modifier = Modifier.weight(1f),
                )
                SleepTimePickerTile(
                    icon = PerfIcon.LightMode,
                    accent = palette.wake,
                    accentContainer = palette.wakeContainer,
                    title = homeResources.getString(R.string.sleep_mode_config_auto_exit_time),
                    timeText = sleepTimeLabel(autoExitTime),
                    enabled = !isLocked,
                    onPickTime = { pickTime(autoExitTime) { autoExitTime = it } },
                    onStepMinus = {
                        LiquidGlassHaptics.segmentTick(view)
                        autoExitTime = autoExitTime.minusMinutes(15)
                    },
                    onStepPlus = {
                        LiquidGlassHaptics.segmentTick(view)
                        autoExitTime = autoExitTime.plusMinutes(15)
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            LiquidGlassButton(
                onClick = {
                    onSave(
                        reminderEnabled,
                        reminderTime.hour * 60 + reminderTime.minute,
                        autoExitTime.hour * 60 + autoExitTime.minute,
                    )
                },
                enabled = !isLocked,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(homeResources.getString(R.string.sleep_mode_config_save))
            }
        }
    }
}

@Composable
internal fun SleepModeStartConfirmDialog(
    config: SleepModeConfig,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val homeResources = LocalResources.current
    val now = ZonedDateTime.now()
    val endEpochMs = rememberSaveable(config.autoExitMinuteOfDay) {
        SleepModePolicy.computeAutoExitEpochMs(now, config.autoExitMinuteOfDay)
    }
    val endLabel = Instant.ofEpochMilli(endEpochMs)
        .atZone(now.zone)
        .format(remember { DateTimeFormatter.ofPattern("HH:mm") })
    val durationMinutes = ((endEpochMs - now.toInstant().toEpochMilli()) / 60_000L).coerceAtLeast(1L)
    val durationText = sleepDurationLabel(durationMinutes)
    val bodyText = if (config.allowPhoneCalls) {
        homeResources.getString(R.string.sleep_mode_start_confirm_body_calls, endLabel, durationText)
    } else {
        homeResources.getString(R.string.sleep_mode_start_confirm_body_full, endLabel, durationText)
    }

    val isDark = LocalDarkTheme.current
    val amberInk = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(homeResources.getString(R.string.sleep_mode_start_confirm_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(text = bodyText, style = MaterialTheme.typography.bodyMedium)
                if (config.shizukuFreezeEnabled) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = amberInk.copy(alpha = if (isDark) 0.14f else 0.09f),
                        border = BorderStroke(0.75.dp, amberInk.copy(alpha = if (isDark) 0.34f else 0.24f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.WarningAmber,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(16.dp),
                                tint = amberInk,
                                contentDescription = null,
                            )
                            Text(
                                text = homeResources.getString(R.string.sleep_shield_warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = amberInk,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(endEpochMs) }) {
                Text(homeResources.getString(R.string.sleep_mode_start_confirm_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_cancel))
            }
        },
    )
}

@Composable
internal fun SleepOverlayPermissionDialog(
    onDismiss: () -> Unit,
    onGrant: () -> Unit,
) {
    val homeResources = LocalResources.current
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(homeResources.getString(R.string.sleep_mode_overlay_permission_title)) },
        text = {
            Text(
                text = homeResources.getString(R.string.sleep_mode_overlay_permission_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onGrant) {
                Text(homeResources.getString(R.string.sleep_mode_overlay_permission_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_cancel))
            }
        },
    )
}

@Composable
private fun formatSleepLockRemaining(remainingMs: Long): String =
    LockRemainingFormatter.formatRemaining(remainingMs)

@Composable
internal fun SleepMethodologyDialog(onDismiss: () -> Unit) {
    val homeResources = LocalResources.current
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(homeResources.getString(R.string.sleep_methodology_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = homeResources.getString(R.string.sleep_methodology_p1),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = homeResources.getString(R.string.sleep_methodology_p2),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = homeResources.getString(R.string.sleep_methodology_p3),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_methodology_close))
            }
        },
    )
}
