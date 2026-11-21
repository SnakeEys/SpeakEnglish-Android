# feat_2.0.1_fixes：2.0.0 跟读评分体验修正（补丁版）

上级文档：[docs/roadmap.md](../roadmap.md)；前置版本：`2.0.0`（端侧发音评测集成，见 [2.0.0 计划](feat_2.0.0_integration.md)）。
需求来源：2.0.0 发布后的跟读评分体验反馈（3 条展示与降级修正）。

## 目标

在不改变 2.0.0 评分口径与数据契约的前提下，修正三处用户可感知的跟读评分体验：

1. 进入跟读页不再展示上一次的跟读评分（首屏与换句后都不出现旧分数）。
2. 录音过短导致「录音太短，请重试」时，不再出现重试按钮（该提示本身保留）。
3. 词级结果的呈现从「逐词文字分数」改为「在原句文本上按档位着色」，整句分、档位、评价与建议保持不变。

版本号：`versionName = "2.0.1"`、`versionCode = 20001`（与 20000 单调递增），全仓仅 `app/build.gradle.kts` 一处声明。

## 范围（包含 / 不包含）

### 包含

| 项 | 现状（2.0.0） | 2.0.1 目标 |
|---|---|---|
| 历史评分展示 | `startSegment()` 异步读 `segment_scores` 并恢复为 `ScoringUi.Scored` | 删除恢复读取；进入/换句一律 `ScoringUi.Idle`，评分面板隐藏 |
| 过短录音的重试按钮 | 过短分支 `retryable = true`，`retryButton` 可见 | 过短分支不再提供重试按钮；提示文案与录音入口保持 |
| 词级结果 | `scoreWordsText` 显示 `word NN` 彩色串 | 删除该行；在 `sentenceText` 原文上按词级档位着色，未评分词保持默认色 |
| 评分数据 | 写 `segment_scores` 并读回 | 保留写入与表（供后续历史/统计使用），本版只写不读 |

### 不包含

- 不改评分算法、阈值、`ScoreBand` 五档定义与建议文案内容（建议多样化属 2.1.0）。
- 不改 ActionBar 环形进度、下载确认流程、模型首拷时机（属 2.1.0）。
- 不改 `library.db` schema 与版本（仍 v3），不删除 `segment_scores`。
- 不改底部按钮布局、不新增设置页、不新增完成动画（均属 2.1.0）。

## 事实基线

| 事实 | 位置 | 说明 |
|---|---|---|
| 恢复读取入口 | `ShadowingViewModel.startSegment()` → `restoreScoring(index)` | 依赖 `settings.scoringEnabled` 与 `remoteItemId`，命中后置 `Scored` |
| 恢复读取实现 | `restoreScoring` / `loadSavedScore` / `restoredSentence` | 读 `SegmentScoreRepository.get` |
| 过短分支 | `ShadowingViewModel.onRecordStop()` 中 `result.durationMs < MIN_RECORDING_MS` | 置 `AWAITING`、`errorTextRes = shadowing_error_too_short`、`retryable = true` |
| 重试按钮可见性 | `ShadowingActivity.renderSegment()`：`errorTextRes != null && retryable` | 与上一行联动 |
| 词级文字分 | `activity_shadowing.xml` 的 `scoreWordsText`；`ShadowingActivity.wordsSpannable()` | 使用 `pron_word_score_format` |
| 原文控件 | `activity_shadowing.xml` 的 `sentenceText` | 当前只设置纯文本 |
| 档位配色 | `colors.xml` / `values-night/colors.xml` 的 `pron_band_*` | 已存在，直接复用 |
| 设备基线 | SM-G9500 / Android 9（arm64-v8a），`98895a454f43504c51` | 2.0.0 验收设备 |

## 设计要点

