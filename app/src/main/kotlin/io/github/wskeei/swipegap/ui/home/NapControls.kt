package io.github.wskeei.swipegap.ui.home

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.data.NapRecord
import io.github.wskeei.swipegap.data.NapSettings
import io.github.wskeei.swipegap.data.NapSource
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.util.toast
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private fun clock(minute: Int) = LocalTime.ofSecondOfDay(minute * 60L)
private fun LocalTime.minuteOfDay() = hour * 60 + minute
private fun NapRecord.time(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalTime()

@Composable
internal fun NapGuardCard(
    state: SleepEstimateUiState,
    data: SleepScreenData,
    vm: SleepEstimateVm,
    active: Boolean,
    permission: () -> Unit,
) {
    val settings = data.bundle.napSettings
    val palette = rememberSleepPalette()
    var preview by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableStateOf(false) }
    var window by rememberSaveable { mutableStateOf(false) }
    if (preview) MorningWakePreview(nap = true) { preview = false }
    if (start) NapStartSheet(settings, onDismiss = { start = false }, permission = permission) {
        vm.setNapSettings(settings.copy(napDefaultDurationMinutes = it))
    }
    if (window) {
        var from by rememberSaveable { mutableIntStateOf(settings.napWindowStartMinute) }
        var to by rememberSaveable { mutableIntStateOf(settings.napWindowEndMinute) }
        val draft = settings.copy(napWindowStartMinute = from, napWindowEndMinute = to)
        NapSheet(stringResource(R.string.nap_window), { window = false }) {
            Text(stringResource(R.string.nap_range), style = MaterialTheme.typography.bodyMedium)
            NapTimes(from, to, true, { from = it }, { to = it })
            LiquidGlassButton(onClick = {
                vm.setNapSettings(draft)
                window = false
            }, enabled = draft.valid() && !state.saving, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.nap_save))
            }
        }
    }
    LiquidGlassGroupedCard {
        Column(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
                palette.manualContainer.copy(alpha = 0.82f), palette.manualContainer.copy(alpha = 0f),
            ))).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PerfIcon(PerfIcon.LightMode, contentDescription = null, tint = palette.manual)
                Text(stringResource(R.string.nap_title), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
            }
            LiquidGlassButton(onClick = { start = true }, enabled = !active && !state.saving,
                modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.nap_start) + " · " +
                    stringResource(R.string.nap_minutes, settings.napDefaultDurationMinutes))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nap_tracking), Modifier.weight(1f))
                Switch(checked = settings.napTrackingEnabled, enabled = !state.saving &&
                    (data.supportsAutomatic || settings.napTrackingEnabled),
                    onCheckedChange = { vm.setNapSettings(settings.copy(napTrackingEnabled = it)) })
            }
            Text(stringResource(if (data.supportsAutomatic) R.string.nap_hint else R.string.nap_secure),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = { window = true })
                .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nap_window), Modifier.weight(1f))
                Text(sleepTimeLabel(clock(settings.napWindowStartMinute)) + " – " +
                    sleepTimeLabel(clock(settings.napWindowEndMinute)), color = MaterialTheme.colorScheme.primary)
            }
            TextButton(onClick = { preview = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.nap_preview))
            }
        }
    }
}

@Composable
private fun NapSheet(title: String, dismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    LiquidGlassModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = dismiss) { Text(stringResource(R.string.i18n_home_cancel)) }
            }
            content()
        }
    }
}

@Composable
private fun NapStartSheet(settings: NapSettings, onDismiss: () -> Unit, permission: () -> Unit, rememberLength: (Int) -> Unit) {
    var input by rememberSaveable { mutableStateOf(settings.napDefaultDurationMinutes.toString()) }
    val minutes = input.toIntOrNull() ?: 0
    val presets = listOf(20, 30, 45, 60, 0)
    val custom = stringResource(R.string.morning_custom)
    val context = LocalContext.current
    val now by produceState(ZonedDateTime.now()) {
        while (true) {
            value = ZonedDateTime.now()
            kotlinx.coroutines.delay(1_000)
        }
    }
    val end = now.plusMinutes(minutes.toLong())
    val valid = minutes in 15..180 && end.toLocalDate() == now.toLocalDate()
    NapSheet(stringResource(R.string.nap_start), onDismiss) {
        Text(if (valid) stringResource(R.string.nap_until, sleepTimeLabel(end.toLocalTime()))
            else stringResource(R.string.nap_invalid),
            style = if (valid) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.bodyMedium,
            color = if (valid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
        LiquidGlassSegmentedControl(items = presets, selectedIndex = presets.indexOf(minutes).takeIf { it >= 0 } ?: presets.lastIndex,
            labelProvider = { if (it == 0) custom else it.toString() },
            onSelect = { _, value -> input = if (value == 0) "" else value.toString() })
        OutlinedTextField(value = input, onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) input = it },
            label = { Text(stringResource(R.string.nap_length)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.nap_guard_hint), style = MaterialTheme.typography.bodyMedium)
        LiquidGlassButton(onClick = {
            when (SleepModeEngine.startNap(minutes)) {
                SleepModeEngine.StartSleepResult.STARTED -> {
                    if (minutes != settings.napDefaultDurationMinutes) rememberLength(minutes)
                    onDismiss()
                }
                SleepModeEngine.StartSleepResult.MISSING_OVERLAY_PERMISSION -> {
                    onDismiss()
                    permission()
                }
                else -> toast(context.getString(R.string.sleep_mode_toast_launch_failed))
            }
        }, enabled = valid, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.nap_start)) }
    }
}

