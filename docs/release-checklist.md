# 发布检查单（M3-6 / M3-7）

发布前逐项核对并勾选；每项附实际命令与预期/实际结果。本文件随每次对外构建更新。

> 本版对应 `1.0.0 (10000)`。设备相关未覆盖项（第 5 节、第 6 节性能项）不在 M3 内关闭，转入 [M6 计划](plan/m6-device-release.md)；`1.1.0 (10100)` 发布时按 M6 更新第 1、2、3、4、7 节。

## 1. 版本号

- [x] `versionName` = `1.0.0`，`versionCode` = `10000`（`app/build.gradle.kts` 的 `defaultConfig`）。
- [x] 与 `android.build/outputs/apk/release/output-metadata.json` 一致（实测：`versionCode: 10000`、`versionName: "1.0.0"`）。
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
SHA-256: 84:8C:FE:F5:73:6A:CC:02:AF:D6:CC:F6:4E:05:71:A0:50:E5:E7:01:C4:EC:34:68:16:A1:10:A5:C2:19:C5:9E
Valid until: 2036年11月10日星期一
```

- [x] 产物签名校验（实测 `apksigner verify --print-certs`，退出码 0）：

```
Signer #1 certificate DN: CN=SpeakEnglish Local Verification, O=SpeakEnglish, C=CN
Signer #1 certificate SHA-256 digest: 848cfef5736acc02afd6ccf64e0571a050e5e701c4ec346816a110a5c219c59e
```

> 本机密钥口令为 `localverify`，**仅用于本机验证签名链路，不可用于分发**。正式发布必须由项目负责人用同一 `keystore.properties` 协议替换为正式密钥（格式见 `keystore.properties.example`）。

## 3. 产物路径

| 项 | 路径 / 值 |
|---|---|
| Release APK | `app/build/outputs/apk/release/app-release.apk`（已签名，非 `-unsigned`） |
| 产物元数据 | `app/build/outputs/apk/release/output-metadata.json` |
| 体积（实测） | 2 789 253 B（约 2.66 MiB） |
| R8 映射 | `app/build/outputs/mapping/release/mapping.txt` |
| lint 报告 | `app/build/reports/lint-results-debug.txt` |

## 4. 构建与质量命令

在仓库根目录执行：

```bat
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleRelease
.\gradlew.bat :app:signingReport
```

| 命令 | 结果（实测） |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL |
| `testDebugUnitTest` | BUILD SUCCESSFUL；53 个用例，0 失败 |
| `lintDebug` | BUILD SUCCESSFUL；`lint-results-debug.txt`：0 errors, 18 warnings；无 `HardcodedText` |
| `assembleRelease` | BUILD SUCCESSFUL；产出 `app-release.apk`（已签名） |
| `:app:signingReport` | release 变体签名信息见第 2 节 |

## 5. 安装与主路径

设备可用时执行：

```bat
adb uninstall com.english.app
adb install -r app/build/outputs/apk/release/app-release.apk
```

- [ ] M1 听力闭环：首页「开始练习」→ 课程列表 → 播放 → 作答 → 结果页。
- [ ] 跟读闭环：首页「口语跟读」→ 跟读列表 → 示范播放 → 录音 → 回放我的录音。

当前结果：**未覆盖（无连接设备）**（`adb devices` 为空，无 AVD）。命令已就绪，设备接入后按 [M6-1](plan/m6-device-release.md) 执行并回填。

## 6. 已知问题

1. 音频为占位资源 `assets/audio/placeholder_tone.wav`，非真实课程语音。
2. 远程 MP3 为流式播放，不缓存；断网或 URL 失效时音频不可用，提示「网络不可用或音频加载失败，请检查网络后重试」（`playback_error_network`），内容库在离线时展示缓存并提示 `library_stale_notice`。
3. 发音评分未实现（M2-3、M2-4、M2-5、M2-7 暂缓；M2-6 已交付跟读 UI），无识别服务依赖，见 [degradation-paths.md](degradation-paths.md)。
4. 冷启动耗时与录音内存峰值为静态基线，未实测，见 [performance-baseline.md](performance-baseline.md)。
5. release APK 使用本机验证密钥签名，不可分发。

## 7. 发布说明草案

> **SpeakEnglish 1.0.0**
>
> - 听力练习：课程列表、音频播放、选择题与听写题、结果与错题回顾，进度跨会话保留。
> - 口语跟读：示范句分段播放、录音跟读、回放自己的录音；有 LRC 的课程按字幕时间轴分段。
> - 统一加载/空态/错误态，播放失败按原因给出提示。
> - 支持系统深色模式。
> - 已知限制：发音评分尚未提供；远程音频暂不支持；当前音频为占位素材。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-13 | 初版 | 记录 1.0.0 版本、签名、产物、命令与已知问题 |
| 2026-11-15 | 范围澄清 | 设备相关未覆盖项转入 M6；修正评分暂缓任务范围为 M2-3/4/5/7（M2-6 已交付）；补变更记录表 |
| 2026-11-15 | M4 已知问题 | 远程音频改为流式播放并新增 `playback_error_network` 与离线缓存提示；同步已知问题第 2 条 |