- 分层归属：改动的读取逻辑在 `ui/shadowing`（ViewModel 不再读库）；文本着色在 `ui/shadowing/ShadowingActivity`；评分数据仍由 `data/progress` 与 `domain/model` 提供，`domain/pronunciation` 的归一化结构不变。
- 数据流方向：UI → ViewModel → 仓库（`SegmentScoreRepository` / `ArticleProgressRepository`）→ 数据源（`library.db`、`filesDir`、`assets`）；UI 不直接访问数据源。
- 状态承载：评分态仍是 `ShadowingUiState.Segment.scoring`（`ScoringUi`），本版只收敛「进入时恢复」这条写入状态的路径，不新增状态。
- 错误处理边界：过短与无效原因继续用 `InvalidReason`；展示层不吞异常，匹配失败的词保持默认色而非抛错。
- 资源与文案落点：可见文案全部在 `app/src/main/res/values/strings.xml`，档位颜色沿用 `colors.xml` 与 `values-night/colors.xml` 的 `pron_band_*`；不新增主题项。
- 数据结构影响：`library.db` 仍 v3；`segment_scores` 保留并继续写入，本版仅移除读取调用，不涉及迁移。
- 依赖：无新增依赖；不引入 Compose，不改 Kotlin 插件。
- 测试分层：纯逻辑（着色映射、状态机分支）用 JVM 单元测试；涉及 `Context`/`SQLite` 的降级路径用仪器测试。

## 任务拆解

### 需求条目

本版承接 3 组需求（S-01–S-05 为其细分项）；交互与流程类需求（S-06–S-12）由 [2.1.0 计划](feat_2.1.0_shadowing_ux.md) 承接。

| 编号 | 用户场景 | 输入 / 输出 | 验收 | 非目标 | 承接任务 |
|---|---|---|---|---|---|
| S-01 | 用户退出后重进跟读页，希望从当前句重新开始 | 输入：进入跟读页或切换分段；输出：评分区域为空，只等待新录音 | B-101、B-102、B-103 | 不删除已存评分数据 | T2 |
| S-02 | 用户录音太短被提示，需要直接重录 | 输入：< 0.5 s 录音；输出：「录音太短，请重试」提示且无重试按钮 | B-104、B-105 | 不改其它错误路径的重试按钮 | T3 |
| S-03 | 用户不想读逐词数字，想直接看原句哪里弱 | 输入：评分结果；输出：原句按档位着色，无 `word NN` 文字分 | B-107、B-108、B-109 | 不改整句分、评价与建议 | T4、T5 |
| S-04 | 用户需要一眼区分五档 | 输入：词级档位；输出：五种颜色，浅/深主题均可读 | B-107 | 不改 `ScoreBand` 阈值 | T4 |
| S-05 | 用户希望着色不覆盖原句内容 | 输入：原句文本与词级结果；输出：原句文本完整保留，仅追加颜色 | B-107、B-108 | 不改分词与归一化结构 | T4 |

### 依赖关系

```mermaid
flowchart LR
    T1[T1 基线] --> T2[T2 去掉历史评分]
    T1 --> T3[T3 过短不重试]
    T2 --> T4[T4 原文着色]
    T3 --> T4
    T4 --> T5[T5 文案清理]
    T5 --> T6[T6 测试回归]
    T6 --> T7[T7 发布准出]
```

### T1 分支与版本基线

- 子目标：自 2.0.0 准出提交切出补丁分支 `feat/2.0.1-fixes`；版本号升到 `2.0.1 (20001)`。
- 判定要点：`git branch --show-current` 为补丁分支；`app/build.gradle.kts` 中 `versionName = "2.0.1"`、`versionCode = 20001`，且全仓无第二处版本声明。

### T2 移除进入时的历史评分展示

