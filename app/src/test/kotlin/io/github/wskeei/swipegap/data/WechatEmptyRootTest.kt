package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import kotlinx.serialization.json.Json
import li.songe.selector.MatchOption
import li.songe.selector.Selector
import li.songe.selector.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WechatEmptyRootTest {
    private val local = RawSubscription(LOCAL_SUBS_ID, "本地订阅", 1)
    private fun asset(name: String) = File("src/main/assets/$name").readText()

    @Test
    fun onlyMatchesEmptyRootsOnConfirmedDedicatedActivities() {
        for (page in WechatEmptyRootPage.entries) {
            val preset = page.preset
            val group = preset.install(local, asset(preset.asset)).apps.single().groups.single()
            val rule = group.rules.single { it.key == page.ruleKey }
            assertSame(page, WechatEmptyRootPage.resolve(WECHAT_APP_ID, group, rule))
            assertNull(WechatEmptyRootPage.resolve("example.app", group, rule))
            assertNull(WechatEmptyRootPage.resolve(WECHAT_APP_ID, group, group.rules.first()))
            assertEquals(listOf(page.activity), rule.activityIds)
            assertEquals("back", rule.action)
            val cooldown = when (page) {
                WechatEmptyRootPage.Album -> 2
                WechatEmptyRootPage.Profile -> 3
                WechatEmptyRootPage.SharedFeed -> 4
                WechatEmptyRootPage.Live -> 2
                else -> 1
            }
            assertEquals(cooldown, rule.actionCdKey)
            if (page == WechatEmptyRootPage.SharedFeed) assertEquals(1800L, rule.matchDelay)
            if (page == WechatEmptyRootPage.Live) assertEquals(900L, rule.matchDelay)
            val layered = page == WechatEmptyRootPage.Channels || page == WechatEmptyRootPage.SharedFeed
            assertEquals(if (layered) 2 else 1, rule.actionMaximum)
            assertEquals("match", rule.resetMatch)
            val selector = Selector.parse(rule.anyMatches!!.single())
            assertTrue(selector.isMatchRoot)
            fun hit(count: Int): Boolean {
                val transform = Transform<Unit>(
                    getName = { null },
                    getAttr = { _, name -> if (name == "childCount") count else null },
                    getChildren = { emptySequence() },
                    getParent = { null },
                )
                return selector.match(Unit, transform, MatchOption(group.fastQuery == true)) != null
            }
            assertTrue(hit(0))
            assertFalse(hit(1))
            val target = WECHAT_APP_ID + page.activity
            assertTrue(page.acceptsActiveRoot(7, 7, WECHAT_APP_ID, 0))
            assertFalse(page.acceptsActiveRoot(-1, -1, WECHAT_APP_ID, 0))
            assertFalse(page.acceptsActiveRoot(7, 8, WECHAT_APP_ID, 0))
            assertFalse(page.acceptsActiveRoot(7, 7, "other.app", 0))
            assertFalse(page.acceptsActiveRoot(7, 7, WECHAT_APP_ID, 1))
            assertTrue(page.accepts(WECHAT_APP_ID, target))
            assertFalse(page.accepts(null, target))
            assertFalse(page.accepts("example.app", target))
            assertFalse(page.accepts(WECHAT_APP_ID, null))
            assertFalse(page.accepts(WECHAT_APP_ID, target + "Other"))
            val controls = listOf(
                ".ui.LauncherUI",
                ".ui.chatting.ChattingUI",
                ".plugin.profile.ui.ContactInfoUI",
                ".plugin.finder.live.view.FinderLiveVisitorUI",
            ) + WechatEmptyRootPage.entries.filter { it != page }.map { it.activity }
            for (other in controls) {
                assertFalse(page.accepts(WECHAT_APP_ID, WECHAT_APP_ID + other))
            }
        }
    }

    @Test
    fun upgradesBoth421GroupsIndependentlyWithoutOverwritingEdits() {
        val pages = WechatEmptyRootPage.entries.distinctBy { it.preset }
        val old = pages.fold(local) { sub, page ->
            val name = page.preset.asset.removeSuffix(".json")
            page.preset.install(sub, File("src/test/resources/$name-421.json").readText())
        }
        val saved = RawSubscription.parse(Json.encodeToString(old), json5 = false)
        val current = pages.fold(local) { sub, page -> page.preset.install(sub, asset(page.preset.asset)) }
        assertEquals(current.apps, saved.upgradeWechatPresets(::asset).apps)
        assertSame(current, current.upgradeWechatPresets { error("Already current") })
        assertSame(saved, saved.upgradeWechatPresets { null })
        val app = saved.apps.single()
        for (index in app.groups.indices) {
            val groups = app.groups.toMutableList()
            groups[index] = groups[index].copy(actionCd = 9876L)
            val edited = saved.copy(apps = listOf(app.copy(groups = groups)))
            val result = edited.upgradeWechatPresets(::asset).apps.single().groups
            assertSame(groups[index], result[index])
            assertEquals(current.apps.single().groups[1 - index], result[1 - index])
        }
    }
}
