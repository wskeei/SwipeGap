# Changelog

All notable SwipeGap changes are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/). New formal releases use CalVer YY.MMDD.R (Beijing time); historical SemVer entries are unchanged.

## [Unreleased]

## [27.0102.1] - 2027-01-02

### 中文

- 升级液态玻璃悬浮控件为单 Pass 零预模糊「活水滴」光学引擎：底部导航栏、分段选择器、开关滑块与顶部悬浮操作胶囊在 Android 13 及以上支持中心凸面轻放大、边缘弯月面局部折射、双月牙 Fresnel 高光与内侧暗线，按住、拖动和点击切项时瞬间退雾晶化并随时间与密度归一速度产生投影面积守恒拉伸及松手弹性落位；同时在 Android 12、老系统、节电模式、减弱动效与降低透明度下保持分级降级与无障碍可读性。
- 重构数字自律复盘为证据与节律工作台：统一「全部 / 申请 / 守住 / 拦截」四视角，将取消申请与提前结束剩余时长整合呈现并保持口径独立；修复日视图和注意力河流钻入拦截目标为空、丢失锚定日期以及切视角清空筛选的问题。
- 升级复盘页视觉与交互：接入滚动联动液态玻璃顶栏与折叠大标题、同源四色语义摘要、可滑动追光节律与趋势画布、可点击下钻分布拆解、顶层惰性按日证据流、单条脱敏证据详情底表与唯一规则直达入口。
- 修复历史应用组提前结束记录的归属，减少长证据列表不必要的完整明细计算；运行时着色器不可用时保留文字重放的光学降级效果，减少开关动画造成的不必要界面重组。

### English

- Upgraded floating Liquid Glass controls to a single-pass, zero-pre-blur water-droplet optical engine: on Android 13 and later, the floating bottom tab bar, segmented control, toggle switch thumb, and top-bar floating pills feature subtle convex center magnification, meniscus rim refraction, dual-crescent Fresnel highlights, and an inner meniscus shadow; pressing, scrubbing, and tapping clear the veil into crystal clarity with frame-rate-independent velocity stretch and spring release momentum, while preserving graceful fallbacks for Android 12, older Android versions, Power Save, Reduce Motion, and Reduce Transparency.
- Rebuilt Digital Self-Discipline Review into an evidence and rhythm workbench with unified All, Requests, Restraint, and Blocks lenses that bring cancellations and early-exit unused time together without mixing denominators. Fixed empty intercept drill-downs from daily analytics and the attention river, dropped anchor dates, and cleared target filters when switching lenses.
- Upgraded review visuals and interactions with a scroll-linked Liquid Glass header and collapsing large title, unified 4-color semantic summaries, interactive scrubbing rhythm and trend canvases, click-to-filter breakdowns, a top-level lazy daily evidence feed, privacy-safe evidence detail sheets, and direct links to matching rules.
- Fixed group attribution for historical early exits and avoided unnecessary full-detail computation in long evidence lists. Preserve label replay in the optical fallback when runtime shaders are unavailable, and reduce unnecessary switch animation recomposition.

## [27.0101.1] - 2027-01-01

### 中文

- 晨起确认跳过、关闭或超时后，下次息屏再解锁会重新询问。默认起床时间随解锁刷新，保留原入睡时间。
- 修复滚动时顶栏透字、底表描边错位和部分操作重复震动。提亮深色睡眠守护入口，分析与胶片使用本地化的手动专注名称。
- 改进滚动顶栏、开关、时间胶片和睡眠图表的动效与绘制。Android 15 及以上在部分交互中请求高刷新率，节电或减弱动效时停用该提示。
- 调整开关、滑杆、锁定确认和底表的触感，修复部分 Android 13 及以上设备因旧系统设置而缺少触觉反馈的问题。

### English

- After a skip, dismissal or timeout, morning check-in asks again on the next unlock. The suggested wake time updates while the original bedtime stays the same.
- Fixed content showing through scrolled headers, misplaced sheet borders and duplicate haptics. Brightened the dark Sleep Guard shortcut and localized manual focus entries in analytics and the filmstrip.
- Refined scrolling headers, switches, the filmstrip and sleep charts. Some interactions request a high refresh rate on Android 15 and later unless power saving or reduced motion is active.
- Updated feedback for switches, sliders, lock confirmations and bottom sheets. Fixed missing feedback caused by a stale system setting on some Android 13 and later devices.

## [26.1231.2] - 2026-12-31

### 中文

- 睡眠守护新增定时午休、可选的午觉自动估计和醒来确认。睡眠复盘可补记、修改或删除午觉，日分析和首页胶片同步展示，夜间统计保持独立。

### English

- Added timed nap guard, optional nap estimates and wake check-ins. Add, edit or delete naps in Sleep Review. Daily analytics and the home film show naps separately from overnight statistics.

## [26.1231.1] - 2026-12-31

### 中文

- 设置按用途分组，新增系统应用语言入口。首次同意前可离线阅读约定和隐私，在关于页可查看本版本更新、许可和反馈渠道。
- 诊断默认预览摘要，完整诊断包和 HTTP 调试需确认。配置导入先校验，再报告写入、保留和失败项。更新统一使用 GitHub 正式版。
- 重设计专注模式和安装监测页面。可查看专注倒计时、运行状态和近 90 天安装变更，按事件类型筛选或点选日期查看明细。锁定组中的新应用可在保存前撤回。
- 专注模式校验定时规则，防止快速启动覆盖进行中的会话。修复自定义锁定时长溢出。
- 安装监测忽略应用更新，补录可识别的重装，按本地时区统一明细和 CSV 时间。移除的预置目标不会在重进页面后恢复。
- 应用组锁定或开启全局锁后仍可添加应用，原有成员和启用状态保持锁定。
- 优化网址规则草稿、批量编辑与时段设置。域名规则现在能识别带 #片段 的地址，批量新建规则的拦截提示跟随应用语言。
- 修正历史安装时长和同日重装计数；恢复配置时保留本机安装监测状态，导出失败会清理临时文件。

### English

- Settings now groups related tasks and links to app language settings. Read privacy and terms offline before accepting, and find release notes, licenses and support channels in About.
- Preview diagnostics before copying. Full archives and HTTP debugging require confirmation. Configuration restore validates the archive and reports applied, retained and failed items. Updates use stable GitHub releases.
- Redesigned Focus Mode and Install Monitor with session countdowns, runtime status, and 90 days of changes filterable by event type or date. You can undo additions to locked groups before saving.
- Focus validates schedules and prevents quick starts from replacing active sessions. Fixed overflow in custom lock durations.
- Install monitoring ignores package updates, reconciles reinstalls, and uses local time for details and CSV. Removed default targets stay removed.
- You can add apps to a locked group, including under global lock. Existing members and the enabled state stay locked.
- Refined URL rule drafts, bulk editing and schedules. Domain rules now match addresses with #fragments, and default messages for rules created in bulk follow the app language.
- Corrected historical install durations and same-day reinstall counts. Restoring settings preserves local install-monitor initialization, and failed exports clean up temporary files.

## [26.1230.3] - 2026-12-30

### 中文

- 睡眠守护新增授权后启用的系统勿扰、Android 15 就寝效果和可选 Shizuku 原生应用暂停（仅限已配置启用整应用拦截规则的符合条件应用），支持未锁定时确认退出及通话设置实时更新。
- 恢复记录保留安装身份、暂停标记和恢复状态，避免误解冻其他限制；完善重启、升级、异常退出和断联恢复，保留原勿扰与独立变更。系统不保证准点恢复，请按页面提示核实。

- 晨起确认新增日出弧线、滚动时钟和分场景触觉反馈，支持在弹窗内调整起床时间。
- 自律运行状态卡用本地化文字展示最近判定。自动重开与限额面板可直接选择巡检间隔和每日关闭次数，从预设切换到自定义时预填 30 分钟。

### English

- Sleep Guard adds authorized system DND, Android 15 bedtime visuals and optional native Shizuku suspension for eligible apps covered by enabled whole-app blocking rules, with confirmed unlocked exit and live call preferences.
- Recovery journals retain installation identity, suspension markers and recovery state, protecting unrelated suspensions and existing or independently changed DND settings. Reboot, update, interrupted exit and connection recovery were improved; Android cannot guarantee timely recovery, so verify status as prompted.

