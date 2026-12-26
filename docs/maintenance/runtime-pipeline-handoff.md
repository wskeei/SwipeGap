# SwipeGap 决策管线与性能优化交接手册

交接日期为 2026-12-26。本次只涉及开发与验证，合并由仓库所有者操作。接手时先重新核对远端，避免将两轮改动放到同一个 PR。

## 1. 先处理分支依赖

| 分支 | 交接时的状态 | 下一步 |
| --- | --- | --- |
| `main` | 远端为 `770ef6b4` | 重新查询，保留原工作树里用户删除的五份历史文档 |
| `codex/github-only` | 已推送至 `e2a6b745`，[分支 CI](https://github.com/wskeei/SwipeGap/actions/runs/51922690791) 成功，查询时尚无 PR | 仓库所有者可从[比较页](https://github.com/wskeei/SwipeGap/compare/main...codex/github-only?expand=1)创建第一轮 PR。该次 push 跳过了模拟器与依赖评审，仍需检查 PR |
| `codex/runtime-pipeline` | 基于 `e2a6b745` 的本地独立工作树，尚未推送 | 第一轮合入后对齐新 main，再单独验证和提 PR |

当前机器上的实现位于 `/Users/zeiy/project/SwipeGap-runtime`。只打开原项目目录看不到这些提交。在其他机器上接手前，先确认本地分支已获授权推送或已移交提交。

```bash
git status --short --branch
git worktree list
git fetch origin main
git log --oneline e2a6b745..HEAD
git diff --stat e2a6b745..HEAD
gh pr list --head codex/github-only --state all
```

如果第一轮以 squash 方式合并，提交 ID 会改变。先确认第一轮变更确实已进入 main，再从最新 `origin/main` 建新分支，按顺序移植 `e2a6b745..codex/runtime-pipeline` 的提交，并包含本手册及后续修正。保留原分支便于对照。若 main 已包含 `e2a6b745`，直接按正常分支同步流程处理。核对差异，尤其是版本文件、工作流和 Unreleased 段。不要重推旧发布版本、移动标签或替换签名。

## 2. 实现位置

| 本地提交 | 阅读入口 | 已完成的范围 |
| --- | --- | --- |
| `2b220d45` | [core](../../core)、[网站构建](../../website/README.md) | 抽离三个 KMP 模块。周计划、仲裁、玻璃策略、胶片物理和部分节律算法位于 commonMain。睡眠、花园和精确小数计算使用 jvmMain。网站静态导出调用 Kotlin/JS 计算间用比 |
| `f0b1b2e8` | [运行时](../../app/src/main/kotlin/io/github/wskeei/swipegap/a11y)、[纯策略](../../core/policy/src/commonMain/kotlin/io/github/wskeei/swipegap/policy) | 协调器共享前台快照。异步读取后复核优先级。增加决策记录、回放、选择器快速判断和按分钟失效的浏览器规则索引 |
| `3ff43e33` | [页面](../../app/src/main/kotlin/io/github/wskeei/swipegap/ui)、[Baseline Profile](../../app/src/main/baseline-prof.txt) | 拆分九个超过千行的 Page 文件。历史按记录 ID 懒加载，庆祝动画把部分逐帧读取移到绘制层，胶片复用形状。加入手写启动和滚动预编译规则 |
| `5a83e77b` | [开发手册](../../README_DEV.md#decision-replay)、[设备矩阵](../testing/runtime-pipeline.md) | 记录优先级、回放边界、设备验证步骤 |

包名、版本文件、签名配置和 Room schema 相对第一轮基线均未变更。当前实现保留各引擎的数据库、会话令牌、冷却及服务生命周期。涉及既有历史记录的改动需单独做迁移设计。

## 3. 已补齐与待真机/远端验证项

### 已完成的开发与 JVM 自动化验证

1. **P0 · 执行器并发仲裁与失败恢复（已完成代码与 JVM 并发集成测试）**：
   - 抽离纯 JVM 可测的 `InterventionArbiter` 并接入 `InterventionExecutor`，统一维护单一阻塞浮层占用槽位、优先级抢占（`Sleep > Focus > BlockApp > BlockUrl > Request`）、`ownerGeneration` 代次围栏、前台包名校验与访问令牌校验。
   - 所有 5 个引擎（`SleepModeEngine`、`FocusModeEngine`、`AppBlockerEngine`、`UrlBlockerEngine`、`UsageGuardEngine`）和 6 个阻塞浮层服务（含 `UsageGuardTimeoutOverlayService`）已接入 `EXTRA_LAUNCH_TOKEN` 挂载失败与 `onDestroy` 幂等释放；修复 `UrlBlockerEngine` 非定时路径在跳转前与 300ms 延迟后未复核前台包名的问题、修复 `UsageGuardEngine.showTimeoutOverlay` 绕过执行器的问题、修复 `SleepModeEngine.reconcileCallState` 跳过统一评估的问题。
   - 新增 `InterventionConcurrencyTest`，用可控调度交错测试地址栏命中、延迟 Room 授权读取、快速 A→B→A 切换、owner 切换中途抢占、重复回调防双层浮层、挂载失败释放后重试及睡眠跨 owner 存活。
2. **P1 · 时间旅行回放引擎升级 v2（已完成代码与单测）**：
   - `DecisionReplay` 新增 `v2` 格式，包含单调序号 `seq`、匿名访问序号 `visitSeq`、受限枚举 `DecisionSource` 与 `ExecutionOutcome`，同时保留 `v1` 解析兼容与脱敏约束，并修复时钟回拨导致相对时间为负时 `sleepUntilMs` 误判的边界问题。
   - 新增 `ReplayReport` 与 `replayStream`，遇到首个差异或序号逆序时输出上下文窗口行号，并接入 `:core:policy:replayDecisions` CLI。
3. **P1 · 无障碍热路径零 IPC 短路增强（已完成代码与单测）**：
   - `SelectorEventIndex.canSkip` 增加 `hasAliveRules = !rules.skipConsumeEvent` 判断：当前台窗口所有候选规则已结束或超出 `matchTime` 窗口时，直接短路 `CONTENT_CHANGED`，免除队列锁、协程派发与 `consumeEvent`；同时保留窗口切换、全局规则、包名变更前台校正与原始监听器。
4. **P2 · 继续拆分剩余长页面（已完成）**：
   - 拆分 `UsageGuardPage.kt`（抽离 `UsageGuardTabs.kt` 与 `UsageGuardDialogsHost.kt`）与 `SubscriptionDetailPage.kt`（抽离 `SubscriptionDetailTopBar.kt` 与 `SubscriptionDetailTabs.kt`），隔离列表标签、顶部更多菜单与弹窗状态，保留滚动状态与恢复行为，并同步 `UsageGuardFrontendContractTest`。

### 仍需真机与远端仓库所有者处理的项目

- **真机回归（未执行，当前环境无已连接 Android 设备）**：依照[设备矩阵](../testing/runtime-pipeline.md)在无障碍、Shizuku 辅助和 Automation 模式分别验证同应用重算、锁定、自动重开、系统 HOME、熄屏唤醒、权限撤回及最新公开版本数据升级。
- **真机性能测量（未执行）**：在同一支持高刷的真机对比基线和候选 release 包的冷启动、Perfetto FrameTimeline（120Hz 8.33ms 预算）、Binder/CPU 次数及亮屏/待机能耗。
- **远端分支与 PR 合并**：先合入 `codex/github-only`，再将 `codex/runtime-pipeline` 对齐最新 `main` 推送、核对 Actions 耗时与质量门禁后提 PR。

## 4. 复验命令与交付条件

从项目根目录使用 JDK 21，Android 构建需要 SDK 37。网站使用 Node.js 24。首次安装依赖时请允许联网。

```bash
bash scripts/verify-local.sh --doctor
bash scripts/verify-local.sh --fast
python3 -m unittest discover -s .github/ci
bash scripts/verify-local.sh --full
./gradlew --configuration-cache -PswipegapCandidate=true :app:assembleRelease
unzip -l app/build/outputs/apk/release/app-release-unsigned.apk | grep assets/dexopt/
git diff --check e2a6b745 HEAD
```

`--full` 不含模拟器。设备工具齐备时追加 `--smoke`，仅使用可清空的测试 AVD。上面的候选 APK 未签名，不能作为正式发布文件。网站单独运行以下命令。

```bash
cd website
export NEXT_PUBLIC_BASE_PATH=/SwipeGap
npm ci --no-audit --no-fund
npm run build
bash preview-test.sh
```

获得远端授权后仅推功能分支。确认最新 SHA 对应的适用检查通过，再提交 PR。说明本轮优先级、仍独立的异步路径、已测设备和待验证项。由仓库所有者合并。正式发布另按[发布手册](../releasing.md)执行。
