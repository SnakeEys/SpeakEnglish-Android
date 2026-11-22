# SpeakEnglish

英语口语学习应用：**听力练习** + **口语跟读**；发音评分自 `2.0.0` 起以端侧实现接入（实验性，阈值未校准）。

- 包名：`com.english.app`
- 形态：单模块 `:app`，原生 View 体系（AppCompat + Material 2），Kotlin
- 工具链：Gradle 9.6.0（wrapper）、AGP 9.5.1 内置 Kotlin、JDK 17
- SDK：minSdk 26 / targetSdk 36 / compileSdk 36

## 当前状态

当前状态：`2.1.1 (20101)` 已完成（2.0.0 功能版 + 2.0.1 补丁版 + 2.1.0 交互与设置页小更新 + 2.1.1 跟读交互修复）。2.1.1 修复 6 项手动验收问题：移除跟读页段内「重试」入口（整页加载失败仍保留）、麦克风图标浅色主题白/深色主题黑、回放录音不再打断评分、增加小号麦克风操作提示、上一段/下一段在有相邻段时常驻可点、切段时统一取消录音/回放/评分并重置状态。2.1.0 把跟读操作区固定在页面底部（上一段 / 麦克风 / 下一段），末段完成后播放礼花动画并自动返回文章详情页，新增设置页承载评分开关，同档建议随机展示，评分模型改为用户确认后从安装包拷贝；2.0.1 保留：进入跟读页不回显历史评分、过短录音不显示重试按钮、词级结果按档位着色原句。1.3.1 补丁版为基础，1.3.0 在 1.2.2 内容库与详情页基础上新增：跟读进度持久化（位置 / 完成标记 / 最近练习时间 / 最近一条）、首页滑到底自动加载与三态（已完成 / 未完成 / 未开始）背景+图标样式、已完成沉底排序、底部「文章」/「我的」双 TAB、MINE（跟读历史 / 最近跟读入口 + 底部版本号；Setting 仅 ActionBar 图标入口）、History 双 TAB 列表（含 `MM/dd/yyyy HH:mm` 最近练习时间）、跟读恢复与离线提示、详情页三态标识；1.3.1 修复 6 项（列表 Ripple 越界、退出跟读页仍在播放、MINE 入口贴边、本地文案中文化、录音回放音量、网络失败仍显示「重试」）。需求与 T1–T14 拆解见 [1.3.0 计划](docs/archive/versions/1.3.x/1.3.0-shadowing-progress-mine.md)，补丁记录见 [1.3.1 文档](docs/archive/versions/1.3.x/1.3.1-fixes.md)，版本范围见 [docs/roadmap.md](docs/roadmap.md)。1.2.0–1.2.2 的历史交付（内容库首页、详情页、手动缓存、底部控制区）仍适用，见 [docs/archive/versions/1.2.x/](docs/archive/versions/1.2.x/1.2.0-library-home.md)。

