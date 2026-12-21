package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Configuration
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.util.ResolvedSubscriptions
import io.github.wskeei.swipegap.util.UsedSubsEntry
import io.github.wskeei.swipegap.util.subscriptionRulesEnabled
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeConfigurationPolicyTest {
    @Test
    fun everySourceMustBeKnownToReportEmpty() {
        fun resolve(flags: List<Boolean?>) = HomeConfigurationPolicy.resolve(
            flags[0], flags[1], flags[2], flags[3], flags[4], flags[5],
        )
        val empty = List<Boolean?>(6) { false }
        assertEquals(Configuration.Empty, resolve(empty))
        assertEquals(Configuration.Unknown, resolve(List(6) { null }))
        for (index in empty.indices) {
            assertEquals(Configuration.Unknown, resolve(empty.toMutableList().apply { set(index, null) }))
            assertEquals(Configuration.Configured, resolve(empty.toMutableList().apply { set(index, true) }))
        }
        assertEquals(Configuration.Configured, resolve(listOf(true, null, null, null, null, null)))
    }

    @Test
    fun onlyMatchingResolvedSubscriptionsCanConfirmEmptyRules() {
        val item = SubsItem(id = 1, order = 0, enable = true, ctime = 0, mtime = 0)
        val raw = RawSubscription.parse(
            """{id:1,name:'Sample',version:1,globalGroups:[{key:1,name:'Group',rules:[{matches:'*'}]}]}""",
        )
        val items = listOf(item)
        val loaded = mapOf(item.id to raw)
        val disabled = ResolvedSubscriptions(listOf(UsedSubsEntry(item, raw)), false)
        assertEquals(null, subscriptionRulesEnabled(items, emptyMap(), null, emptySet()))
        assertEquals(null, subscriptionRulesEnabled(items, loaded, null, emptySet()))
        assertEquals(null, subscriptionRulesEnabled(items, loaded, disabled, setOf(item.id)))
        val updated = mapOf(item.id to raw.copy(version = 2))
        assertEquals(null, subscriptionRulesEnabled(items, updated, disabled, emptySet()))
        assertEquals(false, subscriptionRulesEnabled(items, loaded, disabled, emptySet()))
        assertEquals(true, subscriptionRulesEnabled(items, loaded, disabled.copy(hasRules = true), emptySet()))
        assertEquals(false, subscriptionRulesEnabled(emptyList(), emptyMap(), null, emptySet()))
    }

    @Test
    fun failedQueryCannotProduceSetup() = runBlocking {
        val empty = flowOf(false)
        val failed = flow<Boolean> { error("query failed") }
        assertEquals(
            Configuration.Unknown,
            homeConfigurations(empty, empty, empty, failed, empty, empty).first(),
        )
        assertEquals(
            Configuration.Unknown,
            homeConfigurations(empty, empty, empty, empty, empty, flowOf(null)).first(),
        )
        // An unreadable source must not hide evidence from a healthy source.
        assertEquals(
            Configuration.Configured,
            homeConfigurations(flowOf(true), empty, empty, failed, empty, empty).first(),
        )
        assertEquals(
            Configuration.Empty,
            homeConfigurations(empty, empty, empty, empty, empty, empty).first(),
        )
    }
}
