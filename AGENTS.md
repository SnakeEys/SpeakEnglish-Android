# 仓库指南（Repository Guidelines）

**SpeakEnglish**（`com.english.app`）：英语听力与口语练习 Android 应用。单模块、原生 View 体系（AppCompat + Material 2）、Kotlin 开发。

本仓库是多仓库项目中的 Android 子仓库，位于总仓库 `SpeakEnglish` 的 `SpeakEnglish-Android/` 目录下；跨仓库规则见总仓库的 `AGENTS.md` 与 `docs/cross-repo-process.md`。

本文件只放**项目级约束与文档索引**。开发流程、编码规则、命令与质量门槛由 `docs/` 下的规范承载，不在本文件重复。

## 工作方式

收到用户需求后不直接写代码，按 `docs/` 的规范链路推进：

| 阶段 | 依据文档 |
|---|---|
| 需求评审、版本类型判定、产出版本计划 | [docs/requirement-review-spec.md](../docs/requirement-review-spec.md) |
| 分支、实现、自检命令、合入主干 | [docs/development-process.md](docs/development-process.md) |
| 版本完成后的审计与归档 | [docs/audit-spec.md](../docs/audit-spec.md) |
| 当前版本状态与版本路线图 | [docs/roadmap.md](docs/roadmap.md) |
| APK 上架前检查（仅对外发布前读取） | [docs/release-checklist.md](docs/release-checklist.md) |
| 文档职责与更新建议 | [docs/doc-update-policy.md](../docs/doc-update-policy.md) |

- 没有评审通过的计划文档（`docs/plan/`）不开工；计划结构、编码规则、命令与判定全部以 `docs/` 为准。
- 需求评审、审计、文档政策、提交规范属于跨平台公共规范，权威副本在总仓库 `../docs/`；本仓库只保留命令、发布检查单与版本明细。
- `docs/archive/` 为只读归档，不参与常规流程。
- 本文件与 `docs/` 冲突时，以 `docs/` 为准。

## 项目约束

- 单模块 `:app`，包名 `com.english.app`，源码在 `app/src/main/java/com/english/app/`。
- 原生 View 体系（AppCompat + Material 2，非 Material3）；**禁止** Compose 相关依赖与 `buildFeatures.compose`。
- **禁止**添加 `org.jetbrains.kotlin.android` 插件（AGP 9.5.1 内置 Kotlin 支持）。
- JDK 17 API 上限；`compileSdk 36`、`minSdk 26`、`targetSdk 36`。
- 构建：Gradle 9.6.0 wrapper、AGP 9.5.1；AGP 9 DSL 写法固定——`compileSdk { version = release(36) }`、release 用 `optimization { enable = true; packageScope = … }`（不写 `minifyEnabled`）。
- 依赖版本只在 `gradle/libs.versions.toml` 声明，业务代码用 `implementation(libs.…)`，禁止内联版本号。
- 仓库只在 `settings.gradle.kts` 声明（阿里云镜像 + `google()`/`mavenCentral()`），保持 `FAIL_ON_PROJECT_REPOS`；禁止 `mavenLocal()` 与模块级 `repositories {}`。
- 不入库：`local.properties`（本机 `sdk.dir`）、`keystore.properties`、`*.jks`、`*.keystore`。
- 当前无 CI、无 lint 基线、release 产物未签名；质量门槛靠本地实测命令，明细见 `docs/development-process.md`。

## 关键路径

| 路径 | 用途 |
|---|---|
| `app/src/main/java/com/english/app/` | Kotlin 源码，新建文件沿用此包路径 |
| `app/src/main/res/` | 资源与布局：`values/`、`values-night/`、`layout/`、`drawable/`、`mipmap-*`、`xml/` |
| `app/src/main/AndroidManifest.xml` | 组件与权限声明 |
| `app/src/main/keepRules/rules.keep` | R8 keep 规则（AGP 9 风格） |
| `app/src/test/…`、`app/src/androidTest/…` | JVM 单元测试 / 仪器测试 |
| `gradle/libs.versions.toml` | 所有版本号的唯一来源 |
| `docs/` | 规范、流程与版本文档（本文件只做索引） |