- Morning check-in now shows a sunrise arc and rolling clock, with inline time adjustments and haptic feedback for each action.
- The runtime card describes recent decisions in your language. The automatic recovery sheet groups interval presets and daily limits, and starts custom intervals at 30 minutes when switching from a preset.

## [26.1230.2] - 2026-12-30

### 中文

- 睡眠守护新增可关闭、可预览的晨起确认，支持回溯或自选起床时间、再睡会儿和今天跳过。未确认时保留已开启的自动估计。

- 关闭晨起确认时清除未完成的提示，不凭旧状态写入兜底记录；已确认的历史记录保留。正式拦截优先，确认保存界面所显示的起床时刻。
- 优化云端候选构建复用与模拟器并行准备，保留候选来源校验及全部质量门槛。

### English

- Sleep Guard adds an optional morning check-in with a preview, earlier or custom wake times, snooze and skip. Automatic estimates continue when enabled.
- Disabling morning check-in discards unfinished prompts and prevents stale fallback records, while preserving confirmed records. Blocking interventions keep priority, and confirmation saves the displayed wake time.
- Streamlined cloud candidate reuse and parallel emulator preparation while retaining source verification and all quality gates.

## [26.1230.1] - 2026-12-30

### 中文

- 知止并排展示专注模板和睡眠排程，睡眠守护集中展示夜间窗口、排程锁和作息目标。
- 日分析可点选或滑动查看各小时的专注、受管使用、拦截和克制明细。睡眠光带按当日绘制，标签按起床日显示整晚估算。
- 修正日分析跨夏令时的小时定位，并避免重叠明细重复计算时长。

### English

- Pause shows focus templates and sleep schedules side by side. Sleep Guard brings the overnight window, schedule lock and sleep goals together.
- Tap or drag across Day analytics to inspect hourly focus, managed use, interceptions and voluntary stops. The sleep band stays within the day while its label shows the full night for that wake date.
- Correct hourly alignment across daylight-saving changes and avoid double-counting overlapping detail durations.

## [26.1229.1] - 2026-12-29

### 中文

- 重构「分析」为日、周、月、年四个尺度，统一四色语义，将行为习惯、规则复盘、睡眠边界和年度地图整合进对应视图；清理旧分析页面与重复代码。
- 重组「知止」为三层工作台，独立订阅页面，更新相关导航。使用复盘的筛选器随应用名称变化更新。
- 睡眠守护集中管理睡眠模式、排程和目标。睡眠复盘保留趋势与校正。睡前提醒直达确认，决策录制移至高级设置，修正行为流、河流与规则复盘跳转。
- 统一首页、报告、河流、行为流与年度地图的使用时段归属和去重，报告可单独查看允许时段使用。保留多分组标签、同日两次入睡与零点提前结束，只有进入记录的专注不再计入实测时长。
- 首页胶片与分析页共用每日注意力时间线，补齐起床、入睡、专注、分组允许时段使用和提前结束记录。连续拦截与取消合并显示次数，规则申请取消显示为取消。

- 验证范围：云端构建、测试与模拟器验证；真机交互、长时守护与升级尚未实测。

### English

- Reorganized Analytics into Day, Week, Month and Year scales with consistent four-color semantics. Integrated behavior habits, rule review, sleep boundaries and the annual map into the corresponding views; removed deprecated analytics screens and redundant code.
- Reorganized Pause into a three-layer console with a dedicated Subscriptions page and updated navigation. Usage review filters observe changes to app names.
- Split Sleep Guard controls from Sleep Review trends and corrections. Bedtime reminders open confirmation and decision recording moved to Advanced settings. Updated flow, river and rule review links.
- Aligned usage attribution across Home, reports, the river, behavior flow and annual map. Reports separate allowed use from requests. Overlapping groups, multiple bedtimes and midnight exits retain their details. Focus starts alone no longer add measured time.
- The Home filmstrip now shares the daily Analytics timeline, including wake and bedtime markers, focus, allowed use by group and early exits. Repeated blocks and cancellations show counts, and cancelled rule requests are labeled as cancellations.

- Verification scope: cloud builds, tests and emulator checks; physical-device interactions, long-running protection and upgrade behavior have not been tested.

## [26.1228.2] - 2026-12-28

### 中文

- 补齐报告行为节律图三色图例与双量纲说明；修复数字花园生长回放的副标题与导出文件名；年度报告遵循数字花园开关并本地化海报标签；注意力河流无障碍列表支持展开事件详情并按日期距离动态匹配复盘范围。
- 明确睡眠锁定范围包含「允许接打电话」，限制睡眠完成鼓励语仅在结束后 12 小时内显示；补齐睡眠时长达标图例、禁用态睡前提醒时间卡片、设置页通知保存判断与局部关闭白名单联动、首页历史胶片日期分析入口、专注与拦截页定时刷新时钟，并同步更新官网上手指南与范围口径。
- 手动和快速启动专注可锁至会话结束。修复定时专注与网址父子规则的锁定校验，全局锁期间仍可新增拦截项。网址时段须选择生效日，应用拦截首页用时按重叠区间去重。

- 时间轴按选中日期和事件类型打开复盘，累计激励单独标注。进行中的周期不再判断总量升降。修正跨日退出、规则归属和年度睡眠规律度均值。
- 分析页报告和详情现随今日、近 7 天或近 30 天切换，并与此前相同天数比较。申请间隔趋势显示每天的中位间隔。

- 验证范围：云端构建和模拟器检查；未进行真机长时锁定、OEM 后台行为或升级测试。

### English

- Added a three-color legend and dual-scale note to the report daily activity chart; fixed Digital Garden playback subtitle and export filename; honored the Digital Garden switch and localized poster labels in the Annual Yearbook; enabled inline segment details in Attention River's accessible list and matched review drill-downs to the selected date range within 30 days.
- Clarified that sleep schedule locks also cover the Allow phone calls toggle and scoped the sleep completion banner to 12 hours after a session ends; added the goal-met legend dot, disabled styling for inactive reminder time, fixed settings notification dirty-check and allowlist visibility parity, aligned historical home film links, added periodic countdown/lock clocks on focus and blocker screens, and updated website onboarding and range copy.
- Manual and quick-start focus locks now cover the full session. Fixed lock checks for scheduled focus and nested URL rules. Global locks allow new entries. URL schedules require an active day, and the app blocker overview counts overlapping usage once.

- Timeline links follow the selected date and event type. All-time rewards are labeled separately. Ongoing periods no longer judge changes in totals. Fixed cross-day exits, rule attribution, and average sleep regularity on the annual map.
- Analytics reports and details now follow Today, Last 7 Days, or Last 30 Days and compare with the preceding period of equal length. Request gap trends show daily medians.

- Verification scope: cloud builds and emulator checks; long-running locks, OEM background behavior and upgrades on physical devices have not been tested.

## [26.1228.1] - 2026-12-28

### 中文

- 睡眠模式自动退出时不再写入起床时间。睡眠估计移至分析页顶部。开启正向激励后，可查看本机累计开启睡眠模式的次数，并在结束时收到鼓励。
- 正向激励按目标和行为分别计数。同一应用或规则获批使用后，下次主动放弃申请从第 1 次开始。动画和读屏会立即显示或读出本次数字。
- 「数字生活可视化 2.0」更名为「数字生活可视化」。修复上下滚动时图表、分段选择器、开关、首页胶片卷和花园滑块容易误触、卡住页面的问题。改善注意力河流缩放到边界时的页面滚动，修复年度地图横向滚动冲突和再次点击无法取消选中的问题。

### English

- Sleep mode no longer records a wake time when it ends automatically. Sleep estimates now appear at the top of Analytics. With positive reinforcement enabled, you can see how many times you’ve started sleep mode on this device and receive encouragement when it ends.
- Positive reinforcement counts are tracked separately for each target and action. After access to an app or rule is granted, the next request you voluntarily give up starts a new streak at one. Animations and screen readers now show or announce the current count immediately.
- Renamed “Digital Life Visualization 2.0” to “Digital Life Visualization”. Fixed accidental selections and pauses during vertical scrolling over charts, segmented controls, switches, the home film reel and garden sliders. Improved page scrolling at the zoom limits of Attention River and fixed horizontal scrolling and tap-to-deselect in the Annual Life Map.

## [26.1227.1] - 2026-12-27

### 中文

