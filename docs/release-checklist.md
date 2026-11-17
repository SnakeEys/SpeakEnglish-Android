# 发布检查单（1.2.2）

> 适用范围：`1.2.2 (10202)`。本版本仅用于内部/测试分发，不对外发布；对外发布前需更换正式签名密钥并重新执行本检查单。
>
> 产物文件每次构建都会变化，本检查单不记录 APK 哈希与体积；只验证构建、签名配置、安装与运行结果。

## 1. 版本

- [x] `versionName` = `1.2.2`，`versionCode` = `10202`（`app/build.gradle.kts`）。
- [x] `app/build/outputs/apk/release/output-metadata.json` 为 `versionCode: 10202`、`versionName: "1.2.2"`。
- [x] 版本号符合 `major.minor.patch` 与 `major*10000 + minor*100 + patch` 策略。

## 2. 签名

- [x] 根目录 `keystore.properties` 存在且不入库；`.gitignore` 覆盖 `keystore.properties`、`release-keystore.jks`、`*.jks`、`*.keystore`。
- [x] release APK 已签名（`apksigner.bat verify --print-certs` 退出码 0；V2 Signer：`CN=SpeakEnglish Local Verification, O=SpeakEnglish, C=CN`，SHA-256 `848cfef5736acc02afd6ccf64e0571a050e5e701c4ec346816a110a5c219c59e`）。
- [ ] 对外发布前更换正式密钥；替换后已安装用户需卸载重装。

> 当前密钥为本机验证密钥，口令弱且不入库，只可用于内部/测试分发；不得对外发布。

## 3. 构建

在仓库根目录执行：

```bat
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest
.\gradlew.bat assembleRelease
```

| 命令 | 结果（2026-11-17 实测） |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL |
| `testDebugUnitTest` | BUILD SUCCESSFUL；125 个用例，0 失败 |
| `lintDebug` | BUILD SUCCESSFUL；0 errors / 26 warnings（`GradleDependency`、`NewerVersionAvailable`、`MergeRootFrame`、`ButtonStyle`、`UseKtx` 等，无 `HardcodedText`） |
| `connectedDebugAndroidTest` | BUILD SUCCESSFUL；5 个用例，0 失败（`HomeActivityTest` 1、`LibraryItemStoreTest` 4；设备需保持亮屏，否则 Activity 进入 STOPPED 会导致外壳断言失败） |
| `assembleRelease` | BUILD SUCCESSFUL；产出已签名 `app-release.apk` |

## 4. 安装与运行

```bat
adb install -r app/build/outputs/apk/release/app-release.apk
```

设备：`98895a454f43504c51`（SM-G9500 / Android 9 / SDK 28），安装后 `versionName=1.2.2`、`versionCode=10202`。

- [x] 冷启动进入内容库列表（类目 chips、行副标题「类目 · 日期」、可跟读图标、加载更多）。
- [x] 详情页：底部控制区 `播放/暂停 | 进度条 + 当前/总时长 | 跟读`；点击播放/暂停与拖动进度条生效。
- [x] 跟读返回后恢复播放：离开前在播则从原位置续播，离开前暂停则停在原位置（BUG-002 修复）。
- [x] 缓存写入 `files/{audio,text,lrc}`；断网时已缓存条目可用、未缓存条目显示空态。
- [x] 全程 `logcat` 无 `FATAL`。
- [x] 深色主题按截图核对；设备夜间模式被系统锁定（`mNightModeLocked=true`），浅色配色以 `res/values/` 显式取值为准。

> 验收完成后设备已重装 debug 变体用于开发；上表为 release 产物安装时的结论。

## 5. 已知问题与优化

已确认的缺陷与优化项统一由 [bug-report.md](bug-report.md) 追踪（当前：`BUG-001` 低 / 待处理，`OPT-001` 中 / 待评估）。本检查单不复制清单，也不收录 BACKLOG、明确暂缓或明确不做的内容。

## 6. 发布说明

> **SpeakEnglish 1.2.2**
>
> - 首页：内容库列表成为首页；类目筛选、分页、标题剥离、可跟读图标。
> - 详情页：折叠标题、LRC 高亮随播放推进、底部控制区（播放/暂停、可拖动进度条、`当前 / 总时长`、跟读入口）。
> - 播放：跟读页返回后按离开前状态恢复播放与进度（修复「返回后点播放无声」）。
> - 缓存与离线：手动缓存文本/音频/LRC；已缓存条目断网仍可阅读、播放、跟读。
> - 主题：浅色/深色语义色板统一，详情页 AppBar 与首页一致。
> - 本版本仅内部/测试分发，签名不可对外。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-13 | 初版 | 记录 1.0.0 版本、签名、产物、命令与已知问题 |
| 2026-11-15 | 1.1.0 改版 | 版本、签名、构建、安装与发布说明更新为 1.1.0 结果 |
| 2026-11-15 | 版本化调整 | 移除阶段引用、APK 哈希/体积与详细产物校验；已知问题移入 bug-report；只保留构建、签名配置、安装与运行结论 |
| 2026-11-17 | 1.2.2 改版（审计修正） | 范围改为 `1.2.2 (10202)`；构建结果按实测更新（125 单元测试、lint 0 error / 26 warning、5 仪器测试）；补签名字节名与指纹、release 安装与首页渲染结论、BUG-002 回归项；修正 `HomeActivityTest` 的标题断言（首页 ActionBar 标题为应用名），仪器测试恢复全绿 |
