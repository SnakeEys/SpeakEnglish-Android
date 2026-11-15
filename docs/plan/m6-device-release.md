# M6 计划：设备验收与 1.1.0 发布

> 状态：**未开始**。上级文档：[roadmap.md](../roadmap.md) · 流程规范：[development-process.md](../development-process.md) · 前置阶段：[M4](m4-remote-library.md)、[M5](m5-learning-experience.md)

## 阶段目标

关闭 M3 遗留的设备相关验收项，补齐仪器测试与实测性能数据，并以正式签名产出可对外分发的 `1.1.0` 版本。

## 起点事实

- `adb devices` 为空、无 AVD，M3 的安装走查、截图、降级演练、性能实测均为「未覆盖（无连接设备）」。
- `app/src/androidTest/` 无测试文件，`connectedDebugAndroidTest` 当前没有可执行用例。
- `docs/evidence/` 目录不存在，[visual-audit.md](../visual-audit.md) 的截图命令尚无落盘目标。
- release 使用本机验证密钥（`localverify`），不可分发；正式密钥由项目负责人提供。
- 当前版本 `1.0.0 (10000)`；按 M3 版本策略，`1.1.0` 对应 `versionCode = 10100`。

## 范围

**包含**

- 至少一台真机上的主路径走查（听力、跟读、内容库）；有模拟器时补充第二个环境。
- 视觉矩阵截图（浅色/深色、大字号）与降级路径演练回填。
- 冷启动耗时、录音内存峰值、内容库加载三项实测数据回填。
- 至少 1 条仪器测试：启动 `HomeActivity` 并验证入口可见。
- `1.1.0` 版本号、正式签名、release 产物校验、发布检查单与说明更新。
- M4/M5/M6 计划归档与 roadmap 状态更新。

**不包含**

- 应用商店上架、CI 流水线、灰度发布。
- 新增业务功能（发现缺陷按 M4/M5 任务规则修复，不在本阶段加功能）。
- 正式签署不可用时的「先发后补」；密钥缺失则发布阻塞。

## 任务拆解

| ID | 任务 | 产出 | 依赖 | 验收要点 |
|---|---|---|---|---|
| M6-1 | 设备主路径走查 | 真机 + 模拟器走查记录（命令、设备型号、系统版本、结果） | M4、M5 准出 | 听力闭环、跟读闭环、内容库→跟读三路径无崩溃；`logcat` 无 FATAL |
| M6-2 | 视觉与降级回填 | `docs/evidence/m6/` 截图；更新 [visual-audit.md](../visual-audit.md)、[degradation-paths.md](../degradation-paths.md) | M6-1 | 6 个既有页面 + M4/M5 新页面 × 浅/深色均有截图；降级表逐项「通过」 |
| M6-3 | 性能实测 | 冷启动 `am start -W`、录音 6 轮后 PSS、内容库加载耗时 | M6-1 | 数值写入 [performance-baseline.md](../performance-baseline.md)；标注设备与采集命令 |
| M6-4 | 仪器测试 | `app/src/androidTest/` 冒烟用例 | M6-1 | `connectedDebugAndroidTest` 退出码 0；用例只断言入口与导航这类稳定契约 |
| M6-5 | 版本与签名 | `versionCode 10100` / `versionName 1.1.0`；正式密钥签名；发布说明 | M6-1..M6-4 | `assembleRelease` 成功；`apksigner verify` 通过；发布检查单更新为 1.1.0 |
| M6-6 | 归档与收尾 | M4–M6 计划移入 `docs/archive/plan/`；roadmap/README 状态更新 | M6-5 | 链接可解析；归档索引与文档清单同步 |

## 验收标准

1. `adb devices` 输出至少 1 台在线真机；走查记录包含设备型号、Android 版本、安装命令与三路径结果（证据：命令输出 + 截图文件名）。使用模拟器时追加第二份记录。
2. 浅色/深色截图覆盖：首页、课程列表、练习、结果、跟读列表、跟读页、内容库、题目解析/切题界面；大字号下无裁切（证据：`docs/evidence/m6/`）。
3. 降级路径表三条全部有结论：无网络/远程音频、拒绝麦克风权限、识别服务缺失；每条含文案键与可恢复操作（设备执行，非静态推断）。
4. 冷启动 `TotalTime`、录音 6 轮后 `TOTAL PSS`、内容库加载耗时均有实测值；与 M3 静态基线并列记录，不删除旧基线。
5. `connectedDebugAndroidTest` 退出码 0，至少 1 个用例通过。
6. `app-release.apk` 已签名且 `apksigner verify --print-certs` 退出码 0；证书不是 `CN=SpeakEnglish Local Verification` 的本机验证密钥（正式密钥由负责人提供）。
7. `assembleDebug`、`testDebugUnitTest`、`lintDebug`、`assembleRelease` 全部退出码 0；发布检查单版本号为 `1.1.0 (10100)`。
8. 文档：M4–M6 计划归档、roadmap 阶段状态、README 索引与发布说明全部更新，链接检查失败数 0。

## 风险与缓解

| 风险 | 影响 | 缓解 |
|---|---|---|
| 无设备/无模拟器 | 阶段无法准出 | 提前准备 1 台真机（minSdk 26 以上）+ 1 个 AVD；验收项不得以「应能通过」替代 |
| 正式签名密钥未提供 | 无法分发 | 负责人提供 `keystore.properties` 与密钥；缺失则 M6-5 阻塞，保持 1.0.0 状态 |
| 远程内容在真实网络下失败（URL 编码、TLS、缓存） | 内容库主路径不可用 | M6-1 使用移动网络与 Wi-Fi 各走查一次；失败按 M4 风险表修复 |
| 实测性能劣于基线 | 无法给优化判据 | 记录设备与命令；劣化超过 20% 时登记为缺陷，不在本阶段做优化重构 |
| 验收期范围蔓延 | 发布延期 | 只修缺陷；新需求登记到下一阶段 |

## 文档同步

版本号、签名、设备证据、性能数值、降级结论变化后，必须同步更新本文档、[release-checklist.md](../release-checklist.md)、[visual-audit.md](../visual-audit.md)、[performance-baseline.md](../performance-baseline.md)、[degradation-paths.md](../degradation-paths.md)、[roadmap.md](../roadmap.md)、README。规则见 [doc-update-policy.md](../doc-update-policy.md)。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-15 | 初版 | 定义设备验收、仪器测试、1.1.0 发布与归档 6 个任务与 8 条验收标准 |
