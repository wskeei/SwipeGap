# Contributing to SwipeGap

感谢你愿意为 SwipeGap 提交反馈或代码。SwipeGap 是由个人维护的 GKD fork，目标是把无障碍自动化能力和数字自律保护结合起来。项目欢迎小而清晰的修复和文档改进，但不承诺每个提议都会合并。

## 先选择正确的入口

- 可复现的应用 bug：使用 [Bug report](https://github.com/wskeei/SwipeGap/issues/new?template=bug_report.yml)。
- 已经明确、可执行的功能需求：使用 [Feature request](https://github.com/wskeei/SwipeGap/issues/new?template=feature_request.yml)。
- 使用问答、规则讨论、设备兼容性或尚不确定的想法：使用 [Discussions](https://github.com/wskeei/SwipeGap/discussions)。
- 未公开的安全漏洞：不要创建公开 Issue，按 [SECURITY.md](SECURITY.md) 的方式私密报告。
- 只影响上游 GKD、第三方订阅规则或选择器内容的问题，应先确认是否应该反馈给对应的维护者。

提交前请先搜索已有 Issue、PR 和 Discussion，避免重复报告。

## 开发环境与验证

主要技术栈是 Kotlin、Android/Jetpack Compose、Room、Ktor、Shizuku 和 Kotlin Multiplatform selector。默认由 GitHub Actions 使用 JDK 21 验证。推送 `codex/**`、`feat/**`、`fix/**` 或 `chore/**` 分支后，在 Actions 中确认最新提交的适用检查通过再提 PR。PR 保留模拟器冒烟、依赖审查及适用的 CodeQL 检查。详见[开发指南](README_DEV.md#build-and-test)。

本地调试可按需运行以下命令。

```bash
./gradlew :selector:jvmTest
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleDebug :app:assembleRelease
```

### 本地验证与界面检查

- 运行 `bash scripts/verify-local.sh --doctor` 检查 JDK 21 和 Android SDK。用 `--fast` 检查差异、单元测试和 debug 编译，或用 `--gradlew :app:testDebugUnitTest` 定向验证。需要复现完整 CI 基线时用 `--full`。
- 修改文案时同步更新 `values` 和 `values-zh` 的资源、占位符与相关双语文档，运行 `python3 scripts/check_i18n.py`。新增或修改随仓库分发的 Material 图标时核对来源和许可，运行 `python3 scripts/audit-material-icons.py`。
- 用中英文和 200% 字号检查长标题、换行、弹窗滚动及按钮可达性。用 TalkBack 检查焦点顺序、图标操作说明、开关状态和图表文字替代。确保颜色之外也能识别状态，倒计时不会每秒打断朗读。PR 中列出实测环境和未验证项。

如果修改无障碍、悬浮窗、通知、后台服务、Shizuku、数据库迁移或数字自律规则，请在 PR 中写明真实设备验证情况；JVM 测试不能替代这些验证。

## 分支、提交和 PR

- 从最新 `main` 创建 `codex/` 或清晰描述用途的分支。
- 每个 PR 聚焦一个目的，避免把业务重构和基础设施改动混在一起。
- 保留有意义的提交记录；不要求贡献者为了形式强行重写全部历史。
- PR 描述必须说明目的、影响范围、测试命令和未验证项。
- 涉及 Room entity 时同时提交 migration、schema 和迁移测试。
- 涉及发布、版本号、GitHub Actions 或权限时，说明对签名密钥、token 权限、Release 历史的影响。
- 维护者会根据风险、方向、测试结果和后续维护成本决定是否合并。

PR 提交前至少运行 `git diff --check`，并确认没有把 `.jks`、密码、token、日志原文、申请理由、URL 或屏幕内容提交进去。

## 隐私与敏感数据

本应用会处理应用列表、无障碍节点、快照、URL 规则、使用申请理由和行为日志等可能敏感的数据。上传日志或截图前请删除：

- 申请理由、个人计划、账号、手机号、邮箱和聊天内容；
- URL 中的 token、Cookie、Authorization header、私密 query 参数和完整路径；需要复现 URL blocker 时可以提供合成或脱敏后的 host/path；
- 屏幕录制中不相关的第三方应用内容、应用列表、无障碍 node text 和通知正文；
- 设备序列号、精确 build ID、导出的数据库、备份压缩包和 crash/log 原文中的个人数据；
- keystore、`gradle.properties`、GitHub secret 和任何密码。

如果无法确认某份日志是否安全，先在 Discussion 中询问，不要直接公开上传。

## 许可证

代码按 [GPL-3.0](LICENSE) 发布。提交者应确认自己有权按该许可证提供代码；本项目当前不要求 CLA 或 DCO。贡献者仍需遵守第三方代码、字体、图标和订阅规则各自的许可证。
