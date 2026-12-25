package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

object LockRemainingFormatter {
    fun formatRemaining(remainingMs: Long): String {
        if (remainingMs <= 0L) return localizedCoreText(R.string.i18n_core_min, 0)
        if (remainingMs < 60_000L) return localizedCoreText(R.string.i18n_core_under_1min)

        val totalMinutes = remainingMs / 60_000L
        val days = totalMinutes / 1_440L
        val hours = totalMinutes / 60L % 24L
        val minutes = totalMinutes % 60L
        return when {
            days > 0 && hours > 0 -> localizedCoreText(R.string.i18n_core_d_h, days, hours)
            days > 0 -> localizedCoreText(R.string.i18n_core_days_only, days)
            hours > 0 && minutes > 0 -> localizedCoreText(R.string.i18n_core_h_min, hours, minutes)
            hours > 0 -> localizedCoreText(R.string.i18n_core_h, hours)
            else -> localizedCoreText(R.string.i18n_core_min, minutes)
        }
    }
}
