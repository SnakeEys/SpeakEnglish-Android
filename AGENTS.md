# 仓库指南（Repository Guidelines）

**SpeakEnglish**（`com.english.app`）：英语听力与口语练习 Android 应用。单模块、原生 View 体系（AppCompat + Material 2），Kotlin 开发。

## 架构与数据流

- 仅一个 Gradle 模块 `:app`；新增代码放在 `app/src/main/java/com/english/app/` 下。
- 采用 View 体系，**不是 Compose**；不要添加 Compose 相关依赖或 `buildFeatures.compose`。
- 建议按职责分层：

```
app/src/main/java/com/english/app/
├── ui/<screen>/     Activity/Fragment + ViewModel
├── data/            仓库、数据源
└── domain/          模型/用例（确有需要时）
```
- 如有必要，可按职责增加其它包，避免包嵌套过深，如`utils`。
- 数据流方向：UI → ViewModel → 仓库 → 数据源；UI 不直接访问数据源。
- 新增 Activity/Fragment 时同步在 `AndroidManifest.xml` 注册；启动页需带 `MAIN`/`LAUNCHER` intent-filter。

## 关键目录

| 路径 | 用途 |
|---|---|
| `app/src/main/java/com/english/app/` | 全部 Kotlin 源码，新建文件沿用此包路径 |
| `app/src/main/res/` | 资源：`values/`、`values-night/`、`drawable/`、`mipmap-*`、`xml/`；布局放 `res/layout/` |
| `app/src/main/keepRules/rules.keep` | AGP 9 风格的 R8 keep 规则 |
| `app/src/test/java/com/english/app/` | JVM 单元测试 |
| `app/src/androidTest/java/com/english/app/` | 设备/模拟器上的仪器测试 |
| `gradle/libs.versions.toml` | 所有版本号的唯一来源 |
| `gradle/wrapper/` | Gradle 9.6.0 wrapper |

## 开发命令

在仓库根目录使用（Windows，PowerShell 或 cmd）：

```bat
.\gradlew.bat assembleDebug              :: 构建 debug APK
.\gradlew.bat installDebug               :: 安装到已连接设备/模拟器
.\gradlew.bat testDebugUnitTest          :: JVM 单元测试
.\gradlew.bat connectedDebugAndroidTest  :: 仪器测试（需设备）
.\gradlew.bat lintDebug                  :: Android Lint
.\gradlew.bat clean
```

- 改动后至少执行 `assembleDebug`，并运行覆盖改动的最窄测试任务。
- `gradle.properties` 已开启配置缓存；修改构建脚本会使缓存失效，属正常现象。

## 代码规范与常用模式

- **语言/版本**：Kotlin，源码放在 `java/` 目录。JDK 17（`compileOptions` 与 IDE 字节码目标均为 17），不要使用更高版本 API，除非同步升级配置。
- **Kotlin 插件**：AGP 9.5.1 内置 Kotlin 支持，**不要**添加 `org.jetbrains.kotlin.android` 插件。
- **风格**：`kotlin.code.style=official` — 4 空格缩进、尾随逗号、禁止通配符导入。项目未配置 ktlint/detekt/spotless，遵循 Kotlin 官方风格并与相邻代码一致。
- **包名**：统一 `com.english.app`；Manifest 不写 `package`，命名空间由 `app/build.gradle.kts` 提供。
- **命名**：类 `PascalCase`，资源 `lower_snake_case`，View ID `camelCase`，测试类 `<被测对象>Test`，测试方法描述行为（如 `speechRecording_stopsOnSilence`）。
- **资源**：所有可见文案放 `res/values/strings.xml`，禁止硬编码；颜色放 `colors.xml`；主题需同时维护 `themes.xml` 与 `values-night/themes.xml`。
- **依赖管理**：先在 `gradle/libs.versions.toml` 的 `[versions]`/`[libraries]` 声明，再使用 `implementation(libs.…)`，禁止内联版本号。
- **异步与状态**：统一使用 `ViewModel` + 协程/`Flow`，避免回调嵌套；引入前在 version catalog 中添加 `kotlinx-coroutines` 与 `lifecycle-viewmodel-ktx`。
- **错误处理**：边界处使用明确的异常或结果类型，不要用 `null` 静默吞掉错误。

## 重要文件

| 文件 | 作用 |
|---|---|
| `app/build.gradle.kts` | 模块配置：SDK 版本、依赖、release 优化 |
| `gradle/libs.versions.toml` | 版本清单：AGP 9.5.1、core-ktx 1.10.1、appcompat 1.6.1、material 1.10.0、JUnit 4.13.2 |
| `app/src/main/AndroidManifest.xml` | 应用与组件声明：Activity、权限在此添加 |
| `settings.gradle.kts` | 工程名、模块、仓库镜像与 `FAIL_ON_PROJECT_REPOS` |
| `gradle.properties` | JVM 参数、配置缓存、Kotlin 代码风格 |
| `app/src/main/res/values/themes.xml` | `Theme.SpeakEnglish`，父主题 `Theme.MaterialComponents.DayNight.DarkActionBar`（Material 2，非 Material3） |
| `local.properties` | 本机 `sdk.dir`，已 gitignore，禁止提交 |

## 运行时与工具链

- **JDK**：17（Android Studio 自带 `jbr-17`）。
- **构建**：Gradle 9.6.0（wrapper 从腾讯镜像下载），AGP 9.5.1。
- **AGP 9 DSL**：按现有写法使用，不要改回旧语法：
  - `compileSdk { version = release(36) }`（不是 `compileSdk = 36`）
  - release 使用 `optimization { enable = true; packageScope = … }`（不是 `minifyEnabled`）
- **SDK**：compileSdk 36、minSdk 26、targetSdk 36。
- **仓库镜像**：使用阿里云 Maven 镜像 + `google()`/`mavenCentral()`；保持 `FAIL_ON_PROJECT_REPOS`，仓库只在 `settings.gradle.kts` 声明，不要改用 `mavenLocal()` 或下沉到模块脚本。
- 未配置 CI、lint 基线、release 签名；`assembleRelease` 产物未签名。

## 测试与质量

- **单元测试**：JUnit 4（`junit:junit:4.13.2`），位于 `app/src/test/…`，命令 `testDebugUnitTest`。
- **仪器测试**：`AndroidJUnitRunner`（见 `app/build.gradle.kts` 的 `testInstrumentationRunner`），依赖 `androidx.test.ext:junit:1.1.5` 与 Espresso 3.5.1，位于 `app/src/androidTest/…`，命令 `connectedDebugAndroidTest`（需设备/模拟器）。
- 纯逻辑用 JVM 单元测试；只有真实 Android API（Context、传感器、语音等）才写仪器测试。
- 质量门槛：`assembleDebug` + `lintDebug` + `testDebugUnitTest`。
