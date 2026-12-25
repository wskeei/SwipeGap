package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.WECHAT_APP_ID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WechatAlbumLaunchTest {
    private val host = "$WECHAT_APP_ID.plugin.flutter.ui.MMFlutterViewActivity"
    private val launcher = "$WECHAT_APP_ID.ui.LauncherUI"
    private val contact = "$WECHAT_APP_ID.plugin.profile.ui.ContactInfoUI"

    @Test
    fun acceptsOnlyTheWindowOpenedFromMoments() {
        for (origin in listOf(launcher, contact)) {
            val state = WechatAlbumLaunch()
            state.click(100, origin, true)
            assertFalse(state.matches(101, 7))
            state.onWindow(150, host, 7)
            state.onWindow(175, "android.widget.FrameLayout", 7)
            assertTrue(state.matches(2100, 7))
            assertFalse(state.matches(2101, 7))
            assertFalse(state.matches(99, 7))
            assertFalse(state.matches(160, 8))
            state.onWindow(200, host, 8)
            assertFalse(state.matches(201, 8))
            assertFalse(state.matches(201, 7))
        }
    }

    @Test
    fun olderClicksCannotRearmAnInterruptedAlbumVisit() {
        val state = WechatAlbumLaunch()
        state.click(100, launcher, true)
        state.onWindow(110, host, 7)
        state.click(150, contact, false)
        state.click(120, launcher, true)
        state.onWindow(160, host, 7)
        assertFalse(state.matches(170, 7))
        state.click(180, launcher, true)
        state.onWindow(190, host, 8)
        assertTrue(state.matches(191, 8))
    }

    @Test
    fun rejectsMissingClicksOtherEntriesInterruptionsAndExpiredEvents() {
        fun verifyRejected(setup: WechatAlbumLaunch.() -> Unit) {
            val state = WechatAlbumLaunch().apply(setup)
            state.onWindow(200, host, 7)
            assertFalse(state.matches(201, 7))
        }
        verifyRejected {}
        verifyRejected { click(100, null, true) }
        verifyRejected { click(100, "$WECHAT_APP_ID.ui.chatting.ChattingUI", true) }
        verifyRejected { click(100, launcher, true); click(110, launcher, false) }
        verifyRejected { click(100, contact, true); onWindow(120, launcher, 4) }
        verifyRejected { click(100, contact, true); clear() }
        val expired = WechatAlbumLaunch()
        expired.click(100, launcher, true)
        expired.onWindow(2101, host, 7)
        assertFalse(expired.matches(2101, 7))
    }
}
