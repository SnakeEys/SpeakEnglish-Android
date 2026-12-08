# 开发流程规范

## 适用范围

`:app` 单模块内的所有功能开发、修复与重构。

- 上游：[requirement-review-spec.md](../../docs/requirement-review-spec.md) 评审需求并产出版本计划文档，开发按该计划执行。
- 下游：[audit-spec.md](../../docs/audit-spec.md) 在版本完成后审计执行情况与证据。
- 本文只描述「计划已产出之后怎么干活」；版本状态见 [roadmap.md](roadmap.md)，上架前检查见 [release-checklist.md](release-checklist.md)（仅发布前读取）。

## 流程总览

```mermaid
flowchart TD
    A[需求评审 · requirement-review-spec] --> B[版本计划文档]
    B --> C[从 master 检出开发分支]
    C --> D[实现]
    D --> E[自检与验证]
    E --> F[合入主干]
    F --> G{版本完成审计 · audit-spec}
    G -- 不通过 --> D
    G -- 通过 --> H[归档与 roadmap 更新]
```

## 1. 开工前提

- 存在评审通过的计划文档 `docs/plan/<version>-<slug>.md`，含任务拆解（T1…）与验收标准（A-1…）。
- 版本类型（小版本 / 补丁版本）已按需求评审规范判定并写入计划。
- 没有计划文档的工作不开工；新冒出的需求先走需求评审，不在实现阶段顺手加。

## 2. 开分支

- 基准：`master` 的最新提交（即最新准出版本）。用户明确指定其它基线（如某个已准出的版本分支）时，按指定基线切出。
- 命名：`feat/<version>-<slug>`（如 `feat/2.6.0-model-download`）；缺陷修复用 `fix/<version>-<slug>`。分支名带版本号，便于与 [roadmap.md](roadmap.md) 对照。
- 检出后先跑一次 `.\gradlew.bat assembleDebug` 确认基线可构建，再动代码；基线不可构建先停下报告，不在坏基线上叠加改动。
- `master` 只接收合并，不直接在其上开发或提交。已存在同名远程分支时先确认归属，不复用他人分支。

## 3. 实现

- 分层：`ui/`（Activity/Fragment + ViewModel）、`data/`（仓库、数据源）、`domain/`（模型/用例）。数据流 UI → ViewModel → 仓库 → 数据源，UI 不直接访问数据源。
- 状态与异步：ViewModel + 协程/`Flow`，不用回调嵌套；错误在边界用明确的异常或结果类型，不用 `null` 静默吞掉。
- 编码：Kotlin 官方风格（4 空格缩进、尾随逗号、禁止通配符导入）、View 体系；语言与工具链版本上限见 `AGENTS.md`。
- 组件与资源：新增 Activity/Fragment 同步在 `app/src/main/AndroidManifest.xml` 注册；可见文案进 `strings.xml`，颜色进 `colors.xml`，主题同时维护 `values/themes.xml` 与 `values-night/themes.xml`。
- 依赖：新增依赖先在 `gradle/libs.versions.toml` 声明再用 `implementation(libs.…)`；工具链版本与各项禁止性约束见 `AGENTS.md`，本文件不重复。
- 提交：同一时刻同一个 git 分支只允许一个任务在途改动，任务完成即提交（按任务编号逐个提交，提交信息写明任务）；多分支并行不受该限制，但任务在某个分支开始后必须在该分支内提交完成；不夹带无关文件、格式化噪音与构建脚本调参。
- 准出：debug 构建上目标路径可跑通；新增/修改的逻辑有对应单元测试，或写明不可测原因。

## 4. 自检与验证

按改动范围执行**最窄且足够**的命令，全部在仓库根目录：

| 时机 | 命令 | 判定 |
|---|---|---|
| 每次改动后 | `.\gradlew.bat assembleDebug` | 退出码 0，无新增告警 |
| 触及逻辑 | `.\gradlew.bat testDebugUnitTest` | 全部用例通过 |
| 触及资源/Manifest/依赖 | `.\gradlew.bat lintDebug` | 无新增 error |
| 触及真实 Android API（`Context`、传感器、`AudioRecord` 等） | `.\gradlew.bat connectedDebugAndroidTest` | 需设备；未连接则记为未覆盖并写明原因 |

测试分层：纯逻辑写 JVM 单元测试（`app/src/test/…`，JUnit 4）；只有真实 Android API 才写仪器测试（`app/src/androidTest/…`）。

准出：命令结果与「未覆盖项 + 原因」随任务记录。项目无 CI，结果必须本地实测，不得以「应该能过」代替。

## 5. 合入主干

- 合入前确认：Boundaries 之外无顺手改动；计划中的任务与提交一一对应。
- 合入方式：`git merge --no-ff` 回 `master`，保留版本分支的合并点与本地分支（除非用户明确要求删除）。
- 补丁版本合入前再核对一次版本类型：只含优化与缺陷修复，未命中流程变更判据；不符则改判小版本或回退。
- 文档：按 [doc-update-policy.md](../../docs/doc-update-policy.md) 的建议同步（建议性，非逐条强制）。

## 6. 版本完成与归档

- 按 [audit-spec.md](../../docs/audit-spec.md) 逐项审计；审计不通过不得归档。
- 计划文档移入 `docs/archive/versions/<version>/`（唯一副本），并在 [archive/README.md](archive/README.md) 加索引行。
- 更新 [roadmap.md](roadmap.md)：版本状态、当前版本、路线图。
- 未纳入本版的需求不并入当前版本；需要继续做就走下一次需求评审。

## 常见偏离处置

| 偏离 | 处置 |
|---|---|
| 没有计划文档就开工 | 停下，先走需求评审产出计划 |
| 在 `master` 上直接开发或提交 | 停下，按 §2 从基线切出 `feat/<version>-<slug>` 分支后继续 |
| 分支基线落后于最新准出版本 | 不直接在旧基线叠加改动；与负责人确认后重建分支或先合入基线 |
| 实现中发现范围不足 | 记入计划文档的风险/偏差，由负责人裁定是否扩范围，不自行加需求 |
| 补丁版本混入流程变更 | 停止合入，改判小版本或回退 |
| 本地命令无法执行（无设备/SDK 缺失） | 记录环境限制与未覆盖范围，并在审计时显式声明 |
| 文档与实现不一致 | 以实现为准更新文档 |
