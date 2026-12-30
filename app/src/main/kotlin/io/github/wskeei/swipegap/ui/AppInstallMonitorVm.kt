package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.META

import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.AppInstallLog
import io.github.wskeei.swipegap.data.MonitoredApp
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.sharedDir
import io.github.wskeei.swipegap.util.toast
import java.io.File
import java.io.IOException
import io.github.wskeei.swipegap.data.InstallMonitorRepository
import io.github.wskeei.swipegap.permission.canQueryPkgState
import io.github.wskeei.swipegap.util.userAppInfoMapFlow
import io.github.wskeei.swipegap.util.userAppIconMapFlow
import kotlinx.coroutines.flow.flowOn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal fun resolveCurrentInstallState(
    packageName: String,
    monitoredInstalledMap: Map<String, Boolean>,
    cachedInstalledPackages: Set<String>
): Boolean {
    return monitoredInstalledMap[packageName] ?: cachedInstalledPackages.contains(packageName)
}

class AppInstallMonitorVm : BaseViewModel() {

    val monitoredAppsFlow = DbSet.monitoredAppDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val today = localDayState(viewModelScope)
    val queryPermission = canQueryPkgState.stateFlow.asStateFlow()
    val selectedDate = MutableStateFlow<LocalDate?>(null)
    private val history = DbSet.appInstallLogDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val blocker = combine(DbSet.appGroupDao.queryAll(), DbSet.blockTimeRuleDao.queryAll()) { groups, rules ->
        groups to rules
    }
    internal val presentationFlow = combine(
        monitoredAppsFlow, history, blocker, userAppInfoMapFlow, today,
    ) { targets, logs, blocking, apps, clock ->
        installMonitorPresentation(targets, logs, blocking.first, blocking.second, apps.mapValues { it.value.name }, clock)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val presenceFlow = combine(selectedDate, history, monitoredAppsFlow, today, userAppInfoMapFlow) { date, logs, targets, clock, apps ->
        if (date == null) return@combine emptyList()
        val states = targets.filter { it.enabled }.associate { it.packageName to it.isCurrentlyInstalled }
        val names = targets.associate { it.packageName to it.displayName }
        val installed = apps.filterValues { !it.hidden }.keys
        presenceOnDate(logs, date, clock.zoneId) { resolveCurrentInstallState(it, states, installed) }
            .map { row ->
                row.copy(appName = apps[row.packageName]?.name ?: names[row.packageName] ?: row.appName)
            }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val heatmapDataFlow: StateFlow<Map<LocalDate, Int>> = combine(
        history, today,
    ) { logs, clock ->
        installHeatmap(logs, clock.date, clock.zoneId)
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope, SharingStarted.Eagerly,
        installHeatmap(emptyList(), today.value.date, today.value.zoneId),
    )

    // 添加应用 - 搜索和过滤状态
    val searchKeyword = MutableStateFlow("")
    val showSystemApps = MutableStateFlow(false)

    private val chineseName = Regex("[\u4e00-\u9fa5].*")

    // 本机已安装应用列表 (搜索过滤后)
    val installedAppsFlow = combine(
        userAppInfoMapFlow,
        searchKeyword,
        showSystemApps
    ) { appMap, keyword, showSystem ->
        appMap.values.asSequence()
            .filter { app ->
                if (app.hidden || app.id == META.appId) return@filter false
                if (!showSystem && app.isSystem) return@filter false
                if (keyword.isBlank()) return@filter true
                app.name.contains(keyword, true) || app.id.contains(keyword, true)
            }
            .sortedWith(compareBy({ !it.name.matches(chineseName) }, { it.name })) // 简单排序：中文在前
            .toList()
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val appIconsFlow = userAppIconMapFlow.asStateFlow()
    var isListExpanded by mutableStateOf(true)

    fun initDefaultApps() = viewModelScope.launch(Dispatchers.IO) {
        InstallMonitorRepository.seedDefaults()
        if (!canQueryPkgState.updateAndGet()) return@launch
        DbSet.monitoredAppDao.getEnabledPackageNames().forEach { refreshInstalledStatus(it) }
    }

    private suspend fun refreshInstalledStatus(pkg: String) {
        if (!queryPermission.value) return
        val pm = app.packageManager
        val observedAt = System.currentTimeMillis()
        val info = try {
            pm.getPackageInfo(pkg, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            if (canQueryPkgState.updateAndGet()) {
                InstallMonitorRepository.observe(pkg, false, observedAt, null)
            }
            return
        } catch (_: SecurityException) {
            return
        }
        val name = runCatching { info.applicationInfo?.loadLabel(pm)?.toString() }.getOrNull()
        InstallMonitorRepository.observe(pkg, true, observedAt, name, info.firstInstallTime)
    }

    fun toggleAppEnabled(app: MonitoredApp) = viewModelScope.launch(Dispatchers.IO) {
        val enabled = DbSet.withTransaction {
            val current = DbSet.monitoredAppDao.getByPackageName(app.packageName) ?: return@withTransaction false
            if (current.enabled != app.enabled) return@withTransaction false
            DbSet.monitoredAppDao.update(current.copy(enabled = !current.enabled))
            !current.enabled
        }
        if (enabled) refreshInstalledStatus(app.packageName)
    }

    fun addMonitoredApp(packageName: String, displayName: String) = viewModelScope.launch(Dispatchers.IO) {
        if (packageName.isBlank() || displayName.isBlank() || packageName == META.appId) {
            toast(pagesText(R.string.i18n_pages_complete_all_fields))
            return@launch
        }

        val inserted = DbSet.withTransaction {
            if (DbSet.monitoredAppDao.getByPackageName(packageName) != null) return@withTransaction false
            DbSet.monitoredAppDao.insert(MonitoredApp(packageName, displayName))
            true
        }
        if (!inserted) {
            toast(pagesText(R.string.i18n_pages_already_in_the_monitored_list))
            return@launch
        }

        toast(pagesText(R.string.i18n_pages_added, displayName))
        refreshInstalledStatus(packageName)
    }

    fun deleteMonitoredApp(app: MonitoredApp) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.monitoredAppDao.delete(app)
        toast(pagesText(R.string.i18n_pages_removed_76de37, app.displayName))
    }

    suspend fun exportToCsv(): File? = withContext(Dispatchers.IO) {
        val logs = DbSet.appInstallLogDao.getAll()
        if (logs.isEmpty()) return@withContext null

        val states = monitoredAppsFlow.value.filter { it.enabled }.associate { it.packageName to it.isCurrentlyInstalled }
        val installed = userAppInfoMapFlow.value.filterValues { !it.hidden }.keys
        val zone = ZoneId.systemDefault()
        val file = File.createTempFile("app_install_logs_", ".csv", sharedDir)
        try {
            file.bufferedWriter().use { writer ->
                writer.write(pagesText(R.string.i18n_pages_date_time_app_name_package_name))
                for (log in logs) {
                    val install = log.action == AppInstallLog.ACTION_INSTALL
                    val status = when {
                        !install || !queryPermission.value -> "-"
                        resolveCurrentInstallState(log.packageName, states, installed) -> pagesText(R.string.i18n_pages_yes)
                        else -> pagesText(R.string.i18n_pages_no)
                    }
                    val time = Instant.ofEpochMilli(log.timestamp).atZone(zone)
                    val row = listOf(
                        time.toLocalDate().toString(), time.format(installTimeFormat), log.appName, log.packageName,
                        if (install) pagesText(R.string.i18n_pages_install) else pagesText(R.string.i18n_pages_uninstall), status,
                    )
                    writer.write(row.joinToString(",", transform = ::csvField))
                    writer.newLine()
                }
            }
        } catch (failure: IOException) {
            file.delete()
            throw failure
        }
        file
    }
}
