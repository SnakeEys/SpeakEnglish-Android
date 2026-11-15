# SpeakEnglish

英语口语学习应用：**听力练习** + **口语跟读**；发音评分暂缓（负责人决定，不计为遗漏）。

- 包名：`com.english.app`
- 形态：单模块 `:app`，原生 View 体系（AppCompat + Material 2），Kotlin
- 工具链：Gradle 9.6.0（wrapper）、AGP 9.5.1 内置 Kotlin、JDK 17
- SDK：minSdk 26 / targetSdk 36 / compileSdk 36

## 当前状态

当前状态：M0–M3 已完成——听力闭环（首页 → 课程列表 → 播放 → 作答 → 结果，进度跨会话保留）、跟读录制与回放（示范分段播放 → 录音 / 长按跟读 → 回放；LRC 或 `startMs`/`endMs` 分段）、统一加载/空态/错误态、深色主题适配、release 版本与签名（`1.0.0` / `10000`，本地 `keystore.properties` 注入，示例见 `keystore.properties.example`）。

M4 已实现远程内容库与真实音频：首页新增「内容库」入口，拉取远程 `library.json`（类目筛选、每页 20 条、版本未变不重写缓存、离线回退缓存并提示）、远程 MP3 流式播放（失败提示 `playback_error_network`），以及基于远程 LRC 的跟读（分段数等于有效 LRC 行数，缺少 LRC 的条目不进入跟读）。M4 已于设备 `98895a454f43504c51` 通过验收（线上 40 条 / 7 类目、筛选与分页、远程播放、30 段 LRC 跟读、断网与缺 LRC 提示）。发音评分暂缓，契约保留在 M2 计划。听力课程内容仍来自 `app/src/main/assets/lessons/*.json`，本地课程音频暂用 `assets/audio/placeholder_tone.wav` 占位。

M5 已实现学习体验补齐：6 个非启动页支持 ActionBar 返回（出栈语义，跟读页从内容库进入即回内容库）、练习页上一题/下一题且按题目保留作答与判分、`styles.xml` 字号层级（题干 20sp，题号/选项/解析 16sp）、课程 JSON 可选 `explanation` 在提交后展示。JVM 单元测试 100 个；导航、切题与解析已在设备 `98895a454f43504c51` 走查。

当前路线图（M4–M6）：[M4 远程内容库与真实音频](docs/plan/m4-remote-library.md)（已完成）→ [M5 学习体验与练习导航](docs/plan/m5-learning-experience.md)（已完成）→ [M6 设备验收与 1.1.0 发布](docs/plan/m6-device-release.md)（下一步）。M0–M3 阶段计划已归档至 `docs/archive/plan/`，索引见 [docs/archive/README.md](docs/archive/README.md)；M3 的设备相关验收（截图、安装走查、降级演练、性能实测）仍以「未覆盖（无连接设备）」记录，由 M6 关闭；M4 的验收 3、4 已在设备验证，见 [docs/release-checklist.md](docs/release-checklist.md)。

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
| [docs/roadmap.md](docs/roadmap.md) | 阶段划分、里程碑、依赖关系、范围基线 |
| [docs/development-process.md](docs/development-process.md) | 需求 → 设计 → 实现 → 验证 → 评审 → 发布流程与质量门槛 |
| [docs/archive/plan/m1-listening-core.md](docs/archive/plan/m1-listening-core.md) | M1 听力练习闭环的计划与验收标准 |
| [docs/archive/plan/m2-speaking-scoring.md](docs/archive/plan/m2-speaking-scoring.md) | M2 跟读与发音评分的计划、评分口径与验收标准 |
| [docs/archive/plan/m3-polish-release.md](docs/archive/plan/m3-polish-release.md) | M3 打磨与发布准备的计划与验收标准 |
| [docs/plan/m4-remote-library.md](docs/plan/m4-remote-library.md) | M4 远程内容库契约、缓存、远程播放与跟读 |
| [docs/plan/m5-learning-experience.md](docs/plan/m5-learning-experience.md) | M5 导航、切题、字号与题目解析 |
| [docs/plan/m6-device-release.md](docs/plan/m6-device-release.md) | M6 设备验收、仪器测试与 1.1.0 发布 |
| [docs/reference/voa-library-sample.json](docs/reference/voa-library-sample.json) | 远程内容库接口样例（20 条，仅作契约参考） |
| [docs/archive/README.md](docs/archive/README.md) | 已完成阶段的计划文档归档索引 |
| [docs/visual-audit.md](docs/visual-audit.md) | 页面 × 主题视觉核对矩阵与对比度计算 |
| [docs/performance-baseline.md](docs/performance-baseline.md) | 冷启动与录音内存的静态性能基线 |
| [docs/degradation-paths.md](docs/degradation-paths.md) | 无网络/无麦克风权限/识别服务缺失的降级路径 |
| [docs/release-checklist.md](docs/release-checklist.md) | 版本、签名、产物路径与发布验证检查单 |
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
