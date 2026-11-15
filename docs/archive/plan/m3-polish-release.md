# M3 计划：打磨与发布准备

> 状态：**已完成并归档**（2026-11-15）。设备相关验收项以「未覆盖（无连接设备）」记录，见 [release-checklist.md](../../release-checklist.md)。

上级文档：[roadmap.md](../../roadmap.md) · 前置阶段：[m2-speaking-scoring.md](m2-speaking-scoring.md)

## 阶段目标

把 M1+M2 的能力打磨到可对外交付的水平，并完成发布前必须的工程检查（体积、稳定性、文案、签名与版本策略）。

## 范围

**包含**

- 体验与视觉一致性（深色主题、空态/错误态、加载态）。
- 性能与包体：启动耗时、音频/录音内存占用、R8 `optimization` 与 `keepRules` 校验。
- 健壮性：无网络、无麦克风权限、识别服务缺失三类降级路径。
- 发布准备：版本号策略、release 产物检查、发布说明与检查单、签名方案落地。

**不包含**

- 新功能（新题型、新评分维度）——新需求另行立项。
- CI/CD 流水线（当前仓库无 CI，列为发布后事项）。
- 应用商店上架运营与合规申报。

## 任务拆解

| ID | 任务 | 产出 | 依赖 | 验收要点 |
|---|---|---|---|---|
| M3-1 | 视觉与主题一致性审查 | 全页面截图清单 + 修复项 | M2 准出 | `values/` 与 `values-night/` 主题成对且无硬编码颜色 |
| M3-2 | 全局状态设计 | 统一空态/错误态/加载态组件与文案 | M3-1 | 每类状态在 `strings.xml` 有对应文案，页面复用同一组件 |
| M3-3 | 启动与内存性能基线 | 静态性能基线记录（启动路径与录音内存） | M2 准出 | 冷启动主线程无 I/O 与解析；录音内存为常量级（给出算式）；运行时数值在无设备时标注未测量 |
| M3-4 | R8 与 keep 规则校验 | `app/src/main/keepRules/rules.keep` 的必需规则；`packageScope` 复核 | M3-3 | release 构建通过且已签名；M1 听力闭环与跟读「示范→录音→回放」在 release 产物上可用（无设备时标注未覆盖） |
| M3-5 | 降级路径演练 | 无网络（远程音频）/拒绝麦克风权限两场景的行为确认 | M3-2 | 两场景有明确文案与可恢复操作；识别服务缺失记为不适用并给出证据 |
| M3-6 | 版本与发布物料 | `versionCode`/`versionName` 策略、发布说明、发布检查单 | 全阶段 | 发布检查单逐项可勾选，含产物路径与验证命令 |
| M3-7 | 签名方案落地 | release 签名配置（不入库密钥） | M3-6 | `assembleRelease` 产出已签名 APK；密钥与口令不入仓库 |

## 版本策略

- `versionName` 采用 `major.minor.patch`（当前 `1.0.0`）。
- `versionCode` 采用 `major*10000 + minor*100 + patch`（当前 `1.0.0` → `10000`）。
- 每次对外构建必须同时递增 `versionCode` 与 `versionName`，改完同步 `app/build.gradle.kts`，并与 `docs/release-checklist.md` 第 1 节保持一致。

## 验收标准

1. 逐页面核对清单完成，深色/浅色主题下均无不可读文本；证据形式为 [visual-audit.md](../../visual-audit.md) 的逐页矩阵 + 对比度计算，设备可用时附截图。
2. 无网络（远程音频）与拒绝麦克风权限两场景各有一条可复现操作路径与对应文案；识别服务缺失一条标注不适用并附 `grep` 证据（见 [degradation-paths.md](../../degradation-paths.md)）。
3. release 构建 `.\gradlew.bat assembleRelease` 成功且产物已签名（`app-release.apk`）；安装后 M1 听力闭环与跟读录制/回放可用，无设备时在 [release-checklist.md](../../release-checklist.md) 标注未覆盖。
4. `.\gradlew.bat assembleDebug`、`.\gradlew.bat testDebugUnitTest`、`.\gradlew.bat lintDebug` 在阶段末全部退出码 0，且 lint 无 Error。
5. `app/src/main/keepRules/rules.keep` 中每条 keep 规则都有注释说明其保护的对象与原因，无"预防性"兜底规则。
6. 版本号策略写入本文档「版本策略」章节，并与 `app/build.gradle.kts` 实际值一致（当前 `1.0.0` / `10000`）。
7. 发布检查单包含：版本号、签名、产物路径、lint/测试结果、已知问题列表。

## 风险与缓解

| 风险 | 影响 | 缓解 |
|---|---|---|
| 签名密钥管理缺失 | 无法产出可分发产物 | 密钥由项目负责人保管，配置通过本地属性注入，仓库只保留示例占位说明 |
| R8 混淆破坏评分/识别调用 | release 专属崩溃 | M3-4 在 release 产物上手动走通两条主路径，而非仅跑 debug |
| 性能基线无对照 | 优化无判据 | M3-3 先记录基线再改，改动前后对比同一指标 |
| 打磨期范围蔓延（顺手加功能） | 阶段无法收敛 | 新需求一律登记到下一阶段或新立项，不在本阶段实现 |

## 文档同步

版本策略、签名流程、发布检查单、`keepRules` 约定变化后，必须同步更新本文档与 [review-checklist.md](../../review-checklist.md)。规则见 [doc-update-policy.md](../../doc-update-policy.md)。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-11 | 初版 | 定义 7 个任务与 7 条验收标准 |
| 2026-11-13 | 修订验收依据 | 评分/识别未实现：M3-4/M3-5 验收改为当前能力范围；M3-3 改为静态分析；补版本策略与签名协议 |
| 2026-11-15 | 完成并归档 | 阶段结项：设备相关验收记为未覆盖；文档移至 docs/archive/plan/ |
