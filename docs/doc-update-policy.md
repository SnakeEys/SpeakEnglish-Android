# 文档更新与维护政策

## 目的

保证文档与仓库事实不漂移：任何使文档失效的代码/配置变更，都必须触发对应文档更新，且失效可被发现。

## 文档清单与归属

| 文档 | 归属阶段 | 主要内容 | 失效信号 |
|---|---|---|---|
| [roadmap.md](roadmap.md) | 全局 | 阶段划分、依赖、现状基线 | 阶段新增/合并/取消；技术栈基线变化 |
| [development-process.md](development-process.md) | 全局 | 需求到发布流程、质量门槛命令 | 构建任务名变化（AGP/Gradle 升级）；测试分层调整 |
| [archive/plan/m1-listening-core.md](archive/plan/m1-listening-core.md) | M1（已归档） | 听力闭环任务与验收 | 课程 schema、播放器接口变化 |
| [archive/plan/m2-speaking-scoring.md](archive/plan/m2-speaking-scoring.md) | M2（已归档） | 跟读与评分任务与契约 | 评分字段语义、Provider 接口、权限变化 |
| [archive/plan/m3-polish-release.md](archive/plan/m3-polish-release.md) | M3（已归档） | 打磨与发布准备 | 版本策略、签名方案、keep 规则约定变化 |
| [archive/plan/m4-remote-library.md](archive/plan/m4-remote-library.md) | M4（已归档） | 远程库契约、缓存语义、远程播放与跟读 | 远程库 schema、`PlayerError` 变体、缓存策略变化 |
| [archive/plan/m5-learning-experience.md](archive/plan/m5-learning-experience.md) | M5（已归档） | 导航、切题、字号、题目解析 | 课程 schema（`explanation`）、导航约定变化 |
| [archive/plan/m6-device-release.md](archive/plan/m6-device-release.md) | M6（已归档） | 设备验收、仪器测试、1.1.0 发布 | 版本号、签名、设备证据与性能数值更新 |
| [archive/README.md](archive/README.md) | 全局 | 归档索引与归档状态 | 计划文档归档/取消归档 |
| [visual-audit.md](visual-audit.md) | M3 建立，M6 回填 | 页面 × 主题检查矩阵、对比度计算、修复项 | 新增页面/布局、主题或颜色资源变化 |
| [performance-baseline.md](performance-baseline.md) | M3 建立，M6 实测回填 | 冷启动、录音内存与内容库加载基线 | 启动路径、录音实现、网络播放或采样参数变化 |
| [degradation-paths.md](degradation-paths.md) | M3 建立，M4/M6 更新 | 降级路径与文案 | 权限、网络/播放错误模型或识别能力变化 |
| [release-checklist.md](release-checklist.md) | M3 建立，M6 更新 | 版本、签名、产物与验证结果 | 版本号、签名配置或构建命令变化 |
| [review-checklist.md](review-checklist.md) | 全局 | 内容审核维度 | 新增审核维度（如无障碍、隐私） |
| [doc-update-policy.md](doc-update-policy.md) | 全局 | 本文档 | 文档清单增删 |

根目录 `README.md` 只承担入口职责：项目简介、当前状态摘要、构建命令、文档索引。它不承载细节，细节一律进 `docs/`。

## 触发事件矩阵

| 变更类型 | 必须更新的文档 |
|---|---|
| 升级 Gradle / AGP / JDK / SDK | roadmap.md（基线表）、development-process.md（命令与约束） |
| 新增/移除依赖 | roadmap.md（依赖现状）、对应阶段的计划（理由与替代方案） |
| 构建任务名或阈值变化 | development-process.md（质量门槛表） |
| 新增阶段或调整阶段顺序 | roadmap.md、相关计划文档的开头引用 |
| 修改跨阶段契约（播放器接口、评分字段、课程 schema） | 契约定义所在文档 + 引用它的计划文档 |
| 修改远程库 schema、缓存语义或播放错误模型 | archive/plan/m4-remote-library.md、roadmap.md、degradation-paths.md |
| 新增页面/模块 | 对应阶段计划的"任务拆解"与"验收标准" |
| 发布方式变化（签名、版本号策略） | archive/plan/m3-polish-release.md、release-checklist.md、archive/plan/m6-device-release.md、README.md（若影响构建命令） |
| 审核维度变化 | review-checklist.md |
| 文档增删 | doc-update-policy.md（清单表）、README.md（索引） |
| 计划文档归档或取消归档 | roadmap.md、README.md、doc-update-policy.md、archive/README.md |

## 更新流程

```mermaid
flowchart LR
    A[变更提交] --> B{是否命中触发矩阵}
    B -- 否 --> Z[无需更新]
    B -- 是 --> C[更新对应文档]
    C --> D[按 review-checklist 自检]
    D --> E[文档变更记录追加一行]
    E --> F[与代码同批评审]
```

规则：

1. 文档更新与代码变更**同批**评审，不允许"随后补文档"。
2. 每次实质修改在对应文档末尾"变更记录"表追加一行（日期、摘要、影响范围）。
3. 已归档阶段的历史结论与验收结果不改写；链接、路径、字段/接口、文案、命令等事实性错误可直接修正，并在变更记录追加一行说明修正原因。
4. 文档内容以仓库事实为准；文档与实现冲突时，先改文档说明现状，再讨论是否改实现。

## 失效识别与校验

文档失效的四个可机检信号（阶段验收前与每次文档变更后执行）：

| 信号 | 检查方式 | 判据 |
|---|---|---|
| 死链 | 解析文档内相对链接，检查目标存在 | 失败数 = 0 |
| 占位符残留 | 扫描未完成标记 | 命中数 = 0 |
| 图表破损 | 统计 Mermaid 开启与闭合栅栏 | 一一配对 |
| 必备章节缺失 | 按文档类型检查必需章节标题 | 全覆盖 |

人工信号：评审发现文档中出现仓库不存在的文件、任务或版本号（对应 [review-checklist.md](review-checklist.md) 的 A 组）。

## 版本与归档

- 文档不单独打版本号；以"变更记录"表的时间顺序作为历史。
- 阶段准出时，该阶段计划文档进入只读状态（仅允许追加变更记录与修正行）。
- 全局文档（roadmap、development-process、review-checklist、doc-update-policy）在阶段切换时必须重新核对一遍基线表与命令表。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-11 | 初版 | 建立文档清单、触发矩阵、校验信号 |
| 2026-11-13 | 增补 M3 文档 | 清单加入 visual-audit、performance-baseline、degradation-paths、release-checklist |
| 2026-11-15 | 归档 M1–M3 计划 | 文档清单与链接改为 docs/archive/plan/；新增归档索引与归档触发事件 |
| 2026-11-15 | 新增 M4–M6 文档归属 | 文档清单加入 docs/plan/m4–m6；visual-audit/performance-baseline/degradation-paths 标注 M6 回填；触发矩阵加入远程库契约 |
| 2026-11-15 | 归档 M4–M6 计划 | 文档清单与触发矩阵路径改为 `archive/plan/m4–m6`，归属标注「已归档」；当前无进行中计划 |
| 2026-11-15 | 审计修正 | 计划目录表述改为「目录不存在、无进行中计划」；README 职责加入当前状态摘要；归档文档允许附带变更记录的事实性修正 |
