# SpeakEnglish Roadmap

## 产品目标

构建一款英语口语学习应用，覆盖两条主线能力：

1. **听力练习**：播放英文音频/合成语音，配套题目检验理解程度，沉淀错题与进度。
2. **口语跟读**：播放示范句 → 用户录音跟读 → 系统对发音给出可解释的评分。

## 范围基线（仓库事实）

| 项 | 事实 | 对规划的含义 |
|---|---|---|
| 模块结构 | 单模块 `:app`，包名 `com.english.app` | 阶段内不拆模块；分层用包（`ui/`、`data/`、`domain/`） |
| UI 体系 | 原生 View（AppCompat 1.6.1 + Material 1.10.0，`Theme.MaterialComponents.DayNight.DarkActionBar`） | 禁止引入 Compose；新页面用 Activity/Fragment + ViewModel |
| 构建 | Gradle 9.6.0 wrapper、AGP 9.5.1 内置 Kotlin、JDK 17 | 不添加 `org.jetbrains.kotlin.android` 插件 |
| SDK | minSdk 26 / targetSdk 36 / compileSdk 36 | 音频、录音、`SpeechRecognizer` 均可用；无需兼容低版本分支 |
| 依赖 | core-ktx 1.10.1、appcompat 1.6.1、material 1.10.0、gson 2.11.0（仅树模型解析）、recyclerview 1.3.2、lifecycle 2.6.2（viewmodel-ktx/runtime-ktx）、coroutines 1.7.3；测试 junit 4.13.2、androidx.test.ext:junit 1.1.5、espresso-core 3.5.1 | 任何新增依赖先入 `gradle/libs.versions.toml`，并在阶段设计中说明理由 |
| 质量设施 | 无 CI、无 lint baseline；release 通过根目录 `keystore.properties` 注入签名（密钥不入库，示例 `keystore.properties.example`） | 质量门槛靠本地命令执行；正式发布密钥由项目负责人替换 |
| 现状 | M0–M3 全部完成：6 个 Activity（首页/课程列表/练习/结果/跟读列表/跟读页）、asset 课程 JSON、`MediaPlayer` 播放器、`AudioRecord` 录音 + WAV 回放、LRC/句子分段、统一状态组件、release 签名与版本 `1.0.0 (10000)`；评分未实现（M2 范围调整为录制与回放）；JVM 单元测试 53 个 | 后续评分另行立项；设备相关验收（截图/安装走查/降级演练）记录为未覆盖 |

## 阶段总览

| 阶段 | 名称 | 状态 | 核心交付物 | 计划文档 |
|---|---|---|---|---|
| M0 | 工程基线 | 已完成 | 可构建的 `:app` 骨架、版本目录、仓库规范 | 本文档（基线章节） |
| M1 | 听力练习闭环 | 已完成 | 首页、听力课程列表、播放器、题目、结果与进度 | [archive/plan/m1-listening-core.md](archive/plan/m1-listening-core.md) |
| M2 | 跟读与发音评分 | 已完成（评分暂缓，范围改为录制与回放） | 录音/回放、跟读页；评分管线、评分结果页、评分 Provider 抽象暂缓 | [archive/plan/m2-speaking-scoring.md](archive/plan/m2-speaking-scoring.md) |
| M3 | 打磨与发布准备 | 已完成（设备相关验收记录为未覆盖） | 体验完善、性能与体积优化、发布物料与检查单 | [archive/plan/m3-polish-release.md](archive/plan/m3-polish-release.md) |

## 阶段依赖

```mermaid
flowchart LR
    M0[M0 工程基线] --> M1[M1 听力闭环]
    M1 --> M2[M2 跟读评分]
    M2 --> M3[M3 打磨发布]
    M1 -. 复用播放组件 .-> M2
    M2 -. 评分结果数据 .-> M3
```

依赖说明：

- M1 的音频播放组件是 M2 示范句回放的唯一实现，M2 不得另起一套播放逻辑。
- M2 的评分结果结构决定 M3 的复习/统计展示，M3 不得改写评分语义。
- M1 与 M2 之间不设并行阶段：评分需要稳定的跟读目标句来源（课程数据模型）。

## 归档

M0–M3 阶段计划已归档至 [docs/archive/plan/](archive/plan/)，索引见 [archive/README.md](archive/README.md)。归档文档不再改写历史结论，仅追加变更记录。

## 阶段准入与准出总则

| 关口 | 要求 |
|---|---|
| 准入（进入阶段） | 上一阶段准出项全部通过；本阶段计划文档已评审通过；数据/接口契约已写入文档 |
| 准出（结束阶段） | 阶段计划的"验收标准"逐条有证据；`assembleDebug`、`testDebugUnitTest`、`lintDebug` 全绿；文档已同步更新（见 [doc-update-policy.md](doc-update-policy.md)） |

## 非目标

以下内容不在 M0–M3 范围内，除非另行立项：

- 多模块化改造、动态特性、Compose 迁移。
- 账号体系、社交、付费。
- 多语言界面（仅英文学习内容 + 中文界面文案）。
- CI 流水线搭建、应用商店上架运营。

日历排期（具体周次/日期）由项目负责人另行确定；本文档只定义顺序、依赖与判据。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-11 | 初版 | 建立 M0–M3 阶段划分与依赖 |
| 2026-11-11 | M1 完成 | M1 状态置为已完成；更新依赖现状（gson/recyclerview/lifecycle/coroutines）与仓库现状（4 个页面、播放器、进度、27 个单测） |
| 2026-11-12 | M2 部分交付 | M2 状态改为进行中（跟读录制与回放完成，评分暂缓）；更新现状基线（2 个跟读页面、`AudioRecord` 录音、LRC 分段、53 个单测） |
| 2026-11-13 | M3 进行中 | M3 状态改为进行中（视觉/状态/发布物料已落地，设备相关验收待补）；补版本 `1.0.0 (10000)` 与签名配置说明 |
| 2026-11-15 | M0–M3 收官归档 | M2/M3 置为已完成（记录评分暂缓与设备项未覆盖）；计划文档移至 docs/archive/plan/；新增归档索引 |
