package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.AppInstallLog
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.MonitoredApp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal enum class InstallEventKind { Install, Uninstall, Reinstall }

internal data class MonitorAppInfo(
    val packageName: String,
    val name: String,
    val target: MonitoredApp?,
    val groups: List<AppGroup>,
    val directRuleIds: List<Long>,
    val groupRuleIds: List<Long>,
    val hasEnabledRule: Boolean,
) {
    val hasRule get() = directRuleIds.isNotEmpty() || groupRuleIds.isNotEmpty()
}

internal data class InstallEventRow(
    val id: Long,
    val app: MonitorAppInfo,
    val kind: InstallEventKind,
    val timestamp: Long,
    val day: LocalDate,
    val time: String,
)

internal data class MonitorDay(val events: List<InstallEventRow>) {
    val installs = events.count { it.kind == InstallEventKind.Install }
    val reinstalls = events.count { it.kind == InstallEventKind.Reinstall }
    val uninstalls = events.count { it.kind == InstallEventKind.Uninstall }
    val distinctApps = events.distinctBy { it.app.packageName }.size
}

internal data class InstallMonitorPresentation(
    val targets: List<MonitorAppInfo>,
    val days: Map<LocalDate, MonitorDay>,
    val zone: ZoneId,
) {
    val enabledCount = targets.count { it.target?.enabled == true }
    val installedCount = targets.count { it.target?.enabled == true && it.target.isCurrentlyInstalled }
    val eventCount = days.values.sumOf { it.events.size }
}

internal val installTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

internal fun installMonitorPresentation(
    targets: List<MonitoredApp>,
    logs: List<AppInstallLog>,
    groups: List<AppGroup>,
    rules: List<BlockTimeRule>,
    labels: Map<String, String>,
    today: LocalDay,
): InstallMonitorPresentation {
    val monitored = targets.associateBy { it.packageName }
    val memberships = groups.flatMap { group -> group.getAppList().distinct().map { it to group } }
        .groupBy({ it.first }, { it.second })
    val byTarget = rules.groupBy { it.targetType to it.targetId }
    val sorted = logs.sortedWith(installOrder)
    val names = sorted.filter { it.appName.isNotBlank() && it.appName != it.packageName }
        .associate { it.packageName to it.appName }
    val cache = mutableMapOf<String, MonitorAppInfo>()
    fun info(pkg: String) = cache.getOrPut(pkg) {
        val target = monitored[pkg]
        val memberOf = memberships[pkg].orEmpty()
        val direct = byTarget[BlockTimeRule.TARGET_TYPE_APP to pkg].orEmpty()
        val inherited = memberOf.flatMap { group ->
            byTarget[BlockTimeRule.TARGET_TYPE_GROUP to group.id.toString()].orEmpty()
                .map { it to group.enabled }
        }
        MonitorAppInfo(
            pkg,
            labels[pkg]?.takeIf { it.isNotBlank() && it != pkg }
                ?: target?.displayName?.takeIf { it.isNotBlank() && it != pkg } ?: names[pkg] ?: pkg,
            target, memberOf, direct.map { it.id }, inherited.map { it.first.id },
            direct.any { it.enabled } || inherited.any { (rule, enabled) -> enabled && rule.enabled },
        )
    }
    val previous = mutableMapOf<String, String>()
    val start = today.date.minusDays(89)
    val rows = sorted.mapNotNull { log ->
        val pkg = log.packageName
        val kind = when (log.action) {
            AppInstallLog.ACTION_INSTALL -> if (previous[pkg] == AppInstallLog.ACTION_UNINSTALL) {
                InstallEventKind.Reinstall
            } else InstallEventKind.Install
            AppInstallLog.ACTION_UNINSTALL -> InstallEventKind.Uninstall
            else -> return@mapNotNull null
        }
        if (previous.put(pkg, log.action) == log.action) return@mapNotNull null
        val local = Instant.ofEpochMilli(log.timestamp).atZone(today.zoneId)
        val day = local.toLocalDate()
        if (day !in start..today.date) return@mapNotNull null
        InstallEventRow(log.id, info(pkg), kind, log.timestamp, day, local.format(installTimeFormat))
    }
    return InstallMonitorPresentation(
        targets.map { info(it.packageName) },
        rows.asReversed().groupBy { it.day }.mapValues { MonitorDay(it.value) },
        today.zoneId,
    )
}

// Measure each month at its natural width, then fit labels back from the right edge.
internal fun installMonthOffsets(
    width: Int,
    columns: Int,
    cellWidth: Int,
    starts: List<Int>,
    widths: List<Int>,
): IntArray {
    val offsets = IntArray(starts.size)
    val stride = (width - cellWidth).coerceAtLeast(0) / (columns - 1).coerceAtLeast(1).toFloat()
    val gap = ((width - widths.sum()) / (widths.size - 1).coerceAtLeast(1)).coerceIn(0, cellWidth / 2)
    var edge = width
    for (i in starts.indices.reversed()) {
        offsets[i] = minOf((stride * starts[i]).toInt(), edge - widths[i]).coerceAtLeast(0)
        edge = offsets[i] - gap
    }
    // A partial first month may leave only one week before the next label.
    for (i in 1 until offsets.size) {
        offsets[i] = maxOf(offsets[i], offsets[i - 1] + widths[i - 1] + gap)
    }
    return offsets
}