**从 3.x 直接升级：**旧版「规则保护」的订阅全屏拦截开关不再生效。旧配置和历史记录保留，但不会自动转换。若要对订阅规则启用临时使用申请，请在「规则保护」中手动配置；临时放行仅影响获批的规则组。

- 重构桌面小组件与系统下拉快捷磁贴：移除旧版「快速启动专注」和「使用申请复盘」小组件（升级后需重新添加新组件），保留并统一「数字花园」圆角与高对比规范；新增「今日节律 · 守护概览」「专注入口 · 实时陪伴」「停顿间隔 · 戒断锚点」「夜间收心 · 睡眠守护」4 个桌面小组件及「快速专注」「睡眠模式」2 个系统下拉快捷磁贴。全部复用统一领域入口与分析口径、原生 Chronometer 省电计时与事件驱动按需刷新，支持深浅色、Material You 动态取色与降低透明度，并严格屏蔽申请理由、完整 URL、选择器与节点文本。

- 使用申请新增意图提醒。默认按申请时长展开横幅，可改为固定间隔、居中确认卡或关闭。普通模式可在切回时提醒，支持直接提前结束。

- 新增「数字生活可视化 2.0」统一视觉体系（入口位于「分析」页）：
  - **一天的注意力河流**：按本地日期呈现睡眠、起床估计、专注、深度专注、申请使用、娱乐/社交/受管使用与睡前片段；支持双指缩放（1×–6×）、拖动、按事件钻取、跨日查看与无障碍列表模式，无可靠记录的时段保持空白。
  - **行为流向图**：采用交互式 Sankey 流向图展示进入娱乐、应用切换、用后去向与连续申请诱因等转换路径，并同步提供文字摘要与结构化明细表以保障无障碍可读性。
  - **年度数字生活地图**：以 GitHub 风格 365/366 天矩阵汇聚全年活动，支持在专注时间、申请频率、主动提前结束、连续使用、睡眠规律、规则临时关闭与已记录娱乐用时 7 个维度之间切换，可点击单日钻取并直达当日注意力河流。
  - **数字花园 2.0**：新增四季粒子与实时昼夜光影切换、不同专注类型生长为对应植物（雪松/翠竹/银杏/静莲/常青）、长期专注累积为多层森林林冠、支持回看过去某一天花园状态与年度花园生长回放，并新增高清手机壁纸导出（1440×3200）、直接设为系统壁纸与 Android 动态壁纸服务；保持休息或中断专注不削弱已有成果的原则。
  - **年度报告（数字生活年鉴）**：100% 在本机生成年度专注收获、最常主动结束使用的应用、最稳定生活时段、规则演进、最长连续专注、季度申请节律变化与全年数字花园，支持由用户主动选择是否导出高清年鉴海报或脱敏 Markdown 摘要。

- 优化无障碍运行时：预编译应用拦截目标、索引网址规则、缓存分钟级调度结果、减少空闲查询与不必要的节点文本读取，限制事件批次并保留混合事件的根节点回退。新增回归、设备回放与 Perfetto 性能分析工具；真机 CPU、帧率及耗电变化尚未量化。
- 修复旧小组件操作可能覆盖或结束新专注会话的问题；锁屏下快捷专注需解锁，配置页校验组件归属，停用使用申请后不再显示其额度，减少数字花园重复刷新。
- 改善可视化数据口径：按实际本地日期和时段统计，避免重叠记录重复计时；未知或无法确认的历史不编造数据。年度 Markdown 默认不含应用名称，动态壁纸关闭后隐藏画作。
- 更新发布验签流程，兼容 Android Build-Tools 37 的证书输出，继续执行唯一签名者、证书指纹、校验和与构建证明验证。

### English

**Upgrading directly from 3.x:** The old full-screen subscription block in Rule Protection no longer applies. Existing settings and history are retained but are not converted. To enable temporary requests for subscription rules, configure them in Rule Protection; a grant applies only to the approved rule group.

- Redesigned home screen widgets and added Quick Settings tiles: removed legacy Focus Quick Start and Usage Guard Review widgets (add replacement widgets after upgrading), aligned Digital Garden with unified rounded-card and high-contrast chrome, and added four widgets (Daily Rhythm Overview, dual-state Focus Companion, Pause Anchor for a bound app or app group, and Sleep Guard) plus Quick Focus and Sleep Mode Quick Settings tiles. All widgets reuse unified domain coordinators and analytics policies, rely on native Chronometer and event-driven refreshes, adapt to light/dark themes, Material You dynamic color, and Reduce Transparency, and never expose request reasons, full URLs, selectors, or node text.

- Usage requests now show the original reason in a timed banner by default. Choose fixed intervals, a confirmation card or Off. Normal mode can also remind you on return. Both styles let you finish early.

- Added **Digital Life Visualization 2.0** as a unified on-device visual suite under Analytics:
  - **Attention River**: local-day stream covering sleep, wake estimates, focus, deep focus, usage requests, entertainment/social/managed usage, and pre-sleep; supports pinch-to-zoom (1×–6×), panning, event drill-down, cross-day browsing, and an accessible list mode while leaving unrecorded intervals blank.
  - **Behavior Flow**: interactive Sankey transition diagram highlighting paths into entertainment, app switching, post-usage outcomes, and consecutive request triggers, paired with plain-language summaries and an accessible transition table.
  - **Annual Digital Life Map**: 365/366-day contribution matrix switchable across 7 metrics (focus time, request frequency, early exits, consecutive use, sleep regularity, rule temporary disables, and recorded entertainment time), with per-day inspection and direct jump to Attention River.
  - **Digital Garden 2.0**: adds seasonal drift particles and live day/night lighting, distinct plant species per focus category (Cedar, Bamboo, Ginkgo, Lotus, Evergreen), cumulative multi-layer forest canopy tiers from long-term focus, past-day time-travel review, annual growth timelapse playback, HD phone wallpaper export (1440×3200), direct wallpaper apply, and an Android Live Wallpaper service — preserving all grown plants across rest days without guilt or decay.
  - **Annual Digital Life Yearbook**: generated 100% on-device with focus harvest, top voluntary early-exit apps, most stable life period, rule evolution, longest continuous focus, quarterly request rhythm shifts, and the full-year digital garden, with optional user-controlled PNG poster or sanitized Markdown export.

- Optimized the accessibility runtime: precompiled app-blocking targets, indexed URL rules, cached minute-level schedule matches, reduced idle queries and unnecessary node-text reads, and bounded event batches while retaining root fallback for mixed events. Added regression tests, device replay and Perfetto tooling; physical-device CPU, frame rate and battery changes have not yet been quantified.
- Prevented stale widget actions from replacing or ending newer focus sessions; Quick Focus requires unlocking on the lock screen, configuration screens validate widget ownership, disabled usage requests no longer contribute a displayed quota, and redundant Garden refreshes are reduced.
- Improved visualization accuracy using actual local dates and intervals, avoiding double-counted overlaps and invented history where evidence is insufficient. Annual Markdown excludes app names by default, and turning off Digital Garden hides live wallpaper artwork.
- Updated release signature verification to support Android Build-Tools 37 certificate output while retaining single-signer, certificate-fingerprint, checksum and build-attestation checks.

## [26.1226.1] - 2026-12-26

### 中文

**从 3.x 直接升级：**旧版「规则保护」的订阅全屏拦截开关不再生效。旧配置和历史记录保留，但不会自动转换。若要对订阅规则启用临时使用申请，请在「规则保护」中手动配置；临时放行仅影响获批的规则组。

- 修复首页时间胶片中由订阅规则触发的拦截与规则申请记录显示为“未知应用”的问题：还原对应被拦截应用图标与名称，并在描述中标明触发拦截的规则名称。
- 正式版本号改用北京时间日期版规则 `YY.MMDD.R`（本版起可从 4.x 同签名覆盖安装）；保留历史版本与 Android 安装序号连续递增，内部构建不占版本序号。
- 统一睡眠、专注、应用、网址与使用申请的决策优先级，增加可选的脱敏决策回放。跳过无有效规则的部分查询，拆分长页面，优化历史滚动与庆祝动画，并加入启动和滚动预编译配置。
- 统一为 GitHub 直装版，移除 Play 专用界面和无障碍守护的渠道限制。继续检查用户授权、运行模式、权限和锁定状态。

### English

**Upgrading directly from 3.x:** The old full-screen subscription block in Rule Protection no longer applies. Existing settings and history are retained but are not converted. To enable temporary requests for subscription rules, configure them in Rule Protection; a grant applies only to the approved rule group.

