package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.WECHAT_APP_ID
import io.github.wskeei.swipegap.data.WechatEmptyRootPage

/** Keep the time and window only. The Flutter host also displays unrelated pages. */
internal class WechatAlbumLaunch {
    private var lastEventTime = Long.MIN_VALUE
    private var clickedAt: Long? = null
    private var window: Int? = null

    @Synchronized
    fun clear() {
        clickedAt = null
        window = null
    }

    @Synchronized
    fun click(time: Long, activity: String?, momentsEntry: Boolean) {
        if (time < lastEventTime) return
        lastEventTime = time
        clear()
        if (momentsEntry && (activity == "$WECHAT_APP_ID.ui.LauncherUI" ||
                activity == "$WECHAT_APP_ID.plugin.profile.ui.ContactInfoUI")
        ) {
            clickedAt = time
        }
    }

    @Synchronized
    fun onWindow(time: Long, activity: String?, id: Int) {
        if (time < lastEventTime) return
        lastEventTime = time
        val start = clickedAt ?: return
        if (time - start !in 0..2000L || id < 0 || (window != null && window != id)) {
            clear()
        } else if (activity == WECHAT_APP_ID + WechatEmptyRootPage.Album.activity) {
            window = id
        } else if (activity?.startsWith("$WECHAT_APP_ID.") == true) {
            clear()
        }
    }

    @Synchronized
    fun matches(time: Long, id: Int): Boolean {
        val start = clickedAt ?: return false
        return window == id && time - start in 0..2000L
    }
}