- 内容库首页（「文章」TAB）：底部双 TAB 中的默认页，启动即列表（类目筛选、每页 20 条、滑到底自动加载、标题剥离日期与类目段、可跟读图标）；行按「已完成 / 未完成 / 未开始」显示背景与状态图标，已完成条目沉底；首次进入按「内容日」（09:30 分界）拉取远程 `library.json`，此后展示本地 SQLite 缓存。
- 「我的」与 History：「我的」提供「跟读历史」/「最近跟读」入口（文本左对齐、入口块垂直居中，1.3.1 起左右各留 24dp 边距）与底部版本号，ActionBar 右上齿轮进入设置页（评分开关 + 版本号）；History 为未完成 / 已完成双 TAB 列表，行含「最近练习时间」（`MM/dd/yyyy HH:mm`）。
- 跟读进度：进入跟读即写「未完成」并记录分段与位置，杀进程后可从上次位置恢复；完成最后一段标记「已完成」；已完成文章再次进入按 `reset` 规则从第 1 段开始。
- 文章详情页：折叠标题、正文按 LRC 行显示并随播放高亮、底部控制区（播放/暂停 | 可拖动进度条 + `当前 / 总时长` | 跟读）、右上「缓存」，副标题下方显示与首页一致的跟读状态标识（只读，仅浏览不改进度）。
- 手动缓存与离线：缓存 txt/mp3/lrc 到应用内目录；已缓存条目断网仍可阅读、播放、跟读，未缓存条目断网显示「该内容尚未缓存，且当前无网络」空态；跟读页对「无网络且未缓存」单独提示先缓存。
- 跟读录制与回放：示范分段播放 → 录音 / 长按跟读 → 回放；LRC 或 `startMs`/`endMs` 分段。操作区固定在底部三键栏（上一段 / 麦克风 / 下一段），首段禁用上一段，有相邻段时上一段/下一段常驻可点（无需先录音），末段按钮变「完成」且需本段录音完成；切换分段会取消当前录音、回放与评分；完成时礼花动画约 1.2 s 后自动返回文章详情页，完成标记在动画开始前落库。
- 配色：浅色/深色两套语义色板（`brand_primary`、`brand_secondary`、`divider_color` 等），主题不再引用 `purple_*`/`teal_*`。
- 质量：JVM 单元测试源码 218 例（2.1.1 实测 218 例、0 失败、2 跳过，含评测链路、归一化、首拷闸门、词表编解码、原句着色映射、分段导航与建议随机）、仪器测试源码 20 例（`HomeActivityTest`、`SettingsActivityTest`、`LibraryItemStoreTest`、`SqliteArticleProgressStoreTest`、`SqliteSegmentScoreStoreTest`、`LibraryDatabaseMigrationTest`、`EspeakG2pTest`）、`lintDebug` 2.1.1 实测 0 error / 29 warning。
- 1.3.1 补丁（`1.3.1 (10301)`）：修 6 项——列表 Ripple 收敛到 item 边界、退出跟读页即停止播放（仅「详情页 → 跟读页」交接保留续播）、「我的」入口左右各 24dp 边距、本地入口文案中文化、录音回放音量按峰值归一化、网络加载失败不再显示无意义的「重试」。负责人已于 2026-11-18 手动验收确认；**未留 `assembleDebug` / `testDebugUnitTest` / `lintDebug` 与设备截图日志**，说明见 [1.3.1 文档 §5](docs/archive/versions/1.3.x/1.3.1-fixes.md)。

- 设备验收（2.1.1，`feat/2.1.1-fixes` debug，SM-G9500 / Android 9，arm64-v8a）：B-301–B-309 逐条通过（B-303 深色主题因 ROM 锁定夜间模式标注部分取证）。录音失败与权限拒绝两种错误均无「重试」入口且可再次录音；过短录音后直接重录可继续；回放进行中评分结果照常落地，不长期停在「评分中…」；小号提示随录音状态切换；首段上一段禁用、非首段双向可点、末段「完成」需先录音；评分中/录音中/回放中切换分段均无旧分数、无串段；底部麦克风 bounds 评分前后均为 `[456,1872][624,2040]`；末段礼花后回 `ArticleDetailActivity`；设置页开关杀进程后持久化；模型确认拷贝后自动评分，同档采样 2 种建议，原句按档位着色；单元 218 例、仪器 20 例、lint 0 error / 29 warning。
- 设备验收（2.1.0，`feat/2.1.0-shadowing-ux` debug，SM-G9500 / Android 9，arm64-v8a）：B-201–B-215 逐条通过（B-213 低内存路径标注未取证）。底部三键 bounds 在评分前后均为 `[456,1872][624,2040]`（麦克风），首段上一段禁用、末段「完成」；末段完成后礼花约 1.2 s 自动回 `ArticleDetailActivity`，动画中按返回立即回详情且 `completed=1`；MINE 齿轮进入设置页、开关杀进程后持久化；同一档位采样出现 3 种建议；清数据后进入跟读页不自动拷贝，确认后 `files/models` 4 个文件无 `.part`，拷贝完成自动出分；未拷贝模型显示「发音评分未就绪」，撤销录音权限显示「录音失败，请重试」且「重试」可见；仪器 20 例、单元 218 例、lint 0 error；release APK 39.4 MB 且无 `assets/models/`。
- 设备验收（2.0.1，`feat/2.0.1-fixes` debug，SM-G9500 / Android 9，arm64-v8a）：首次进入与退出重进同一分段均无评分面板（该段 `segment_scores` 已有记录）；按住 0.6 s 松开显示「录音太短，请重试」且无重试按钮，随后点跟读可直接重录；撤销录音权限后显示「录音失败，请重试」且「重试」可见；正常录音后原句按档位着色（0 分全红、混合档位红绿），句末句号为默认色，页面无逐词文字分；升级覆盖安装前后 `library.db` 均为 v3，`segment_scores` 与 `article_shadowing_progress` 行数不变。深色主题因本机 ROM 锁定夜间模式未采集（`cmd uimode night yes` 返回 `Night mode: no`），档位色沿用 2.0.0 夜配色。
- 设备验收（2.0.0，`98895a454f43504c51`：SM-G9500 / Android 9，arm64-v8a）：14 个仪器测试通过；首次进入跟读页 6 s 内完成首拷（`files/models` 4 个文件、无 `.part`），二次 `prepare` 不重拷；评分面板显示整句分 + 五档 + 词级分 + 建议 + 「实验性 · 阈值未校准」；空麦/短音频走「有效语音过短」分支；删除模型目录后显示「发音评分未就绪」且跟读不受影响；下载入口先弹 > 300 MB 确认、确认后提示「暂未开放」且 `filesDir` 无新增；`library.db` v2→v3 迁移与 `segment_scores` 读写通过；重进跟读页可见上次分数。冷启动首次评分 8.2 s（预算 15 s）。
- 设备验收（1.3.0，`98895a454f43504c51`：SM-G9500 / Android 9）：11 个仪器测试通过（`connectedDebugAndroidTest`）；首页双 TAB、滑到底自动加载（滚至第 84 条，无「加载更多」）、三态状态图标与已完成条目沉底；MINE 的 History/Recent 左对齐且入口块垂直居中、底部 `v1.3.0`、右上看齿轮点击后仍停留 `HomeActivity` 且无 FATAL；History 双 TAB、空态、`MM/dd/yyyy HH:mm` 时间行、未完成条目直达跟读并恢复 `3 / 35`、已完成条目弹窗取消不改库 / 确认后重置为 `1 / 18` 并转入未完成列表；详情页显示「未完成跟读」标识，进出详情页多次后进度行四字段逐字段不变；断网未缓存提示、已缓存条目断网仍可跟读。未覆盖：真实录音走完最后一段的完成落库、深色主题截图（设备 `mNightModeLocked=true`）、History 超过 20 条的分页。
- 设备验收（1.2.2，`98895a454f43504c51`：SM-G9500 / Android 9）：列表首屏、详情自动播放与 LRC 高亮跟随、底部控制区三区 bounds 与 `02:09 / 04:58` 时间格式、点击/拖动进度条 seek、播放/暂停图标切换、「跟读」跳转、竖屏与横屏滚到底部最后一行不被控制区遮挡、缓存写入 `files/{audio,text,lrc}`、断网已缓存/未缓存两种路径、内容日 prefs 与 `library.db` 持久化、深色首页与详情页截图核对；`logcat` 无 `FATAL`（三星 ROM 锁定 `mNightModeLocked=true`，浅色截图未采集，浅色配色以 `values/` 显式取值为准）。
- 签名：release 通过根目录 `keystore.properties` 注入，沿用本机根目录 `release-keystore.jks`（gitignore，不入库；`CN=SpeakEnglish Local Verification`）。**该密钥口令弱且不入库分发，只可用于内部/测试分发；对外上架前必须更换**（换后已安装用户需卸载重装）。

