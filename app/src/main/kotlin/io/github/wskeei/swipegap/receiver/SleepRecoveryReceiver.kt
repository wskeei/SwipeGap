package io.github.wskeei.swipegap.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class SleepRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED && intent.action != ACTION_SLEEP_EXIT) return
        val result = goAsync()
        val finished = AtomicBoolean(false)
        fun finish() { if (finished.compareAndSet(false, true)) result.finish() }
        // Don't keep the broadcast alive through arbitrarily many Binder operations.
        // The shield's durable journal and alarm provide a further retry if the process is killed.
        val guard = appScope.launch { delay(8_000L); finish() }
        SleepModeEngine.refreshNativeShield().invokeOnCompletion {
            guard.cancel()
            finish()
        }
    }

    companion object {
        private const val ACTION_SLEEP_EXIT = "io.github.wskeei.swipegap.action.SLEEP_EXIT"

        // Process-independent fallback. The in-process deadline watcher remains the primary timer.
        fun schedule(end: Long) {
            val alarm = checkNotNull(app.getSystemService(AlarmManager::class.java))
            val intent = PendingIntent.getBroadcast(
                app, 0, Intent(app, SleepRecoveryReceiver::class.java).setAction(ACTION_SLEEP_EXIT),
                PendingIntent.FLAG_IMMUTABLE,
            )
            if (end == 0L) alarm.cancel(intent)
            else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, intent)
        }
    }
}
