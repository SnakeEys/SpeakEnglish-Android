# M5 计划：学习体验与练习导航

> 状态：**未开始**。上级文档：[roadmap.md](../roadmap.md) · 流程规范：[development-process.md](../development-process.md) · 前置阶段：[M4 远程内容库](m4-remote-library.md)

## 阶段目标

补齐 M1/M2 遗留的导航与作答体验问题：页面层级可返回、练习内可前后切题、字号层级合理、答后可见题目解析。不改变数据来源与播放/录音链路。

## 起点事实

- 6 个 Activity 均由 ActionBar 承载标题，但未启用 `setDisplayHomeAsUpEnabled`；系统返回依赖返回栈。
- `PracticeViewModel` 以顺序推进为主，无回看已答题目的入口。
- 题干预设字号与选项字号相同，长题干可读性不足。
- 题目 schema 无解析字段（见 [M1 课程 schema](../archive/plan/m1-listening-core.md)）。
- `docs/temp.txt` 记录的「项目未进入 git 跟踪」已过期：仓库已跟踪 105 个文件、2 次提交，本条不再列入任务。

## 范围

**包含**

- 非启动页的向上导航（ActionBar `home`）与结果页返回目标统一。
- 练习内上一题/下一题切换；已答状态、当前题号、最终得分保持一致。
- 题号、题干、选项的字号与间距层级（写入 `styles`/`dimens`，不在布局内写字面值）。
- 课程 JSON 可选字段 `explanation`：答后展示解析；缺失时不显示。
- 新增/修改逻辑的 JVM 单测与文案外部化。

**不包含**

- ViewBinding/Compose 迁移（`findViewById` 维持现状，见 roadmap 暂缓项）。
- 新题型、错题本、收藏、学习统计。
- 远程内容接入听力答题（M4 已明确不包含）。
- 手势/动画等视觉重设计。

## 数据契约变更

`questions[]` 新增可选字段：

| 字段 | 类型 | 约束 |
|---|---|---|
| `explanation` | String | 可选；存在时必须非空（`BLANK` 视为非法），仅展示，不参与判分 |

规则：未知字段仍忽略；旧课程 JSON 无需修改即可加载（向后兼容）。解析失败原因复用 `FieldErrorReason.BLANK`。

## 任务拆解

| ID | 任务 | 产出 | 依赖 | 验收要点 |
|---|---|---|---|---|
| M5-1 | 向上导航 | 5 个非启动页（课程列表、练习、结果、跟读列表、跟读页）启用 ActionBar 返回；`ResultActivity` 返回课程列表而非练习页 | M3 准出 | 每页返回目标可复现；不产生重复 Activity 栈 |
| M5-2 | 题目前后切换 | `PracticeViewModel` 增加上一题/下一题与索引状态；作答记录按题目保留 | M5-1 | 单测：前后切换不丢答案；重复提交不重复计分；最终得分等于各题判定之和 |
| M5-3 | 字号与层级 | `styles.xml` 定义题号/题干/选项文本样式；题干 ≥ 18sp，题号与选项 ≥ 16sp | M5-1 | 布局中无字面 `textSize`；浅/深色下不裁切（设备证据由 M6 回填） |
| M5-4 | 题目解析 | 解析器支持可选 `explanation`；练习页答后展示；新增 `practice_explanation_*` 文案 | M5-2 | 单测：合法/缺失/空串三类；旧 JSON 不变；答前不泄露解析 |
| M5-5 | 回归与文档 | 更新课程 schema 引用、README 能力描述；全量命令验证 | 全阶段 | 53+ 用例通过；`lintDebug` 无新增 Error |

## 验收标准

1. 从首页进入的任意二级/三级页面都能通过 ActionBar 返回上一层级；结果页返回课程列表，不回到练习页（可复现操作路径）。
2. 练习页可前进/后退切题；切回已答题时保留所选/输入内容与判分结果；最终结果页得分与逐题判定一致（JVM 单测 + 页面操作）。
3. 题干样式 ≥ 18sp、题号与选项 ≥ 16sp，定义在 `styles.xml`；布局文件无硬编码 `textSize`（静态检查）。
4. 含 `explanation` 的题目在提交后显示解析；不含时不显示空块；旧课程文件加载行为不变（JVM 单测）。
5. `.\gradlew.bat assembleDebug`、`.\gradlew.bat testDebugUnitTest`、`.\gradlew.bat lintDebug` 全部退出码 0。
6. 所有新增可见文案位于 `strings.xml`，`HardcodedText` 无新增。

设备截图（浅/深色、大字号）在 [M6](m6-device-release.md) 统一回填；无设备不影响本阶段的逻辑验收。

## 风险与缓解

| 风险 | 影响 | 缓解 |
|---|---|---|
| 前后切题与「提交后立即判分」状态冲突 | 重复计分或答案被覆盖 | 以题目 id 为键保存答案与判定；单测覆盖往返切换 |
| 结果页返回栈残留练习页 | 返回行为不一致 | 结果页跳转使用 `FLAG_ACTIVITY_CLEAR_TOP` + `SINGLE_TOP` 到课程列表 |
| 解析字段诱发课程 JSON 返工 | 旧内容加载失败 | 字段可选且向后兼容；解析失败仅限显式空串 |
| 字号调整导致小屏裁切 | 布局破损 | 使用 `styles` 统一调整；M6 在最小屏设备/大字号下截图核对 |

## 文档同步

课程 schema（`explanation`）、导航约定、字号层级变化后，必须同步更新本文档、[m1-listening-core.md](../archive/plan/m1-listening-core.md)（只追加修正行）、[roadmap.md](../roadmap.md)、[visual-audit.md](../visual-audit.md)。规则见 [doc-update-policy.md](../doc-update-policy.md)。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-15 | 初版 | 定义导航、切题、字号、解析 4 项体验任务与 6 条验收标准 |
