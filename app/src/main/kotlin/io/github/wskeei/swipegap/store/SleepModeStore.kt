package io.github.wskeei.swipegap.store

import io.github.wskeei.swipegap.data.SleepModeConfig

val sleepModeFlow by lazy {
    createAnyFlow(
        key = "sleep_mode",
        default = { SleepModeConfig() },
        private = true,
    )
}
