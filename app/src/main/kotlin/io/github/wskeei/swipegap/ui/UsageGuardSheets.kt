package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.util.UsageGuardIntentReminderPolicy as Reminders
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageGuardTag
import io.github.wskeei.swipegap.data.formatScheduleTimeRange
import io.github.wskeei.swipegap.data.formatWeekdays
import io.github.wskeei.swipegap.data.parseTimeOrNull
import io.github.wskeei.swipegap.data.parseWeekdays
import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveContainer
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningContainer
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.AllowedRequestWindow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val usageGuardDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
internal val usageGuardTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
internal val usageGuardLockDateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val usageGuardMonthDayTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

internal fun formatAllowedWindowRange(window: AllowedRequestWindow): String =
    formatScheduleTimeRange(window.startTime, window.endTime)

internal fun formatAllowedWindowDays(daysOfWeek: String): String =
    formatWeekdays(parseWeekdays(daysOfWeek))

internal fun formatNextAllowedWindowTime(
    nextEpochMs: Long,
    nowEpochMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val target = Instant.ofEpochMilli(nextEpochMs).atZone(zoneId)
    val now = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
    val timeText = target.format(usageGuardTimeFormatter)
    return when (target.toLocalDate()) {
        now.toLocalDate() -> "${pagesText(R.string.i18n_pages_usage_history_today)} $timeText"
        now.toLocalDate().plusDays(1) -> pagesText(R.string.i18n_pages_usage_window_next_day_badge, timeText)
        else -> target.format(usageGuardMonthDayTimeFormatter)
    }
}

@Composable
internal fun formatLockActiveText(lockEndTime: Long, nowMs: Long): String {
    val pageResources = LocalResources.current
    val formattedEnd = Instant.ofEpochMilli(lockEndTime)
        .atZone(ZoneId.systemDefault())
        .format(usageGuardLockDateTimeFormatter)
    val remaining = formatRemainingTime((lockEndTime - nowMs).coerceAtLeast(0L))
    return pageResources.getString(R.string.i18n_pages_usage_lock_active_until, formattedEnd, remaining)
}

@Composable
internal fun formatQuotaLimitText(maxRequests: Int?, maxMinutes: Int?): String {
    val pageResources = LocalResources.current
    val parts = buildList {
        maxRequests?.takeIf { it > 0 }?.let {
            add(pageResources.getString(R.string.i18n_pages_usage_quota_count_unit, it))
        }
        maxMinutes?.takeIf { it > 0 }?.let {
            add(pageResources.getString(R.string.i18n_pages_usage_quota_minutes_unit, it))
        }
    }
    return if (parts.isEmpty()) {
        pageResources.getString(R.string.i18n_pages_usage_quota_unlimited)
    } else {
        parts.joinToString(" · ")
    }
}

@Composable
internal fun formatTodayProgressText(
    usage: UsageGuardRecord.TargetDailyUsage?,
    limit: UsageGuardQuotaPolicy.QuotaLimit,
): String {
    val pageResources = LocalResources.current
    val usedReq = usage?.requestCount ?: 0
    val usedMin = usage?.totalMinutes ?: 0
    val reqPart = limit.maxRequests?.let {
        pageResources.getString(R.string.i18n_pages_usage_quota_today_requests_of, usedReq, it)
    } ?: pageResources.getString(R.string.i18n_pages_usage_quota_today_requests_only, usedReq)
    val minPart = limit.maxMinutes?.let {
        pageResources.getString(R.string.i18n_pages_usage_quota_today_minutes_of, usedMin, it)
    } ?: pageResources.getString(R.string.i18n_pages_usage_quota_today_minutes_only, usedMin)
    return "$reqPart · $minPart"
}

