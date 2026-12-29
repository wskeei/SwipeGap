# AndroidX Material icons / AndroidX Material 图标

SwipeGap uses the public API of `androidx.compose.material:material-icons-core:1.7.8`. Of the 65 style-qualified icons in the original inventory, 24 are provided by core. The remaining 41 Kotlin files in [the app source tree](../../app/src/main/kotlin/androidx/compose/material/icons) are unmodified entries from **Google Maven's published source archive**, not redrawn assets. Style and auto-mirroring are part of each icon's identity. Keep the original packages, file names and Apache notices. No UI call site, tint or accessible label changes.

65 项图标按样式和名称区分：24 项直接使用 core，41 项按原包名原样保留官方实现。切勿把同名的填充、描边和自动镜像图标当作同一个。应用内附 [Apache 2.0 许可证](../../app/src/main/assets/licenses/androidx-material-icons-Apache-2.0.txt)。源文件保留原始版权头。

**Source / 官方来源:** Google Maven, [extended sources](https://dl.google.com/dl/android/maven2/androidx/compose/material/material-icons-extended-android/1.7.8/material-icons-extended-android-1.7.8-sources.jar) and [core sources](https://dl.google.com/dl/android/maven2/androidx/compose/material/material-icons-core-android/1.7.8/material-icons-core-android-1.7.8-sources.jar). Version and SHA-256s of both archives and all selected sources are in [upstream.json](upstream.json). All vendored files are reproduced verbatim; no custom generator and no network downloads in the build.

**Reproduce / 验收：**

- Check the offline copies: `python3 scripts/audit-material-icons.py`. To check original archive bytes and rule out duplicates across libraries, add `--jars <directory-containing-both-source-jars>`.
- Release dependency integrity: `--runtime-report build/reports/security-dependencies.txt` checks the existing Gradle report, including transitive dependencies, without starting another Gradle build. A changed core version, unresolved dependency or reintroduced extended library fails the check.
- For a version update, verify both artifacts again. Do not edit generated paths: replace from the new official archive and update provenance together. To visually compare, render on the same emulator/image, density and scale; compare LTR and RTL, selected/unselected tint, and existing spoken labels. Directional icons must flip just as before. Identical upstream sources protect geometry, viewport, paths and mirroring, not just display names.
- 原样逐文件校验、release 依赖树校验和原有中英冒烟测试相互补充；真机性能、全页像素以及提速均不应仅凭源文件校验得出。性能对比须在相同 runner/工具链、冷/热缓存分组，重复构建整个候选 APK。不要跳过 R8、签名、质量门或冒烟来制造提速。
