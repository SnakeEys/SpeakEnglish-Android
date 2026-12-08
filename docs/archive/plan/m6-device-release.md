# M6 计划：设备验收与 1.1.0 发布

> 状态：**已完成并归档**（2026-11-15）。上级文档：[roadmap.md](../../roadmap.md) · 流程规范：[development-process.md](../../development-process.md) · 前置阶段：[M4](m4-remote-library.md)、[M5](m5-learning-experience.md)

## 阶段目标

关闭 M3 遗留的设备相关验收项，补齐仪器测试与实测性能数据，并以已签名产物发布 `1.1.0` 版本。

## 起点事实（执行前实测，已修正初版描述）

- 真机 `98895a454f43504c51` 在线：SM-G9500 / `dreamqltezc` / Android 9（SDK 28）/ 1080×2220 / density 480；无 AVD、无 system-image，本阶段只用真机。
- 6 个非启动页 Activity 均为 `android:exported="false"`，`am start -n` 会抛 `SecurityException: ... not exported from uid`，页面进入只能由首页按钮点击驱动。
- 实际 7 个 Activity、8 类画面（练习页含答题态与答后解析/切题态）。
- `app/src/androidTest/` 原本无测试文件；本阶段新增 `HomeActivityTest`（3 用例）。
- 视觉与降级结论以设备现场核对为准，过程材料不纳入仓库。
- release 沿用仓库内 `release-keystore.jks`（gitignore，不入库；`CN=SpeakEnglish Local Verification`，口令 `localverify`），负责人决定 1.1.0 不更换密钥；该密钥不可对外分发。
- 发布版本 `1.1.0 (10100)`。

## 范围

**包含**

- 真机主路径走查（听力、跟读、内容库→跟读）。
- 视觉矩阵逐页核对（浅色/深色、大字号）与降级路径演练回填。
- 冷启动耗时、录音 6 轮内存、内容库加载三项实测数据回填。
- 仪器测试：启动 `HomeActivity` 验证入口可见，并验证两处导航。
- `1.1.0` 版本号、签名、release 产物校验、发布检查单与说明更新。
- M4/M5/M6 计划归档与 roadmap 状态更新。

**不包含**

- 应用商店上架、CI 流水线、灰度发布、模拟器环境。
- 新增业务功能（发现缺陷按 M4/M5 任务规则修复，不加功能）。

## 任务拆解

| ID | 任务 | 产出 | 依赖 | 验收要点 | 结果 |
|---|---|---|---|---|---|
| M6-1 | 设备主路径走查 | 真机走查记录（命令、设备型号、系统版本、结果） | M4、M5 准出 | 听力闭环、跟读闭环、内容库→跟读三路径无崩溃；`logcat` 无 FATAL | 通过：三路径全部走通，`FATAL` 命中 0，`versionName=1.1.0` |
| M6-2 | 视觉与降级回填 | 更新 [visual-audit.md](../versions/1.1.0/visual-audit.md)、[degradation-paths.md](../versions/1.1.0/degradation-paths.md) | M6-1 | 8 类画面 × 浅/深色逐页核对通过；大字号无裁切；降级表逐项有结论 | 通过：8 类画面浅/深两轮 + 大字号 5 页现场核对，无裁切；降级第 2 条设备演练通过 |
| M6-3 | 性能实测 | 冷启动 `am start -W`、录音 6 轮后内存、内容库加载耗时 | M6-1 | 数值写入 [performance-baseline.md](../versions/1.1.0/performance-baseline.md)；标注设备与采集命令 | 通过：冷启动中位 280 ms；内容库首帧中位 85 ms；录音 6 轮 `TOTAL:` 76664 → 70362 KB |
| M6-4 | 仪器测试 | `app/src/androidTest/java/com/english/app/HomeActivityTest.kt` | M6-1 | `connectedDebugAndroidTest` 退出码 0；只断言入口与导航这类稳定契约 | 通过：3 用例 0 失败（入口可见、开始练习→课程列表、口语跟读→跟读列表） |
| M6-5 | 版本与签名 | `versionCode 10100` / `versionName 1.1.0`；沿用现有 `release-keystore.jks` 签名；发布说明 | M6-1..M6-4 | `assembleRelease` 成功；`apksigner verify` 退出码 0 且产物为已签名 `app-release.apk`；发布检查单更新为 1.1.0 | 通过：构建成功，DN `CN=SpeakEnglish Local Verification, O=SpeakEnglish, C=CN`，APK sha256 `feae2177…045bc7`（当前构建产物，重新构建会变化）；同时修复 release 启动崩溃（见下） |
| M6-6 | 归档与收尾 | M4–M6 计划移入 `docs/archive/plan/`；roadmap/README 状态更新 | M6-5 | 链接可解析；归档索引与文档清单同步 | 通过：三份计划已归档，链接检查 `broken=0` |

