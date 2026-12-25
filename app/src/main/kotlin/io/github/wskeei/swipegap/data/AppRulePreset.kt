package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.localizedCoreText

import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

const val WECHAT_APP_ID = "com.tencent.mm"

private const val ALIPAY_APP_ID = "com.eg.android.AlipayGphone"
private const val PDD_APP_ID = "com.xunmeng.pinduoduo"
private const val TAOBAO_APP_ID = "com.taobao.taobao"
private const val JD_APP_ID = "com.jingdong.app.mall"

enum class AppRulePreset(
    val appId: String,
    val appName: String,
    val key: Int,
    val groupName: String,
    val asset: String,
    private val subtitleText: () -> String,
) {
    Channels(
        WECHAT_APP_ID, "微信", 88080, "视频号-打开即退出", "wechat-channels.json",
        { localizedCoreText(R.string.i18n_core_add_to_the_local_subscription_to_exit_wechat_channels_and_close) },
    ),
    Moments(
        WECHAT_APP_ID, "社交应用", 88091, "朋友圈-打开即退出", "social-feed.json",
        { localizedCoreText(R.string.preset_social_feed_subtitle) },
    ),
    Zhihu(
        WECHAT_APP_ID, "微信", 88081, "知乎小程序-打开即退出", "wechat-zhihu.json",
        { localizedCoreText(R.string.i18n_core_add_to_the_local_subscription_to_close_the_zhihu_mini_program_w) },
    ),
    XVideo(
        "com.twitter.android", "X", 88082, "X 视频-打开即退出", "x-video.json",
        { localizedCoreText(R.string.i18n_core_add_to_the_local_subscription_to_exit_the_swipeable_video_feed) },
    ),
    AlipayIndexPlus(
        ALIPAY_APP_ID, "支付宝", 88083, "指数+-打开即退出", "alipay-index-plus.json",
        { localizedCoreText(R.string.preset_alipay_index_plus_subtitle) },
    ),
    AlipayGold(
        ALIPAY_APP_ID, "支付宝", 88084, "黄金-打开即退出", "alipay-gold.json",
        { localizedCoreText(R.string.preset_alipay_gold_subtitle) },
    ),
    AlipayStock(
        ALIPAY_APP_ID, "支付宝", 88085, "股票-打开即退出", "alipay-stock.json",
        { localizedCoreText(R.string.preset_alipay_stock_subtitle) },
    ),
    AlipayFund(
        ALIPAY_APP_ID, "支付宝", 88086, "基金-打开即退出", "alipay-fund.json",
        { localizedCoreText(R.string.preset_alipay_fund_subtitle) },
    ),
    AlipayQuoteDetail(
        ALIPAY_APP_ID, "支付宝", 88087, "股票与指数详情-打开即退出", "alipay-quote-detail.json",
        { localizedCoreText(R.string.preset_alipay_quote_detail_subtitle) },
    ),
    AlipayPanYouPost(
        ALIPAY_APP_ID, "支付宝", 88092, "盘友圈帖子-打开即退出", "alipay-panyou-post.json",
        { localizedCoreText(R.string.preset_alipay_panyou_post_subtitle) },
    ),
    AlipayPanYouFeed(
        ALIPAY_APP_ID, "支付宝", 88093, "盘友圈-切到理财好品", "alipay-panyou-feed.json",
        { localizedCoreText(R.string.preset_alipay_panyou_feed_subtitle) },
    ),
    PddVideo(
        PDD_APP_ID, "拼多多", 88088, "多多视频-打开即退出", "pdd-video.json",
        { localizedCoreText(R.string.preset_pdd_video_subtitle) },
    ),
    TaobaoVideo(
        TAOBAO_APP_ID, "淘宝", 88089, "淘宝视频-打开即退出", "taobao-video.json",
        { localizedCoreText(R.string.preset_taobao_video_subtitle) },
    ),
    JdDiscovery(
        JD_APP_ID, "京东", 88090, "京东逛-打开即退出", "jd-discovery.json",
        { localizedCoreText(R.string.preset_jd_discovery_subtitle) },
    );

    val subtitle: String get() = subtitleText()

    val displayAppName: String get() = if (this == Moments) {
        localizedCoreText(R.string.preset_social_app)
    } else when (appId) {
        WECHAT_APP_ID -> localizedCoreText(R.string.i18n_core_wechat)
        ALIPAY_APP_ID -> localizedCoreText(R.string.preset_alipay)
        PDD_APP_ID -> localizedCoreText(R.string.preset_pdd)
        TAOBAO_APP_ID -> localizedCoreText(R.string.preset_taobao)
        JD_APP_ID -> localizedCoreText(R.string.preset_jd)
        else -> appName
    }

    val displayGroupName: String get() = when (this) {
        Channels -> localizedCoreText(R.string.i18n_core_exit_wechat_channels)
        Moments -> localizedCoreText(R.string.preset_social_feed)
        Zhihu -> localizedCoreText(R.string.i18n_core_exit_the_zhihu_mini_program)
        XVideo -> localizedCoreText(R.string.i18n_core_exit_the_x_video_feed)
        AlipayIndexPlus -> localizedCoreText(R.string.preset_alipay_index_plus)
        AlipayGold -> localizedCoreText(R.string.preset_alipay_gold)
        AlipayStock -> localizedCoreText(R.string.preset_alipay_stock)
        AlipayFund -> localizedCoreText(R.string.preset_alipay_fund)
        AlipayQuoteDetail -> localizedCoreText(R.string.preset_alipay_quote_detail)
        AlipayPanYouPost -> localizedCoreText(R.string.preset_alipay_panyou_post)
        AlipayPanYouFeed -> localizedCoreText(R.string.preset_alipay_panyou_feed)
        PddVideo -> localizedCoreText(R.string.preset_pdd_video)
        TaobaoVideo -> localizedCoreText(R.string.preset_taobao_video)
        JdDiscovery -> localizedCoreText(R.string.preset_jd_discovery)
    }

    /** Preserve custom rules, even when their numeric key happens to match a bundled rule. */
    fun displayRuleName(rule: RawSubscription.RawRuleProps): String? = when {
        this == Channels && rule.key == 1 && rule.name == "视频号首页和视频播放页" -> localizedCoreText(R.string.i18n_core_channels_rule_1)
        this == Channels && rule.key == 2 && rule.name == "关闭视频号直播" -> localizedCoreText(R.string.i18n_core_channels_rule_2)
        this == Channels && rule.key == 3 && rule.name == "视频号作者主页" -> localizedCoreText(R.string.i18n_core_channels_rule_3)
        this == Channels && rule.key == 4 && rule.name == "分享播放页内返回" ->
            localizedCoreText(R.string.i18n_core_channels_rule_4)
        this == Channels && rule.key == 5 && rule.name == "分享播放页缺少返回按钮时返回" ->
            localizedCoreText(R.string.i18n_core_channels_rule_5)
        this == Moments && rule.key == 1 && rule.name == "退出朋友圈动态列表" ->
            localizedCoreText(R.string.preset_social_feed_list)
        this == Moments && rule.key == 2 && rule.name == "退出个人朋友圈" ->
            localizedCoreText(R.string.preset_social_feed_profile)
        this == Zhihu && rule.key == 1 && rule.name == "关闭已确认的知乎小程序窗口" -> localizedCoreText(R.string.i18n_core_zhihu_rule_1)
        this == XVideo && rule.key == 1 && rule.name == "退出沉浸式视频" -> localizedCoreText(R.string.i18n_core_xvideo_rule_1)
        this == AlipayIndexPlus && rule.key == 1 && rule.name == "退出指数+首页" ->
            localizedCoreText(R.string.preset_alipay_index_plus_rule)
        this == AlipayGold && rule.key == 1 && rule.name == "退出黄金首页" ->
            localizedCoreText(R.string.preset_alipay_gold_rule)
        this == AlipayStock && rule.key == 1 && rule.name == "退出股票首页" ->
            localizedCoreText(R.string.preset_alipay_stock_rule)
        this == AlipayFund && rule.key == 1 && rule.name == "退出基金首页" ->
            localizedCoreText(R.string.preset_alipay_fund_rule)
        this == AlipayQuoteDetail && rule.key == 1 && rule.name == "退出股票或指数行情详情" ->
            localizedCoreText(R.string.preset_alipay_quote_detail_rule)
        this == AlipayPanYouPost && rule.key == 1 && rule.name == "退出盘友圈帖子" ->
            localizedCoreText(R.string.preset_alipay_panyou_post_rule)
        this == AlipayPanYouFeed && rule.key == 1 && rule.name == "点击理财好品栏目" ->
            localizedCoreText(R.string.preset_alipay_panyou_feed_rule)
        this == PddVideo && rule.key == 1 && rule.name == "点击多多视频页内返回按钮" ->
            localizedCoreText(R.string.preset_pdd_video_rule)
        this == TaobaoVideo && rule.key == 1 && rule.name == "点击淘宝底栏首页" ->
            localizedCoreText(R.string.preset_taobao_video_home)
        this == TaobaoVideo && rule.key == 2 && rule.name == "恢复淘宝视频底栏" ->
            localizedCoreText(R.string.preset_taobao_video_back)
        this == JdDiscovery && rule.key == 1 && rule.name == "退出京东逛频道" ->
            localizedCoreText(R.string.preset_jd_discovery_rule)
        else -> rule.name
    }

    fun displayDescription(original: String?): String? = when {
        this == Channels && original == "自动退出视频号首页、播放页和作者主页，关闭直播" -> localizedCoreText(R.string.i18n_core_channels_desc)
        this == Zhihu && original == "打开知乎小程序时自动关闭。漏拦时可能短暂打开微信菜单核实身份" -> localizedCoreText(R.string.i18n_core_zhihu_desc)
        this == XVideo && original == "打开可上下滑动的沉浸式视频时自动返回，保留时间线内嵌视频" -> localizedCoreText(R.string.i18n_core_xvideo_desc)
        else -> original
    }

    companion object {
        fun forApp(appId: String) = entries.filter { it.appId == appId }
    }

    fun isPreset(group: RawSubscription.RawGroupProps): Boolean =
        group is RawSubscription.RawAppGroup && group.key == key && group.name == groupName

    fun install(local: RawSubscription, source: String): RawSubscription {
        require(local.id == LOCAL_SUBS_ID)
        val app = local.apps.find { it.id == appId } ?: RawSubscription.RawApp(appId, appName)
        if (app.groups.any(::isPreset)) return local
        check(app.groups.none { it.key == key || it.name == groupName }) {
            localizedCoreText(R.string.i18n_core_already_has_a_rule_with_this_name_or_id_check_the_local_subscri, displayAppName)
        }
        val group = RawSubscription.parseAppGroup(Json.parseToJsonElement(source).jsonObject)
        check(isPreset(group) && group.valid) { localizedCoreText(R.string.i18n_core_invalid_preset, displayGroupName) }
        val updated = app.copy(groups = app.groups + group)
        val apps = if (app in local.apps) {
            local.apps.map { if (it.id == appId) updated else it }
        } else {
            local.apps + updated
        }
        return local.copy(apps = apps)
    }
}

