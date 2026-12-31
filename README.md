# SpeakEnglish

## 项目介绍

英语口语学习应用，聚焦两件事：**看英文内容**、**跟读并获取发音反馈**。

当前版本：`2.5.3 (20503)`。

- 包名：`com.english.app`
- 形态：单模块 `:app`，原生 View 体系（AppCompat + Material 2，非 Compose），Kotlin
- 工具链：Gradle 9.6.0（wrapper）、AGP 9.5.1 内置 Kotlin、JDK 17
- SDK：minSdk 26 / targetSdk 36 / compileSdk 36

当前能力：

- **内容**：内容库列表页（类目筛选、分页加载、三态标识），文章详情页（折叠标题、正文随播放高亮、播放控制区、手动缓存）。
- **跟读**：可从任意选段开始，示范分段播放 → 录音 → 回放 → 端侧发音评分；结束前逐段校验完成情况，末段完成进入完成页（满宽动画区、奖杯、随机的完成提示、整篇评分、最高/最低选段，底部并排的重新跟读/回到首页）。
- **进度**：「我的」页面以最近跟读卡片与跟读历史卡片呈现：最近未完成记录可继续跟读，本月强度图按天显示日号并按「跟读次数 + 已完成文章数」双维度着色（两者兼有左右各半、图例两种主题可用）；强度图下「查看更多」可按年月日查看跟读记录、当天明细与当月完成/未完成篇数；首页与跟读历史的未完成条目显示已跟读选段/总选段。跟读进度、完成标记与最近练习时间本地持久化，杀进程后可恢复。
- **评分**：本地 ONNX 推理，输出整句分、原句按档位着色、评价与建议；由设置页开关控制，默认关闭。
- **离线**：已缓存文章断网仍可阅读、播放与跟读。

已知限制：

- 评分档位阈值未经校准，分数仅供实验参考。
- 仅支持 `arm64-v8a`。
- 模型来源仅实现「从安装包拷贝」；服务端下载为占位实现，未开放。
- 无 CI、无 lint baseline，质量门槛依赖本地命令执行。
- release 签名使用本机 `keystore.properties` 注入的**内部测试密钥**，不可用于对外分发；上架前必须更换（更换后已安装用户需卸载重装）。

## 如何使用

### 环境准备

1. JDK 17（Android Studio 自带的 `jbr-17` 即可）。
2. `local.properties` 写入本机 SDK 路径（`sdk.dir=…`），该文件不入库。
3. 首次构建会自动下载 Gradle 9.6.0 与依赖。

### 构建与安装

在仓库根目录执行：

```bat
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
```

release 构建需在仓库根目录提供 `keystore.properties`（参考 `keystore.properties.example`）：

```bat
.\gradlew.bat assembleRelease
```

### 本地发音模型

仓库不包含模型文件，release 构建也不需要模型。本地开发要使用评分能力时：

1. 将 `wav2vec2_espeak_int8.onnx`、`silero_vad.onnx`、`vocab.json`、`model_version.txt` 放入 `app/src/debug/assets/models/`（该目录不入库）。
2. 构建并运行 debug 包。
3. 在跟读页点击 ActionBar 右上角的模型环，确认后模型从安装包拷贝到应用私有目录，完成后自动为当前录音评分。

缺少模型时应用仍可正常使用：跟读页显示「发音评分未就绪」，示范、录音、回放与进度均不受影响。

### 首次使用

1. 启动后进入「文章」列表，选择一篇带跟读标记的文章。
2. 进入详情页可播放与缓存；点「跟读」进入跟读页。
3. 首次录音需授予麦克风权限；首次进入跟读页会询问是否开启发音评分。
4. 评分开关与模型状态可在「我的 → 设置」中调整。

## 目录结构

