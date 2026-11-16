# SpeakEnglish Roadmap

## 产品目标

构建一款英语口语学习应用，覆盖两条主线能力：

1. **听力练习**：播放英文音频，配套题目检验理解程度，沉淀错题与进度。
2. **口语跟读**：播放示范句 → 用户录音跟读；可解释的发音评分**暂缓**（见「暂缓与待定项」）。

## 范围基线（仓库事实）

| 项 | 事实 | 对规划的含义 |
|---|---|---|
| 模块结构 | 单模块 `:app`，包名 `com.english.app` | 阶段内不拆模块；分层用包（`ui/`、`data/`、`domain/`） |
| UI 体系 | 原生 View（AppCompat 1.6.1 + Material 1.10.0，`Theme.MaterialComponents.DayNight.DarkActionBar`） | 禁止引入 Compose；新页面用 Activity/Fragment + ViewModel |
| 构建 | Gradle 9.6.0 wrapper、AGP 9.5.1 内置 Kotlin、JDK 17 | 不添加 `org.jetbrains.kotlin.android` 插件 |
| SDK | minSdk 26 / targetSdk 36 / compileSdk 36 | 音频、录音、`SpeechRecognizer` 均可用；无需兼容低版本分支 |
| 依赖 | core-ktx 1.10.1、appcompat 1.6.1、material 1.10.0、gson 2.11.0（仅树模型解析）、recyclerview 1.3.2、lifecycle 2.6.2（viewmodel-ktx/runtime-ktx）、coroutines 1.7.3；测试 junit 4.13.2、androidx.test.ext:junit 1.1.5、espresso-core 3.5.1 | 任何新增依赖先入 `gradle/libs.versions.toml`，并在阶段设计中说明理由 |
| 质量设施 | 无 CI、无 lint baseline；release 通过根目录 `keystore.properties` 注入签名（密钥不入库，示例 `keystore.properties.example`） | 质量门槛靠本地命令执行；正式发布密钥由项目负责人替换 |
| 版本控制 | 仓库已进入 git 跟踪（基线 2 次提交、105 个文件）；`docs/temp*` 为 gitignore 的草稿 | 文档与代码同批提交 |
| 现状 | M0–M6 全部完成：版本 `1.1.0 (10100)`；7 个 Activity（6 个非启动页经 `ui/common/UpNavigableActivity` 支持 ActionBar 出栈返回）、练习页上一题/下一题与按题目 id 保留作答、`styles.xml` 字号层级、题目可选 `explanation`；JVM 单元测试 100 个；仪器测试 3 个（`HomeActivityTest`）；release 签名沿用本机 `release-keystore.jks`（密钥不入库、不可对外分发）；设备 `98895a454f43504c51` 完成三路径走查、浅/深与大字号逐页视觉核对、降级与性能实测 | 后续需求需另行立项；对外上架前先换正式密钥 |

## 阶段总览

| 阶段 | 名称 | 状态 | 核心交付物 | 计划文档 |
|---|---|---|---|---|
| M0 | 工程基线 | 已完成 | 可构建的 `:app` 骨架、版本目录、仓库规范 | 本文档（基线章节） |
| M1 | 听力练习闭环 | 已完成 | 首页、听力课程列表、播放器、题目、结果与进度 | [archive/plan/m1-listening-core.md](archive/plan/m1-listening-core.md) |
| M2 | 跟读与发音评分 | 已完成（评分暂缓，范围改为录制与回放） | 录音/回放、跟读页；评分管线、评分结果页、评分 Provider 抽象暂缓 | [archive/plan/m2-speaking-scoring.md](archive/plan/m2-speaking-scoring.md) |
| M3 | 打磨与发布准备 | 已完成（设备项由 M6 关闭） | 体验完善、性能与体积优化、发布物料与检查单 | [archive/plan/m3-polish-release.md](archive/plan/m3-polish-release.md) |
| M4 | 远程内容库与真实音频 | 已完成（验收含设备 3、4） | 远程库拉取/筛选/分页/缓存、远程 MP3 播放、远程 LRC 跟读 | [archive/plan/m4-remote-library.md](archive/plan/m4-remote-library.md) |
| M5 | 学习体验与练习导航 | 已完成 | 层级返回、题目前后切换、字号层级、题目解析 | [archive/plan/m5-learning-experience.md](archive/plan/m5-learning-experience.md) |
| M6 | 设备验收与 1.1.0 发布 | 已完成 | 设备走查与视觉核对、降级/性能实测、3 个仪器用例、已签名 1.1.0 发布 | [archive/plan/m6-device-release.md](archive/plan/m6-device-release.md) |

## 阶段依赖

```mermaid
flowchart LR
    M0[M0 工程基线] --> M1[M1 听力闭环]
    M1 --> M2[M2 跟读录制与回放]
    M2 --> M3[M3 打磨发布]
    M3 --> M4[M4 远程内容库]
    M4 --> M5[M5 学习体验]
    M5 --> M6[M6 设备验收与发布]
    M3 -. 未覆盖的设备验收项 .-> M6
    M4 -. 播放器与内容库 .-> M6
```

依赖说明：

- M4 的远程播放必须扩展既有 `AudioPlayerProvider` / `MediaPlayerAudioPlayer`，不得另起一套播放逻辑；远程 LRC 复用 `LrcParser` 与 `ShadowingSegmentResolver`。
- M5 只改导航、练习状态与展示层；除可选 `explanation` 字段外不改变课程数据契约。
- M6 依赖 M4、M5 的功能稳定，并集中关闭 M3 记录的设备相关未覆盖项；设备缺失时不得置为已完成；签名沿用现有本机 `release-keystore.jks`，该密钥不可对外分发（对外上架前必须更换，换后已安装用户需卸载重装）。
- 发音评分不属于 M4–M6 的依赖链，见下节。