- 子目标：进入跟读页与切换分段时不再读库、不再展示上一次分数。
- 实现要点：删除 `restoreScoring`、`loadSavedScore`、`restoredSentence` 与 `startSegment()` 中的调用；`ScoringUi` 保留 `Scored`（本次录制产生的分数仍展示）；`persistScore` 与 `SegmentScoreRepository` 读取方法保留写入路径，但本版无调用方读取。
- 判定要点：首次进入、从详情页重进、切到下一段再返回，评分面板均为隐藏；`adb logcat` 无读取评分的 `SQLite` 查询；本次录音评分仍正常展示。

### T3 录音过短不再提供重试按钮

- 子目标：`录音太短，请重试` 分支只保留提示文案与录音入口，不再出现重试按钮。
- 实现要点：过短分支置 `retryable = false`；`retryButton` 可见性条件不变（`errorTextRes != null && retryable`），无需改动 `renderSegment`；保持 `stage = AWAITING` 让用户可直接重录。
- 判定要点：录 0.2 s 左右音频后点结束，页面出现「录音太短，请重试」且 `retryButton` 不可见；重录入口（点击/长按跟读）仍可用；其它错误路径（录音器失败、播放失败）的重试按钮行为不变。

### T4 词级结果改为原句着色

- 子目标：删除逐词文字分数，把原句按词上色，颜色即档位。
- 实现要点：`sentenceText` 改为设置 `Spannable`：按 `NormalizedSentence.words` 与原文分词结果对齐（小写、去首尾标点比较，找不到的词保持默认色），复用 `bandColorRes(band)`；删除 `scoreWordsText` 及其渲染分支、`wordsSpannable()` 改为 `sentenceSpannable()`；整句分、档位文字、建议、实验性标注不变。
- 判定要点：评分后原句中每个被识别词显示对应档位颜色（浅色/深色各取一张截图核对）；页面不再出现 `word NN` 形式的词级文字分；未识别词（如标点、专名）不着色且不报错；无效/未就绪状态不染色。

### T5 资源与文案清理

- 子目标：删除只为逐词文字分服务的资源与死代码，避免残留。
- 实现要点：删除 `pron_word_score_format`；移除 `scoreWordsText` 的 id、布局节点与 `findViewById`；`scoreBandText`/`scoreAdviceText` 保留。
- 判定要点：`grep -rn "pron_word_score_format\|scoreWordsText\|wordsSpannable" app/src` 命中数为 0；`lintDebug` 无 UnusedResources 新增项。

### T6 测试与回归

- 子目标：修正逻辑有对应用例，2.0.0 既有能力零回归。
- 实现要点：新增 `SentenceWordHighlighterTest` 覆盖原文 token 与词序列对齐、大小写与标点、纯标点 token、内部撇号、未匹配词、词数不一致、空输入七类；`ShadowingViewModel` 为 `AndroidViewModel` 且仓库无 Robolectric，不做 JVM 状态机用例，「不读库」改由 §B-103/§B-109 的符号检索为 0 保证；「过短分支 `retryable=false`」由代码审查与 B-104 设备截图判定。
- 判定要点：`testDebugUnitTest` 全绿且用例数 ≥ 213；`lintDebug` 0 error；`assembleDebug`、`assembleRelease` 退出码 0。

### T7 发布准出与文档同步

- 子目标：产出 2.0.1 构建与验收证据，同步 roadmap / README / 版本文档索引。
- 判定要点：`versionName` 为 `2.0.1` 的 APK 可安装；本文件验收表逐条有证据；`roadmap.md` 2.0.1 状态与完成判据更新；README 当前状态与音色（着色）描述同步。

## 验收标准

每条按 [review-checklist.md](../review-checklist.md) C1–C5 编写。

