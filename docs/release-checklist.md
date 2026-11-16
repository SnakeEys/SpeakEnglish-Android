# 发布检查单（1.1.0）

> 适用范围：`1.1.0 (10100)`。本版本仅用于内部/测试分发，不对外发布；对外发布前需更换正式签名密钥并重新执行本检查单。
>
> 产物文件每次构建都会变化，本检查单不记录 APK 哈希与体积；只验证构建、签名配置、安装与运行结果。

## 1. 版本

- [x] `versionName` = `1.1.0`，`versionCode` = `10100`（`app/build.gradle.kts`）。
- [x] `app/build/outputs/apk/release/output-metadata.json` 为 `versionCode: 10100`、`versionName: "1.1.0"`。
- [x] 版本号符合 `major.minor.patch` 与 `major*10000 + minor*100 + patch` 策略。

## 2. 签名

- [x] 根目录 `keystore.properties` 存在且不入库；`.gitignore` 覆盖 `keystore.properties`、`release-keystore.jks`、`*.jks`、`*.keystore`。
- [x] `.\gradlew.bat :app:signingReport` 的 `release` 变体显示已配置签名。
- [x] release APK 已签名（`apksigner verify --print-certs` 退出码 0）。
- [ ] 对外发布前更换正式密钥；替换后已安装用户需卸载重装。

> 当前密钥为本机验证密钥 `CN=SpeakEnglish Local Verification`，口令弱且不入库，只可用于内部/测试分发；不得对外发布。

## 3. 构建

在仓库根目录执行：

```bat
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest
.\gradlew.bat assembleRelease
```

| 命令 | 结果（实测） |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL |
| `testDebugUnitTest` | BUILD SUCCESSFUL；100 个用例，0 失败 |
| `lintDebug` | BUILD SUCCESSFUL；0 errors / 22 warnings；无 `HardcodedText` |
| `connectedDebugAndroidTest` | BUILD SUCCESSFUL；3 用例，0 失败 |
| `assembleRelease` | BUILD SUCCESSFUL；产出已签名 `app-release.apk` |

## 4. 安装与运行

```bat
adb install -r app/build/outputs/apk/release/app-release.apk
```

设备：`98895a454f43504c51`（SM-G9500 / Android 9 / SDK 28），安装后 `versionName=1.1.0`。

- [x] 听力闭环：首页 → 课程列表 → 播放 → 作答 → 结果。
- [x] 跟读闭环：首页 → 跟读列表 → 示范播放 → 录音 → 回放。
- [x] 内容库→跟读：首页 → 内容库 → 远程条目 → 示范播放 → 录音 → 回放。
- [x] 全程 `logcat` 无 `FATAL`。
- [x] 浅色/深色、大字号与权限拒绝态已按 [visual-audit.md](archive/versions/1.1.0/visual-audit.md) 核对。

## 5. 已知问题与优化

已确认的缺陷与优化项统一由 [bug-report.md](bug-report.md) 追踪。本检查单不复制清单，也不收录 BACKLOG、明确暂缓或明确不做的内容。

## 6. 发布说明

> **SpeakEnglish 1.1.0**
>
> - 内容库：远程内容库、类目筛选、分页与离线缓存；条目可直接进入跟读。
> - 真实音频：内容库条目使用远端 MP3 流式播放，失败时按原因提示。
> - 跟读：远程条目按远端 LRC 分段；示范播放、录音、回放。
> - 练习：课程内前后切题，答后显示正确答案与解析。
> - 界面：层级返回、字号层级、深色模式与大字号。
> - 本版本仅内部/测试分发，签名不可对外。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-13 | 初版 | 记录 1.0.0 版本、签名、产物、命令与已知问题 |
| 2026-11-15 | 1.1.0 改版 | 版本、签名、构建、安装与发布说明更新为 1.1.0 结果 |
| 2026-11-15 | 版本化调整 | 移除阶段引用、APK 哈希/体积与详细产物校验；已知问题移入 bug-report；只保留构建、签名配置、安装与运行结论 |
