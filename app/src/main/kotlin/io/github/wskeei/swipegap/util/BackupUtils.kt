package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.MainViewModel
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.store.stableChannel
import io.github.wskeei.swipegap.ui.component.waitResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.jsonObject
import io.github.wskeei.swipegap.R

import android.net.Uri
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.data.AppConfig
import io.github.wskeei.swipegap.data.CategoryConfig
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.a11yScopeAppListFlow
import io.github.wskeei.swipegap.store.actionCountFlow
import io.github.wskeei.swipegap.store.blockA11yAppListFlow
import io.github.wskeei.swipegap.store.blockMatchAppListFlow
import io.github.wskeei.swipegap.store.storeFlow
import java.io.File

@Serializable
private data class DbData(
    val subsItems: List<SubsItem>? = null,
    val subsConfigs: List<SubsConfig>? = null,
    val categoryConfigs: List<CategoryConfig>? = null,
    val appConfigs: List<AppConfig>? = null,
)

object BackupUtils {
    private val backupStoreFlowList
        get() = listOf(
            storeFlow,
            actionCountFlow,
            blockMatchAppListFlow,
            blockA11yAppListFlow,
            a11yScopeAppListFlow,
        )

    suspend fun exportBackUpData(): File {
        val tempDir = createGkdTempDir()
        tempDir.resolve("store").run {
            mkdir()
            backupStoreFlowList.forEach { storeFlow ->
                resolve(storeFlow.filename).writeText(storeFlow.encodeSelf())
            }
        }
        tempDir.resolve("db.json").writeText(
            json.encodeToString(
                DbData(
                    subsItems = DbSet.subsItemDao.queryAll(),
                    subsConfigs = DbSet.subsConfigDao.queryAll(),
                    categoryConfigs = DbSet.categoryConfigDao.queryAll(),
                    appConfigs = DbSet.appConfigDao.queryAll(),
                )
            )
        )
        tempDir.resolve("subscription").run {
            mkdir()
            subsMapFlow.value.values.forEach { subs ->
                resolve("${subs.id}.json").writeText(json.encodeToString(subs))
            }
        }
        val file = sharedDir.resolve("swipegap-backup-${System.currentTimeMillis()}.zip")
        try {
            check(ZipUtils.zipFiles(tempDir.listFiles()!!.filterNotNull(), file))
            file.inputStream().use { BackupPreflight.read(it, app.cacheDir) }
        } catch (e: Exception) {
            file.delete()
            throw e
        } finally {
            tempDir.deleteRecursively()
        }
        return file
    }

    private val restoreMutex = Mutex()

    internal fun prepare(files: Map<String, String>) = RestorePlan().apply {
        for ((path, text) in files) validate {
            when {
                path == "db.json" -> {
                    require(json.parseToJsonElement(text).jsonObject.keys.any {
                        it in setOf("subsItems", "subsConfigs", "categoryConfigs", "appConfigs")
                    })
                    val data = json.decodeFromString<DbData>(text)
                    data.subsItems?.forEach { add { DbSet.subsItemDao.insertOrIgnore(it).single() != -1L } }
                    data.subsConfigs?.forEach { add { DbSet.subsConfigDao.insertOrIgnore(it).single() != -1L } }
                    data.categoryConfigs?.forEach { add { DbSet.categoryConfigDao.insertOrIgnore(it).single() != -1L } }
                    data.appConfigs?.forEach { add { DbSet.appConfigDao.insertOrIgnore(it).single() != -1L } }
                }
                path == "store/store.json" -> {
                    val fields = json.parseToJsonElement(text).jsonObject
                    val known = json.parseToJsonElement(storeFlow.encodeSelf()).jsonObject
                    require(fields.keys.any { it in known })
                    val settings = json.decodeFromString<SettingsStore>(text).stableChannel()
                    require(settings.httpServerPort in 1..65535 && (settings.useA11y || settings.useAutomation))
                    replace {
                        val local = storeFlow.value
                        storeFlow.restore(settings.copy(
                            accessibilityGuardEnabled = local.accessibilityGuardEnabled,
                            accessibilityGuardLockEndTime = local.accessibilityGuardLockEndTime,
                            accessibilityGuardAutoReenableArmed = local.accessibilityGuardAutoReenableArmed,
                            autoReenableDailyDisableUsed = local.autoReenableDailyDisableUsed,
                            autoReenableDailyDisableDayStartAt = local.autoReenableDailyDisableDayStartAt,
                            enableStatusService = local.accessibilityGuardEnabled || settings.enableStatusService,
                        ))
                    }
                }
                path == "store/action_count.txt" -> {
                    val value = text.trim().toLong()
                    require(value >= 0)
                    replace { actionCountFlow.restore(value) }
                }
                path.startsWith("store/") -> {
                    val target = listOf(blockA11yAppListFlow, blockMatchAppListFlow, a11yScopeAppListFlow)
                        .find { path == "store/${it.filename}" }
                    if (target == null) skipped++ else {
                        val apps = AppListString.decode(text)
                        require(text.lines().all { it.isBlank() || it in apps })
                        replace { target.restore(apps) }
                    }
                }
                path.startsWith("subscription/") && path.endsWith(".json") -> {
                    val subscription = json.decodeFromString<RawSubscription>(text)
                    require(path == "subscription/${subscription.id}.json")
                    replace(exists = { subscription.id in subsMapFlow.value }) {
                        persistSubscription { subscription }
                    }
                }
                else -> skipped++
            }
        }
    }

    suspend fun importBackUpData(uri: Uri, vm: MainViewModel) = restoreMutex.withLock {
        val title = localizedCoreText(R.string.i18n_home_backup_and_restore)
        if (!vm.termsAcceptedFlow.value) return@withLock
        suspend fun show(message: String) = vm.dialogFlow.waitResult(
            title = title, text = message, dismissRequest = true,
        )
        val plan = try {
            app.contentResolver.openInputStream(uri)!!.use {
                prepare(BackupPreflight.read(it, app.cacheDir))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (plan == null || plan.count == 0) {
            val counts = if (plan == null) "" else "\n" + localizedCoreText(
                R.string.backup_result, 0, 0, 0, plan.skipped, plan.failed,
            )
            show(localizedCoreText(R.string.backup_invalid) + counts)
            return@withLock
        }
        show(localizedCoreText(R.string.backup_scope) + "\n\n" +
            localizedCoreText(R.string.backup_review, plan.count, plan.skipped, plan.failed))
        val now = System.currentTimeMillis()
        if (storeFlow.value.accessibilityGuardLockEndTime > now ||
            io.github.wskeei.swipegap.a11y.SleepModeEngine.isLockedNow(now) ||
            DbSet.digitalSelfDisciplineLockDao.hasAnyActiveLock(now)
        ) {
            show(localizedCoreText(R.string.backup_locked))
            return@withLock
        }
        plan.applyAll()
        if (plan.applied > 0 && plan.failed == 0) checkSubsUpdate(false)
        show(localizedCoreText(
            R.string.backup_result, plan.applied - plan.replaced, plan.replaced,
            plan.kept, plan.skipped, plan.failed,
        ))
    }
}
