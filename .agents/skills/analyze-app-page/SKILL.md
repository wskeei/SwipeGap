---
name: analyze-app-page
description: 使用 SwipeGap 的 ADB 工具分析已连接 Android 设备上的页面，定位公开导航控件，对比多入口与无 ID 页面，用真实选择器回放脱敏样本，生成和排查页面级退出预设。适用于“只屏蔽某个频道”“这个页面漏拦或误拦”等需要真机页面证据的请求。整应用限时、网址规则和纯选择器语法问题无需调用。
---

# 分析 Android 页面

先明确目标应用、需要识别的页面和必须保留的相邻页面。区分“定位入口”和“识别进入后的页面”。首页也可能显示相同的入口和推荐文字。

## 采集

从 SwipeGap 仓库根目录运行 [现有脚本](../../../scripts/analyze_app_page.py)。按实际应用替换示例包名和按钮名。优先从已有预设或用户给出的信息确认包名。用 `adb get-state` 确认连接，多设备时通过本地 `ANDROID_SERIAL` 选定目标，避免输出设备标识。

若用户已停在目标页，先原地检查，保留当前页面。只定位控件时可到此结束。

```bash
python3 scripts/analyze_app_page.py --package com.jingdong.app.mall --inspect --label 首页 --label 逛
```

需要判断页面特征时，在可交互终端启动一次对比，保持同一进程。每次页面稳定后再发送一次回车。

```bash
python3 scripts/analyze_app_page.py --package com.jingdong.app.mall --label 首页 --label 逛 --targets 2
```

1. 采集容易误拦的普通页，例如带有目标入口的首页。
2. 进入目标页，按 `--targets` 次数采集。尽量让样本覆盖内容变化、不同子频道或底栏隐藏。
3. 返回普通页，再采集一次。检查实际落点，尤其要区分返回首页、恢复底栏和关闭弹窗。

脚本只读取页面。仅在用户授权的范围内导航，点击前用当前页面核对目标，避免沿用旧坐标。锁屏、设备未授权或前台不符时停止采集，说明需要恢复的状态。若 Activity 在采集中变化，待页面稳定后重新对比。

## 多入口与无 ID 页面

先问清或从已有证据确定需要覆盖的入口。用 `--inspect --structure` 查看脱敏层级。公开导航词完整匹配文字或描述后，工具会向上寻找最近的可点击节点。坐标只供当次核对。不要为找入口输出原始 XML。遇到共享 Activity 时，同时采集相似的普通页。

多入口排查优先一次采完，保存在权限受限的临时目录。用公开入口名作 `--route`，每条入口都按普通页、目标页、返回后普通页的顺序采集。将选择器依赖的公开文字和描述逐个加入 `--label`，其他文字不会保留。

```bash
work=$(mktemp -d)
python3 scripts/analyze_app_page.py --package com.tencent.mm \
  --route 发现 --route 搜索 --route 好友资料 --label 返回 --label Back --save "$work/samples.json"
python3 scripts/analyze_app_page.py --package com.tencent.mm --replay "$work/samples.json" --structure --limit 16
```

- 标准错误流报告 Activity、节点数和指定按钮。JSON 中 `matches` 是所有目标样本共有且普通页未出现的候选。不同页面可能没有共同候选，检查 `groups` 内的入口、Activity 和样本数。
- 同一 Activity 且存在共同区分特征的入口可合并。优先核对独有容器，缺少资源 ID 时检查父子关系、相邻兄弟和子节点数。候选默认最多八个，排序考虑容器、唯一性和短 ID。位置和子节点数量可能随内容、语言或版本改变，需要额外采样。
- 如果对照不足或采集中 Activity 改变，重新采集。不要只凭通用 Activity、返回按钮、普通文字或候选排序决定退出。

## 验证和交付

`--verify` 与 `--draft` 通过仓库 JDK 21 和 Android SDK 调用 JVM 选择器。已有规则优先用 `--verify` 指向实际应用规则组 JSON。也可用 `--inspect --verify 文件 --expect target` 或 `--expect control` 做单页核对。未指定预期的单页只报告命中。

```bash
python3 scripts/analyze_app_page.py --package com.tencent.mm --replay "$work/samples.json" \
  --draft "$work/draft" --key 99001
python3 scripts/analyze_app_page.py --package com.tencent.mm --replay "$work/samples.json" \
  --verify "$work/draft/group.json"
```

- 草稿使用每组前两个以内的候选和返回动作。编号仅为示例。缺少独有证据或复验不符时不会导出。检查 `verification` 逐页预期、实际结果和命中规则序号（从 1 开始）。出现误拦或漏拦时检查公开词、层级变化和分组，再修改规则回放。
- 只在新目录生成规则组、脱敏树、Kotlin 测试和检查清单。原始树、设备样本、入口、版本与输出留在本地。只提交合成测试数据。详见 [README_DEV](../../../README_DEV.md#compare-android-pages-for-a-local-preset)。
- 回放验证页面选择器，不执行动作。无法复现系统事件、权限、冷却、版本限制和实际返回落点。分别汇报页面观察、选择器复验、安装后真机结果和未覆盖项。
- 仅当用户要求实现或修复预设时，参照 `app/src/main/assets/jd-discovery.json`、`AppRulePreset.kt` 和 `JdDiscoveryTest.kt` 接入本地订阅，核对编号、动作、中英文资源和隐藏或缺失控件。
