# SpeakEnglish

英语口语学习应用：**听力练习** + **口语跟读**；发音评分暂缓（负责人决定，不计为遗漏）。

- 包名：`com.english.app`
- 形态：单模块 `:app`，原生 View 体系（AppCompat + Material 2），Kotlin
- 工具链：Gradle 9.6.0（wrapper）、AGP 9.5.1 内置 Kotlin、JDK 17
- SDK：minSdk 26 / targetSdk 36 / compileSdk 36

## 当前状态

当前状态：`1.1.0 (10100)` 已完成；版本范围与后续 BACKLOG 见 [docs/roadmap.md](docs/roadmap.md)。

- 听力闭环：首页 → 课程列表 → 播放 → 作答 → 结果（含解析与错题回顾），进度跨会话保留。
- 跟读录制与回放：示范分段播放 → 录音 / 长按跟读 → 回放；LRC 或 `startMs`/`endMs` 分段。
- 远程内容库：首页「内容库」入口，拉取远程 `library.json`（类目筛选、每页 20 条、版本未变不重写缓存、离线回退缓存并提示 `library_stale_notice`）；远程 MP3 流式播放（失败提示 `playback_error_network`）；基于远程 LRC 的跟读。
- 学习体验：6 个非启动页支持 ActionBar 出栈返回、练习页上一题/下一题与按题目保留作答、字号层级（题干 20sp，题号/选项/解析 16sp）、课程 JSON 可选 `explanation`。
- 质量：JVM 单元测试 100 个（0 失败）、仪器测试 3 个（`HomeActivityTest`）、`lintDebug` 0 error / 22 warning。
- 设备验收（`98895a454f43504c51`：SM-G9500 / Android 9）：三路径走查、浅色/深色与大字号逐页视觉核对、降级路径演练、冷启动与内存实测全部完成，`logcat` 无 `FATAL`。
- 签名：release 通过根目录 `keystore.properties` 注入，沿用本机根目录 `release-keystore.jks`（gitignore，不入库；`CN=SpeakEnglish Local Verification`）。**该密钥口令弱且不入库分发，只可用于内部/测试分发；对外上架前必须更换**（换后已安装用户需卸载重装）。

发音评分暂缓（负责人决定，不计为遗漏），契约保留在 M2 计划。听力课程内容仍来自 `app/src/main/assets/lessons/*.json`，本地课程音频暂用 `assets/audio/placeholder_tone.wav` 占位；内容库条目使用真实远端音频。

版本计划与 1.1.0 验收证据已归档：M1–M6 见 [docs/archive/plan/](docs/archive/plan/)，索引见 [docs/archive/README.md](docs/archive/README.md)；1.1.0 的验收结论与实测数值见 [archive/plan/m6-device-release.md](docs/archive/plan/m6-device-release.md)、[archive/versions/1.1.0/performance-baseline.md](docs/archive/versions/1.1.0/performance-baseline.md) 与 [docs/release-checklist.md](docs/release-checklist.md)。

## 构建与验证

在仓库根目录执行（Windows）：

```bat
.\gradlew.bat assembleDebug              :: 构建 debug APK
.\gradlew.bat testDebugUnitTest          :: JVM 单元测试
.\gradlew.bat lintDebug                  :: Android Lint
.\gradlew.bat assembleRelease            :: 构建 release APK（需根目录 keystore.properties）
.\gradlew.bat connectedDebugAndroidTest  :: 仪器测试（需设备/模拟器）
.\gradlew.bat installDebug               :: 安装到已连接设备
```

## 文档索引

| 文档 | 内容 |
|---|---|
| [docs/roadmap.md](docs/roadmap.md) | 产品目标、版本目标、BACKLOG、工程约束与版本准入/准出 |
| [docs/development-process.md](docs/development-process.md) | 需求 → 设计 → 实现 → 验证 → 评审 → 发布流程与质量门槛 |
| [docs/archive/plan/m1-listening-core.md](docs/archive/plan/m1-listening-core.md) | M1 听力练习闭环的计划与验收标准 |
| [docs/archive/plan/m2-speaking-scoring.md](docs/archive/plan/m2-speaking-scoring.md) | M2 跟读与发音评分的计划、评分口径与验收标准 |
| [docs/archive/plan/m3-polish-release.md](docs/archive/plan/m3-polish-release.md) | M3 打磨与发布准备的计划与验收标准 |
| [docs/archive/plan/m4-remote-library.md](docs/archive/plan/m4-remote-library.md) | M4 远程内容库契约、缓存、远程播放与跟读 |
| [docs/archive/plan/m5-learning-experience.md](docs/archive/plan/m5-learning-experience.md) | M5 导航、切题、字号与题目解析 |
| [docs/archive/plan/m6-device-release.md](docs/archive/plan/m6-device-release.md) | M6 设备验收、仪器测试与 1.1.0 发布 |
| [docs/reference/voa-library-sample.json](docs/reference/voa-library-sample.json) | 远程内容库接口样例（20 条，仅作契约参考） |
| [docs/archive/README.md](docs/archive/README.md) | 已完成版本的计划与验收证据归档索引 |
| [docs/archive/versions/1.1.0/visual-audit.md](docs/archive/versions/1.1.0/visual-audit.md) | 1.1.0 页面 × 主题视觉核对与对比度证据 |
| [docs/archive/versions/1.1.0/performance-baseline.md](docs/archive/versions/1.1.0/performance-baseline.md) | 1.1.0 冷启动、内存与内容库加载验收证据 |
| [docs/archive/versions/1.1.0/degradation-paths.md](docs/archive/versions/1.1.0/degradation-paths.md) | 1.1.0 网络/权限/识别服务降级验收证据 |
| [docs/release-checklist.md](docs/release-checklist.md) | 版本、签名、安装运行与发布验证检查单 |
| [docs/bug-report.md](docs/bug-report.md) | 已确认缺陷、优化项与已知限制 |
| [docs/review-checklist.md](docs/review-checklist.md) | 内容审核清单（事实、一致性、可验证性、格式、范围） |
| [docs/doc-update-policy.md](docs/doc-update-policy.md) | 文档更新触发矩阵与失效校验 |

## 目录结构

```
app/src/main/java/com/english/app/   Kotlin 源码（ui/、data/、domain/）
app/src/main/res/                    资源：布局、字符串、颜色、主题（含 values-night/）
app/src/main/keepRules/rules.keep    R8 keep 规则
app/src/test/java/com/english/app/   JVM 单元测试
app/src/androidTest/java/…           仪器测试
gradle/libs.versions.toml            依赖与版本唯一来源
docs/                                项目管理文档
```

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-15 | 当前状态更新 | M0–M6 完成，版本 `1.1.0 (10100)`；补远程内容库、设备验收与签名的分发限制 |
| 2026-11-15 | 审计修正 | 签名文件改为本机 gitignore 文件；性能基线说明加入 M6 实测；同步文档索引 |
| 2026-11-15 | 版本化调整 | 当前状态改为版本口径；性能/降级文档链接改到 1.1.0 归档证据；新增 bug-report 索引 |