## 暂缓与待定项

### 发音评分（负责人已决定暂缓）

- 状态：**暂缓**，不是遗漏。2026-11-15 由项目负责人确认：M2 只交付录制与回放，评分不在当前路线图内。
- 保留契约：M2 的 `accuracy` / `completeness` 字段语义与「逐词可解释」要求仍是未来实现的唯一口径（[m2 计划](archive/plan/m2-speaking-scoring.md)）。
- 暂缓任务：M2-3 评分领域模型、M2-4 文本对齐、M2-5 评分 Provider、M2-7 评分结果页与历史；M2-6 已交付跟读 UI 与状态机（无识别/评分阶段）。
- 重启条件（需负责人决策后才进入路线图）：确定评分来源（系统 `SpeechRecognizer` / 云端评测 / 本地模型）、离线可用性、单次成本与隐私处理方式。
- 重启前不得新增评分 UI、分数文案或评分依赖。

### 低优先级待定（不在 M4–M6）

| 项 | 状态 | 说明 |
|---|---|---|
| ViewBinding 迁移 | 暂缓 | `findViewById` 维持现状；等页面数量或维护成本出现证据再评估，禁止 Compose |
| 多模块化 | 非目标 | 单模块足够，拆分无收益 |
| 远程题库/自动出题 | 未立项 | 远程库只有音频、文本与 LRC，无题目/答案；自动生成质量不可控 |
| MP3 离线缓存 | 未立项 | M4 只做流式播放；断网时列表可读、音频报错 |

## 归档

M0–M6 阶段计划已归档至 [docs/archive/plan/](archive/plan/)，索引见 [archive/README.md](archive/README.md)。归档文档的历史结论与验收结果不改写；事实性错误可修正并追加变更记录。当前无进行中的阶段计划（`docs/plan/` 目录不存在，需新立项时创建）。

## 阶段准入与准出总则

| 关口 | 要求 |
|---|---|
| 准入（进入阶段） | 上一阶段准出项全部通过；本阶段计划文档已评审通过；数据/接口契约已写入文档 |
| 准出（结束阶段） | 阶段计划的"验收标准"逐条有证据；`assembleDebug`、`testDebugUnitTest`、`lintDebug` 全绿；文档已同步更新（见 [doc-update-policy.md](doc-update-policy.md)）；设备项未覆盖时只能标记「实现完成，验收未覆盖」 |

## 非目标（M0–M6 已交付范围）

以下内容不在 M0–M6 已交付范围内；后续是否纳入由新立项决定：

- 发音评分（暂缓，见上）、自动出题、远程题库。
- CI 流水线、应用商店上架与运营、灰度发布。
- Compose 迁移、多模块化、动态特性。
- 账号体系、社交、付费、收藏、多语言界面。
- 后台播放、音频焦点精细化、MP3 离线缓存。

日历排期（具体周次/日期）由项目负责人另行确定；本文档只定义顺序、依赖与判据。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-11 | 初版 | 建立 M0–M3 阶段划分与依赖 |
| 2026-11-11 | M1 完成 | M1 状态置为已完成；更新依赖现状（gson/recyclerview/lifecycle/coroutines）与仓库现状（4 个页面、播放器、进度、27 个单测） |
| 2026-11-12 | M2 部分交付 | M2 状态改为进行中（跟读录制与回放完成，评分暂缓）；更新现状基线（2 个跟读页面、`AudioRecord` 录音、LRC 分段、53 个单测） |
| 2026-11-13 | M3 进行中 | M3 状态改为进行中（视觉/状态/发布物料已落地，设备相关验收待补）；补版本 `1.0.0 (10000)` 与签名配置说明 |
| 2026-11-15 | M0–M3 收官归档 | M2/M3 置为已完成（记录评分暂缓与设备项未覆盖）；计划文档移至 docs/archive/plan/；新增归档索引 |
| 2026-11-15 | 新增 M4–M6 与审计修正 | 删除「M2 评分结果数据决定 M3 复习/统计」的失效依赖；新增远程内容库、体验完善、设备验收三阶段；评分明确记为负责人决定暂缓；现状补 git、`INTERNET`、仪器测试事实 |
| 2026-11-15 | M4 完成 | M4 状态置为已完成（验收 3、4 已在设备 `98895a454f43504c51` 通过）；现状更新为 7 个 Activity、`INTERNET`、远程库/播放/跟读与 91 个 JVM 单测 |
| 2026-11-15 | M5 完成 | M5 状态置为已完成；现状更新为 6 个非启动页出栈返回、练习前后切题与作答记录、字号层级、可选 `explanation` 与 100 个 JVM 单测；导航/切题/解析已用设备 `98895a454f43504c51` 走查 |
| 2026-11-15 | M6 完成并归档 | M6 置为已完成（设备走查 + 视觉核对 + 降级/性能实测 + 3 个仪器用例）；版本 `1.1.0 (10100)`，签名沿用本机 `release-keystore.jks`（不可对外分发）；M4–M6 计划移至 `docs/archive/plan/`，当前无进行中计划；修复 release R8 `packageScope` 引起的启动崩溃 |
| 2026-11-15 | 审计修正 | M3 状态改为「设备项由 M6 关闭」；「docs/plan/ 为空」改为目录不存在、无进行中计划，与仓库状态一致 |