- Fixed subscription-rule interceptions and rule requests appearing as "Unknown app" in the Home time filmstrip: now resolves the targeted app icon and name and describes which rule triggered the block.
- Adopted Beijing-time CalVer `YY.MMDD.R` for formal releases (installs directly over existing 4.x builds with the same signing key), preserving historical tags and monotonically increasing Android version codes; internal builds do not consume release numbers.
- Unified intervention priority and added opt-in decision replay. Skipped inactive browser queries, split large pages, deferred history and animation work, and added a startup and scrolling Baseline Profile.
- Consolidated distribution into a single GitHub APK. Removed Play-specific UI and the distribution check for Accessibility Guard. Consent, runtime mode, permission and lock checks remain in place.

## [4.2.3] - 2026-12-26

### 中文

**从 3.x 直接升级：**旧版「规则保护」的订阅全屏拦截开关不再生效。旧配置和历史记录保留，但不会自动转换。若要对订阅规则启用临时使用申请，请在「规则保护」中手动配置；临时放行仅影响获批的规则组。

- Debug 版可在空白日预览模拟胶片，未完成首次配置或需要恢复服务时也可查看。演示记录不写入本机历史。

- 首页在保护正常时显示时间胶片，支持最近七天按日浏览、拖动定位、查看相邻记录间隔及跳转今日分析。专注入口移至「知止」，进行中的专注与权限修复仍优先显示。

- 新增可关闭的「数字花园」月度画作、年度画卷和桌面小组件；依据已完成的专注、提前退出、主动放弃申请及进入睡眠模式的本机记录生成，可按日查看并自行导出 PNG。

- 将正向激励悬浮窗与设置预览升级为全屏沉浸式庆祝舞台：采用全屏主题氛围背景（支持 Android 12+ 跨窗口模糊、柔和光束、双层全屏扩散光环与睡眠星海夜空）、多波次全屏礼花与立体翻转卷曲彩带（中心爆发、左右礼炮交叉发射、二次高空礼花与顶部持续彩带飘落，并区分为前景/背景景深层），并同步精细调校多段触觉震动编排以匹配礼炮与彩带节奏；轻触屏幕任意位置即可立即收起。

- 重构「分析」页，围绕四个核心自我复盘问题提供接近 Apple Health / Oura 的阅读与交互体验：
  - **我的注意力何时最易被打断**：新增 24 小时注意力节律图与每日垂直行为时间轴，支持近 7 日逐日切换，串联展示起床/入睡估算、专注块、受管使用块、拦截聚集和主动退出/放弃，并标注当日最易被打断的 2 小时窗口。
  - **反复打开应用的习惯**：自动识别结束使用后 3 分钟内再次申请同一应用及拦截后短时反复尝试，展示高发时段分布、与上期对比、高频应用与最长连续循环。
  - **哪些规则对我有帮助**：每条规则支持点击进入独立的「规则复盘」页（`RuleReviewPage`），呈现被触发次数、主动放弃申请及放弃率、提前结束次数与省下时长、启用前后重新申请间隔变化（仅展示客观观察差异，不将相关性当作因果关系）以及临时关闭/自动重开频次。
  - **每周个人报告**：新增「每周报告」阅读页（`WeeklyReportPage`），支持按周翻阅、七日行为节律图、核心指标周对比与迷你趋势线、关键线索和可筛选的原始记录浏览器；明确不设没有可靠依据的综合自律评分。
- 补齐底层数据采集与本地持久化（Room 数据库无损升级至 v39，新增 `focus_session_log` 专注会话历史表和 `rule_lifecycle_event` 规则启用/临时关闭/自动重开记录表），并兼容旧版本历史数据回溯。
- 修复跨日提前结束统计、夏令时小时桶错位、重复时段和专注规则历史误归属；保留无法归属的总体统计。

- 优化全屏激励动画状态读取，减少不必要的页面重组；减少动效或透明度时避免运行无用动画。修复首页胶片拖动与旧动画交错导致的跳变、详情随实时记录刷新意外关闭或切换；优化弹层滚动和触控目标。
- 数字花园按实际已完成专注聚合，避免重复计时，保留历史总数及跨月记录；优化年度画卷与小组件刷新。旧版专注历史可能仅有估算，不能可靠归属到规则的记录仍计入总体统计。

### English

**Upgrading directly from 3.x:** The old full-screen subscription block in Rule Protection no longer applies. Existing settings and history are retained but are not converted. To enable temporary requests for subscription rules, configure them in Rule Protection; a grant applies only to the approved rule group.

- Debug builds can preview synthetic filmstrip events on empty days, including during setup and recovery. Samples stay out of local history.

- Home now shows a draggable filmstrip with daily records from the last seven days, event gaps and a link to today’s analysis. Start focus from Pause. Active sessions and runtime recovery still take priority.

- Added an optional Digital Garden with monthly artwork, annual scrolls and a home-screen widget. Drawn from local completed focus, early exits, resisted requests and Sleep Mode entries, with daily details and user-initiated PNG export.

- Upgraded the positive reinforcement overlay and Settings preview into a full-screen celebration stage with themed atmospheric backdrops (Android 12+ cross-window blur support, subtle sunburst rays, dual full-screen shockwave halos, and serene full-screen sleep starlight), multi-wave full-screen confetti and 3D-tumbling curling ribbons (hero center burst, twin crossing side cannons, secondary airbursts, and sustained top ribbon rain across background and foreground depth layers), plus phase-locked multi-act haptic choreography; tap anywhere to dismiss immediately.

- Reinvented the Analytics page around four core self-understanding questions with an Apple Health / Oura inspired reading experience:
  - **When is my attention interrupted?**: Added a 24-hour attention rhythm chart and daily chronological behavior timeline with 7-day day-by-day scrubbing, uniting sleep/wake estimates, focus blocks, managed usage sessions, clustered interceptions, voluntary resists/early exits, and the most vulnerable 2-hour window.
  - **Repeated app-reopening habits**: Detects rapid re-requests within 3 minutes of finishing the same app and rapid post-interception retries, showing time-of-day concentration, period-over-period delta, top loop apps, and longest consecutive chains.
  - **Which rules are helping me?**: Every rule now opens its own dedicated Rule Review page (`RuleReviewPage`) with triggers, abandoned requests, early exits & saved time, observed before-vs-after re-request interval comparisons (explicitly factual, never asserting causation), and temporary disable / auto-reenable counts.
  - **Personal Weekly Report**: Added a Weekly Report reader (`WeeklyReportPage`) with week-by-week navigation, a 7-day behavior rhythm chart, week-over-week trend cards with sparklines, context highlights, and a filterable raw event explorer — intentionally omitting any composite self-discipline score.
- Strengthened local behavioral data capture with non-destructive Room DB v39 migration adding `focus_session_log` (manual and scheduled focus session history) and `rule_lifecycle_event` (rule enable, temporary disable, and auto-reenable audit trail), with seamless pre-v39 history fallback.
- Corrected cross-day early-exit counts, daylight-saving hour buckets, duplicate timeline intervals and focus-rule attribution; unattributed history remains in overall analytics.
- Reduced unnecessary full-screen celebration recomposition and avoided needless animation under reduced motion or transparency. Fixed filmstrip drag jumps and detail sheets unexpectedly closing or changing on live event updates; improved sheet scrolling and touch targets.
- Digital Garden aggregates actual completed focus without double counting, preserves historical totals and cross-month records, and improves annual artwork and widget refresh. Older focus history may be estimated; records without reliable rule attribution remain in overall statistics.

## [4.2.2] - 2026-12-26

### 中文

**从 3.x 直接升级：**旧版「规则保护」的订阅全屏拦截开关不再生效。旧配置和历史记录保留，但不会自动转换。若要对订阅规则启用临时使用申请，请在「规则保护」中手动配置；临时放行仅影响获批的规则组。

