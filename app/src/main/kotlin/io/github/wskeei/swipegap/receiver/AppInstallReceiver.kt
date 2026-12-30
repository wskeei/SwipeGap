package io.github.wskeei.swipegap.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.wskeei.swipegap.data.InstallMonitorRepository
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.util.LogUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal fun installBroadcastState(action: String?, replacing: Boolean): Boolean? = when {
    replacing -> null
    action == Intent.ACTION_PACKAGE_ADDED -> true
    action == Intent.ACTION_PACKAGE_REMOVED -> false
    else -> null
}

class AppInstallReceiver : BroadcastReceiver() {
    companion object {
        private val writes = Mutex()
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.data?.schemeSpecificPart ?: return
        if (pkg == context.packageName) return
        val installed = installBroadcastState(
            intent.action, intent.getBooleanExtra(Intent.EXTRA_REPLACING, false),
        ) ?: return
        val now = System.currentTimeMillis()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                writes.withLock {
                    if (DbSet.monitoredAppDao.getByPackageName(pkg)?.enabled != true) return@withLock
                    val label = if (installed) {
                        val pm = context.packageManager
                        runCatching { pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString() }.getOrNull()
                    } else null
                    InstallMonitorRepository.observe(pkg, installed, now, label, broadcast = true)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                LogUtils.d("Install event write failed", failure::class.java.simpleName)
            } finally {
                pending.finish()
            }
        }
    }
}