@Composable
private fun NapTimes(from: Int, to: Int, enabled: Boolean, changeFrom: (Int) -> Unit, changeTo: (Int) -> Unit) {
    val context = LocalContext.current
    val palette = rememberSleepPalette()
    @Composable
    fun tile(start: Boolean, modifier: Modifier) {
        val time = clock(if (start) from else to)
        val change = if (start) changeFrom else changeTo
        SleepTimePickerTile(
            icon = if (start) PerfIcon.DarkMode else PerfIcon.LightMode,
            accent = if (start) palette.bedtime else palette.manual,
            accentContainer = if (start) palette.bedtimeContainer else palette.manualContainer,
            title = stringResource(if (start) R.string.nap_from else R.string.nap_to),
            timeText = sleepTimeLabel(time), enabled = enabled,
            onPickTime = {
                TimePickerDialog(context, { _, h, m -> change(h * 60 + m) }, time.hour, time.minute, true).show()
            },
            onStepMinus = { change(time.minusMinutes(15).minuteOfDay()) },
            onStepPlus = { change(time.plusMinutes(15).minuteOfDay()) },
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

@Composable
internal fun NapReviewRow(day: SleepEstimateDay, enabled: Boolean, edit: () -> Unit) {
    val nap = day.nap
    TextButton(onClick = edit, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        PerfIcon(PerfIcon.LightMode, contentDescription = null, tint = rememberSleepPalette().manual,
            modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        if (nap == null) Text(stringResource(R.string.nap_add)) else {
            val source = when (nap.source) {
                NapSource.AUTOMATIC -> R.string.nap_automatic
                NapSource.MANUAL -> R.string.nap_manual
                NapSource.GUARD -> R.string.nap_guard
                NapSource.CONFIRMED -> R.string.nap_confirmed
            }
            Text(stringResource(R.string.nap_duration, sleepCompactDurationLabel(nap.durationMinutes.toLong())) +
                " · " + sleepTimeLabel(nap.time(nap.startAtEpochMs)) + "–" + sleepTimeLabel(nap.time(nap.endAtEpochMs)) +
                " · " + stringResource(source))
        }
    }
}

@Composable
internal fun NapCorrectionBottomSheet(state: SleepEstimateUiState, vm: SleepEstimateVm) {
    val draft = state.napDraft ?: return
    val date = draft.date
    val row = draft.record
    val context = LocalContext.current
    var from by rememberSaveable(date) { mutableIntStateOf(row?.time(row.startAtEpochMs)?.minuteOfDay() ?: 780) }
    var to by rememberSaveable(date) { mutableIntStateOf(row?.time(row.endAtEpochMs)?.minuteOfDay() ?: 810) }
    var confirm by remember(date) { mutableStateOf(false) }
    val valid = to - from in 1..180 &&
        date.atTime(clock(to)).atZone(row?.zone ?: ZoneId.systemDefault()).toInstant() <= Instant.now()
    NapSheet(stringResource(if (row == null) R.string.nap_add else R.string.nap_edit), vm::closeNap) {
        TextButton(onClick = {
            DatePickerDialog(context, { _, y, m, d -> vm.editNap(LocalDate.of(y, m + 1, d)) },
                date.year, date.monthValue - 1, date.dayOfMonth).apply {
                datePicker.maxDate = System.currentTimeMillis()
            }.show()
        }, enabled = !state.saving) {
            Text(date.toString() + " · " + sleepWeekdayLabel(date))
        }
        NapTimes(from, to, !state.saving, { from = it }, { to = it })
        if (!valid || state.editError != null) {
            Text(state.editError ?: stringResource(R.string.nap_invalid_time), color = MaterialTheme.colorScheme.error)
        }
        LiquidGlassButton(onClick = { vm.saveManualNap(date, clock(from), clock(to)) },
            enabled = valid && !state.saving, modifier = Modifier.fillMaxWidth()) {
            Text(if (valid) stringResource(R.string.nap_save) + " · " + stringResource(R.string.nap_minutes, to - from)
                else stringResource(R.string.nap_save))
        }
        if (row != null) {
            if (confirm) Text(stringResource(R.string.nap_confirm_delete))
            LiquidGlassDestructiveButton(onClick = { if (confirm) vm.deleteNap(date) else confirm = true },
                enabled = !state.saving, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.nap_delete)) }
        }
    }
}
