package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

fun formatTimeAgo(timestamp: Long): String {
    val currentTime = System.currentTimeMillis()
    val timeDifference = currentTime - timestamp

    val minutes = TimeUnit.MILLISECONDS.toMinutes(timeDifference)
    val hours = TimeUnit.MILLISECONDS.toHours(timeDifference)
    val days = TimeUnit.MILLISECONDS.toDays(timeDifference)
    val weeks = days / 7
    val months = (days / 30)
    val years = (days / 365)
    return when {
        years > 0 -> localizedCoreText(R.string.i18n_core_y_ago, years)
        months > 0 -> localizedCoreText(R.string.i18n_core_mo_ago, months)
        weeks > 0 -> localizedCoreText(R.string.i18n_core_wk_ago, weeks)
        days > 0 -> localizedCoreText(R.string.i18n_core_d_ago, days)
        hours > 0 -> localizedCoreText(R.string.i18n_core_h_ago, hours)
        minutes > 0 -> localizedCoreText(R.string.i18n_core_min_ago, minutes)
        else -> localizedCoreText(R.string.i18n_core_just_now)
    }
}

private val dateFormatters = ConcurrentHashMap<Pair<String, Locale>, DateTimeFormatter>()

fun Long.format(formatStr: String): String {
    val locale = Locale.getDefault()
    val formatter = dateFormatters.computeIfAbsent(formatStr to locale) {
        DateTimeFormatter.ofPattern(formatStr, locale)
    }
    return formatter.format(Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()))
}

data class ThrottleTimer(
    private val interval: Long = 500L,
) {
    private var lastAccessTime: Long = 0L
    fun expired(): Boolean {
        val t = System.currentTimeMillis()
        if (t - lastAccessTime > interval) {
            lastAccessTime = t
            return true
        }
        return false
    }
}

@Composable
fun throttle(
    fn: (() -> Unit),
): (() -> Unit) {
    val timer = remember { ThrottleTimer() }
    return remember(fn) {
        {
            if (timer.expired()) {
                fn.invoke()
            }
        }
    }
}

@Composable
fun <T> throttle(
    fn: ((T) -> Unit),
): ((T) -> Unit) {
    val timer = remember { ThrottleTimer() }
    return remember(fn) {
        {
            if (timer.expired()) {
                fn.invoke(it)
            }
        }
    }
}