- 修复进入睡眠模式挂载全屏悬浮窗时因根容器缺少 `ViewTreeLifecycleOwner` 和 `ViewTreeSavedStateRegistryOwner` 导致应用崩溃的问题。
- 适配目标应用 8.0.81 的空控件树场景。动态列表、短视频首页、作者主页、作品、分享播放页和直播观看页支持按页面返回。个人相册额外核对入口事件。仅自动更新未编辑的本地旧预设。
- 全面重构应用触觉震动引擎（`SwipeGapHaptics`）：统一正向激励、Liquid Glass 控件、图表滑动与拦截悬浮窗反馈；支持 Android 16+ 连续强度/锐度包络（`BasicEnvelopeBuilder`）、Android 12+ 按原语自适应降级与真实硬件时长补偿的线性马达组合（消除上升原语后的静默断层）、以及快速滑动频率节流与力度自适应；修复次级按钮误用拒绝震动和提前结束按钮与激励震动冲突的问题，并在设置预览中展示当前设备触觉引擎等级。
- 提前结束允许时段或使用申请、主动放弃申请、进入或完成专注时，可获得动态勋章和触觉反馈；分析页显示累计成就、连续天数和节省时长。专注页可进入睡眠模式设置。真正进入睡眠后仅轻振一次，不叠加庆祝动画，也不影响来电。
- 修复拦截悬浮窗、使用申请、专注模式与睡眠模式等页面中均值时间、最近间隔趋势、剩余锁定时间、跨午夜时段及图表坐标轴在窄屏或大字体下被截断、省略或错位的问题；为多处底部弹窗补齐滚动与输入法安全边距适配。

### English

**Upgrading directly from 3.x:** The old full-screen subscription block in Rule Protection no longer applies. Existing settings and history are retained but are not converted. To enable temporary requests for subscription rules, configure them in Rule Protection; a grant applies only to the approved rule group.

- Fixed a crash when entering Sleep Mode where the full-screen overlay root container lacked `ViewTreeLifecycleOwner` and `ViewTreeSavedStateRegistryOwner`.
- Updated social-feed and short-video presets for empty accessibility trees in version 8.0.81 of the target app. Back navigation covers feed, video home, creator pages, shared videos, and livestream pages. Album pages additionally require a verified feed-entry event. Only unmodified local presets upgrade automatically.
- Overhauled the app-wide haptic engine (`SwipeGapHaptics`) across positive reinforcement, Liquid Glass controls, chart/tab scrubbing, and mounted blocking overlays: adds Android 16+ continuous intensity/sharpness envelopes (`BasicEnvelopeBuilder`), duration-compensated per-primitive LRA compositions on Android 12+, cadence-aware scrub coalescing, fixes secondary tonal buttons misfiring reject haptics and early-exit button/celebration clashes, and displays the active hardware haptic tier in Settings preview.
- Ending an allowed window or usage request early, resisting a request, and entering or completing focus can now trigger a badge and haptics. Analytics shows achievements, streaks and time saved. The Focus page links to Sleep Mode; starting a confirmed sleep session adds a gentle haptic without covering the sleep screen or calls.
- Fixed truncated, ellipsized, and misaligned durations, interval trends, lock countdowns, cross-midnight schedules, and chart axes across blocking overlays, usage requests, focus/sleep views, and analytics on narrow screens or large font scales, and added scroll and IME inset handling to bottom sheets.

## [4.2.1] - 2026-12-25

### 中文

**从 3.x 直接升级：**旧版「规则保护」的订阅全屏拦截开关不再生效。旧配置和历史记录保留，但不会自动转换。若要对订阅规则启用临时使用申请，请在「规则保护」中手动配置；临时放行仅影响获批的规则组。

- 睡眠估计新增「睡眠模式」：支持设定晚间睡前提醒推送与每日自动退出时间，支持通过全屏动态夜空悬浮窗拦截手机操作（进入后不可提前退出，可选仅保留接打电话或全程拦截），支持锁定睡眠开始与结束时间防止修改，并在自动退出后将符合时长条件的时段补入空白日期，保留已有或已清除的记录。

### English

**Upgrading directly from 3.x:** The old full-screen subscription block in Rule Protection no longer applies. Existing settings and history are retained but are not converted. To enable temporary requests for subscription rules, configure them in Rule Protection; a grant applies only to the approved rule group.

- Added Sleep Mode to Sleep Estimates: configure a nightly bedtime reminder notification and daily auto-exit time, block phone interaction with an animated full-screen nocturnal overlay (no early exit, with an optional phone-call-only exception or full lock), lock the sleep schedule to prevent edits until the lock expires, and fill empty days with eligible sessions while preserving existing and cleared dates.

## [4.2.0] - 2026-12-25

### 中文

**从 3.x 直接升级：**旧版「规则保护」的订阅全屏拦截开关不再生效。旧配置和历史记录保留，但不会自动转换。若要对订阅规则启用临时使用申请，请在「规则保护」中手动配置；临时放行仅影响获批的规则组。

- 应用拦截支持为应用组与单独应用的允许/禁止规则设置允许使用时长；允许时段内显示左上角正计时悬浮胶囊（应用组共享累计用时），支持点击提前结束当前允许时段，并在数据分析中对比本期与上期的使用时长，重叠时段不会重复计入。旧规则在重新保存前不设额度。
- 使用申请页的间用比按分钟刷新，间隔不再显示长小数；移除旧版统计口径提示。
- 修复部分小米桌面上 SwipeGap 图标只显示背景色的问题。
- 开发分支推送后由 GitHub Actions 执行质量检查与四种 APK 构建，PR 保留模拟器冒烟测试。
- 睡眠估计新增多时间范围的作息与停用时长图表、作息目标和单日记录编辑。
- 拦截提示新增当日次数，区分应用打开尝试和实际拦截。规则申请页显示该规则组今天在当前应用中的触发次数。
- 修复应用拦截页漏算放行期间打开应用的问题。下次拦截从最近一次尝试打开算起，放行不增加拦截次数。
- 修复从动态列表打开分享视频后可能反复返回、仍停留在播放页的问题。加载本地订阅时更新未编辑的旧版预设，保留自定义规则。
- 支付宝新增两项可独立开启的预设，分别用于退出盘友圈帖子，以及在选中盘友圈时切到理财好品。

### English

**Upgrading directly from 3.x:** The old full-screen subscription block in Rule Protection no longer applies. Existing settings and history are retained but are not converted. To enable temporary requests for subscription rules, configure them in Rule Protection; a grant applies only to the approved rule group.

- App Blocker now requires an allowed-use duration for both allow and block schedules on app groups and single apps, shows a top-left ascending usage pill during allowed windows (shared across group members) with tap-to-end-window-early support, and compares usage across periods in Analytics without counting overlapping intervals twice. Existing rules stay uncapped until saved again.
- The usage-request ratio now refreshes once a minute, with compact interval labels and no legacy statistics notice.
- Fixed an issue where Xiaomi Home could show only the background of the SwipeGap icon.
- Run quality checks and all four APK builds on development branch pushes, keeping emulator smoke tests on PRs.
- Added sleep schedule and phone inactivity charts across multiple date ranges, schedule goals and daily record editing.
- Added daily counts to blockers and rule requests, separating opening attempts from displayed blocks.
- Fixed the app blocker interval to include the latest opening during allowed hours without counting it as a block.
- Fixed repeated Back actions that could leave a shared video open after opening it from a social feed. The local subscription updates unedited copies of the preset and preserves custom rules.
- Added separate Alipay presets to exit Panyouquan posts and switch to 理财好品 when Panyouquan is selected.

## [4.1.0] - 2026-12-21

### 中文

- 首页以「今日简报」为主，保留正在专注时的状态和权限异常时的修复入口。
- 重做「知止」的订阅中心与统一详情，集中查看和管理订阅、应用与规则。
- 重做使用申请配置页，支持按星期和时间设置允许申请的时段；已有配置升级后默认沿用原行为，打开时段限制需主动设置。
- 无障碍权限守护新增独立配置锁定：支持选择今日内、一周、一个月或自定义天/小时，也可指定未来的日期与时间作为准确截止时间，支持延长锁定；锁定期间无法关闭无障碍权限守护或切换出无障碍工作模式，到期后自动解除。

### English

- The home screen leads with Today’s Brief while keeping active focus status and permission recovery easy to find.
- Redesigned the subscription hub and unified detail view in Pause, bringing subscription, app, and rule controls together.
- Redesigned Usage Guard settings and added allowed request hours by weekday and time. Existing settings keep their behavior on upgrade; configure a schedule to opt in.
- Added a standalone duration lock for Accessibility Guard with presets (rest of today, 1 week, 1 month) and custom day/hour durations, or choose the exact future local date and time. Existing locks can be extended; while active, Accessibility Guard cannot be turned off and operating mode cannot be switched away from Accessibility mode until the deadline passes.

