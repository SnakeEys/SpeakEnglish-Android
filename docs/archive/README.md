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

当前无进行中计划；新版本计划建立后按版本归档到 `plan/`，验收证据归档到 `versions/<version>/`。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-15 | 初版 | 建立 M0–M3 归档索引 |
| 2026-11-15 | 指向新计划 | 增加 M4 起计划的入口说明；归档状态不变 |
| 2026-11-15 | 归档 M4–M6 | 新增 M4/M5/M6 三行；M3 的设备相关项记录为由 M6 关闭 |
| 2026-11-15 | 审计修正 | 将「`docs/plan/` 当前为空」改为目录不存在、无进行中计划 |
| 2026-11-15 | 版本化调整 | 索引按版本分组；新增 1.1.0 验收证据目录（含 visual-audit）；M0 不再链接 roadmap 基线章节 |