@Composable
internal fun formatWindowStatusCaption(
    status: UsageGuardRequestWindowPolicy.WindowStatus,
    nowMs: Long,
): String {
    val pageResources = LocalResources.current
    return when {
        !status.isRestricted -> pageResources.getString(R.string.i18n_pages_usage_window_status_all_day)
        status.isAlwaysBlocked -> pageResources.getString(R.string.i18n_pages_usage_window_status_always_blocked)
        status.isAllowed -> {
            val active = status.activeWindow
            if (active != null) {
                pageResources.getString(
                    R.string.i18n_pages_usage_window_status_open_now,
                    "${active.startTime}-${active.endTime}",
                )
            } else {
                pageResources.getString(R.string.i18n_pages_usage_window_status_all_day)
            }
        }
        else -> {
            val next = status.nextAllowedAtEpochMs?.let { formatNextAllowedWindowTime(it, nowMs) }
            if (next != null) {
                pageResources.getString(R.string.i18n_pages_usage_window_status_blocked_now, next)
            } else {
                pageResources.getString(R.string.i18n_pages_usage_window_status_blocked_short)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AppPolicyBottomSheet(
    appId: String,
    appName: String,
    isWhitelistScope: Boolean,
    removeLabel: String,
    profile: UsageGuardAppProfile?,
    settings: SettingsStore,
    todayUsage: UsageGuardRecord.TargetDailyUsage?,
    isGloballyLocked: Boolean,
    globalLockEndTime: Long,
    nowMs: Long,
    onDismiss: () -> Unit,
    onSelectGrantMode: (Int) -> Unit,
    onSaveRequestWindows: (mode: Int, windows: List<AllowedRequestWindow>) -> Unit,
    onSaveQuota: (maxRequests: Int?, maxMinutes: Int?) -> Unit,
    onOpenAppLock: () -> Unit,
    onRemove: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val currentGrantMode = profile?.grantMode ?: settings.usageGuardDefaultGrantMode
    val appLockEndTime = profile?.lockEndTime ?: 0L
    val isAppLocked = UsageGuardLockPolicy.isLocked(appLockEndTime, nowMs)
    val effectiveLockEndTime = maxOf(globalLockEndTime, appLockEndTime)
    val isAnyLocked = isGloballyLocked || isAppLocked

    val effectiveLimit = UsageGuardQuotaPolicy.effectiveLimit(
        profile?.dailyMaxRequests,
        profile?.dailyMaxMinutes,
        settings.usageGuardDefaultDailyMaxRequests,
        settings.usageGuardDefaultDailyMaxMinutes,
    )

    var selectedWindowMode by remember(appId, profile?.requestWindowMode) {
        mutableIntStateOf(profile?.requestWindowMode ?: UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT)
    }
    var draftWindows by remember(appId, profile?.allowedRequestWindowsJson) {
        mutableStateOf(profile?.allowedRequestWindows.orEmpty())
    }
    var editingWindowIndex by remember { mutableStateOf<Int?>(null) }
    var showAddWindowDialog by remember { mutableStateOf(false) }

    var appMaxRequestsText by remember(appId, profile?.dailyMaxRequests) {
        mutableStateOf(profile?.dailyMaxRequests?.toString().orEmpty())
    }
    var appMaxMinutesText by remember(appId, profile?.dailyMaxMinutes) {
        mutableStateOf(profile?.dailyMaxMinutes?.toString().orEmpty())
    }

    val liveDraftWindowStatus = remember(
        selectedWindowMode,
        draftWindows,
        settings.usageGuardDefaultAllowedRequestWindows,
        nowMs / 30_000L,
    ) {
        UsageGuardRequestWindowPolicy.evaluate(
            appMode = selectedWindowMode,
            appWindows = draftWindows,
            defaultWindows = settings.usageGuardDefaultAllowedRequestWindows,
            nowEpochMs = nowMs,
        )
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LiquidGlassModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // App identity header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cs.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(appId = appId, modifier = Modifier.size(34.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isAnyLocked) {
                        Text(
                            text = formatLockActiveText(effectiveLockEndTime, nowMs),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = overlaySemanticWarningColor(),
                        )
                    } else if (isWhitelistScope) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_usage_whitelist_skip),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                if (isAnyLocked) {
                    val (warnBg, warnFg) = overlaySemanticWarningContainer()
                    OverlayStatusPill(
                        text = pageResources.getString(R.string.i18n_pages_usage_app_locked_badge),
                        containerColor = warnBg,
                        contentColor = warnFg,
                        leadingIcon = PerfIcon.Lock,
                    )
                }
            }

            if (!isWhitelistScope) {
                // Today usage strip
                val progressText = formatTodayProgressText(todayUsage, effectiveLimit)
                OverlayInsetPanel(padding = 12.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_usage_quota_today_progress, progressText),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                            color = cs.onSurface,
                        )
                        val progressFraction = computeQuotaProgressFraction(todayUsage, effectiveLimit)
                        if (progressFraction != null) {
                            QuotaProgressBar(fraction = progressFraction)
                        }
                    }
                }

                // Section 1: Grant Mode
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_rule_request_grant_mode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val grantModes = listOf(
                        UsageGuardPolicy.GRANT_MODE_STRICT to pageResources.getString(R.string.i18n_pages_strict_mode),
                        UsageGuardPolicy.GRANT_MODE_RESUMABLE to pageResources.getString(R.string.i18n_pages_standard_mode),
                    )
                    LiquidGlassSegmentedControl(
                        items = grantModes,
                        selectedIndex = if (currentGrantMode == UsageGuardPolicy.GRANT_MODE_STRICT) 0 else 1,
                        labelProvider = { it.second },
                        onSelect = { _, (mode, _) -> onSelectGrantMode(mode) },
                    )
                    Text(
                        text = if (currentGrantMode == UsageGuardPolicy.GRANT_MODE_STRICT) {
                            pageResources.getString(R.string.i18n_pages_request_again_after_leaving_the_app)
                        } else {
                            pageResources.getString(R.string.i18n_pages_return_anytime_before_expiry)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }

                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.25f))

                // Section 2: Allowed Request Time Windows (NEW)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_usage_window_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        WindowLiveStatusBadge(status = liveDraftWindowStatus, nowMs = nowMs)
                    }
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_usage_window_app_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    if (isAppLocked && !isGloballyLocked) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_usage_window_locked_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = overlaySemanticWarningColor(),
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val windowModes = listOf(
                            UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT to pageResources.getString(R.string.i18n_pages_usage_window_mode_follow_default),
                            UsageGuardRequestWindowPolicy.WINDOW_MODE_ALWAYS_ALLOW to pageResources.getString(R.string.i18n_pages_usage_window_mode_always_allow),
                            UsageGuardRequestWindowPolicy.WINDOW_MODE_CUSTOM to pageResources.getString(R.string.i18n_pages_usage_window_mode_custom),
                            UsageGuardRequestWindowPolicy.WINDOW_MODE_ALWAYS_BLOCK to pageResources.getString(R.string.i18n_pages_usage_window_mode_always_block),
                        )
                        windowModes.forEach { (mode, label) ->
                            LiquidGlassChip(
                                label = label,
                                selected = selectedWindowMode == mode,
                                enabled = !isGloballyLocked,
                                onClick = { selectedWindowMode = mode },
                            )
                        }
                    }

                    when (selectedWindowMode) {
                        UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT -> {
                            val inherited = settings.usageGuardDefaultAllowedRequestWindows
                            OverlayInsetPanel(padding = 12.dp) {
                                if (inherited.isEmpty()) {
                                    Text(
                                        text = "${pageResources.getString(R.string.i18n_pages_usage_window_inherited_prefix)}${pageResources.getString(R.string.i18n_pages_usage_window_status_all_day)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = pageResources.getString(R.string.i18n_pages_usage_window_inherited_prefix).trimEnd(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onSurfaceVariant,
                                        )
                                        inherited.forEach { window ->
                                            Text(
                                                text = "${formatAllowedWindowRange(window)} · ${formatAllowedWindowDays(window.daysOfWeek)}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                color = cs.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        UsageGuardRequestWindowPolicy.WINDOW_MODE_CUSTOM -> {
                            AllowedWindowsListSection(
                                windows = draftWindows,
                                enabled = !isGloballyLocked,
                                emptyHint = pageResources.getString(R.string.i18n_pages_usage_window_empty_custom),
                                onAddPreset = { preset ->
                                    draftWindows = UsageGuardRequestWindowPolicy.normalizeWindows(draftWindows + preset)
                                },
                                onEdit = { index -> editingWindowIndex = index },
                                onDelete = { index ->
                                    draftWindows = draftWindows.filterIndexed { i, _ -> i != index }
                                },
                                onAddNew = { showAddWindowDialog = true },
                            )
                        }

                        UsageGuardRequestWindowPolicy.WINDOW_MODE_ALWAYS_BLOCK -> {
                            OverlayInsetPanel(
                                padding = 12.dp,
                                accentBorderColor = overlaySemanticWarningColor().copy(alpha = 0.45f),
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_usage_window_status_always_blocked),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = overlaySemanticWarningColor(),
                                )
                            }
                        }

                        else -> {
                            OverlayInsetPanel(padding = 12.dp) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_usage_window_status_all_day),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    LiquidGlassButton(
                        enabled = !isGloballyLocked,
                        onClick = {
                            onSaveRequestWindows(selectedWindowMode, draftWindows)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_usage_window_save))
                    }
                }

                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.25f))

                // Section 3: Daily Quota
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_usage_app_quota_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_usage_app_quota_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    val defaultReqHint = settings.usageGuardDefaultDailyMaxRequests?.let {
                        pageResources.getString(
                            R.string.i18n_pages_usage_quota_follow_default,
                            pageResources.getString(R.string.i18n_pages_usage_quota_count_unit, it),
                        )
                    } ?: pageResources.getString(R.string.i18n_pages_usage_quota_unlimited)
                    val defaultMinHint = settings.usageGuardDefaultDailyMaxMinutes?.let {
                        pageResources.getString(
                            R.string.i18n_pages_usage_quota_follow_default,
                            pageResources.getString(R.string.i18n_pages_usage_quota_minutes_unit, it),
                        )
                    } ?: pageResources.getString(R.string.i18n_pages_usage_quota_unlimited)
                    val quotaFontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackQuotaFields = maxWidth < 310.dp || quotaFontScale >= 1.25f
                        val reqField: @Composable (Modifier) -> Unit = { mod ->
                            LiquidGlassTextField(
                                value = appMaxRequestsText,
                                onValueChange = { value ->
                                    if (value.all(Char::isDigit) && value.length <= 4) {
                                        appMaxRequestsText = value
                                    }
                                },
                                modifier = mod,
                                label = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_max_requests)) },
                                placeholder = { Text(defaultReqHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                enabled = !isGloballyLocked,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                        }
                        val minField: @Composable (Modifier) -> Unit = { mod ->
                            LiquidGlassTextField(
                                value = appMaxMinutesText,
                                onValueChange = { value ->
                                    if (value.all(Char::isDigit) && value.length <= 4) {
                                        appMaxMinutesText = value
                                    }
                                },
                                modifier = mod,
                                label = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_max_minutes)) },
                                placeholder = { Text(defaultMinHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                enabled = !isGloballyLocked,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                        }
                        if (stackQuotaFields) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                reqField(Modifier.fillMaxWidth())
                                minField(Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                reqField(Modifier.weight(1f))
                                minField(Modifier.weight(1f))
                            }
                        }
                    }
                    LiquidGlassButton(
                        enabled = !isGloballyLocked,
                        onClick = {
                            onSaveQuota(
                                appMaxRequestsText.toIntOrNull(),
                                appMaxMinutesText.toIntOrNull(),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_usage_quota_save))
                    }
                }

                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.25f))

                // Section 4: Lock App
                LiquidGlassTonalButton(
                    enabled = !isGloballyLocked,
                    onClick = onOpenAppLock,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        if (isAppLocked) {
                            pageResources.getString(R.string.i18n_pages_usage_lock_extend_action)
                        } else {
                            pageResources.getString(R.string.i18n_pages_usage_app_lock_action)
                        },
                    )
                }
            }

            LiquidGlassDestructiveButton(
                enabled = !isAnyLocked,
                tonal = true,
                onClick = onRemove,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(removeLabel)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showAddWindowDialog) {
        TimeWindowEditorDialog(
            initial = AllowedRequestWindow(startTime = "19:00", endTime = "21:00", daysOfWeek = "1,2,3,4,5,6,7"),
            onDismiss = { showAddWindowDialog = false },
            onConfirm = { created ->
                draftWindows = UsageGuardRequestWindowPolicy.normalizeWindows(draftWindows + created)
                showAddWindowDialog = false
            },
        )
    }

    editingWindowIndex?.let { index ->
        draftWindows.getOrNull(index)?.let { current ->
            TimeWindowEditorDialog(
                initial = current,
                onDismiss = { editingWindowIndex = null },
                onConfirm = { updated ->
                    val nextList = draftWindows.toMutableList().apply { set(index, updated) }
                    draftWindows = UsageGuardRequestWindowPolicy.normalizeWindows(nextList)
                    editingWindowIndex = null
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DefaultAllowedWindowsSheet(
    currentWindows: List<AllowedRequestWindow>,
    isGloballyLocked: Boolean,
    nowMs: Long,
    onDismiss: () -> Unit,
    onSave: (List<AllowedRequestWindow>) -> Unit,
) {
    val pageResources = LocalResources.current
    var draftWindows by remember(currentWindows) { mutableStateOf(currentWindows) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val draftStatus = remember(draftWindows, nowMs / 30_000L) {
        UsageGuardRequestWindowPolicy.evaluate(
            appMode = UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
            appWindows = emptyList(),
            defaultWindows = draftWindows,
            nowEpochMs = nowMs,
        )
    }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_usage_window_default_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                WindowLiveStatusBadge(status = draftStatus, nowMs = nowMs)
            }
            Text(
                text = pageResources.getString(R.string.i18n_pages_usage_window_default_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AllowedWindowsListSection(
                windows = draftWindows,
                enabled = !isGloballyLocked,
                emptyHint = pageResources.getString(R.string.i18n_pages_usage_window_status_all_day),
                onAddPreset = { preset ->
                    draftWindows = UsageGuardRequestWindowPolicy.normalizeWindows(draftWindows + preset)
                },
                onEdit = { editingIndex = it },
                onDelete = { index ->
                    draftWindows = draftWindows.filterIndexed { i, _ -> i != index }
                },
                onAddNew = { showAddDialog = true },
            )

            if (draftWindows.isNotEmpty()) {
                LiquidGlassTonalButton(
                    enabled = !isGloballyLocked,
                    onClick = { draftWindows = emptyList() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_usage_window_clear_all))
                }
            }

            LiquidGlassButton(
                enabled = !isGloballyLocked,
                onClick = {
                    onSave(draftWindows)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(pageResources.getString(R.string.i18n_pages_usage_window_save))
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAddDialog) {
        TimeWindowEditorDialog(
            initial = AllowedRequestWindow(startTime = "19:00", endTime = "21:00", daysOfWeek = "1,2,3,4,5,6,7"),
            onDismiss = { showAddDialog = false },
            onConfirm = { created ->
                draftWindows = UsageGuardRequestWindowPolicy.normalizeWindows(draftWindows + created)
                showAddDialog = false
            },
        )
    }

    editingIndex?.let { index ->
        draftWindows.getOrNull(index)?.let { current ->
            TimeWindowEditorDialog(
                initial = current,
                onDismiss = { editingIndex = null },
                onConfirm = { updated ->
                    val nextList = draftWindows.toMutableList().apply { set(index, updated) }
                    draftWindows = UsageGuardRequestWindowPolicy.normalizeWindows(nextList)
                    editingIndex = null
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllowedWindowsListSection(
    windows: List<AllowedRequestWindow>,
    enabled: Boolean,
    emptyHint: String,
    onAddPreset: (AllowedRequestWindow) -> Unit,
    onEdit: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onAddNew: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (windows.isEmpty()) {
            OverlayInsetPanel(padding = 12.dp) {
                Text(
                    text = emptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        } else {
            OverlayInsetPanel(padding = 4.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    windows.forEachIndexed { index, window ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = enabled) { onEdit(index) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Schedule,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = formatAllowedWindowRange(window),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = cs.onSurface,
                                )
                                Text(
                                    text = formatAllowedWindowDays(window.daysOfWeek),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            if (enabled) {
                                PerfIconButton(
                                    imageVector = PerfIcon.Delete,
                                    onClick = { onDelete(index) },
                                )
                            }
                        }
                        if (index != windows.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                thickness = 0.5.dp,
                                color = cs.outlineVariant.copy(alpha = 0.45f),
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_usage_window_quick_presets),
                style = MaterialTheme.typography.labelMedium,
                color = cs.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val quickPresets = listOf(
                    pageResources.getString(R.string.i18n_pages_usage_window_preset_lunch) to
                        AllowedRequestWindow("12:00", "13:30", "1,2,3,4,5,6,7"),
                    pageResources.getString(R.string.i18n_pages_usage_window_preset_evening) to
                        AllowedRequestWindow("19:00", "21:00", "1,2,3,4,5,6,7"),
                    pageResources.getString(R.string.i18n_pages_usage_window_preset_weekend) to
                        AllowedRequestWindow("00:00", "23:59", "6,7"),
                )
                quickPresets.forEach { (label, preset) ->
                    LiquidGlassChip(
                        label = label,
                        selected = preset in windows,
                        enabled = enabled,
                        leadingIcon = {
                            PerfIcon(
                                imageVector = PerfIcon.Add,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        },
                        onClick = { onAddPreset(preset) },
                    )
                }
            }
        }

        LiquidGlassTonalButton(
            enabled = enabled,
            onClick = onAddNew,
            modifier = Modifier.fillMaxWidth(),
        ) {
            PerfIcon(
                imageVector = PerfIcon.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(pageResources.getString(R.string.i18n_pages_usage_window_add))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimeWindowEditorDialog(
    initial: AllowedRequestWindow,
    onDismiss: () -> Unit,
    onConfirm: (AllowedRequestWindow) -> Unit,
) {
    val pageResources = LocalResources.current
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val palette = LocalLiquidGlassPalette.current

    val initStart = parseTimeOrNull(initial.startTime)
    val initEnd = parseTimeOrNull(initial.endTime)
    var startHour by remember(initial) { mutableIntStateOf(initStart?.hour ?: 19) }
    var startMinute by remember(initial) { mutableIntStateOf(initStart?.minute ?: 0) }
    var endHour by remember(initial) { mutableIntStateOf(initEnd?.hour ?: 21) }
    var endMinute by remember(initial) { mutableIntStateOf(initEnd?.minute ?: 0) }
    var selectedDays by remember(initial) {
        mutableStateOf(
            parseWeekdays(initial.daysOfWeek).filter { it in 1..7 }.toSet().ifEmpty { (1..7).toSet() },
        )
    }

    val startText = String.format(Locale.ROOT, "%02d:%02d", startHour, startMinute)
    val endText = String.format(Locale.ROOT, "%02d:%02d", endHour, endMinute)
    val isCrossMidnight = (startHour * 60 + startMinute) > (endHour * 60 + endMinute)

    val dayLabels = listOf(
        1 to pageResources.getString(R.string.i18n_core_mon),
        2 to pageResources.getString(R.string.i18n_core_tue),
        3 to pageResources.getString(R.string.i18n_core_wed),
        4 to pageResources.getString(R.string.i18n_core_thu),
        5 to pageResources.getString(R.string.i18n_core_fri),
        6 to pageResources.getString(R.string.i18n_core_sat),
        7 to pageResources.getString(R.string.i18n_core_sun),
    )

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = pageResources.getString(R.string.i18n_pages_usage_window_editor_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TimePickerTile(
                        label = pageResources.getString(R.string.i18n_pages_usage_window_start_time),
                        value = startText,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    startHour = hour
                                    startMinute = minute
                                },
                                startHour,
                                startMinute,
                                true,
                            ).show()
                        },
                    )
                    TimePickerTile(
                        label = pageResources.getString(R.string.i18n_pages_usage_window_end_time),
                        value = endText,
                        badge = if (isCrossMidnight) {
                            pageResources.getString(R.string.i18n_pages_usage_window_next_day_badge, "").trim()
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f),
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    endHour = hour
                                    endMinute = minute
                                },
                                endHour,
                                endMinute,
                                true,
                            ).show()
                        },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_usage_window_days_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = pageResources.getString(R.string.i18n_core_every_day),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { selectedDays = (1..7).toSet() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            Text(
                                text = pageResources.getString(R.string.i18n_core_weekdays),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { selectedDays = setOf(1, 2, 3, 4, 5) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            Text(
                                text = pageResources.getString(R.string.i18n_core_weekends),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { selectedDays = setOf(6, 7) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        dayLabels.forEach { (dayNum, label) ->
                            val selected = dayNum in selectedDays
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) cs.primary else cs.surfaceContainerHighest)
                                    .border(
                                        width = 0.5.dp,
                                        color = if (selected) Color.Transparent else palette.cardHairlineBorder,
                                        shape = CircleShape,
                                    )
                                    .toggleable(value = selected, role = Role.Checkbox) { checked ->
                                        selectedDays = if (checked) selectedDays + dayNum else selectedDays - dayNum
                                    }
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) cs.onPrimary else cs.onSurface,
                                )
                            }
                        }
                    }

                    if (selectedDays.isEmpty()) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_usage_window_days_required),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedDays.isNotEmpty(),
                onClick = {
                    onConfirm(
                        AllowedRequestWindow(
                            startTime = startText,
                            endTime = endText,
                            daysOfWeek = selectedDays.sorted().joinToString(","),
                        ),
                    )
                },
            ) {
                Text(pageResources.getString(R.string.i18n_pages_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(pageResources.getString(R.string.i18n_pages_cancel))
            }
        },
    )
}

@Composable
private fun TimePickerTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val palette = LocalLiquidGlassPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceContainer)
            .border(0.5.dp, palette.cardHairlineBorder, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.primary,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = cs.onSurface,
        )
    }
}

@Composable
internal fun WindowLiveStatusBadge(
    status: UsageGuardRequestWindowPolicy.WindowStatus,
    nowMs: Long,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val (bg, fg, icon, text) = when {
        !status.isRestricted -> Quadruple(
            cs.surfaceContainerHighest,
            cs.onSurfaceVariant,
            null,
            pageResources.getString(R.string.i18n_pages_usage_window_mode_always_allow),
        )
        status.isAlwaysBlocked -> {
            val (wBg, wFg) = overlaySemanticWarningContainer()
            Quadruple(wBg, wFg, PerfIcon.Block, pageResources.getString(R.string.i18n_pages_usage_window_mode_always_block))
        }
        status.isAllowed -> {
            val (pBg, pFg) = overlaySemanticPositiveContainer()
            Quadruple(
                pBg,
                pFg,
                PerfIcon.Check,
                status.activeWindow?.let { "${it.startTime}-${it.endTime}" }
                    ?: pageResources.getString(R.string.i18n_pages_usage_window_mode_always_allow),
            )
        }
        else -> {
            val (wBg, wFg) = overlaySemanticWarningContainer()
            val nextText = status.nextAllowedAtEpochMs?.let {
                pageResources.getString(
                    R.string.i18n_pages_usage_window_status_blocked_now,
                    formatNextAllowedWindowTime(it, nowMs),
                )
            } ?: pageResources.getString(R.string.i18n_pages_usage_window_status_blocked_short)
            Quadruple(wBg, wFg, PerfIcon.Schedule, nextText)
        }
    }
    OverlayStatusPill(
        text = text,
        containerColor = bg,
        contentColor = fg,
        leadingIcon = icon,
        maxLines = 2,
    )
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

internal fun computeQuotaProgressFraction(
    usage: UsageGuardRecord.TargetDailyUsage?,
    limit: UsageGuardQuotaPolicy.QuotaLimit,
): Float? {
    if (!limit.hasAnyLimit) return null
    val reqRatio = limit.maxRequests?.takeIf { it > 0 }?.let {
        (usage?.requestCount ?: 0).toFloat() / it.toFloat()
    }
    val minRatio = limit.maxMinutes?.takeIf { it > 0 }?.let {
        (usage?.totalMinutes ?: 0).toFloat() / it.toFloat()
    }
    return listOfNotNull(reqRatio, minRatio).maxOrNull()?.coerceIn(0f, 1f)
}

@Composable
internal fun QuotaProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tint = when {
        fraction >= 1f -> cs.error
        fraction >= 0.8f -> overlaySemanticWarningColor()
        else -> cs.primary
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(cs.surfaceContainerHighest),
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DefaultQuotaSheet(
    currentMaxRequests: Int?,
    currentMaxMinutes: Int?,
    isGloballyLocked: Boolean,
    onDismiss: () -> Unit,
    onSave: (maxRequests: Int?, maxMinutes: Int?) -> Unit,
) {
    val pageResources = LocalResources.current
    var reqText by remember(currentMaxRequests) { mutableStateOf(currentMaxRequests?.toString().orEmpty()) }
    var minText by remember(currentMaxMinutes) { mutableStateOf(currentMaxMinutes?.toString().orEmpty()) }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_usage_quota_default_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_usage_quota_default_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val quotaFontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackFields = maxWidth < 310.dp || quotaFontScale >= 1.25f
                val reqInput: @Composable (Modifier) -> Unit = { mod ->
                    LiquidGlassTextField(
                        value = reqText,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit) && value.length <= 4) reqText = value
                        },
                        modifier = mod,
                        label = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_max_requests)) },
                        placeholder = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_unlimited)) },
                        singleLine = true,
                        enabled = !isGloballyLocked,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                val minInput: @Composable (Modifier) -> Unit = { mod ->
                    LiquidGlassTextField(
                        value = minText,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit) && value.length <= 4) minText = value
                        },
                        modifier = mod,
                        label = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_max_minutes)) },
                        placeholder = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_unlimited)) },
                        singleLine = true,
                        enabled = !isGloballyLocked,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                if (stackFields) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        reqInput(Modifier.fillMaxWidth())
                        minInput(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        reqInput(Modifier.weight(1f))
                        minInput(Modifier.weight(1f))
                    }
                }
            }
            LiquidGlassButton(
                enabled = !isGloballyLocked,
                onClick = {
                    onSave(reqText.toIntOrNull(), minText.toIntOrNull())
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(pageResources.getString(R.string.i18n_pages_usage_quota_save))
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MinReasonLengthSheet(
    currentMinLength: Int,
    isGloballyLocked: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val pageResources = LocalResources.current
    var text by remember(currentMinLength) { mutableStateOf(currentMinLength.toString()) }
    val presets = listOf(4, 8, 12, 20)

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_reason_requirement),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_saving_changes_the_minimum_length_required),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_usage_min_reason_value, preset),
                        selected = text.toIntOrNull() == preset,
                        enabled = !isGloballyLocked,
                        onClick = { text = preset.toString() },
                    )
                }
            }
            LiquidGlassTextField(
                value = text,
                onValueChange = { value ->
                    if (value.all(Char::isDigit) && value.length <= 3) text = value
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(pageResources.getString(R.string.i18n_pages_minimum_characters)) },
                singleLine = true,
                enabled = !isGloballyLocked,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            LiquidGlassButton(
                enabled = !isGloballyLocked && (text.toIntOrNull() ?: 0) >= 1,
                onClick = {
                    onSave(text.toIntOrNull() ?: currentMinLength)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(pageResources.getString(R.string.i18n_pages_save))
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickDurationsSheet(
    currentOptions: List<Int>,
    isGloballyLocked: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<Int>) -> Unit,
) {
    val pageResources = LocalResources.current
    var texts by remember(currentOptions) { mutableStateOf(currentOptions.map(Int::toString)) }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_four_quick_durations),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_the_request_form_shows_these_four),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0 to 1, 2 to 3).forEach { (left, right) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        listOf(left, right).forEach { idx ->
                            LiquidGlassTextField(
                                value = texts.getOrElse(idx) { "" },
                                onValueChange = { value ->
                                    if (value.all(Char::isDigit) && value.length <= 4) {
                                        texts = texts.toMutableList().also { list ->
                                            while (list.size <= idx) list.add("")
                                            list[idx] = value
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                label = { Text(pageResources.getString(R.string.i18n_pages_option, (idx + 1).toString())) },
                                singleLine = true,
                                enabled = !isGloballyLocked,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                        }
                    }
                }
            }
            LiquidGlassButton(
                enabled = !isGloballyLocked,
                onClick = {
                    onSave(texts.map { it.toIntOrNull() ?: 0 })
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(pageResources.getString(R.string.i18n_pages_save_durations))
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TagLibrarySheet(
    tags: List<UsageGuardTag>,
    isGloballyLocked: Boolean,
    onDismiss: () -> Unit,
    onAddTag: (String) -> Unit,
    onDeleteTag: (UsageGuardTag) -> Unit,
) {
    val pageResources = LocalResources.current
    var customTagText by remember { mutableStateOf("") }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_frequently_used_tags),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_preset_tags_make_it_easy_to),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tags.forEach { tag ->
                    LiquidGlassChip(
                        label = if (tag.isPreset) tag.displayName else "${tag.name} ×",
                        selected = false,
                        enabled = !isGloballyLocked || tag.isPreset,
                        onClick = { if (!tag.isPreset && !isGloballyLocked) onDeleteTag(tag) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassTextField(
                    value = customTagText,
                    onValueChange = { customTagText = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(pageResources.getString(R.string.i18n_pages_add_tag)) },
                    singleLine = true,
                    enabled = !isGloballyLocked,
                )
                LiquidGlassButton(
                    enabled = !isGloballyLocked && customTagText.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    onClick = {
                        onAddTag(customTagText)
                        customTagText = ""
                    },
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_add))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun IntentReminderSheet(
    current: Reminders.ReminderConfig,
    locked: Boolean,
    onDismiss: () -> Unit,
    onSave: (Reminders.ReminderConfig) -> Unit,
) {
    val res = LocalResources.current
    var draft by remember(current) { mutableStateOf(current) }
    val allowed = UsageGuardVm.canSaveReminder(current, draft, locked)
    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(res.getString(R.string.intent_reminder_title), style = MaterialTheme.typography.titleLarge)
            LiquidGlassSegmentedControl(
                items = listOf(R.string.intent_reminder_off, R.string.intent_reminder_smart, R.string.intent_reminder_interval),
                selectedIndex = draft.mode,
                labelProvider = { res.getString(it) },
                onSelect = { index, _ -> draft = draft.copy(mode = index) },
            )
            val hint = when (draft.mode) {
                Reminders.MODE_OFF -> R.string.intent_reminder_off_hint
                Reminders.MODE_INTERVAL -> R.string.intent_reminder_interval_hint
                else -> R.string.intent_reminder_smart_hint
            }
            Text(res.getString(hint), style = MaterialTheme.typography.bodySmall)
            if (draft.mode == Reminders.MODE_INTERVAL) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Reminders.intervals.forEach { minutes ->
                        LiquidGlassChip(
                            label = res.getString(R.string.intent_reminder_every, minutes),
                            selected = draft.intervalMinutes == minutes,
                            onClick = { draft = draft.copy(intervalMinutes = minutes) },
                        )
                    }
                }
            }
            if (draft.mode != Reminders.MODE_OFF) {
                LiquidGlassSegmentedControl(
                    items = listOf(R.string.intent_reminder_banner, R.string.intent_reminder_card),
                    selectedIndex = draft.style,
                    labelProvider = { res.getString(it) },
                    onSelect = { index, _ -> draft = draft.copy(style = index) },
                )
                if (draft.style == Reminders.STYLE_BANNER) {
                    Text(res.getString(R.string.intent_reminder_collapse))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Reminders.dismissTimes.forEach { seconds ->
                            LiquidGlassChip(
                                label = res.getString(R.string.intent_reminder_seconds, seconds),
                                selected = draft.autoDismissSeconds == seconds,
                                onClick = { draft = draft.copy(autoDismissSeconds = seconds) },
                            )
                        }
                    }
                } else {
                    Text(res.getString(R.string.intent_reminder_card_hint), style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(res.getString(R.string.intent_reminder_return), Modifier.weight(1f))
                    PerfSwitch(checked = draft.remindOnReturn, onCheckedChange = { draft = draft.copy(remindOnReturn = it) })
                }
                androidx.compose.material3.Surface(
                    shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("05:00 · " + res.getString(R.string.intent_reminder_check), style = MaterialTheme.typography.labelLarge)
                        Text(res.getString(R.string.intent_reminder_example))
                        Text(
                            res.getString(R.string.intent_reminder_continue) + "   ·   " + res.getString(R.string.intent_reminder_finish),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            if (!allowed) Text(res.getString(R.string.i18n_pages_usage_config_locked), color = MaterialTheme.colorScheme.error)
            LiquidGlassButton(
                enabled = allowed,
                onClick = { onSave(draft); onDismiss() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(res.getString(R.string.i18n_pages_save)) }
        }
    }
}