```text
app/src/main/java/com/english/app/   Kotlin 源码（ui/、data/、domain/）
app/src/main/res/                    资源：布局、字符串、颜色、主题（含 values-night/）
app/src/main/keepRules/rules.keep    R8 keep 规则
app/src/main/jniLibs/                espeak-ng 预编译库
app/src/main/cpp/                    espeak-ng JNI 封装与 CMake 配置
app/src/test/java/com/english/app/   JVM 单元测试
app/src/androidTest/java/…           仪器测试（需设备/模拟器）
gradle/libs.versions.toml            依赖与版本唯一来源
keystore.properties.example          release 签名配置模板
```

## 构建验证

在仓库根目录执行（Windows）：

| 命令 | 用途 | 判定 |
|---|---|---|
| `.\gradlew.bat assembleDebug` | 构建 debug APK | 退出码 0 |
| `.\gradlew.bat testDebugUnitTest` | JVM 单元测试 | 全部用例通过 |
| `.\gradlew.bat lintDebug` | Android Lint | 无新增 Error |
| `.\gradlew.bat connectedDebugAndroidTest` | 仪器测试 | 需连接设备或模拟器 |
| `.\gradlew.bat assembleRelease` | 构建 release APK | 需 `keystore.properties` |

纯逻辑使用 JVM 单元测试；只有依赖真实 Android API（`Context`、传感器、录音等）的路径才写仪器测试。

## 开源项目与模型相关引用

| 组件 | 用途 | 说明 |
|---|---|---|
| ONNX Runtime for Android | 端侧推理运行时 | 以 Maven 依赖引入，版本见依赖清单 |
| espeak-ng | 音素化与 G2P | 源码与预编译库随仓库分发（`app/src/main/cpp/`、`app/src/main/jniLibs/`） |
| Silero VAD | 语音活动检测 | 模型文件由开发者本地放置，不入库 |
| wav2vec2（量化） | 发音评测声学模型 | 模型文件由开发者本地放置，不入库 |
| Vosk（vosk-android 0.3.75） | 流式语音识别 | Apache 2.0，以 Maven 依赖引入 |
| vosk-model-small-en-us-0.15 | 英文小模型 | Apache 2.0，运行时下载，不入库 |

各上游项目的许可证与分发义务以官方发布为准；对外分发前需逐项核对并随包附上必要的许可声明。本仓库当前不包含统一的许可证文件。

## 历史版本

| 版本 | 主要内容 |
|---|---|
| 1.0.0 | 听力练习闭环、跟读录制与回放、发布准备 |
| 1.1.0 | 远程内容库、远程播放与跟读、设备验收与发布 |
| 1.2.0 | 内容库首页替换旧入口、文章详情页、手动缓存与离线 |
| 1.3.0 | 跟读进度持久化与恢复、首页三态与自动加载、底部双 TAB 与「我的」、跟读历史 |
| 2.0.0 | 端侧发音评测集成：模型落地、评分接入与展示 |
| 2.1.0 | 跟读底部固定操作栏、分段切换、完成动画收尾、设置页与评分开关 |
| 2.1.1 | 评分与回放并发、上下段常驻、麦克风图标与重试入口补丁 |
| 2.2.0 | 跟读任意选段、结束前逐段完成校验、总段数/完成状态/练习事件持久化 |
| 2.3.0 | 跟读完成页、2 秒礼花、奖杯、整篇评分与最高/最低选段、重新跟读/回到首页 |
| 2.4.0 | 我的页面卡片化、最近跟读、本月练习强度图与「更多」 |
| 2.5.0 | 跟读记录筛选页、月历着色与当天明细、当月统计、列表选段进度、刷新图标 |
| 2.5.1 | 「我的」卡片标题与内间距、强度图日号文本与空白格描边、跟读/完成双维度着色与单行双组图例 |
| 2.5.2 | 结果页按钮缩小并排且固定底部、动画区满宽紧贴 ActionBar、完成提示 6 条文案随机 |
| 2.5.3 | 列表进度文本独占一行并加大加粗（首页/跟读历史/按日筛选统一）、「更多」「查看更多」与筛选页年月水波纹收进控件 |