// Resolve the old bundled copy on load. Keep the stored file intact until the next normal edit.
internal fun RawSubscription.upgradeWechatPresets(readAsset: (String) -> String?): RawSubscription {
    if (id != LOCAL_SUBS_ID) return this
    val wechat = apps.singleOrNull { it.id == WECHAT_APP_ID } ?: return this
    val groups = wechat.groups.map { installed ->
        val preset = when {
            AppRulePreset.Channels.isPreset(installed) && installed.rules.size in listOf(3, 5) ->
                AppRulePreset.Channels
            AppRulePreset.Moments.isPreset(installed) && installed.rules.size == 2 ->
                AppRulePreset.Moments
            else -> return@map installed
        }
        if (wechat.groups.count { it.key == installed.key } != 1) return@map installed
        val source = readAsset(preset.asset) ?: return@map installed
        val current = RawSubscription.parseAppGroup(Json.parseToJsonElement(source).jsonObject)
        if (!preset.isPreset(current) || !current.valid) return@map installed
        // The three-rule Channels preset predates the separate shared-feed rules.
        val previous = if (preset == AppRulePreset.Channels && installed.rules.size == 3) {
            current.rules.take(3).map { rule ->
                if (rule.key != 1) rule else rule.copy(
                    excludeActivityIds = rule.excludeActivityIds?.minus(".plugin.finder.ui.FinderShareFeedRelUI"),
                )
            }
        } else {
            current.rules.take(installed.rules.size)
        }
        if (installed == current.copy(rules = previous)) current else installed
    }
    if (groups == wechat.groups) return this
    val updated = wechat.copy(groups = groups)
    return copy(apps = apps.map { if (it === wechat) updated else it })
}

