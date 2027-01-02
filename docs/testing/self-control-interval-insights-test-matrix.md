# 数字自律间隔与拦截归因测试矩阵

本矩阵覆盖规则归因、申请节律、滚动洞察和 Room 迁移。自动化数据使用测试包名、虚构规则名和虚构申请理由；不写入真实 URL、屏幕文本或设备标识。
本次发布不把真机/OEM 验收设为门禁，device-only 状态统一为：**未执行；用户选择在公开 prerelease 下载后自行验证，不作为本次发布门禁。**

## Room 34 使用申请回归

- 用 `UsageGuardMigration33To34ContractTest` 核对升级 SQL、目标键回填和索引。真机覆盖升级后原配置、历史、活动授权和旧拦截配置保留。
- 用 `UsageGuardRecordRepositoryTest` 和 `UsageGuardQuotaPolicyTest` 检查本地日界、拒绝不写入及应用和规则分别计数。真机检查跨午夜提交、表单展示后修改额度、取消后重新触发。
- 用 `UsageGuardLockPolicyTest` 和 `FocusLockVmRuleUsageRequestTest` 核对锁定期间批量更新及父锁。真机检查全局锁和应用锁均阻止关闭无障碍守护。
- 在无障碍和 Automation/Shizuku 模式下检查成功动作后申请、授权跳过动作、失败不展示、重复事件、挂载失败、模式切换和 URL 拦截。应用与多个规则同时授权时，检查最早到期、离开、重返、终止和截图保护。以下旧版选择器拦截项只适用于历史数据和兼容代码。

## 自动化矩阵

| requirement | data setup | automated test | expected result | device-only status |
| --- | --- | --- | --- | --- |
| 时间轴和规则复盘 | 跨年零点、重叠规则、过期日期 | `RuleEffectivenessPolicyTest`、`UsageGuardReviewStateContractTest`、`AnnualLifeMapPolicyTest` | 提前退出按结束日，归因不重复，历史拦截进入对应日，月均百分比不累加 | 未执行真机验证 |
| 报告周期 | 今日、近 7 天、近 30 天和前一期午夜边界 | `WeeklyReportPolicyTest` | 预览与详情范围一致，翻页步长等于周期天数，睡眠按起床日统计 | 未执行。中英文检查空态、进行中、日期及 30 天横向滚动 |
| exact selector attribution | 同一组两条带 key/无 key 规则、两个 app | `SelectorRuleSnapshotTest`、`SelfControlElapsedPolicyTest` | v2 key 隔离订阅/app/group/exact rule，来源只含安全名称/编号 | 未执行；用户选择在公开 prerelease 下载后自行验证，不作为本次发布门禁。 |
| mounted success boundary | accepted、duplicate、invalid、mount failure | `MountedInterceptRecorderTest`、`SelfControlAttemptRecordingContractTest` | 只有 `addView` 成功写 ActionLog/attempt；失败不写冷却或历史 | 同上 |
| missing ActionLog regression | selector 命中拦截分支 | `ActionLogOutcomeContractTest`、`RuleTriggerLogRepositoryTest` | intercepted 行写入，且不调用 `rule.trigger()` | 同上 |
| strict/resumable usage end | 离开、返回、到期、终止、断开 | `UsageGuardUsageEndPolicyTest`、`UsageGuardRecordDaoContractTest` | mark-only/mark+close 语义正确，未知结束不猜时间 | 同上 |
| cancel/no reset | 有 anchor 后取消表单 | `UsageGuardRequestIntervalContractTest`、`UsageRequestRhythmPresentationTest` | 不插入、不关闭、不重置 anchor | 同上 |
| 24h/7d/30d windows | 固定 now、边界内外样本 | `SelfControlInsightWindowPolicyTest`、`SelfControlIntervalPresentationTest` | 含边界、排除未来/旧样本，切换复用同一 30 天数据 | 同上 |
| >30 point aggregation | 31+ 原始点、空桶 | `SelfControlInsightWindowPolicyTest`、`SelfControlInsightAccessibilityContractTest` | 24/28/30 桶上限、桶内平均、原始样本数保留 | 同上 |
| 低样本逐条与边界 | 同小时 12 点、24/25、28/29、30/31 | `SelfControlInsightWindowPolicyTest` | 未超限逐条显示，超限才按 1h/6h/1d 聚合 | 同上 |
| 总记录/有效样本/图形点 | null gap、无效 ratio、空窗口 | `SelfControlIntervalPresentationTest`、`DigitalSelfDisciplineReviewPolicyTest` | 三种数量分开显示，未纳入不伪装为 0 | 同上 |
| 间用比 formula | gap 120m、时长 30/60、缺失/回拨 | `UsageRequestRhythmPolicyTest`、`UsageRequestRhythmPresentationTest` | 4.0×/2.0×，缺失不变成 0，当前值不进历史平均 | 同上 |
| 跨单位公式 | 秒÷分钟、小时÷分钟、小时÷小时、小正 ratio | `UsageRequestRhythmPolicyTest`、`UsageRequestRhythmPresentationTest` | 卡片操作数按分钟显示，正的不足一分钟不显示为零；倍率使用未取整的样本，`<0.01×` 不显示为 `0.0×` | 同上 |
| 表单顺序与单流复盘 | 距离卡、标签、时长反馈、全部/申请/守住/拦截切换 | `UsageGuardRequestLayoutContractTest`、`UsageGuardReviewStateContractTest` | 视觉与无障碍顺序一致，无重复 summary 流 | 同上 |
| 复盘趋势与明细 | ratio/gap 单指标、排行占比、按日分组的证据流 | `DigitalSelfDisciplineReviewPresentationTest`、`DigitalSelfDisciplineReviewAccessibilityTest` | 文字明细与图形点一一对应，敏感字段不出现在语义 | 同上 |
| three ratio averages | 同一数据集分别落入三个窗口 | `SelfControlInsightWindowPolicyTest`、`UsageRequestRhythmPresentationTest` | 近 24h/7d/30d 平均和有效样本数分别显示 | 同上 |
| legacy null data | 旧 row gap/end 为 null、gap=0 | `DigitalSelfDisciplineReviewPolicyTest`、`SelfControlIntervalRepositoryTest` | null 不纳入有效样本，0 合法；显示新口径积累/未知 | 同上 |
| review alignment | requestedAt 与 lastUsageEndedAt 不同 | `DigitalSelfDisciplineReviewPolicyTest` | 复盘使用冻结 `requestGapMs`，不再用相邻 requestedAt 配对 | 同上 |
| privacy | selector/url/reason/node text 作为输入 | `InterceptionSourcePresentationTest`、事件实体契约测试 | 持久化和语义不含敏感文本或 URL | 同上 |
| Room compatibility | schema 32 → 33 新列 | `scripts/tests/test_room_schema_33.py`、Room processor | 仅新增可空/默认字段，32 不变，无 destructive migration | 同上 |
| 构建检查 | 共享源码 | CI `:app:lintDebug :app:assembleRelease`、Nightly `:app:assembleDebug` | 编译与 Lint 通过 | 同上 |