端侧发音评分（`2.0.0`，`2.0.1` 展示调整，`2.1.0` 模型获取与开关入口调整）：跟读页录音结束后本地推理给出整句分 + 原句按档位着色 + 评价与建议（每档 3 条随机取一条；进入页面不回显历史评分，过短录音不提供重试按钮）；进入跟读页不再自动拷贝，点 ActionBar 右上模型环并确认后从安装包拷贝到 `filesDir/models/`，完成后自动为当前录音评分；设置页（首页 MINE 齿轮）承载评分开关并持久化；`RemoteModelSource` 仍为占位（不发网络请求）。**已知限制**：阈值未校准（分数仅供参考）、仅 `arm64-v8a`、真实下载未实现。听力课程内容仍来自 `app/src/main/assets/lessons/*.json`，本地课程音频暂用 `assets/audio/placeholder_tone.wav` 占位；内容库条目使用真实远端音频。

后续版本：暂无（BACKLOG 待立项）。已知限制仍为：阈值未校准、仅 `arm64-v8a`、真实网络下载未实现。

版本计划与验收证据统一归档索引在 [docs/archive/README.md](docs/archive/README.md)（按版本分组）；1.1.0 的验收结论与实测数值见 [archive/plan/m6-device-release.md](docs/archive/plan/m6-device-release.md)、[archive/versions/1.1.0/performance-baseline.md](docs/archive/versions/1.1.0/performance-baseline.md) 与 [docs/release-checklist.md](docs/release-checklist.md)；1.2.0–1.2.2 的计划见 [docs/archive/versions/1.2.x/](docs/archive/versions/1.2.x/1.2.0-library-home.md)，1.3.0–1.3.1 的计划见 [docs/archive/versions/1.3.x/](docs/archive/versions/1.3.x/1.3.0-shadowing-progress-mine.md)，[docs/roadmap.md](docs/roadmap.md) 与 [docs/bug-report.md](docs/bug-report.md) 为长期跟踪文档、不归档。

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

