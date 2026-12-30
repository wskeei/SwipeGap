package io.github.wskeei.swipegap.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.app

class SleepRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != ACTION_SLEEP_EXIT) return
        val result = goAsync()
        SleepModeEngine.refreshNativeShield().invokeOnCompletion { result.finish() }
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