## 分析与复盘回归

用合成名称，记录系统版本、flavor、运行模式、输入、预期、实测和未验证项。以下列出预期，未执行真机验证。

| 场景 | 核对内容 |
| --- | --- |
| 首次加载、失败与恢复 | 上期查询失败可重试，加载和失败均无伪零。今日与近 30 天快速往返，首页始终为今日。 |
| 授权与取消 | 普通模式离开返回、严格模式离开、重叠、跨午夜分别核对授权跨度。3 次成功和 1 次取消显示 25%，取消不改变间隔锚点。 |
| 展示与排名 | 重复启动或挂载失败不新增展示。两款同名应用与同名网址规则分别归入申请榜、拦截榜。各榜含其他的合计与对应柱图一致。 |
| 趋势与覆盖 | 周一、周二、周日有效，七个日期槽中四个缺失且断线。核对文字明细、TalkBack、200% 字体和同一时刻多事件。 |
| 范围与明细 | 近 30 天拦截间隔进入复盘，返回仍选原范围。点击时段、目标及已删除规则，核对筛选总数、首批 20 条和展开结果。今日流水无日期胶囊，历史日保留日期。核对申请行间用比、间隔、申请时长及详情标签。跨午夜检查日期刷新。 |

## 发布后由用户执行的设备检查

- 申请：首条、连续申请、取消、strict/resumable 离开/返回、升级迁移。
- 拦截：selector exact 来源、URL/app 来源、重复启动/挂载失败、10 秒倒计时、HOME 回退。
- 使用申请拦截页：打开后保持同一申请时长，观察 59 秒，间用比整张卡片应保持不变，跨分钟才更新；切换申请时长则立即更新。首次申请和数据不可用仍有相应提示。
- UI：今日/近 7 天/近 30 天 分段控件、间隔/间用比切换、长数据、360dp/600dp/200% 字体/TalkBack、深色主题。
- 平台：无障碍/Shizuku 两 owner、悬浮窗拒绝、系统 Back/Home/最近任务/Force stop/OEM 截图表现。

## 隐私静态检查

```bash
rg -n "reasonText|interceptMessage|pattern|redirectUrl|actualUrl" \
  app/src/main/kotlin/io/github/wskeei/swipegap/data/SelfControlAttemptEvent.kt \
  app/src/main/kotlin/io/github/wskeei/swipegap/data/SelfControlIntervalRepository.kt
rg -n "liveRegion" app/src/main/kotlin/io/github/wskeei/swipegap/ui/component
```

第一条不得命中新事件字段、事件日志或图表语义摘要；第二条不得命中秒级洞察组件。
