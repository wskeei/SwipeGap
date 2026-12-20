package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import kotlinx.serialization.json.Json
import li.songe.selector.QueryContext
import li.songe.selector.Selector
import li.songe.selector.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SocialFeedPresetTest {
    private class Node(
        val name: String,
        val vid: String = "",
        val desc: String = "",
        val clickable: Boolean = false,
        val visible: Boolean = true,
        vararg val children: Node,
    )

    private val transform = Transform<Node>(
        getAttr = { target, name ->
            val node = ((target as? QueryContext<*>)?.current ?: target) as Node
            when (name) {
                "vid" -> node.vid
                "desc" -> node.desc
                "clickable" -> node.clickable
                "visibleToUser" -> node.visible
                "childCount" -> node.children.size
                else -> null
            }
        },
        getName = { it.name },
        getChildren = { it.children.asSequence() },
        getParent = { null },
    )

    private val preset = AppRulePreset.Moments
    private val source = File("src/main/assets/${preset.asset}").readText()
    private val local = preset.install(RawSubscription(LOCAL_SUBS_ID, "本地订阅", 1), source)
    private val group = local.apps.single().groups.single()

    private fun matches(key: Int, vararg nodes: Node): Boolean {
        val rule = group.rules.single { it.key == key }
        val root = Node("FrameLayout", children = nodes)
        return rule.matches!!.all { transform.querySelector(root, Selector.parse(it)) != null }
    }

    @Test
    fun installsOnceAndOnlyGoesBack() {
        assertEquals(WECHAT_APP_ID, local.apps.single().id)
        assertSame(local, preset.install(local, source))
        assertTrue(group.valid && group.matchRoot == true)
        assertTrue(group.rules.all { it.action == "back" })
    }

    @Test
    fun keepsOtherPresetsForTheSameAppAfterReload() {
        val existing = listOf(AppRulePreset.Channels, AppRulePreset.Zhihu)
        val before = existing.fold(RawSubscription(LOCAL_SUBS_ID, "本地订阅", 1)) { sub, entry ->
            entry.install(sub, File("src/main/assets/${entry.asset}").readText())
        }
        val saved = RawSubscription.parse(Json.encodeToString(preset.install(before, source)), json5 = false)
        val groups = saved.apps.single().groups
        assertEquals(3, groups.size)
        (existing + preset).forEachIndexed { index, entry -> assertTrue(entry.isPreset(groups[index])) }
        assertSame(saved, preset.install(saved, source))
    }

    @Test
    fun feedRequiresBothListAndShareButton() {
        assertEquals(
            listOf(".plugin.sns.ui.improve.ImproveSnsTimelineUI"),
            group.rules.single { it.key == 1 }.activityIds,
        )
        val list = Node("RecyclerView", "hbs")
        val share = Node("ImageView", "fq", clickable = true)
        assertTrue(matches(1, list, share))
        assertFalse(matches(1, Node("TextView", desc = "朋友圈")))
        assertFalse(matches(1, list))
        assertFalse(matches(1, share))
        assertFalse(matches(1, list, Node("ImageView", "fq", clickable = true, visible = false)))
    }

    @Test
    fun sharedFlutterActivityRequiresAlbumCoverAndAvatar() {
        assertEquals(
            listOf(".plugin.flutter.ui.MMFlutterViewActivity"),
            group.rules.single { it.key == 2 }.activityIds,
        )
        val back = Node("Button", desc = "返回", clickable = true)
        val image = Node("ImageView")
        val cover = Node("View", clickable = true, children = arrayOf(image, image))
        val name = Node("View", clickable = true)
        val avatar = Node("View", clickable = true, children = arrayOf(image, image))
        fun scroll(vararg children: Node) = Node("ScrollView", children = children)
        assertTrue(matches(2, back, scroll(cover, name, avatar)))
        assertFalse(matches(2, scroll(cover, name, avatar)))
        assertFalse(matches(2, back, scroll(cover, name)))
        assertFalse(matches(2, back, scroll(name, name, avatar)))
        assertFalse(matches(2, back, Node("ScrollView", visible = false, children = arrayOf(cover, name, avatar))))
    }
}