## [4.0.0] - 2026-12-20

### 中文

**升级须知：**旧版「规则保护」里的订阅全屏拦截开关升级后不再生效。旧配置和历史记录保留，不会自动转换。要对订阅规则启用临时使用申请，请在「规则保护」中重新配置；临时放行仅影响获批的规则组。

- 使用申请新增每日申请次数上限、每日申请总时长上限及配置锁定（支持今日内、一周、一个月与自定义锁定时长，全局与单应用锁定并联动无障碍守护）；订阅「规则保护」中的批量/单规则全屏拦截改为规则使用申请，触发规则后可发起临时申请并在批准时长内暂停拦截，与使用申请模块复用悬浮窗及统一复盘/分析统计口径，保留旧配置与历史数据。
- 新增可选的「朋友圈-打开即退出」预设。识别到动态列表或好友的个人相册时返回上一页，不隐藏入口。
- 页面分析工具支持多入口分组、无资源 ID 的布局分析、脱敏样本回放和规则草稿生成，可用项目选择器验证误拦与漏拦。
- 重构分析页与数字自律复盘：将订阅与内置规则自动执行纳入统计、时段分布与按规则组拆分的横向排行，仅存在自动执行记录时不再显示空态；默认自动选中当前范围有数据的榜单与趋势维度。
- 分析页收束为守护大盘、高频排行、时段分布与节律变化四块主卡片；重做「与上期平均值对比」为全宽对比行与变化徽章，将统计口径与隐私说明收纳至弹窗，复盘页置顶明细记录并增加取消与自动执行快捷入口。

### English

**Upgrade note:** The old full-screen subscription block switch in Rule Protection no longer takes effect. Existing settings and history are kept but are not automatically converted. To enable temporary requests for subscription rules, configure them again in Rule Protection. Temporary grants apply only to the approved rule group.

- Added daily request count and total duration caps plus configuration locks (rest of today, 1 week, 1 month, and custom global/per-app locks integrated with Accessibility Guard) to Usage Guard, and replaced subscription full-screen intercept configuration in Rule Protection with temporary rule usage requests reusing the Usage Guard overlay and unified review/analytics metrics while preserving legacy data.
- Added an optional preset that goes back when you open the social feed or a contact’s photo album. The entry points remain available.
- Added multi-route page comparisons, ID-less layout analysis, sanitized replay and rule drafts checked with the project selector engine.
- Redesigned Analytics and Self-Discipline Review: included subscription and built-in rule automatic actions in totals, period bars, and per-rule-group horizontal rankings, fixed empty-state handling when only automatic actions exist, and auto-selected populated ranking tabs and trend metrics.
- Streamlined Analytics into four core cards (Guarded overview, Top activity, Activity by period, and Rhythm & comparison), replaced dense comparison tiles with full-width rows and delta badges, moved metric definitions into an info dialog, and prioritized recent records with cancellation and auto-action shortcuts in Review.

## [3.6.0] - 2026-12-20

### 中文

- 首页优先显示运行问题和当前专注。今日简报直达今日分析，触发记录移至运行详情，常驻通知移至设置；系统未允许通知时，可直达 Android 通知设置。
- 分析页区分加载失败和空记录，支持重试。分列成功申请、取消和拦截展示，修正授权时长名称、排名、高峰和缺样本趋势。可从时段或排名查看筛选后的复盘记录。
- 授权到期后，即使系统延迟执行结束操作，也不会多计授权时长。
- 底栏顺序调整为「首页、知止、分析、设置」，原有快捷方式保持可用。

### English

- Home prioritizes runtime issues and active focus. The daily summary opens today’s analytics. Find trigger history in runtime details and the persistent notification in Settings. If Android blocks these notifications, open its notification settings directly.
- Analytics separates failed queries from empty results and supports retry. Requests, cancellations and displayed blocks have separate counts. Updated grant duration labels, rankings, peaks and trend gaps. Open matching records from a period or ranking.
- Delayed expiry callbacks no longer inflate total grant duration.
- Reordered the bottom tabs to Home, Pause, Analytics, and Settings. Existing shortcuts still work.

## [3.5.0] - 2026-12-19

### 中文

- 底栏「知止」统一拦截、使用申请、专注与订阅。原订阅和快捷方式继续可用；本地订阅只显示一次，原有锁定与暂停操作保留。
- 对受保护的订阅，关闭或删除前重新核验锁定状态；已经停用的订阅仍可重新开启。
- 新增支付宝指数+、黄金、股票、基金四项可单独启用的本地订阅预设，进入对应频道首页时自动返回。另可单独开启股票与指数行情详情自动返回，保留搜索和结果列表。
- 新增拼多多「多多视频-打开即退出」预设，识别视频页后点击页内返回按钮。
- 应用界面、拦截浮层、权限提示、通知、小组件和使用文档提供中文与英文；从系统选择语言，非中文环境默认英文。
- 新增中英文资源一致性检查与双语启动验证。
- 新增可选的「淘宝视频-打开即退出」预设，从底栏进入视频页后自动切回淘宝首页。
- 新增可选的「京东逛-打开即退出」预设，从底栏进入「逛」后自动返回。
- 修复持续停留在前台时应用、应用组、定时专注和网址规则可能错过时段切换的问题。非生效的网址规则不再遮挡后续匹配。使用申请和专注倒计时在亮屏或系统时间调整后重新核对到期时间。
- 新增本地 ADB 页面分析工具，可对比普通页和目标页，列出候选选择器。可在 Codex 中用 `$analyze-app-page` 调用。

### English

- The Pause tab brings blocking, usage requests, focus, and subscriptions together. Existing subscriptions and shortcuts still work, the local subscription is listed once, and lock and pause controls remain available.
- Recheck active protections before disabling or deleting a subscription. Previously disabled subscriptions can still be turned back on.
- Added independent Alipay presets that go back automatically when opening the Index+, Gold, Stocks or Funds landing page. A separate preset exits stock and index quote details while keeping search results accessible.
- Added an optional Pinduoduo preset that exits Duoduo Video using its in-page back button.
- Localize the app, overlays, permission guidance, notifications, widgets, and user documentation. Follow Android language settings and default to English for other languages.
- Require translation parity checks and bilingual Android startup smoke tests.
- Added an optional Exit Taobao Video preset that switches from the Video tab back to Taobao Home.
- Added an optional preset to leave the JD.com Discover tab automatically.
- Recheck app, group, focus and URL schedules without requiring an app switch. Skip inactive URL matches and recheck usage and focus deadlines after wake or clock changes.
- Added a local ADB tool to compare Android pages and suggest candidate selectors. In Codex, invoke it with `$analyze-app-page`.

## [3.4.0] - 2026-12-19

### 中文

- 重做应用与规则拦截、使用申请、超时、专注和无障碍守护浮层。统一液态玻璃面板，完善安全区域、大字体布局、图表切换及辅助操作。
- 减少倒计时动画的重复布局、光晕与图表的重复绘制准备工作，以及申请表的重复数据库订阅。查看图表或规则详情时暂停自动退出。
- 离开应用后授权到期，重新进入直接申请；在前台用完时间仍显示超时提醒。使用控制显示完整申请理由并保留倒计时浮窗位置。
- 应用拦截时先尝试回桌面，失败可重试或手动返回；专注拦截也可直接回桌面。拦截、申请和超时页使用不透明背景。
- 自动重开提供明确的 15 秒选项，修改后按新间隔计时。无障碍守护在最后阶段仅亮屏解锁时按分钟复查；部分设备后台限制仍可能造成延迟。
- 更新说明同时提供中英文；支持语言选择的应用按界面语言显示。

### English

- Redesign the app and rule blocker, usage request, timeout, focus, and accessibility guard overlays with a consistent Liquid Glass panel style, better insets and large-text layouts, chart range controls, and accessibility actions.
- Avoid repeated countdown layouts, unnecessary glow and chart drawing setup, and repeated database subscriptions in the request form. Pause automatic exit while users inspect charts or rule details.
- Ask for a fresh request if a grant expires while the user is away. Foreground expiry still shows the timeout notice. Usage controls show the full request reason and retain the floating countdown position.
- Try Home before showing the app blocker, with retry or manual Home if rejected. Focus blocking also offers Home. Blocking, request, and timeout screens use opaque backgrounds.
- Make the 15-second auto-reenable interval explicit and reschedule after changes. The final accessibility guard stage rechecks each minute only while awake and unlocked; device background restrictions may delay rechecks.
- Provide release notes in both Chinese and English; clients with locale support show the language that matches the app.

