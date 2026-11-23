# 开发流程规范

## 适用范围

适用于 `:app` 单模块内的所有功能开发、修复与重构。版本划分见 [roadmap.md](roadmap.md)；已归档计划与验收证据见 [archive/README.md](archive/README.md)。

## 流程总览

```mermaid
flowchart TD
    A[需求提出] --> B[设计与评审]
    B --> C[实现]
    C --> D[自检与验证]
    D --> E[代码与文档评审]
    E --> F[合入主干]
    F --> G{版本准出?}
    G -- 否 --> A
    G -- 是 --> H[版本验收与归档]
```

每个环节都有明确的**准入条件**（开始前必须具备）与**准出条件**（结束前必须满足）。任一条件不满足则流程不前进，处置方式见对应小节。

## 1. 需求提出

- 产出：一条可判定的需求描述，包含用户场景、输入输出、验收标准、非目标。
- 准入：需求必须先进入 [roadmap.md](roadmap.md) 的 BACKLOG 或已确认版本目标；未立项需求不进本流程。立项时须按 [roadmap.md](roadmap.md) 的「迭代与版本类型约束」判定目标版本类型（小版本 / 补丁版本）：补丁版本不得包含功能流程变更。
- 准出：
  - 验收标准可被检查（能被测试、命令或人工核对判定），不含"体验良好""足够快"这类无法判定的表述。
  - 已标注是否触及数据结构变更（影响下一环节）。
- 数据流约束：需求必须说明数据从 UI → ViewModel → 仓库 → 数据源的方向，UI 不得直接访问数据源。

## 2. 设计与评审

- 产出：设计说明，写入对应版本文档的"任务拆解"或独立设计章节。
- 设计必须回答：分层归属（`ui/`、`data/`、`domain/`）、状态承载（ViewModel + 协程/`Flow`）、错误处理边界（明确异常或结果类型，不用 `null` 静默吞错）、资源与文案落点（`res/values/strings.xml`）。
- 新增依赖的额外要求：
  - 先在 `gradle/libs.versions.toml` 的 `[versions]`/`[libraries]` 声明，业务代码只写 `implementation(libs.…)`。
  - 设计文档必须写明引入理由、替代方案、体积/包体影响。
  - 禁止 Compose 相关依赖与 `buildFeatures.compose`；禁止添加 `org.jetbrains.kotlin.android` 插件。
- 准出：设计评审通过（评审依据见 [review-checklist.md](review-checklist.md)）；接口契约（方法签名、数据类字段、错误类型）已写入文档。

## 3. 实现

- 产出：源码、资源、单元测试。
- 编码约束：Kotlin 官方风格（4 空格缩进、尾随逗号、禁止通配符导入）、JDK 17 API 上限、View 体系 + ViewModel。
- 组件注册：新增 Activity/Fragment 同步在 `app/src/main/AndroidManifest.xml` 注册；启动页带 `MAIN`/`LAUNCHER` intent-filter。
- 资源约束：所有可见文案进 `strings.xml`；颜色进 `colors.xml`；主题同时维护 `values/themes.xml` 与 `values-night/themes.xml`。
- 准出：功能可在 debug 构建上跑通目标路径；新增/修改的逻辑有对应单元测试或明确的不可测原因。

## 4. 自检与验证

按改动范围执行**最窄且足够**的命令，全部在仓库根目录：

| 时机 | 命令 | 判定 |
|---|---|---|
| 每次改动后 | `.\gradlew.bat assembleDebug` | 退出码 0，无新增警告 |
| 触及逻辑 | `.\gradlew.bat testDebugUnitTest` | 全部用例通过 |
| 触及资源/Manifest/依赖 | `.\gradlew.bat lintDebug` | 无新增 Error |
| 触及真实 Android API（`Context`、传感器、`SpeechRecognizer`、`AudioRecord`） | `.\gradlew.bat connectedDebugAndroidTest` | 需设备/模拟器；连接设备时执行，未连接则记录为未覆盖 |

测试分层判据：纯逻辑写 JVM 单元测试（`app/src/test/…`，JUnit 4.13.2）；只有真实 Android API 才写仪器测试（`app/src/androidTest/…`，AndroidJUnitRunner + Espresso 3.5.1）。

准出：上述命令结果与"未覆盖项 + 原因"一起记录在评审请求中。项目当前无 CI，因此命令结果必须由开发者本地执行并附证据，不得以"应该能过"代替。

## 5. 代码与文档评审

- 评审依据：[review-checklist.md](review-checklist.md)（内容维度）、[doc-update-policy.md](doc-update-policy.md)（文档同步维度）。
- 评审必须回答：改动是否引入了第二条实现同一职责的路径（如两套播放器、两套网络层）。
- 准出：检查单逐项标记结论；不通过项已修复或已登记到对应版本文档的风险表。

## 6. 合入主干

- 合入前确认：Boundaries 之外无顺手改动（无关文件、格式化噪音、构建脚本无关调整）。
- 合入后确认：文档同步任务已完成或已登记（见 [doc-update-policy.md](doc-update-policy.md) 的触发事件表）。

## 7. 版本验收与归档

- 逐条核对版本目标的完成判据，每条附证据（命令输出、测试结果、页面核对说明）。
- 更新 [roadmap.md](roadmap.md) 的版本状态；未纳入本版本的遗留项进入 BACKLOG。
- 版本类型核对：归档前确认本版范围与版本类型一致（补丁版本只含优化与缺陷修复，且未改变当前小版本的功能流程）；不一致时不得归档，须转入小版本或回退。
- 归档：版本计划与验收证据移至 `docs/archive/`；历史结论与验收结果不改写，事实性错误可修正并追加变更记录；索引见 [archive/README.md](archive/README.md)。

## 常见偏离处置

| 偏离 | 处置 |
|---|---|
| 需求验收标准不可判定 | 退回需求环节补齐；不接受"先做再定义" |
| 设计引入未声明依赖 | 阻止合入，补齐版本目录声明与设计说明 |
| 本地命令无法执行（无设备/SDK 缺失） | 记录环境限制与未覆盖范围，由评审人决定是否放行 |
| 文档与实现不一致 | 以实现为准更新文档，并在文档变更记录中注明 |

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-11 | 初版 | 建立需求到发布全流程与准入门槛 |
| 2026-11-15 | 阶段引用更新 | 阶段归属由 M1–M3 改为 M4–M6；各阶段任务链接指向 `docs/plan/` 与 `docs/archive/plan/`；归档计划只读规则不变 |
| 2026-11-15 | M6 归档 | M4–M6 计划移入 `docs/archive/plan/`，适用范围句子改为「M0–M6 均已归档」 |
| 2026-11-15 | 审计修正 | 需求准入改为「先立项并归属新阶段」；M0–M6 已归档，当前没有可归属的进行中阶段 |
| 2026-11-15 | 版本化调整 | 正文的阶段表述改为版本/迭代；需求准入改为 BACKLOG 或已确认版本目标；验收章节改为版本验收与归档 |
| 2026-11-23 | 迭代约束引用 | 需求准入与版本验收两处引用 roadmap「迭代与版本类型约束」（补丁版本禁止功能流程变更）；流程环节本身未变 |
