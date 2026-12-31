package io.github.wskeei.swipegap.util

import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Build
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app

internal const val MANUAL_FOCUS_SUBJECT = "manual_start"

// A service/application context can still have the device locale after the user selects
// an app language. Resolve only for synthetic entries, never for an ordinary app label.
internal fun manualFocusLabel(): String {
    val locales = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        app.getSystemService(LocaleManager::class.java)?.applicationLocales
    } else {
        null
    }
    val context = if (locales != null && !locales.isEmpty && locales[0] != app.resources.configuration.locales[0]) {
        app.createConfigurationContext(Configuration().apply { setLocales(locales) })
    } else {
        app
    }
    return context.getString(R.string.focus_ui_active_manual_label)
}