### 本地发音模型资产（2.0.0）

- 仓库与 release APK 均不含模型：`resources/`（参考实现、脚本、测试音频、模型来源）与 `app/src/debug/assets/models/` 都在 `.gitignore` 中。
- 本地开发需要把 `wav2vec2_espeak_int8.onnx`、`silero_vad.onnx`、`vocab.json`、`model_version.txt` 放到 `app/src/debug/assets/models/`；debug 构建随包分发；用户在跟读页点 ActionBar 右上角模型环并确认「开始拷贝」后，才从安装包拷到 `filesDir/models/`。
- 缺少模型时 debug 构建同样可运行：跟读页显示「发音评分未就绪」，示范/录音/回放/进度不受影响；评分结果标注「实验性 · 阈值未校准」。
- `resources/scripts/*.py` 是 PC 侧参考实现，仅用于离线比对，不参与构建，也不入库。

## 文档索引

| 文档 | 内容 |
|---|---|
| [docs/roadmap.md](docs/roadmap.md) | 产品目标、版本目标、BACKLOG、工程约束与版本准入/准出 |
| [docs/archive/versions/2.0.x/2.0.0-integration.md](docs/archive/versions/2.0.x/2.0.0-integration.md) | 2.0.0 计划：端侧发音评测集成、模型首拷、下载占位、评分接入（T1–T12） |
| [docs/archive/versions/2.0.x/2.0.1-fixes.md](docs/archive/versions/2.0.x/2.0.1-fixes.md) | 2.0.1 补丁计划：去历史评分展示、过短不重试、词级改原句着色（T1–T7） |
| [docs/archive/versions/2.1.x/2.1.0-shadowing-ux.md](docs/archive/versions/2.1.x/2.1.0-shadowing-ux.md) | 2.1.0 计划：底部固定操作栏、上下段导航、礼花完成流程、设置页评分开关、建议池、确认后拷贝（T1–T10） |
| [docs/archive/versions/2.1.x/2.1.1-fixes.md](docs/archive/versions/2.1.x/2.1.1-fixes.md) | 2.1.1 补丁计划：移除段内重试、麦克风图标主题着色、评分与回放并发、小号提示、上下段常驻切换（T1–T6） |
| [docs/archive/versions/1.3.x/1.3.0-shadowing-progress-mine.md](docs/archive/versions/1.3.x/1.3.0-shadowing-progress-mine.md) | 1.3.0 需求索引（R1–R24）与 T1–T14 任务拆解（含验收标准、风险、已确认口径） |
| [docs/archive/versions/1.3.x/1.3.1-fixes.md](docs/archive/versions/1.3.x/1.3.1-fixes.md) | 1.3.1 补丁：6 项缺陷/优化修复的处置、提交记录、手动验收结论与日志留档说明 |
| [docs/development-process.md](docs/development-process.md) | 需求 → 设计 → 实现 → 验证 → 评审 → 发布流程与质量门槛 |
| [docs/archive/plan/m1-listening-core.md](docs/archive/plan/m1-listening-core.md) | M1 听力练习闭环的计划与验收标准 |
| [docs/archive/plan/m2-speaking-scoring.md](docs/archive/plan/m2-speaking-scoring.md) | M2 跟读与发音评分的计划、评分口径与验收标准 |
| [docs/archive/plan/m3-polish-release.md](docs/archive/plan/m3-polish-release.md) | M3 打磨与发布准备的计划与验收标准 |
| [docs/archive/plan/m4-remote-library.md](docs/archive/plan/m4-remote-library.md) | M4 远程内容库契约、缓存、远程播放与跟读 |
| [docs/archive/plan/m5-learning-experience.md](docs/archive/plan/m5-learning-experience.md) | M5 导航、切题、字号与题目解析 |
| [docs/archive/plan/m6-device-release.md](docs/archive/plan/m6-device-release.md) | M6 设备验收、仪器测试与 1.1.0 发布 |
| [docs/archive/versions/1.2.x/1.2.0-library-home.md](docs/archive/versions/1.2.x/1.2.0-library-home.md) | 1.2.0 计划：内容库首页、文章详情、缓存与时间窗拉取 |
| [docs/archive/versions/1.2.x/1.2.1-bugfixes.md](docs/archive/versions/1.2.x/1.2.1-bugfixes.md) | 1.2.1 计划：1.2.0 的 8 条缺陷与版本交付 |
| [docs/archive/versions/1.2.x/1.2.2-player-controls.md](docs/archive/versions/1.2.x/1.2.2-player-controls.md) | 1.2.2 计划：详情页播放控制区重构（PC1–PC6） |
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
| 2026-11-16 | 登记 1.2.0 | 当前状态补充下一版本 `1.2.0`（已确认、未启动）与计划链接；文档索引新增 1.2.0 计划；归档目录链接改为指向索引文件（原链接指向目录，非文件） |
| 2026-11-16 | 1.2.0 完成 | 当前状态改为 `1.2.0 (10200)`；能力清单改为内容库首页、文章详情、手动缓存与离线、语义配色；质量与设备验收数据更新 |
| 2026-11-16 | 1.2.1 完成 | 当前状态改为 `1.2.1 (10201)`；记录 8 条缺陷修复（副标题日期、刷新提示、chip 文案/选中态、AppBar 配色、播放/暂停图标、标题与副标题、重建不重播）与计划链接；下一版本指向 `1.2.2` |
| 2026-11-16 | 1.2.2 完成 | 当前状态改为 `1.2.2 (10202)`；详情页控制入口改为底部控制区（播放/暂停 \| 进度条 + `当前/总时长` \| 跟读），移除 FAB 与卫星菜单；能力清单、质量数据（126 单元测试、lint 0 error / 11 warning）与设备验收项同步更新 |
| 2026-11-17 | 审计修正与 1.2.x 归档 | 补记 1.2.2 内合入的 BUG-002 修复（跟读返回后恢复播放）；质量数据按实测改为 125 单元测试、`lintDebug` 0 error / 26 warning；设备验收补控制区与恢复播放两项；归档段落与文档索引补 1.2.x 定版快照入口 |
| 2026-11-17 | 计划文档去重 | `docs/plan/1.2.*.md` 移入 `docs/archive/versions/1.2.x/`，仓库只保留归档内唯一副本；README 状态段与文档索引改为指向归档路径 |
| 2026-11-17 | 登记 1.3.0 计划 | 当前状态补充下一版本 `1.3.0`（已确认、未启动）的范围摘要与计划入口；文档索引新增 1.3.0 计划（该文件 2026-11-18 已移入 [归档](docs/archive/versions/1.3.x/1.3.0-shadowing-progress-mine.md)） |
| 2026-11-17 | 1.3.0 口径与补充需求 | 状态摘要改为 8 项口径确认后的版本（Setting 仅图标入口等）；新增补充需求「详情页三态标识」，任务编号扩展至 T1–T14、需求条目 24 条 |
| 2026-11-17 | 长期文档不归档 | 删除 `docs/archive/versions/1.2.x/` 下的 `roadmap.md`、`bug-report.md` 快照（内容与活文件重复且会立即过期）；归档目录只保留已终结的 1.2.x 计划文档，归档说明与链接同步调整 |
| 2026-11-17 | 1.3.0 完成 | 当前状态改为 `1.3.0 (10300)`：跟读进度持久化与恢复、首页自动加载与三态样式、已完成沉底、底部双 TAB、MINE/History、离线提示、详情页三态标识；质量数据按实测更新（146 单元测试、11 仪器测试、`lintDebug` 0 error / 26 warning）；补 1.3.0 设备实测（`98895a454f43504c51`）并标注未覆盖项 |
| 2026-11-18 | 1.3.1 补记 | 代码已升到 `1.3.1 (10301)` 但文档此前无记载：当前状态改为 1.3.1，补 1.3.1 的 6 项修复与「未留构建/测试/设备证据」说明；质量行改为源码 `@Test` 计数（单元 152、仪器 11）并注明 1.3.1 未重跑；本地入口文案按 1.3.1 改为中文（「文章」「我的」「跟读历史」「最近跟读」） |
| 2026-11-18 | 审计与归档 1.3.x | 1.3.0 计划移入 `docs/archive/versions/1.3.x/`（唯一副本）并更名，README 状态段、文档索引与归档段落改指归档路径；文档索引新增 1.3.1 文档；按既定规则归档目录不放 roadmap/bug-report/README 快照 |
| 2026-11-18 | 1.3.1 手动验收确认 | 负责人手动验收确认 1.3.1 通过：1.3.1 补丁条目与质量行改为「手动验收已确认、未留自动化/日志证据」；文档索引里 1.3.1 条目描述同步为「手动验收结论与日志留档说明」 |
| 2026-11-22 | 2.x 收口与归档 | 当前状态/质量/设备验收保持 2.1.1 实测；文档索引的 2.x 计划改指 `docs/archive/versions/2.0.x`、`2.1.x`；修正本地模型资产说明为「跟读页确认后拷贝」 |
