package io.github.wskeei.swipegap.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal class BlockerLockState {
    var selectedLockDuration by mutableIntStateOf(480)
    var isCustomLockDuration by mutableStateOf(false)
    var customLockDaysText by mutableStateOf("")
    var customLockHoursText by mutableStateOf("")

    fun durationMillis(): Long {
        val minutes = if (isCustomLockDuration) {
            val days = customLockDaysText.ifBlank { "0" }.toIntOrNull() ?: return 0L
            val hours = customLockHoursText.ifBlank { "0" }.toIntOrNull() ?: return 0L
            if (days < 0 || hours < 0) return 0L
            days * 1440L + hours * 60L
        } else {
            selectedLockDuration.toLong()
        }
        return minutes.coerceAtLeast(0L) * 60_000L
    }
}