## [3.3.0] - 2026-12-19

### Added

- Add on-device sleep estimates under Analytics, with a recent trend and manual
  corrections. Ignore alarm-only screen wakes and briefly checking the phone at
  night; leave days empty when there is not enough evidence.

### Changed

- Keep Home, Analytics, Subscriptions, and Settings in the bottom navigation.
  Move the Applications list and the Digital Self-Discipline entry to the top
  of Settings, and omit lock-status text from shortcuts while retaining
  the underlying protection.

### Fixed

- Avoid recomposing the main screen on every scroll update just to animate the
  title. Calculate analytics summaries in the background and reuse glass drawing
  layers without reducing blur, refraction, or animation fidelity.

## [3.2.0] - 2026-12-18

### Added

- Add an optional X rule that returns from the immersive video feed while
  leaving inline timeline videos alone.
- Add a "降低透明度" (Reduce Transparency) appearance setting in Settings so
  floating bars, sheets, dialogs, and overlays switch to high-contrast opaque
  surfaces on demand.

### Changed

- Adopt the Liquid Glass design language across primary tabs, secondary pages,
  shared controls (dialogs, bottom sheets, menus, switches, segmented controls,
  chips, text fields, and grouped top-bar pills), and system overlays with
  tiered Android 12+/13+ backdrop blur, adaptive accessibility fallbacks, and
  cross-window blur behind where supported by the system while preserving
  `FLAG_SECURE` and existing runtime invariants.

### Fixed

- Make live glass blur follow scrolling content with less rendering work.
  Reuse blur layers and effects, keep edge fades softer, and concentrate
  color refraction near the glass rim.
- Make the floating tab bar and segmented selectors follow the finger without
  repeatedly loading intermediate pages; settle on the chosen destination
  when released.

## [3.1.0] - 2026-12-14

### Added

- Add an optional WeChat preset that closes the Zhihu mini program after a
  verified launch from search or recent mini programs. For missed launches,
  recheck the home screen and verify both name and publisher in WeChat’s menu.
- Add a dedicated "分析" bottom navigation tab displaying Today, 7-day, and
  30-day rhythm analytics: intercept/request bar charts, period-over-period
  trend lines (usage ratio, unused gap, and intercept interval), and breakdown
  donuts for intercept sources, top apps, and request tags.
- Record mounted focus-mode interceptions (`KIND_FOCUS_INTERCEPT`) and resisted
  usage-request cancellations (`KIND_USAGE_GUARD_CANCELLED`) without writing
  synthetic `UsageGuardRecord` rows or resetting usage-gap anchors.

### Changed

- Redesign the Home tab to surface core protection controls (service status,
  persistent notification, usage guard, focus mode, app blocker, URL blocker,
  lock/guard, and logs) alongside a Today data overview linking directly to the
  Analytics tab.
- Resolve human-readable app names for app-blocker interceptions and merge
  historical package-name labels across Home and Analytics breakdowns.
- Use original SwipeGap artwork on launch, on the Android launcher and in the
  app. Route built-in help to SwipeGap documentation and keep old internal
  shortcut formats readable without generating new ones.
- Share and save snapshots and diagnostics as local files instead of uploading
  them to an upstream short-link service. The HTTP service home page is now a
  connection guide; its existing API remains available to compatible clients.

### Fixed

- Preserve selected app rules and their scope links across subscriptions and
  key collisions. Fill missing keys without displacing explicit ones, and
  reject ambiguous batches instead of silently dropping groups.
- Distinguish “follow subscription” from “off” in the category switch for
  screen readers. Keep the same tap cycle and padding.
