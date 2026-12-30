package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneId

internal fun installTransition(
    target: MonitoredApp,
    last: AppInstallLog?,
    installed: Boolean,
    observedAt: Long,
    firstInstallTime: Long?,
    label: String?,
    zone: ZoneId,
    broadcast: Boolean,
): AppInstallLog? {
    if (!target.enabled) return null
    val action = if (installed) AppInstallLog.ACTION_INSTALL else AppInstallLog.ACTION_UNINSTALL
    if (last?.action == action || (!broadcast && !installed && last == null)) return null
    val timestamp = firstInstallTime?.takeIf {
        installed && it in 1..observedAt && (last == null || it > last.timestamp)
    } ?: observedAt
    val name = listOf(label, last?.appName, target.displayName)
        .firstOrNull { !it.isNullOrBlank() && it != target.packageName } ?: target.packageName
    return AppInstallLog(
        packageName = target.packageName,
        appName = name,
        action = action,
        timestamp = timestamp,
        date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate().toString(),
    )
}

internal object InstallMonitorRepository {
    suspend fun seedDefaults() {
        if (storeFlow.value.installMonitorSeeded) return
        DbSet.withTransaction {
            if (DbSet.monitoredAppDao.count() == 0) {
                DbSet.monitoredAppDao.insertAll(MonitoredApp.DEFAULT_APPS)
            }
        }
        storeFlow.update { it.copy(installMonitorSeeded = true) }
    }

    // Both receiver and reconciliation use the same transactional transition.
    suspend fun observe(
        packageName: String,
        installed: Boolean,
        observedAt: Long,
        label: String?,
        firstInstallTime: Long? = null,
        broadcast: Boolean = false,
    ) = DbSet.withTransaction {
        val target = DbSet.monitoredAppDao.getByPackageName(packageName) ?: return@withTransaction
        if (!target.enabled) return@withTransaction
        val last = DbSet.appInstallLogDao.latest(packageName)
        if (last != null && last.timestamp > observedAt) return@withTransaction
        installTransition(
            target, last, installed, observedAt, firstInstallTime, label, ZoneId.systemDefault(), broadcast,
        )?.let { DbSet.appInstallLogDao.insert(it) }
        if (target.isCurrentlyInstalled != installed) {
            DbSet.monitoredAppDao.updateInstalledStatus(packageName, installed)
        }
    }
}
