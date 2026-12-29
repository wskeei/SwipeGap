<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/hero-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/assets/hero-light.svg">
  <img alt="SwipeGap — Keep the apps. Break the scroll." src="docs/assets/hero-dark.svg" width="100%">
</picture>

<br/>
<br/>

[![Latest release](https://img.shields.io/github/v/release/wskeei/SwipeGap?display_name=tag&style=flat-square&label=Release&labelColor=13191e&color=14a883)](https://github.com/wskeei/SwipeGap/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/wskeei/SwipeGap/ci.yml?branch=main&style=flat-square&label=CI&labelColor=13191e)](https://github.com/wskeei/SwipeGap/actions/workflows/ci.yml)
[![Nightly](https://img.shields.io/github/actions/workflow/status/wskeei/SwipeGap/nightly.yml?branch=main&style=flat-square&label=Nightly&labelColor=13191e)](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml)
[![Android API](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-14a883?style=flat-square&labelColor=13191e)](README_DEV.md)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-2d6a5c?style=flat-square&labelColor=13191e)](LICENSE)

<p>
  <strong>中文</strong> ·
  <a href="README.en.md">English</a> ·
  <a href="https://wskeei.github.io/SwipeGap/">官方网站</a> ·
  <a href="https://github.com/wskeei/SwipeGap/releases/latest">下载正式版 APK</a> ·
  <a href="docs/guide.md">使用指南</a> ·
  <a href="PRIVACY.md">隐私说明</a> ·
  <a href="https://github.com/wskeei/SwipeGap/issues">反馈问题</a>
</p>

<p>
  <strong>SwipeGap</strong> 是一个开源 Android 专注工具：保留你需要的应用，在下意识点开、继续刷之前，给自己留一点停顿。<br/>
  <em>Keep the apps. Break the scroll.</em>
</p>

</div>

---

## 工作方式与设计理念

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/loop-zh-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/assets/loop-zh-light.svg">
  <img alt="SwipeGap 核心停顿闭环：触发分心入口、插入有意识停顿、明确边界与守护、纯本机节律复盘" src="docs/assets/loop-zh-dark.svg" width="100%">
</picture>

<br/>

| 原则 | 说明 |
| :--- | :--- |
| **限制入口，而非强迫卸载** | 限制分心入口，不替你决定删掉哪个应用。用应用、应用组或网页规则，按需要管理访问范围。 |
| **让每次打开有始有终** | 可以设置专注时段，也可以为受控应用选一个使用时长，把“顺手点开”变成一次有意识的选择。 |
| **复盘节律，而不是打分** | 在设备上查看使用申请与拦截的节律，了解哪些时间和场景最容易打断专注，再调整规则。 |

---

## 应用导航一览

底栏从左到右依次为 **「首页」**、**「知止」**、**「分析」**、**「设置」**：

| 分区 | 核心职责 |
| :--- | :--- |
| **首页** | 优先显示当前运行条件和需要处理的问题；可从「运行详情」检查服务、切换工作模式或排查触发记录。保护正常且不在专注中时，以**时间胶片**展示最近 7 个本地自然日的起床与入睡、专注、申请、分组允许时段使用、取消、拦截与提前结束记录（左右拖动浏览、点中央图标看详情、点日期切天，胶片压缩较长间隔并以记录时间为准）。点「进入今日分析」或「今日简报」直达今日分析。 |
| **知止** | 集中管理使用申请、专注模式、睡眠守护、应用/URL 拦截规则、订阅与软件安装监测；专注会话也从这里开启。 |
| **分析** | 按日、周、月、年复盘。日视图可点选或滑动查看各小时的专注、受管使用、拦截与克制明细。睡眠光带只画当天，标签显示以当天为起床日的整晚估算。 |
| **设置** | 管理常驻通知、工作模式、应用列表中的各 App「打开即退出」本地预设以及基础配置。 |

---

## 核心功能

### 能力矩阵

| 模块 | 一句话概览 | 关键特性 |
| :--- | :--- | :--- |
| **使用申请** | 打开受控应用前先确认意图与时长 | 选中应用或全局 · 严格 / 普通模式 · 标签、理由与定时 · 未使用间隔与间用比 · 桌面小组件 |
| **专注模式** | 用专注时段与白名单隔绝临时分心 | 手动或规则化时段 · 非白名单全屏阻断 · 锁定窗口防中途关闭 |
| **应用与 URL 拦截** | 按时段与组额度管理应用和浏览器地址 | 放行时段共享前台额度 · 先回桌面再提示 · 浏览器地址栏检测与跳转 |
| **页面级退出预设** | 保留主应用，只屏蔽沉浸式信息流 | 支持 X 视频、支付宝多频道与盘友圈、拼多多多多视频、淘宝视频、京东逛 |
| **数字自律复盘** | 纯本机观察触发与停顿节律，不打分 | 申请 / 拦截分流 · 间用比与间隔趋势 · 时段与榜单钻取 · 不存敏感明文 |
| **睡眠估计与模式** | 本地作息估计与睡前全屏约束 | 近 7/14/30/90 天趋势 · 安全锁屏辅助判定 · 睡前提醒与无提前退出悬浮窗 |
| **软件安装监测** | 追踪近 90 天应用安装与卸载节奏 | 本地 90 天热力图 · 同日重装明细 · 可控 CSV 导出 |
| **自动重开与守护** | 防止冲动关闭保护或停用无障碍 | 15 秒巡检或 1–240 分钟恢复 · 72 小时改间隔冷却 · gkd 版分阶段无障碍守护 |

### 详细规则与说明

<details>
<summary><strong>使用申请（流程、普通/严格模式与间用比统计）</strong></summary>

对受控应用启用“申请后使用”的流程：

- 支持仅选中应用或全局生效，支持严格模式和普通模式。
- 申请时需要选择标签、填写理由、选择时长。
- 在「使用申请 → 申请策略 → 意图提醒」中可选择智能节点（默认）、每 3 / 5 / 10 / 15 分钟或关闭。智能节点对 3 分钟以内的申请不定时提醒。普通模式离开至少 30 秒再切回默认会提醒，同一授权距上次提醒不足 60 秒时跳过切回提醒。最后 45 秒不再展开。
- 提醒显示本次标签、理由和剩余时间。横幅默认 8 秒收起，按住可暂停，点按可查看全文。也可选择需要手动确认的居中卡片。选择「已办完，提前结束」会结束授权并尝试返回桌面。关闭提醒后仍可点按倒计时胶囊。
- 普通模式下，提前离开后在有效期内可继续使用；离开期间到期，再次打开直接申请；持续使用至到期才显示超时提示。
- 标签按预设和创建时间稳定排序，“其他”始终固定在列表末尾；距离上次结束使用的秒级信息和历史节律图表位于申请表单顶部，间用比反馈紧邻申请时长。
- 记录每次申请的应用、标签、理由、时长、结束状态；桌面小组件显示今日申请摘要，分析页可切换今日、近 7 天和近 30 天。
- 申请页显示“未使用间隔”：从上次实际结束使用到当前申请的本地统计；拦截页显示对应规则/目标的触发间隔。
- 申请页提供“间用比”反馈：`未使用间隔 ÷ 本次申请时长`，并同时显示近 24 小时、近 7 天、近 30 天平均值。
- 间隔图默认显示近 24 小时，可切换近 7 天或近 30 天；旧记录缺少可信结束时间时保持未知，不回填为 0。
- 公式会把间隔和申请时长自动换成同一秒、分钟或小时单位；有效样本不超过窗口上限时逐条显示，超过上限才聚合，并同时说明总记录、有效样本和图形点数量。

</details>

<details>
<summary><strong>专注模式、应用拦截与 URL 拦截</strong></summary>

**专注模式**

- 支持手动或规则化的专注时段。
- 非白名单应用会被拦截覆盖层阻断。
- 手动和快速启动专注勾选锁定后，整个会话内无法提前结束。锁定中的定时规则不可编辑。

**应用拦截**

- 每个放行时段单独累计前台用时，同组应用共享额度。旧规则升级后不设额度，重新保存时默认 60 分钟。熄屏和运行服务断开会暂停累计。
- 按时间段拦截应用。命中时先请求回到桌面，再显示拦截提示。系统拒绝时可在提示页重试。
- 拦截页显示今天尝试打开该应用和被拦截的次数。一直停留到放行结束只新增一次拦截。网址按规则、专注模式按应用分别统计。规则申请页显示该规则组今天在当前应用中成功执行的次数。按设备本地日期统计，日志裁剪或清除后只统计保留的记录。
- “距离上次尝试打开”按应用单独计算。放行期间每次重新进入前台都会更新起算时间，停留在应用内不会重复计时，也不会增加拦截次数。
- 运行服务连接时，即使一直停留在同一个应用，允许时段结束或拦截时段开始也会重新判定。结束时间设为 23:59 时包含最后一分钟，例如每天允许 22:00–23:59，次日 00:00 起拦截。
- 申请和拦截窗口使用不透明背景覆盖系统允许的区域，输入框和按钮避开系统栏。Android 仍可在上层显示状态栏、导航栏或键盘。
- 应用拦截首页的今日用时按应用合并重叠区间。应用与网址拦截开启全局锁后仍可新增条目，已有条目不可修改、删除或关闭。

**URL 拦截**

- 通过无障碍树读取支持浏览器的地址栏，匹配 URL 规则后进行拦截或跳转。
- 到达拦截时段时会重新检查当前浏览器可见的地址栏。地址栏隐藏或无法读取时，需等浏览器再次提供可读内容。
- 支持浏览器配置和 URL 规则组。网址时段须至少选择一个生效日。

**拦截来源与触发记录**

- 订阅规则执行成功后可按规则组发起使用申请。有效授权期间跳过该组动作，其他组照常匹配。旧版订阅全屏拦截配置和历史保留，旧开关不再控制运行时，也不会自动开启临时授权。
- 应用和规则组分别按本地自然日统计成功申请次数与申请分钟数，提前结束不退回额度；达到上限后当日无法继续提交申请，次日 `00:00` 自动恢复。应用可继承默认额度并单独覆盖，规则组使用在「订阅 → 规则保护」中单独设置的额度；「使用申请」支持按今日内、一周、一个月或自定义时长锁定配置。
- 来源和统计只保存在本机，不新增保存 selector 文本、节点文本、实际 URL、URL pattern 或重复的申请理由。

</details>

<details>
<summary><strong>数字自律复盘、睡眠估计与软件安装监测</strong></summary>

**数字自律复盘**

- 分析页报告跟随所选范围，按本地自然日统计。今日对比昨日，近 7 天或近 30 天对比此前连续 7 天或 30 天。当前周期包含尚未结束的今日，详情可按相同天数翻页。进行中的周期仅展示总量原值，不判断总量升降。
- 同一应用的重叠允许时段只计一次使用时长，保留关联分组。报告单列允许时段使用，不增加申请次数。仅有进入记录的专注不计入实测时长。
- 时间轴单独查看最近 7 天中的一天。正向激励显示累计值。提前退出按实际结束日统计，无法唯一对应规则的历史应用拦截按应用展示。年度地图按有记录的日期求睡眠规律度均值。
- 复盘按“使用申请/拦截”主类型、今日/近 7 天/近 30 天范围组织。
- 使用申请默认查看间用比趋势，也可切换未使用间隔；拦截只查看拦截间隔。
- 分析只覆盖本机已记录的受管行为。成功申请、取消申请、实际展示的拦截分开计数。取消占比为取消数除以取消与成功申请之和。加载失败可原地重试。
- 累计授权时长按申请日归属，包含中途离开，多次授权重叠时分别累计。这个值不能推断前台停留时长。
- 选中柱图时段、申请应用或拦截目标可查看对应记录。先筛选再取最近 10 条。应用榜按应用 ID 区分，拦截榜按类型和目标区分。标签分母为标签出现总次数，结束原因分母为已结束申请数。
- 复盘趋势一次只聚焦一个指标：申请默认为间用比，可切换未使用间隔；每个范围显示本期平均、上一周期、差值、总记录、有效样本和图形点。
- 无效间隔、旧版未知结束时间和无效间用比保持为未知，不显示成 0；复盘文案不包含申请理由、URL、pattern、selector 或节点文本。

- 如需排查规则判定问题，可在「设置 → 高级设置 → 日志」开启决策录制，复现后保存或丢弃。

**睡眠复盘与睡眠守护**

- 在「分析 → 睡眠复盘」切换近 7、14、30 或 90 天的作息区间和停用时长趋势。可以手动补记或修正时间、恢复自动估计和清除单日记录。自动估计默认关闭，开启后才开始记录，需要设备设有安全锁屏。它结合夜间息屏和清晨解锁后的持续或多次短时使用，不把只亮屏的闹钟或短暂夜醒当作起床。数据只保存在本机。没有足够信号的记录会留空，可手动补记。
- 可从复盘页右上角或「知止 → 睡眠守护」进入守护页，设置作息目标、自动估计、通话选项、睡前提醒和退出时间。提醒需要通知权限，点击后仍需确认开启睡眠模式。全屏悬浮窗需要悬浮窗权限，应用内没有提前退出按钮，可选择在来电和拨号时暂时收起。锁定期间无法更改设置或关闭无障碍守护。系统窗口、进程停止和厂商后台限制可能影响提醒与拦截。
- 手动开启的睡眠模式独立于自动估计。自动退出仅解除拦截，不会填写入睡或起床时间。开启正向激励后，进入时和结束后的静默通知会显示本机累计开启次数。计数从升级后首次成功开启算起。

**软件安装监测**

- 安装记录热力图按设备本地日期显示最近 90 天。每个应用在同一天内只计一次，卸载当天也计入。点选日期可查看安装和卸载时间，同一天重新安装会在明细中分开显示。
- 点击导出可通过系统分享面板发送 CSV。文件包含应用名称、包名和安装记录，请先确认接收方。

</details>

<details>
<summary><strong>自动重开与无障碍权限守护</strong></summary>

**自动重开**

- 用于恢复被临时关闭的自律保护，可恢复使用申请总开关以及规则或拦截相关状态。
- 可选择每 15 秒巡检或设置 1 至 240 分钟的间隔。更改间隔会重新计时，下一次修改需等待 72 小时。后台调度可能延迟。

**无障碍权限守护**

- 首页服务开关只支持开启和修复，关闭提示不提供设置快捷入口。仍可手动从 Android 系统设置管理权限。
- 在 gkd 版无障碍模式开启守护后，服务关闭时会显示倒计时，计划在第 15、25、30、33、35、36 分钟提醒。系统休眠或厂商冻结后台进程可能导致延迟，恢复运行时只补发最近一个已到期的提醒。第 36 分钟后，在亮屏解锁时每分钟复查常驻提醒和全屏提示，恢复授权后结束。守护依赖状态服务、通知和悬浮窗权限，无法在系统强行停止应用后自行运行。

</details>

<details>
<summary><strong>选择器、订阅与内置页面级退出预设</strong></summary>

用选择器描述页面和控件，用订阅组织规则。快照和触发记录可帮助排查规则是否匹配；进阶用法参见 [SwipeGap 选择器指南](docs/guide.md#selectors) 和 [SwipeGap 订阅指南](docs/guide.md#subscriptions)。

| 应用 | 预设开关路径（`设置 → 应用列表`） | 行为说明（需开启本地订阅与规则匹配） |
| :--- | :--- | :--- |
| **X** | `X → X 视频-打开即退出` | 进入可上下滑动的沉浸式视频页时自动返回，时间线内嵌视频仍可播放。 |
| **支付宝** | `支付宝 → 指数+ / 黄金 / 股票 / 基金-打开即退出` | 进入对应频道首页自动返回上一页，理财首页仍可使用；另可独立开启「股票与指数详情-打开即退出」，搜索框与结果列表仍可使用。 |
| **支付宝（盘友圈）** | `盘友圈帖子-打开即退出` / `盘友圈-切到理财好品` | 两个独立开关可同时开启：前者从标题为「理财盘友圈」的页面返回，后者在理财页下方选中「盘友圈」时切回「理财好品」（若栏目顺序或布局变化，自动切换可能不生效）。 |
| **拼多多** | `拼多多 → 多多视频-打开即退出` | 从底部进入多多视频时自动点击视频页返回按钮。 |
| **淘宝** | `淘宝 → 淘宝视频-打开即退出` | 从底栏进入「视频」后自动切回淘宝首页；底栏隐藏时先执行返回恢复底栏。 |
| **京东** | `京东 → 京东逛-打开即退出` | 从底栏进入「逛」时自动返回。 |

</details>

---

## 获取安装包与源码构建

> [!NOTE]
> 正式版本与历史更新说明请前往 [Releases](https://github.com/wskeei/SwipeGap/releases)；`main` 上的 [Nightly 构建](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml) 仅保留 7 天，是短期测试构建，不等同于稳定版。版本号、更新说明和可验证安装包遵循 [`docs/releasing.md`](docs/releasing.md)。

排查拦截异常时，可在应用拦截页的运行状态卡开启决策记录，复现后选择保存或丢弃。记录默认关闭，[回放说明](README_DEV.md#decision-replay)列出了保留字段和限制。

### 工程信息与模块

| 属性 / 模块 | 说明 |
| :--- | :--- |
| **包名 (`applicationId`)** | `io.github.wskeei.swipegap`（Debug 应用名：`SwipeGap`） |
| **SDK 目标** | `minSdk`: 26 · `compileSdk` / `targetSdk`: 37 |
| **核心技术栈** | Kotlin · Android / Jetpack Compose · Compose Destinations · Room · Kotlinx Serialization · Ktor · Shizuku |
| **`app`** | Android 主应用（开发用 debug，GitHub Releases 分发单一 release APK） |
| **`core:policy` / `core:analytics` / `core:designsystem`** | 确定性决策与回放、统计分析、玻璃与胶片算法 |
| **`selector`** | Kotlin Multiplatform 选择器解析与匹配逻辑 |
| **`hidden_api`** | 隐藏 API 编译桩 |

<details>
<summary><strong>本地构建与单元测试命令（Unix / Windows PowerShell）</strong></summary>

Unix-like shell：

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :selector:jvmTest :core:policy:jvmTest :core:analytics:jvmTest :core:designsystem:jvmTest
```

Windows PowerShell：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :selector:jvmTest :core:policy:jvmTest :core:analytics:jvmTest :core:designsystem:jvmTest
```

Android 编译和 PR 质量检查以 [GitHub Actions](https://github.com/wskeei/SwipeGap/actions) 为准。更多架构、Room/Store 数据模型与开发约定请先阅读 [`README_DEV.md`](README_DEV.md)——尤其是改动无障碍运行时、自动重开、应用/URL 拦截或使用申请时，这些功能之间存在较多状态联动。

</details>

---

## 社区、文档与治理

| 入口 | 用途 |
| :--- | :--- |
| [官方网站](https://wskeei.github.io/SwipeGap/) · [网站源码与预览](website/README.md) | 产品介绍、交互演示与静态站构建说明 |
| [开发者手册 `README_DEV.md`](README_DEV.md) | 工程结构、运行时架构、数据模型与测试基线 |
| [Discussions](https://github.com/wskeei/SwipeGap/discussions) · [Issues](https://github.com/wskeei/SwipeGap/issues) | 使用问答、设备兼容性讨论与可复现缺陷反馈 |
| [CONTRIBUTING.md](CONTRIBUTING.md) · [UPSTREAM.md](UPSTREAM.md) | 代码贡献指南与上游 GKD 同步边界 |
| [PRIVACY.md](PRIVACY.md) · [SECURITY.md](SECURITY.md) | 隐私边界与安全漏洞私密报告流程 |
| [docs/releasing.md](docs/releasing.md) · [recovery runbook](docs/maintenance/recovery-runbook.md) | 发布验证规范与故障恢复手册 |

---

## 许可证与致谢

本项目遵循 [GPL-3.0](LICENSE) 开源。GPL-3.0 的使用、修改和再分发权利与义务以许可证正文为准。本项目不鼓励也不保证任何违反法律、绕过应用/系统安全策略或违反目标应用服务条款的用途。使用无障碍、悬浮窗、Shizuku 等能力时，请自行理解相关权限风险并遵守所在地区法律法规。

SwipeGap 使用源自 [GKD](https://github.com/gkd-kit/gkd) 的选择器、订阅和无障碍自动化组件。感谢上游维护者与贡献者；项目保留相应的版权声明与 GPL-3.0 许可。
