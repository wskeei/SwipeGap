# SwipeGap Release Guide

发布 PR 前完成版本元数据检查，推送至 `chore/**` 分支并确认最新提交的 CI 通过。可按需[本地复现](../README_DEV.md#build-and-test)。
无论本地环境如何，合并前的 GitHub Actions 检查和打标签前的 main CI 都必须通过。

## Version policy

SwipeGap 新正式版采用 CalVer：`vYY.MMDD.R`（如 `v26.1225.1`）。`YY` 是北京时间年份末两位（2000–2099），`MMDD` 固定四位，前导零不得省略；`R` 是同一北京时间日期内正式发布的序号，从 1 开始。下一天重新从 1 开始。闰年、实际日期与正整数序号均由工具校验。

历史 SemVer（含 4.x、以前的 alpha/beta/rc）保持原样，仅用于更新兼容和历史检查；新正式版不使用 SemVer 或预发布 tag。日常开发、测试和 Nightly Artifact 不消耗正式版本序号或 Android 安装序号。版本名的大小不代表兼容程度；不兼容变更仍必须在双语说明中标注并验证升级。

每一个出现在 Releases 页面并供用户安装的版本都必须拥有：

- 唯一的稳定 `vYY.MMDD.R` annotated tag；
- 大于所有历史 SwipeGap 版本且不可复用的 Android `versionCode`；
- `gradle/version.properties` 中的 `versionName`；
- `CHANGELOG.md` 对应版本段和日期；
- 独立的 GitHub Release、APK、`swipegap-update.json` 和 `SHA256SUMS.txt`。

禁止创建字面量为 `latest` 的滚动 tag 或 Release。GitHub Release 的“Latest”标记只指向最新稳定版，不是一个名为 `latest` 的版本。Nightly 是 Actions Artifact，不是正式版本，也不能替代版本号或 Release 历史。

Nightly 通过 [`nightly.yml`](../.github/workflows/nightly.yml) 按日或手动触发，构建 debug keystore 签名的非发布 APK。它不读取 release Environment，不创建 tag/Release，不覆盖任何历史资产，Artifact 保留 7 天。

历史签名、applicationId 和更新资产 `swipegap-update.json` 保持不变。首次 CalVer 版须可覆盖安装已有 4.x。旧版更新器只能解析无前导零的 SemVer 格式：10–12 月的 CalVer（如 `26.1225.1`）可由旧客户端按 versionCode 正常更新，而 1–9 月（如 `27.0101.1`）的前导零无法被已安装旧客户端识别。此时从官方 GitHub Releases 下载同签名 APK 覆盖安装，无需卸载。升级至支持 CalVer 的客户端后，后续日期均可自动识别。

## 每次发版怎么定版本

1. 查询 GitHub Releases 与所有 tag，确认上一日/同日公开版本以及已保留的候选 tag。只在用户要求时正式发版。
2. 在最新 main 上运行 `python3 scripts/release_version.py next . <upstreamVersionCode>`，以北京时间当天计算版本名与 Android versionCode。例如 `v26.1225.1`、当天再发 `v26.1225.2`、次日 `v26.1226.1`；`versionCode` 与日期无关，严格取 `max(上游序号, 所有历史 tag 序号) + 1`（含已打 tag 但失败的候选）。
3. 仅正式发布 PR 中修改 `gradle/version.properties` 和 CHANGELOG；将 Unreleased 的更新移入准确日期的双语版本段，普通提交不改版本。发布 PR 和主分支 CI、CodeQL 均通过后，自动打 annotated tag。
4. 当天已有未公开的 tag 时，必须先恢复同一 tag 并发布，禁止直接发下一序号。内部构建、尚未打 tag 的候选失败不消耗序号，可重新切版。已打 tag 但因故跨午夜则保留原 tag，禁止把过期日期伪装为正式发布日期；次日重新 .1 并递增安装序号。若同日 tag 已不能恢复（必须修改代码），等待次日而非移动标签或跳过尚未发布的日序号。

## 一体化发布 PR / Integrated release PR

仅在用户明确要求本次功能更新同时发布时采用。无需先合并普通功能 PR 再新建版本 PR：在同一个待审功能分支上收齐实际变更，并在 CHANGELOG 的 Unreleased 写入完整 `### 中文` 和 `### English` 说明。然后基于最新 main 和准确的功能 head 生成发布意图补丁：

```bash
git fetch origin main --tags
python3 scripts/release-intent.py prepare --base "$(git rev-parse origin/main)" --head "$(git rev-parse HEAD)" --apply
git diff --check
```

先确保工作树干净、功能分支包含当前 main，且已提交审核过的双语 Unreleased 说明。省略 `--apply` 只预览候选版本。上述命令生成两个文件的修改，不提交、不推送、不创建 tag。也可从 GitHub Actions 手动运行 [Prepare explicit release intent](../.github/workflows/prepare-release-intent.yml)，在受保护 main 选择当前准确 base SHA 和功能 head SHA；下载补丁 artifact，在仍对应同一 head 的功能分支应用，审查后由授权维护者提交推送。该 workflow 只有读取权限，不执行功能分支的脚本，不创建 PR 或自动合并。

The combined path is opt-in for an explicitly requested release: reviewed feature changes and bilingual Unreleased notes, then version metadata and notes prepared against the exact current base/head. The optional read-only workflow generates a patch; an authorized maintainer applies it and pushes the same branch. No signing, tags, merges or automatic routine releases are performed by preparation.

准备工具计算北京时间今日 CalVer 和单调 versionCode，迁移双语 Unreleased，并写入 `releaseIntent=<versionName>`；拒绝已有发布意图、旧 base、已打 tag 的版本重复使用和未公开的当日上一序号。组合 PR 缺少对应版本的意图标记、缺任一语言说明、日期失效或基于旧 main，均在 CI 预检失败。普通功能 PR 不修改版本或意图，不自动发版；保留原独立发布 PR 和 `releaseRetry` 应急流程。下次发布更新意图标记（独立发布 PR 可以移除旧标记），取消未合并发布意图时撤回版本与日志改动。

合并前依然完成整套 PR quality、R8、双语模拟器、dependency review、CodeQL；合并后仍必须等待准确 main SHA 上全部 CI/CodeQL，再由原签名发布流程打不可变标签。跨日未打 tag 时按新日期重新计算，不抢跑发布。

## Release flow

```text
发布 PR：功能变更（可选）+ 版本号 / CHANGELOG
        ↓
PR CI + dependency review + CodeQL
        ↓
合并 main，等待同一提交的 main CI + CodeQL
        ↓
Actions 在已验证的 main 提交创建 annotated `vYY.MMDD.R` tag
        ↓
Release workflow：核对候选来源与摘要、签名、验签、checksum、attestation
        ↓
Draft Release：上传 APK/swipegap-update.json/SHA256SUMS
        ↓
回下载核对资产、SHA-256 和构建证明后自动发布
```

正式发布不强推 tag、不覆盖已发布资产、不把 main 的每次提交写成 Release。Tag 必须与 `versionName` 完全匹配，CalVer 日期及当日序号和 `versionCode` 必须相对历史版本单调递增；若已发布版本有问题，选择下一个日期序号，并在旧版本说明中标注已知问题。发布工作流发现同名 Release 已存在时会停止，不覆盖历史资产。

## 候选 APK 与重试

CI 用 `-PswipegapCandidate=true :app:assembleRelease` 一次生成未签名的 R8 APK，提前使用版本文件中的稳定版本名和目标标签。正式 main 候选只复用相同提交 SHA、相同 Git 树且来自本仓库成功 main push 的产物；复用时和正式签名前核对 APK 中实际嵌入的 commitId、commitTime 与目标标签。PR 仅在同仓 head 的 Git 树与 PR 合并树一致时才复用该 head 的产物；普通 PR 仅跟随准确同仓提交、同分支且可实际运行的 push（发现窗口 10 秒、排队宽限 25 秒、总预算 6 分钟，包含网络查询和轮询间隔，失败或不可用即自行构建），`chore/release-*` 发布 PR 或带本次新 releaseIntent 的一体化 PR 仅尝试立即可用的产物，未就绪即完整构建。正式签名前仍须通过标签、版本及祖先校验。

- `scripts/ci_candidate.py` 只接受本仓库成功的 `ci.yml` push 运行。工作流、Gradle、版本文件和源码都在完整 Git 树中，另核对 JDK、构建类型、GitHub 归档 SHA-256 和唯一文件名。PR 和 fork 产物不能用于跨运行复用。历史标签的手动签名验证仍可从新版 workflow 入口执行：保留原提交的 GKD 构建任务和测试、Lint，用内部测试签名编译，再用同一正式密钥重签并校验唯一签名者、原证书指纹及实际源码提交信息；已有正式 Release 仍不可替换。
- PR、main 和手动运行分别执行双语冒烟。镜像准备和全新模拟器冷启动与编译并行，不共享活模拟器或快照。模拟器 runner 等待本次成功 candidate job 的唯一同树产物，校验归档摘要后才在临时副本上签名并测试。最终门禁要求测试使用的不可变产物 ID 与生产者输出完全一致。这样节省墙钟时间，但独立 runner 等候会增加 runner 分钟；编译失败、摘要/ID 不符、超时均不能通过。模拟器失败时重跑失败的 job，保留同一运行中的候选 APK。候选保留 7 天。
- 带标签的 Release 只接受目标提交本身成功的 main push CI 上传的候选。无标签试签单独构建，保留原有开发版本后缀规则。缺失、过期或查询不可用时，重新执行单测、Lint 和一次候选编译。摘要或归档结构异常时停止。正式签名、包名、版本、证书、校验和、证明和发布检查始终执行各自适用的步骤。

## CI acceleration / 构建提速

- 可以在功能合并准确 SHA 的 main CI 运行期间准备并开启 `chore/release-*` 发布 PR。两个检查可并行，但合并发布 PR 前须确认功能 main 与发布 PR 的 CI、CodeQL 均通过，且 PR 基于当前 main；发布 PR 合并后仍须等待其准确 main SHA 的完整检查。不得提前合并或打标签。
- The release PR can be prepared while the functional merge's main checks run. Require both sets of checks and the current base before merging; rerun all exact-main release checks before tagging.
- CI quality 和 R8 candidate 使用独立的本地 Gradle task-output cache（位于 runner 临时目录，而非 `~/.gradle/caches` 的 basic 依赖快照）。工具链与构建配置隔离；仅成功的 main push job 可以保存独立提交的缓存，其他 job 只读；单个快照最多 256 MiB，超过即不上传。Gradle 根据任务输入验证缓存命中，缺失即执行；签名、发布候选身份及所有检查不变。
- Quality and R8 candidate task caches are separate, bounded at 256 MiB per snapshot, and writable only by successful main push jobs. Gradle's task input keys remain authoritative; no signing or publishing credentials are cached. Cache misses retain full builds.
- 在至少 10 次正常 PR/main 运行中记录冷/热构建、两类缓存的恢复/保存时间、Gradle task outcomes、整条关键路径、首次成功率和 P50/P95。只比较相同工具链、相似改动与完整验证，不将重跑时间或签名复用混为编译时间。定期以 `--no-build-cache` 对同 SHA 重建并检查包身份与全部质量门槛，防止错误的缓存配置；未测得收益则调整或移除缓存。
- Compare after at least ten representative runs; periodically verify a no-cache rebuild of the same SHA with the same gates. Do not claim a speedup before measurement.

## Signing safety

Release signing secrets 只放在 GitHub `release` Environment：`GKD_STORE_FILE_BASE64`、`GKD_STORE_PASSWORD`、`GKD_KEY_ALIAS`、`GKD_KEY_PASSWORD`。不要把 keystore、密码、base64 或临时 `gradle.properties` 提交到 Git、Issue、日志或 Artifact。

维护者还要在 `release` Environment/repository variable 中设置 `RELEASE_CERT_SHA256`，并从可信本机记录证书指纹。工作流把 keystore 解码到 `$RUNNER_TEMP`，通过环境变量向 `apksigner` 提供密码，Gradle 不接触正式签名密钥，完成后无论成功失败都会清理临时文件。证书指纹必须与 `RELEASE_CERT_SHA256` 对照；指纹变化必须停止发布并调查。维护者应在本地加密保存至少两份离线 keystore 副本，记录 alias、创建日期和指纹，不记录密码到仓库。

手动触发 `Release` workflow 时必须选择受保护的 `main` ref，默认 `publish=false`：它仍会签名、验签并上传 7 天 Artifact，但不会创建 Release。真实 tag 或明确 `publish=true` 的手动运行只会创建并上传稳定 Draft Release；维护者检查三项资产、notes、checksum 和 attestation 后，先运行下述北京时间发布预检，再通过 `gh release edit <tag> --draft=false --prerelease=false --latest` 手动发布。仅已有的、与 `versionName` 匹配且日期为今天的 CalVer tag 才允许手动发布；历史稳定 tag 可从 main 运行 `publish=false` 试签验证，不重新公开旧版本；常规发布见下方自动流程；来自 feature branch 的运行不会接触签名 Environment。手动发布用于明确的应急/恢复场景。

## 自动发布规则

借鉴 [Release Please 的发布 PR 模式](https://github.com/googleapis/release-please/blob/main/docs/design.md)和 [Homebrew 的发布前门槛](https://github.com/Homebrew/brew/blob/main/docs/Releases.md)：发布意图由版本变更明确表达，CI 负责执行，不因每次合并或提交标题自动发布。普通 PR 只进 main；需要正式发版时，按上文填写版本号、递增 Android 安装序号、整理本次更新日志；可选择独立发布 PR，或以明确 releaseIntent 与功能变更放在同一个 PR。Nightly 和普通测试构建不是正式版。

自动流程只监听本仓库 main 的 CI 和 CodeQL 成功事件，且两套检查必须对同一提交全绿。只有这个提交相对第一父提交变更了稳定的 `versionName`，或使用下述显式重切流程，且仍为 main 顶端，才创建首次出现的 annotated tag。不要在发版 PR 合并以后、自动标签产生以前合并下一批 PR。GitHub Actions 用 `GITHUB_TOKEN` 建标签，因此显式触发签名工作流，不依赖 tag push 触发。签名、证书指纹和包信息校验不变；上传草稿后回下载、比对三项资产、验证校验和及 APK 证明，才发布并标记为 Latest。签名期间可以合并普通变更，但新版本切版会阻止旧候选自动公开。

已有 tag 不重打、不移动；如果派发失败，可从对应 tag 重新派发 Release（`publish=true`、`automatic=true`、`tag=vYY.MMDD.R`）且仍满足当天日期、main CI 与签名检查。若尚未打 tag 就有普通提交抢先进 main，可保留同一天的 `versionName` 和 `versionCode`，通过新发布 PR 更新双语说明并增加或递增 `releaseRetry=<versionName>:1`（再次重试用 `:2` 等），下次正常升版移除此标记。未打 tag 且跨日时改日期/日序号、保留尚未占用的安装序号。普通提交保留 marker 不触发发布。

打 tag 和真正公开 Release 之前分别验证北京时间日期及同日上一序号已正式公开；临近北京时间午夜两分钟停止新 tag/公开动作。公开请求限制执行时间；若请求超时，先核对 GitHub Release 的实际 `publishedAt`，勿盲目重试。不得绕过这些检查直接使用 GitHub UI 发布过期候选。手动恢复 draft 前运行 `python3 scripts/release_version.py require-publish-window <tag>`，并确认 `python3 scripts/release_version.py predecessor <tag>` 返回的上一日内 tag 已正式发布、日期正确。

## Release notes

`CHANGELOG.md` 使用 Keep a Changelog，保持 `[Unreleased]` 和每个版本段。每个 Release body 只提取对应版本段；GitHub generated notes 仅作为 PR 分类补充，不把整份历史 changelog 重复粘贴到每个版本。

从 3.3.0 之后的首次发版开始，每个新版本段必须包含 `### 中文`、`### English`，两段分别填写相同变更的实际说明。格式参见 CHANGELOG 的 Unreleased 示例；发布 CI 会拒绝遗漏、重复或空的语言段。已发布历史不回填。

GitHub Release 是静态正文，同时展示两段。更新清单保留双语 `changelog` 供旧版使用，并提供 `localizedChangelog`；支持此功能的客户端按当前应用有效语言选择，所有中文地区使用中文，其他语言回退英文。没有新字段的旧清单仍按原样展示。

更新说明应告诉用户新增、改变、修复、安全影响、权限影响和已知限制，不要写未经验证的承诺。

## Failure and recovery

- tag workflow 因临时平台故障失败且代码、提交和 tag 均不变：从同一 tag 重新运行；已打 tag 如果需要修改代码，待下一北京时间日期重新切版；不移动标签。
- Draft Release 失败：确认没有公开资产后只清理对应 draft；不得删除或替换已发布 Release。
- 已发布 Release 出现问题：不覆盖 tag/资产，按当天下一日序号或下一日 .1 正常发布。
- 签名失败或证书指纹不一致：停止发布，检查 Environment 和离线 keystore，不得绕过验签。
- GitHub API/Actions 暂时故障：保留待发布状态，恢复后从同一个已确认 commit 重新运行；不要移动已经公开的 tag。

发布完成后独立运行 `sha256sum --check SHA256SUMS.txt`、`gh attestation verify <apk> --repo wskeei/SwipeGap`，并按 [`docs/testing/release-smoke-checklist.md`](testing/release-smoke-checklist.md) 做真机升级与应用内更新检查。

### Parallel smoke and push promotion / 并行冒烟与编译复用

A regular same-repo PR may follow a matching active push CI producer for up to six minutes including polling and metadata requests; it can only promote the complete successful run after the original commit/tree, archive and manifest checks. No push producer, changed merge inputs or failed producer means a fresh build. Release-intent PRs still only reuse immediately ready verified artifacts. Main never promotes a PR artifact. The smoke runner warms a clean emulator during R8, accepts only a current-run artifact after candidate job success, and reports its immutable ID for equality validation at the final gate. This trades some extra hosted runner minutes for lower wall time; emulator and application launch deadlines are unchanged.