- Handle unnamed Android profiles and a disconnected Shizuku task listener
  during cleanup. See the [selective upstream review](UPSTREAM.md#selective-backports).
- Correct rejected accessibility gesture results and remove unnecessary waits
  after leaving Android Recents.
- Keep Android rotation settings on automation disconnect and preserve local
  platform-app selection. Avoid labeling a snapshot with another app's activity
  and omit known-empty folders from the diagnostic archive.
- Correct activity prefix matching for global rules without overriding their
  excluded pages.

### Known limitations

- The Zhihu preset was tested on WeChat 8.0.80 with the accessibility service.
  Other WeChat versions, Automation mode, and launches from chat cards or QR
  codes were not tested. The verification menu may briefly appear.

## [3.0.0] - 2026-12-13

### Changed

- Rename the Android app and project to SwipeGap. The application ID and
  Kotlin namespace are now `io.github.wskeei.swipegap`.
- Publish the SwipeGap APK and its updater manifest under separate names so
  the old and new application IDs do not share an update channel.

### Added

- Add an opt-in WeChat Channels preset to the WeChat app configuration page.
  The local subscription keeps the rule and its existing enable/disable settings.

### Fixed

- Recheck app blocking on a confirmed return to the same app, even within
  two seconds of the previous interception.
- Keep the app blocker visible if Android rejects the Home action. Retry
  without recording another interception, or return to the launcher manually.
- Restore installation history CSV export using the configured file provider.
  Quote CSV fields and guard against spreadsheet formula prefixes.
- Count each installed app once per local calendar day across the 90-day
  heatmap, including daylight saving transitions and same-day reinstalls.
- Restore the default focus message “专注当下” and omit session data from focus diagnostics.

### Security

- Upgrade Kotlin to `2.4.21` (with KSP `2.3.14`) and raise Gradle security
  dependency floors for Netty 4.1 (`4.1.137.Final`), Bouncy Castle (`1.85`),
  Apache FreeMarker (`2.3.35`), Square Wire 6 (`6.4.5`), and Guava
  (`33.7.2-jre` / `33.7.2-android`) to remediate open Dependabot alerts.

### Maintenance

- Fix links to the renamed Kotlin package, check maintained Markdown links
  offline in CI, and document the checks available without the Android SDK.
- Remove obsolete DAO queries, the unused focus selection state and redundant
  build dependencies. Keep legacy tables and all existing migration paths.
- Share selector traversal, date tracking and lock input logic. Use Gradle
  configuration caching in the local fast verification mode.
- Index app group membership and direct rules when the configuration changes.
- Enable Gradle build caching and generate all seven dependency reports in one run.
- Remove the unused WeChat contact picker, collection overlay, fetcher and DAO.
  Existing databases retain their contact table and legacy focus columns.
- Share weekly schedule evaluation across focus and blocking rules, and reuse
  the time templates and lock dialog for app and URL blocking.

- Streamline repository modules and CI/Nightly workflows by removing unused
  `baselineprofile`, `quality-lint`, Kover, screenshot-regression, and managed
  device gates while keeping unit tests, Android Lint, dependency security
  floors, four-variant builds, and API 35 minified release APK cold-start smoke
  checks.

### Known limitations

- Automated emulator checks do not establish physical-device behavior. Rapid
  re-entry has not been verified on physical devices.

## [2.3.0] - 2026-08-28

### Fixed

- Add an explicit ten-second screenshot mode that temporarily hides the active
  usage countdown without exposing the countdown or submitted reason.
- Restore the v2.1.0 development baseline and discard the incompatible later
  development route.

### Maintenance

- Restore v2.1.0-compatible coverage, screenshot, managed-device, release-smoke,
  and startup-performance quality gates without reintroducing later product
  modules or database changes.
- Restore v2.1.0-specific static policy tools for sensitive output, lifecycle,
  UI boundaries, behavioral tests, and localization, with legacy debt kept as
  an explicit baseline and new violations rejected.
- Enforce the restored hardcoded-text Lint detector with an explicit baseline
  for legacy v2.1.0 findings.

## [2.1.0] - 2026-08-09

This is the first stable GKD-SDP release. It promotes the tested
`2.0.0-beta.6` product state without changing Android runtime behavior, Room
schema, permissions, dependencies, signing identity, or application ID.

### Changed

- Adopt stable Semantic Versioning: incompatible changes increment MAJOR,
  compatible features increment MINOR, and compatible fixes or maintenance
  increment PATCH; routine test builds use Nightly instead of public betas.
- Make the versioned stable Release the only GitHub Latest target and retire the
  deprecated rolling Release and tag whose literal name was `latest`.

### Fixed

- Reject prerelease version names/tags, reused Android version codes, and
  backwards SemVer cores in release tooling, with the contracts enforced by CI.

### Known limitations

- Physical-device/OEM validation is left for the user after downloading this
  public stable Release and is not claimed by automated release evidence.

## [2.0.0-beta.6] - 2026-08-09

### Fixed

- Keep the active usage-request input visible above the software keyboard and
  preserve scrolling across tag, reason, and custom-duration editors.

### Security

- Preserve `FLAG_SECURE` while making the request overlay resize for the IME.

## [2.0.0-beta.5] - 2026-08-05

### Added

- Add a unified digital self-discipline review with overview, single-metric trends,
  distributions, coverage counts, and recent details for request and interception data.

### Changed

- Keep the “其他” usage tag last, move elapsed-use history to the top of the request form,
  and place ratio feedback beside the requested duration with a common-unit formula.
- Render low-volume interval samples point-for-point and aggregate only after the 24/28/30
  valid-sample limits; distinguish total records, valid samples, excluded rows, and chart points.

### Fixed

- Prevent missing-gap rows from disappearing from insight totals and prevent stable targets
  from splitting into duplicate ranking bars when their display label changes.

### Security

- Add no persistent fields and keep request reasons, URLs, selectors, and node text out of the
  new review projection, chart semantics, logs, and release notes.

### Known limitations

- Legacy rows and rows without a confirmed actual-use end remain unavailable for trusted gap
  and ratio calculations; no historical value is backfilled.

## [2.0.0-beta.4] - 2026-08-05

This prerelease makes interception attribution and usage rhythm easier to
understand while keeping the existing request, blocking, cooldown, and exit
behavior unchanged.

### Added

- Show the exact selector rule and safe app/URL blocker source on mounted interception overlays.
- Record mounted selector interceptions in Home trigger history with a separate outcome.
- Add rolling 24-hour, 7-day, and 30-day interval charts and the local “间用比” metric
  (request gap divided by requested duration), including current-value feedback in the form.
- Show the current interval, average, median, and sample count with readable chart summaries
  across request, app-blocker, selector-intercept, URL-intercept, and review surfaces.

### Changed

- Define usage-request gaps from the last observed end of use instead of the previous request time.
- Keep interval samples and exact-rule attribution bounded and local, with a non-destructive
  Room 32→33 migration and minimal projections for large datasets.

### Fixed

- Distinguish mounted interceptions from executed actions without calling the selector trigger,
  and preserve independent failure handling for ActionLog and interval persistence.
- Treat missing actual end times, clock rollback, future-dated rows, failed mounts, and malformed
  attribution as unavailable rather than inventing a duration or rule source.

### Security

- Store only bounded safe rule-name snapshots; exclude selectors, node text, actual URLs, patterns, and duplicate request reasons.
- Prune exact-rule latest-state keys after 90 days and cap them at 10,000 rows; action history remains capped at 500 rows.

### Known limitations

- Records from before this version do not have reliable actual-use end timestamps and are not
  backfilled into the new gap definition.
- Exact selector-rule interval samples start accumulating with this version because the new
  stable keys cannot safely merge legacy selector intervals.
- Force-stop, process termination, or runtime interruption can leave the actual end unknown;
  the UI shows unavailable instead of guessing.
- Physical-device/OEM validation is deferred until the maintainer downloads this public prerelease.

## [2.0.0-beta.3] - 2026-08-04

This prerelease adds local interval feedback and review tools for the digital
self-discipline flows while keeping the existing request, blocking, cooldown,
and exit behavior unchanged.

### Added

- Show a live interval card in usage-request, app-blocker, selector-intercept,
  and URL-intercept overlays with up to five completed intervals, a growing
  current interval, average, median, and sample count.
- Expand “数字自律复盘” with today/7-day/30-day ranges, request/intercept
  filters, daily median charts, recent details, target rankings, and previous
  period comparison when enough samples exist.
- Add a concise home summary for today’s usage requests and intercepts.
- Store bounded local intercept history (90 days, at most 10,000 rows) and
  migrate Room schema 31 to 32 without copying sensitive request content.

### Changed

- Use stable per-app, per-selector-target, and per-URL-rule keys so intervals
  never cross unrelated applications or rules.
- Keep chart values available as readable text and keep all interval statistics
  local to the device.

### Fixed

- Preserve the existing elapsed-time anchor and successful-mount boundaries;
  failed or duplicate overlay starts do not create interval events.
- Isolate interval storage, chart, and review failures from the original
  request submission and blocking/exit paths.

### Security

- Interval history excludes application reasons, intercept messages, actual
  URLs, URL patterns, page text, screenshots, device identifiers, and telemetry.

## [2.0.0-beta.2] - 2026-08-03

This prerelease contains the runtime repair for digital self-discipline usage
requests.

### Fixed

- Reconcile the current foreground app after controlled-app configuration is
  persisted, so adding an app to normal or strict mode immediately evaluates
  its usage request even when the app was already in the foreground.
- Re-evaluate usage-request policy changes after saving the related settings,
  preventing stale runtime decisions from suppressing the request form.

## [2.0.0-beta.1] - 2026-08-02

This is the first independently versioned GKD-SDP prerelease. It is based on
upstream GKD `v1.12.1`; the changes below describe the fork work included
since that base rather than repeating upstream release notes.

### Added

- Digital self-discipline features: focus mode, app and URL blocking, usage
  requests, automatic re-enable protection, and accessibility guarding.
- Elapsed-time awareness in usage-request forms and self-control intercept
  overlays, including the previous request/open interval.
- A reason overlay beside the usage countdown, protected from screenshots.
- Independent version metadata, release validation, and GitHub Actions release
  infrastructure for this fork.

### Changed

- Runtime ownership and handoff paths now keep self-discipline engines safe in
  both accessibility and automation/Shizuku modes.
- The accessibility service home status cannot be used to turn an active
  service off; disabling remains an explicit Android Settings action.

### Fixed

- Reconciled stale runtime events, foreground transitions, blocker decisions,
  and overlay launch failures across self-control modes.
- Stabilized coordinator and Room-related tests around deterministic runtime
  state transitions.

### Security

- Added accessibility-guard notifications and full-screen recovery behavior
  when the required service permission is disabled.
- Added screenshot protection for the usage reason overlay.

[Unreleased]: https://github.com/wskeei/SwipeGap/compare/v26.1226.1...HEAD
[26.1226.1]: https://github.com/wskeei/SwipeGap/compare/v4.2.3...v26.1226.1
[4.2.3]: https://github.com/wskeei/SwipeGap/compare/v4.2.2...v4.2.3
[4.2.2]: https://github.com/wskeei/SwipeGap/compare/v4.2.1...v4.2.2
[4.2.1]: https://github.com/wskeei/SwipeGap/compare/v4.2.0...v4.2.1
[4.2.0]: https://github.com/wskeei/SwipeGap/compare/v4.1.0...v4.2.0
[4.1.0]: https://github.com/wskeei/SwipeGap/compare/v4.0.0...v4.1.0
[4.0.0]: https://github.com/wskeei/SwipeGap/compare/v3.6.0...v4.0.0
[3.6.0]: https://github.com/wskeei/SwipeGap/compare/v3.5.0...v3.6.0
[3.0.0]: https://github.com/wskeei/SwipeGap/compare/v2.3.0...v3.0.0
[2.3.0]: https://github.com/wskeei/SwipeGap/compare/v2.1.0...v2.3.0
[2.1.0]: https://github.com/wskeei/SwipeGap/compare/v2.0.0-beta.6...v2.1.0
[2.0.0-beta.6]: https://github.com/wskeei/SwipeGap/compare/v2.0.0-beta.5...v2.0.0-beta.6
[2.0.0-beta.5]: https://github.com/wskeei/SwipeGap/compare/v2.0.0-beta.4...v2.0.0-beta.5
[2.0.0-beta.4]: https://github.com/wskeei/SwipeGap/releases/tag/v2.0.0-beta.4
[2.0.0-beta.3]: https://github.com/wskeei/SwipeGap/releases/tag/v2.0.0-beta.3
[2.0.0-beta.2]: https://github.com/wskeei/SwipeGap/releases/tag/v2.0.0-beta.2
[2.0.0-beta.1]: https://github.com/wskeei/SwipeGap/releases/tag/v2.0.0-beta.1
