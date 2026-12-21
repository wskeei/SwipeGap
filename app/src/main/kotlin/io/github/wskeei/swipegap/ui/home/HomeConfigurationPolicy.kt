package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Configuration

internal object HomeConfigurationPolicy {
    fun resolve(
        usageGuardEnabled: Boolean?,
        focusActive: Boolean?,
        focusRulesEnabled: Boolean?,
        appRulesEnabled: Boolean?,
        urlRulesEnabled: Boolean?,
        subscriptionRulesEnabled: Boolean?,
    ): Configuration {
        val sources = listOf(
            usageGuardEnabled, focusActive, focusRulesEnabled,
            appRulesEnabled, urlRulesEnabled, subscriptionRulesEnabled,
        )
        return when {
            true in sources -> Configuration.Configured
            null in sources -> Configuration.Unknown
            else -> Configuration.Empty
        }
    }
}
