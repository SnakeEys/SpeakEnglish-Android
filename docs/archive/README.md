# 归档索引

本目录保存已完成版本的计划与验收证据。归档文档保留原始结论；历史结论与验收结果不改写，事实性错误可修正并在变更记录追加说明。

## 计划文档

| 版本 | 阶段 | 计划文档 | 说明 |
|---|---|---|---|
| 1.0.0 | M0 | — | 工程基线无独立计划文档，结果并入 1.0.0 |
| 1.0.0 | M1 | [plan/m1-listening-core.md](plan/m1-listening-core.md) | 听力练习闭环 |
| 1.0.0 | M2 | [plan/m2-speaking-scoring.md](plan/m2-speaking-scoring.md) | 跟读录制与回放；评分暂缓 |
| 1.0.0 | M3 | [plan/m3-polish-release.md](plan/m3-polish-release.md) | 打磨与发布物料；设备项由 M6 关闭 |
| 1.1.0 | M4 | [plan/m4-remote-library.md](plan/m4-remote-library.md) | 远程内容库、远程 MP3 播放与远程 LRC 跟读 |
| 1.1.0 | M5 | [plan/m5-learning-experience.md](plan/m5-learning-experience.md) | 导航、切题、字号层级与题目解析 |
| 1.1.0 | M6 | [plan/m6-device-release.md](plan/m6-device-release.md) | 设备验收、仪器测试与 `1.1.0 (10100)` 发布 |

## 版本验收证据

| 版本 | 文档 | 内容 |
|---|---|---|
| 1.1.0 | [versions/1.1.0/degradation-paths.md](versions/1.1.0/degradation-paths.md) | 网络、麦克风权限、识别服务缺失的降级演练结论 |
| 1.1.0 | [versions/1.1.0/performance-baseline.md](versions/1.1.0/performance-baseline.md) | 冷启动、录音内存与内容库加载的基线及实测值 |
| 1.1.0 | [versions/1.1.0/visual-audit.md](versions/1.1.0/visual-audit.md) | 页面 × 主题视觉核对、对比度计算与设备复核 |

## 1.2.x 定版快照

1.2.0–1.2.2 无独立验收证据文档，验收结论写在计划与 roadmap/bug-report 内；下表为 2026-11-17 审计修正后的原文副本（`1.2.2 (10202)` 含 BUG-002 修复），逐字节与 `docs/` 下同名文件一致。

| 版本 | 归档文档 | 对应源文件 | 内容 |
|---|---|---|---|
| 1.2.0 | [versions/1.2.x/1.2.0-library-home.md](versions/1.2.x/1.2.0-library-home.md) | `docs/plan/1.2.0-library-home.md` | 内容库首页与文章详情的范围、契约（含 `AudioPlayer` 位置采样扩展定义点）、里程碑 H1–H4、验收标准、U1–U5 裁决 |
| 1.2.1 | [versions/1.2.x/1.2.1-bugfixes.md](versions/1.2.x/1.2.1-bugfixes.md) | `docs/plan/1.2.1-bugfixes.md` | 1.2.0 的 8 条缺陷 BF1–BF8 任务拆解与 BF9 交付记录 |
| 1.2.2 | [versions/1.2.x/1.2.2-player-controls.md](versions/1.2.x/1.2.2-player-controls.md) | `docs/plan/1.2.2-player-controls.md` | 详情页播放控制区重构 PC1–PC6 任务拆解、目标布局与风险 |
| 1.2.x | [versions/1.2.x/roadmap.md](versions/1.2.x/roadmap.md) | `docs/roadmap.md` | 1.2.2 完成状态的 roadmap 定版快照 |
| 1.2.x | [versions/1.2.x/bug-report.md](versions/1.2.x/bug-report.md) | `docs/bug-report.md` | 缺陷与优化清单定版快照（BUG-002 已修复、BUG-001 待处理、OPT-001 待评估） |

跨版本契约（`AudioPlayer.currentPositionMs()`）的唯一定义点保留在 1.2.0 计划「3.3 位置采样与 LRC 高亮」；M1/M2 归档计划不改写，引用关系以本文索引为准。

当前无进行中计划。M0–M6 的计划归档到 `plan/`、验收证据归档到 `versions/<version>/`；1.2.x 起计划与 roadmap/bug-report 定版快照一并归档到 `versions/<version>/`（见上表）。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-15 | 初版 | 建立 M0–M3 归档索引 |
| 2026-11-15 | 指向新计划 | 增加 M4 起计划的入口说明；归档状态不变 |
| 2026-11-15 | 归档 M4–M6 | 新增 M4/M5/M6 三行；M3 的设备相关项记录为由 M6 关闭 |
| 2026-11-15 | 审计修正 | 将「`docs/plan/` 当前为空」改为目录不存在、无进行中计划 |
| 2026-11-15 | 版本化调整 | 索引按版本分组；新增 1.1.0 验收证据目录（含 visual-audit）；M0 不再链接 roadmap 基线章节 |
| 2026-11-17 | 归档 1.2.x | 新增 `versions/1.2.x/`：1.2.0/1.2.1/1.2.2 计划与 roadmap、bug-report 定版快照（`1.2.2 (10202)` 含 BUG-002 修复），逐字节复制、不改写原文；补跨版本契约（`currentPositionMs()`）定义点引用；归档规则补 1.2.x 起计划随版本目录归档 |
| 2026-11-17 | 同步审计修正 | 1.2.0/1.2.2 计划与 roadmap 按审计结论修正（BUG-002 播放器交接口径、125 用例、lint 26 warning、浅色截图口径），归档快照随之重同步，仍与 `docs/` 下同名文件逐字节一致；bug-report、1.2.1 计划无变化 |
