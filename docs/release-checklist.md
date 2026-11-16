# 发布检查单（M3-6 / M3-7，M6 更新至 1.1.0）

发布前逐项核对并勾选；每项附实际命令与预期/实际结果。本文件随每次对外构建更新。

> 本版对应 `1.1.0 (10100)`。设备相关项（第 5 节）与性能实测已在 M6 于真机 `98895a454f43504c51` 完成；详见 [archive/plan/m6-device-release.md](archive/plan/m6-device-release.md)。

## 1. 版本号

- [x] `versionName` = `1.1.0`，`versionCode` = `10100`（`app/build.gradle.kts` 的 `defaultConfig`）。
- [x] 与 `app/build/outputs/apk/release/output-metadata.json` 一致（实测：`versionCode: 10100`、`versionName: "1.1.0"`）。
- [x] 与 [archive/plan/m3-polish-release.md](archive/plan/m3-polish-release.md)「版本策略」一致：`versionName = major.minor.patch`，`versionCode = major*10000 + minor*100 + patch`。

## 2. 签名

- [x] 根目录存在 `keystore.properties`（本机文件，不入库）。
- [x] 密钥文件与口令不入库：`.gitignore` 含 `/keystore.properties`、`/release-keystore.jks`、`*.jks`、`*.keystore`；仓库内只有占位示例 `keystore.properties.example`。
- [x] `.\gradlew.bat :app:signingReport` 的 `release` 变体输出（实测）：

```
Variant: release
Config: release
Store: D:\WorkSpace\AndroidStudioProjects\SpeakEnglish\release-keystore.jks
Alias: speakenglish
SHA1: A5:7B:DB:27:F8:F7:F0:58:23:E8:A1:02:8E:FB:9C:FE:17:6C:57:A3
SHA-256: 84:8C:FE:F5:73:6A:CC:02:AF:D6:CC:F6:4E:05:71:A0:50:E5:E7:01:C4:EC:34:68:16:A1:10:A5:C2:19:C5:9E
```

- [x] 产物签名校验（实测 `apksigner verify --print-certs`，退出码 0）：

```
Signer #1 certificate DN: CN=SpeakEnglish Local Verification, O=SpeakEnglish, C=CN
Signer #1 certificate SHA-256 digest: 848cfef5736acc02afd6ccf64e0571a050e5e701c4ec346816a110a5c219c59e
```

- [x] 证书与 `1.0.0` 相同（同一 `release-keystore.jks`，有效期至 2036-11-10），因此 `1.0.0` → `1.1.0` 可覆盖升级，无需卸载。

> **分发限制（必须保留）**：该密钥口令为 `localverify`（8 位、随本机文件保存），泄漏即可伪造同签名更新包。项目负责人已决定 `1.1.0` 沿用此密钥，用于内部/测试分发；**对外上架前必须替换为强口令密钥**，替换后已安装用户需卸载重装（签名变更）。正式密钥格式见 `keystore.properties.example`。

## 3. 产物路径

| 项 | 路径 / 值 |
|---|---|
| Release APK | `app/build/outputs/apk/release/app-release.apk`（已签名，非 `-unsigned`） |
| 产物元数据 | `app/build/outputs/apk/release/output-metadata.json` |
| 体积（实测） | 1 457 703 B（约 1.39 MiB） |
| APK SHA-256（当前产物实测） | `feae2177419effbe79667188b690f596fad37f6001ea2d069e672af270045bc7` |
| R8 映射 | `app/build/outputs/mapping/release/mapping.txt` |
| lint 报告 | `app/build/reports/lint-results-debug.txt` |

体积从 `1.0.0` 的 2 789 253 B 降到 1 457 703 B：`release.optimization.packageScope` 限定为三个包时 R8 只能部分缩减，且会裁断引用导致启动崩溃（见第 6 节第 6 条）；改为全应用参与缩减后体积减半。

## 4. 构建与质量命令

在仓库根目录执行：

```bat
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest
.\gradlew.bat :app:signingReport
.\gradlew.bat assembleRelease
```

| 命令 | 结果（实测） |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL |
| `testDebugUnitTest` | BUILD SUCCESSFUL；100 个用例，0 失败 |
| `lintDebug` | BUILD SUCCESSFUL；`lint-results-debug.txt`：0 errors, 22 warnings；无 `HardcodedText` |
| `connectedDebugAndroidTest` | BUILD SUCCESSFUL；设备 SM-G9500 - 9；`com.english.app.HomeActivityTest` 3 用例，0 失败 |
| `assembleRelease` | BUILD SUCCESSFUL；产出 `app-release.apk`（已签名） |
| `:app:signingReport` | release 变体签名信息见第 2 节 |