### 执行中发现并修复的缺陷

`1.1.0` 首次 `assembleRelease` 的产物在真机安装后启动即崩：

```
Unable to get provider androidx.startup.InitializationProvider:
java.lang.NoClassDefFoundError: Failed resolution of: Lkotlin/collections/h;
```

根因是 `app/build.gradle.kts` 中 `release.optimization.packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")`：只让这三个包参与 R8 缩减，导致引用关系被裁断。修复为不限定 `packageScope`（`optimization { enable = true }`），全应用参与缩减/混淆；重新构建后启动正常，APK 体积 2.79 MB → 1.46 MB。修复依据与「不要退回该写法」的告诫已写入 `app/src/main/keepRules/rules.keep` 第 4 条。

## 设备走查记录

- 设备：`SM-G9500`（`dreamqltezc`），Android 9 / SDK 28，分辨率 1080×2220，density 480。
- 安装：`adb install -r app/build/outputs/apk/release/app-release.apk`（覆盖安装；`versionName=1.1.0`）。
- 驱动方式：`am start -n com.english.app/.ui.home.HomeActivity` 只用于首页，其余页面由首页按钮点击进入（非导出限制）；坐标来自 `uiautomator dump` 的 `bounds` 中心。
- 主题切换：`adb shell cmd uimode night yes|no` 在该机被 `mNightModeLocked=true` 拦截，需经「设置 → 显示 → 夜间模式 → 立即启用」切换（设备实测）。
- 字号：`adb shell settings put system font_scale 1.0|1.3`，结束后恢复 `0.9`。

| 路径 | 实际操作 | 结果 |
|---|---|---|
| 听力闭环 | 首页「开始练习」→「日常问候」→「播放」（按钮变「暂停」，占位音频约 2 s 后恢复）→ 选「Good morning」→「提交答案」（出现「回答正确」+「解析：…」）→「下一题」→ 听写题输入后提交（显示「回答错误，正确答案：How are you」）→「下一题」→ 选答 →「查看结果」 | 通过，结果页 `67 分 / 答对 2 / 3 题` |
| 跟读闭环 | 首页「口语跟读」→「日常问候」→「重播示范」→「点击/长按跟读」→「正在录音，点击结束」→「录音完成」→「回放我的录音」（按钮变「停止回放」） | 通过 |
| 内容库→跟读 | 首页「内容库」→ 等「全部」→ 点远程条目 `2025-03-18 [Health and Lifestyle] Wilbur and Orville Wright_ The First Airplane` → 自动播放示范（「正在播放示范…」）→ 跟读录音 → 完成 | 通过（远程 LRC 38 段，远端音频可用） |

`logcat` 全程 `FATAL` 命中 0。

### 视觉核对范围（现场核对，无留存件）

按浅色、深色两轮逐页核对：首页、课程列表、练习（答题态与答后解析/切题态）、结果页、跟读列表、跟读页（含权限拒绝态）、内容库；另在 `font_scale=1.3` 下核对首页、课程列表、练习答后、跟读页、内容库五页。逐页结论写入 [visual-audit.md](../versions/1.1.0/visual-audit.md)。大字号核对结果：文本与按钮完整可见，无裁切、无重叠。

## 实测数值

采集设备：`SM-G9500 / Android 9 / SDK 28`，采集时安装的是 release `1.1.0`。

| 指标 | 数值 | 命令 |
|---|---|---|
| 冷启动 `TotalTime` | 280 / 314 / 270 ms，中位 280 ms | `adb shell am force-stop com.english.app` 后 `adb shell am start -W -n com.english.app/.ui.home.HomeActivity`（先热身 1 次，连测 3 次） |
| 内容库 Activity 首帧 | 113 / 81 / 85 ms，中位 85 ms | `adb shell am start -n …/ui.library.LibraryActivity` 不可用，取 `logcat` 的 `Displayed com.english.app/.ui.library.LibraryActivity` |
| 内容库 点击→内容出现 | 2304 / 2337 / 2365 ms，中位 2337 ms | 首页点「内容库」起计时，`uiautomator dump` 轮询到「全部」止；分辨率约 ±1 s，含 dump 轮询开销 |
| 录音 6 轮前后内存 | 76664 → 70362 KB（`dumpsys meminfo` 的 `TOTAL:` 行，即 Pss(KB) 合计；该机无 `TOTAL PSS` 字样） | 同一跟读段连续 6 轮「跟读/结束」，每轮后 `adb shell dumpsys meminfo com.english.app` |