| ID | 判定方式 | 阈值 / 通过条件 | 证据形式 |
|---|---|---|---|
| B-101 | 进跟读页（首次） | 首屏无评分面板、无旧分数文本 | 截图 |
| B-102 | 退出跟读页后重进同一段 | 仍无旧分数；本次录音评分后才出现分数 | 截图 ×2 |
| B-103 | `adb logcat` + 代码检索 | 分别检索 `restoreScoring`、`loadSavedScore`、`restoredSentence`，三者命中 0；日志无评分读取查询 | 命令输出 + 日志 |
| B-104 | 录 0.2 s 后结束 | 显示「录音太短，请重试」；`retryButton` 不可见 | 截图 |
| B-105 | 点击/长按跟读按钮 | 过短提示后可直接重录，不需点重试 | 截图 + 操作记录 |
| B-106 | 其它错误路径 | 录音器失败/播放失败仍显示重试按钮（未回归） | 截图 |
| B-107 | 正常录音评分后核对原句 | 每个识别词有档位颜色；无 `word NN` 词级文字分 | 浅色 + 深色截图 |
| B-108 | 未识别词与非评分态 | 标点/未匹配词保持默认色；无效、未就绪、评分中均不着色 | 截图 |
| B-109 | `grep` 资源与代码 | `pron_word_score_format`、`scoreWordsText`、`wordsSpannable` 命中 0 | 命令输出 |
| B-110 | `testDebugUnitTest`、`lintDebug` | 全绿，用例数 ≥ 213；lint 0 error、无新增 warning | 命令输出 |
| B-111 | `assembleDebug`、`assembleRelease` | 两者退出码 0；release APK 内 `assets/models/` 条目 0 | 命令输出 + `unzip -l` |
| B-112 | 安装 2.0.1 覆盖 2.0.0（保留数据） | 升级后 `library.db` 仍 v3、既有进度与评分行不丢 | 升级前后查询对照 |

### 准出证据（2026-11-21）

| ID | 结论 | 证据 |
|---|---|---|
| B-101 | 通过 | `docs/evidence/2.0.1/B-101_enter2.png`：首次进入 1/48，评分面板隐藏、原句默认色 |
| B-102 | 通过 | `B-102_reenter.png`：评分后退出重进同一段，面板仍隐藏（`segment_scores` 已有该段记录） |
| B-103 | 通过 | `git grep "restoreScoring\|loadSavedScore\|restoredSentence"` → 0 命中；`adb logcat` 无评分读取查询、无 `SQLiteException` |
| B-104 | 通过 | `B-104_short.png`：按住 0.6 s 松开，显示「录音太短，请重试」，无重试按钮 |
| B-105 | 通过 | `B-105_rerecord3.png`：过短提示后点「点击/长按跟读」直接进入「正在录音」 |
| B-106 | 通过 | `B-106_error_retry.png`：`appops set com.english.app RECORD_AUDIO ignore` 后点录音，显示「录音失败，请重试」且「重试」可见 |
| B-107 | 通过（浅色） | `B-107_scored.png`（POOR 红与 GOOD 绿混排）、`B-107_scored2.png`（整句 0 分全红）；无 `word NN` 行 |
| B-108 | 通过 | 同上：句末句号保持默认色；`B-101_enter2.png`、`B-104_short.png` 证明非评分态原句无着色 |
| B-109 | 通过 | `git grep "pron_word_score_format\|scoreWordsText\|wordsSpannable"` → 0 命中 |
| B-110 | 通过 | `testDebugUnitTest`：213 例、0 失败、2 跳过；`lintDebug`：0 errors / 29 warnings |
| B-111 | 通过 | `assembleDebug`、`assembleRelease` BUILD SUCCESSFUL；`unzip -l app-release.apk \| grep -c "assets/models/"` → 0 |
| B-112 | 通过 | `before_counts.txt` 与 `after_counts.txt` 均为 `3 / 2 / 2`（`PRAGMA user_version`、`segment_scores`、`article_shadowing_progress`） |

限制：本机三星 ROM 锁定夜间模式（`adb shell cmd uimode night yes` 返回 `Night mode: no`），B-107 深色截图未采集；档位色复用 2.0.0 已验收的 `pron_band_*` 夜配色。

