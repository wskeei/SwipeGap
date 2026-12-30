package io.github.wskeei.swipegap.util

internal object DiagnosticSummaryPolicy {
    private fun state(value: Boolean?) = when (value) {
        true -> "on"
        false -> "off"
        null -> "unknown"
    }

    fun render(
        version: String, code: Int, commit: String, api: Int, language: String,
        accessibilityMode: Boolean, serviceRunning: Boolean?, overlay: Boolean?,
        notifications: Boolean?, shizuku: Boolean?,
    ): String = buildString {
        val name = version.takeIf { it.matches(Regex("[0-9]+([.][0-9]+){2}(-[0-9a-f]{7})?")) } ?: "unknown"
        val revision = commit.takeIf { it.matches(Regex("[a-fA-F0-9]{7,64}")) }?.take(12) ?: "unknown"
        appendLine("SwipeGap $name ($code)")
        appendLine("Commit: $revision")
        appendLine("Android API $api · " + if (language == "zh") "zh" else "en")
        appendLine(if (accessibilityMode) "Mode: Accessibility" else "Mode: Automation")
        appendLine("Accessibility service: ${state(serviceRunning)}")
        appendLine("Overlay: ${state(overlay)}")
        appendLine("Notifications: ${state(notifications)}")
        append("Shizuku: ${state(shizuku)}")
    }

    inline fun <T> confirmed(accepted: Boolean, action: () -> T): T? =
        if (accepted) action() else null
}

internal fun needsScreenshotSetup(enabled: Boolean, app: String, selector: String) =
    enabled && (app.isEmpty() || selector.isEmpty())