仪器测试用例（`app/src/androidTest/java/com/english/app/HomeActivityTest.kt`）：`home_showsAllEntryButtons`、`home_startButton_opensLessonList`、`home_shadowingButton_opensShadowingList`；只断言入口可见与 Activity 跳转，不依赖异步数据。

## 5. 安装与主路径

```bat
adb install -r app/build/outputs/apk/release/app-release.apk
```

设备：`98895a454f43504c51`（SM-G9500 / Android 9 / SDK 28），`versionName=1.1.0`。

- [x] M1 听力闭环：首页「开始练习」→ 课程列表 →「播放」（按钮变「暂停」）→ 作答 →「提交答案」显示「回答正确」+ 解析 →「下一题」→ 听写题作答 →「查看结果」（`67 分 / 答对 2 / 3 题`）。
- [x] 跟读闭环：首页「口语跟读」→「日常问候」→「重播示范」→「点击/长按跟读」→「正在录音，点击结束」→「回放我的录音」。
- [x] 内容库→跟读：首页「内容库」→ 远程条目 → 示范自动播放 → 跟读录音完成。
- [x] 全程 `logcat` 无 `FATAL`。

视觉核对：8 类画面浅/深两轮、大字号 5 页、权限拒绝态已在设备逐页核对，结论见 [visual-audit.md](visual-audit.md)。

## 6. 已知问题

1. 本地课程音频为占位资源 `assets/audio/placeholder_tone.wav`，非真实课程语音；内容库条目的 MP3 为真实远端音频。
2. 远程 MP3 为流式播放，不缓存；断网或 URL 失效时音频不可用，提示「网络不可用或音频加载失败，请检查网络后重试」（`playback_error_network`），内容库在离线时展示缓存并提示 `library_stale_notice`。
3. 发音评分未实现（M2-3、M2-4、M2-5、M2-7 暂缓；M2-6 已交付跟读 UI），无识别服务依赖，见 [degradation-paths.md](degradation-paths.md)。
4. 性能已实测（冷启动中位 280 ms、内容库首帧中位 85 ms、点击→内容出现中位 2337 ms、录音 6 轮内存未增长），数值见 [performance-baseline.md](performance-baseline.md)；内容库数据到达约 2 s，是后续优化目标。
5. 签名沿用本机验证密钥 `localverify`，不可对外分发，见第 2 节。
6. `1.1.0` 首轮构建曾因 `release.optimization.packageScope` 限定三个包而在启动时崩溃（`NoClassDefFoundError: kotlin/collections/h`），现已改为全应用参与 R8 缩减；发布前必须安装 release APK 实测启动，不能只看构建成功。
7. 练习页提交后「提交」按钮文案变为「下一题」，与常驻的下一题按钮同屏重名（沿用 M5 设计），用户可能困惑。

## 7. 发布说明草案

> **SpeakEnglish 1.1.0**
>
> - 内容库：新增远程内容库，支持类目筛选、分页加载与离线缓存；条目可直接进入跟读。
> - 真实音频：内容库条目使用远端 MP3 流式播放，失败时按原因给出提示（网络不可用、URL 失效、资源缺失）。
> - 跟读：远程条目按远端 LRC 分段跟读；示范播放、录音、回放自己的录音。
> - 练习：课程内可前后切题，答后显示正确答案与解析；结果页保留错题回顾。
> - 界面：页面层级返回更符合预期；练习页字号层级统一；支持系统深色模式与大字号。
> - 已知限制：发音评分尚未提供；远程音频不缓存，断网不可播放；本地课程音频仍为占位素材。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-13 | 初版 | 记录 1.0.0 版本、签名、产物、命令与已知问题 |
| 2026-11-15 | 范围澄清 | 设备相关未覆盖项转入 M6；修正评分暂缓任务范围为 M2-3/4/5/7（M2-6 已交付）；补变更记录表 |
| 2026-11-15 | M4 已知问题 | 远程音频改为流式播放并新增 `playback_error_network` 与离线缓存提示；同步已知问题第 2 条 |
| 2026-11-15 | 1.1.0 改版 | 版本/签名/体积/SHA-256/命令结果/安装走查全部更新为 1.1.0 实测；补仪器测试 3 用例；补 release 启动崩溃与修复说明；发布说明改为 1.1.0 |
| 2026-11-15 | 证据口径 | 第 5 节设备证据改为「设备逐页核对 + visual-audit 结论」，过程材料不纳入仓库 |
| 2026-11-15 | 审计修正 | APK SHA-256 更新为仓库当前 `app-release.apk` 实测值 `feae2177…045bc7`（此前记录为旧构建） |