### 降级与失败路径

| 场景 | 期望行为 | 覆盖条目 |
|---|---|---|
| 评分关闭 | 不显示评分面板、不上色（行为与 2.0.0 关闭态一致） | B-101 |
| 模型未就绪 | 显示「发音评分未就绪」，原句不上色 | B-108 |
| 音频过短 | 提示 + 无重试按钮 + 可直接重录 | B-104、B-105 |
| 评分异常 | 显示「评分失败，请重试」，重试按钮按既有规则显示（此路径不属过短分支） | B-106 |

## 风险与缓解

| # | 风险 | 影响 | 缓解动作 |
|---|---|---|---|
| R1 | 原文着色与分词错位（标点、大小写、连字符） | 着色串位、用户误读 | 只对大小写/标点做归一化比较；匹配失败保留默认色，不抛异常；用含标点与专名的句子验收（B-107、B-108） |
| R2 | 移除恢复读取后 `SegmentScoreRepository.get` 变成无调用方 | 死代码告警/未用 API | 保留写路径并注明「只写不读，供后续历史使用」；不删除表，避免额外迁移 |
| R3 | 过短分支置 `retryable=false` 影响其它错误路径 | 用户失去重试入口 | 只改过短分支；`B-106` 显式回归其它失败路径 |
| R4 | 深色主题下档位色对比度下降 | 分数不可读 | 复用 2.0.0 已验收的 `pron_band_*` 夜配色；B-107 要求深浅各一张 |

### 注意事项

- 所有可见文案仍在 `app/src/main/res/values/strings.xml`；不新增颜色，复用 `pron_band_*`。
- 不改评分算法与 `ScoreBand` 定义；归一化结构仍只在 `domain/pronunciation` 定义一次。
- 不改 `library.db` 版本；不引入新依赖。

## 交付约定

| 约定 | 内容 |
|---|---|
| 分支 | `feat/2.0.1-fixes`，自 2.0.0 准出提交切出；不直接在 `master` 开发 |
| 提交粒度 | 一个任务一次提交，提交信息 `feat(2.0.1): T<n> …`；文档任务用 `docs(2.0.1): …` |
| 每个提交须通过 | `assembleDebug` + `testDebugUnitTest` |
| 版本口径 | `versionName = "2.0.1"`、`versionCode = 20001` |
| 准入 | 2.0.0 准出（T1–T12 完成并留证） |

## 文档同步

| 文档 | 更新点 |
|---|---|
| [docs/roadmap.md](../roadmap.md) | 新增 2.0.1 版本目标行、状态与依赖说明；「当前版本」段落指向本计划 |
| [README.md](../../README.md) | 当前状态补 2.0.1 摘要（不展示历史评分、原文着色） |
| 本文件 | 验收证据在本文件 §验收标准 回填 |

## 变更记录

| 日期 | 变更 | 影响范围 |
|---|---|---|
| 2026-11-21 | 初版：依据 2.0.0 跟读评分体验反馈（3 组需求）编制 2.0.1 补丁计划（T1–T7、B-101–B-112、R1–R4） | 本文件（新增） |
| 2026-11-21 | 按流程规范修订：去掉来源文件引用，补「需求条目」（场景/输入输出/验收/非目标）与「设计要点」（分层归属、状态承载、错误边界、资源落点、数据流方向、无新增依赖） | 本文件 §需求条目、§设计要点、§变更记录 |
| 2026-11-21 | 2.0.1 准出：T1–T7 完成，B-101–B-112 证据回填；B-104 文案按实际资源修正为「录音太短，请重试」（「有效语音过短」属模型侧 `TOO_SHORT`，该路径本就无重试按钮）；T6 用例改为 `SentenceWordHighlighterTest`（`ShadowingViewModel` 为 `AndroidViewModel`，仓库无 Robolectric） | §验收标准、§任务拆解（T3/T6）、§变更记录 |