// Normal app rules accept prefixes and unknown activities. An empty root gives no
// page identity, so only a directly observed, exact component can authorize Back.
internal enum class WechatEmptyRootPage(
    val preset: AppRulePreset,
    val ruleKey: Int,
    val activity: String,
) {
    Moments(AppRulePreset.Moments, 3, ".plugin.sns.ui.improve.ImproveSnsTimelineUI"),
    Album(AppRulePreset.Moments, 4, ".plugin.flutter.ui.MMFlutterViewActivity"),
    Channels(AppRulePreset.Channels, 6, ".plugin.finder.ui.FinderHomeAffinityUI"),
    Profile(AppRulePreset.Channels, 7, ".plugin.finder.feed.ui.FinderProfileUI"),
    SharedFeed(AppRulePreset.Channels, 8, ".plugin.finder.ui.FinderShareFeedRelUI"),
    Live(AppRulePreset.Channels, 9, ".plugin.finder.feed.ui.FinderLiveVisitorUI"),
    ProfileFeed(AppRulePreset.Channels, 10, ".plugin.finder.feed.ui.FinderProfileTimeLineUI");

    fun accepts(rootPackage: String?, observedActivity: String?): Boolean =
        rootPackage == WECHAT_APP_ID && observedActivity == WECHAT_APP_ID + activity

    fun acceptsActiveRoot(targetWindow: Int, activeWindow: Int, activePackage: String?, children: Int): Boolean =
        targetWindow >= 0 && activeWindow == targetWindow && activePackage == WECHAT_APP_ID && children == 0

    companion object {
        fun resolve(
            appId: String,
            group: RawSubscription.RawAppGroup,
            rule: RawSubscription.RawAppRule,
        ): WechatEmptyRootPage? {
            if (appId != WECHAT_APP_ID || rule.anyMatches?.singleOrNull() != "[parent=null][childCount=0]") {
                return null
            }
            return entries.find { it.ruleKey == rule.key && it.preset.isPreset(group) }
        }
    }
}