结论：冷启动与内容库首帧在百毫秒级；内容库数据到达约 2 s 级；6 轮录音后内存未增长（低于测量前），未见泄漏迹象。

## 验收标准

1. `adb devices` 输出至少 1 台在线真机；走查记录包含设备型号、Android 版本、安装命令与三路径结果（证据：命令输出）。模拟器环境本阶段不使用。
2. 视觉核对覆盖：首页、课程列表、练习、结果、跟读列表、跟读页、内容库、题目解析/切题界面，浅色与深色各一轮；大字号下无裁切（结论见 [visual-audit.md](../versions/1.1.0/visual-audit.md)）。
3. 降级路径表三条全部有结论：无网络/远程音频、拒绝麦克风权限、识别服务缺失；每条含文案键与可恢复操作（设备执行，非静态推断）。
4. 冷启动 `TotalTime`、录音 6 轮后内存、内容库加载耗时均有实测值；与 M3 静态基线并列记录，不删除旧基线。
5. `connectedDebugAndroidTest` 退出码 0，至少 1 个用例通过（实际 3 个）。
6. `app-release.apk` 已签名且 `apksigner verify --print-certs` 退出码 0，产物名不为 `-unsigned`。负责人已决定沿用现有 `release-keystore.jks`（`CN=SpeakEnglish Local Verification, O=SpeakEnglish, C=CN`，与 1.0.0 同一证书）；该密钥口令 `localverify` 仅为 8 位且随本机文件保存，只可用于内部/测试分发，对外上架前必须更换为强口令密钥（换密钥后已安装用户需卸载重装）。
7. `assembleDebug`、`testDebugUnitTest`、`lintDebug`、`assembleRelease` 全部退出码 0；发布检查单版本号为 `1.1.0 (10100)`。
8. 文档：M4–M6 计划归档、roadmap 阶段状态、README 索引与发布说明全部更新，链接检查失败数 0。

## 风险与缓解

| 风险 | 影响 | 缓解 |
|---|---|---|
| 无设备 | 阶段无法准出 | 已确认真机在线；验收项不得以「应能通过」替代 |
| 沿用本机验证密钥 | 泄漏即可伪造同签名更新包，不可对外分发 | 已写入验收 6 与发布检查单；上架前更换密钥 |
| 远程内容在真实网络下失败（URL 编码、TLS、缓存） | 内容库主路径不可用 | 设备实测内容库与远程跟读均可用；失败按 M4 风险表修复 |
| 实测性能劣于基线 | 无法给优化判据 | 已记录设备与命令；劣化超过 20% 时登记为缺陷，不在本阶段做优化重构 |
| 验收期范围蔓延 | 发布延期 | 只修缺陷；本次仅为修复 release 启动崩溃而改构建配置，未加功能 |

## 文档同步

版本号、签名、设备证据、性能数值、降级结论变化后，必须同步更新本文档、[release-checklist.md](../../release-checklist.md)、[visual-audit.md](../versions/1.1.0/visual-audit.md)、[performance-baseline.md](../versions/1.1.0/performance-baseline.md)、[degradation-paths.md](../versions/1.1.0/degradation-paths.md)、[roadmap.md](../../roadmap.md)、README。规则见 [doc-update-policy.md](../../../../docs/doc-update-policy.md)。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-15 | 初版 | 定义设备验收、仪器测试、1.1.0 发布与归档 6 个任务与 8 条验收标准 |
| 2026-11-15 | 执行与回填 | 真机走查、浅/深与大字号逐页视觉核对、降级演练、性能实测完成；验收 6 按「沿用现有密钥」改写并附风险说明；修复 release R8 `packageScope` 导致的启动崩溃；M6 置为已完成 |
| 2026-11-15 | 归档 | 计划移入 `docs/archive/plan/`，相对链接深度修正为 `../../` |
| 2026-11-15 | 证据口径调整 | 视觉与降级结论以设备现场核对记录为准，过程材料不纳入仓库；验收 1、2 的证据表述同步改写 |
| 2026-11-15 | 审计修正 | 签名文件改为「本机根目录、gitignore」；APK sha256 更新为当前构建产物；体积口径按当时构建记录 |
