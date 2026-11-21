# feat_2.1.0_shadowing_ux：跟读交互重构与设置页（小更新版）

上级文档：[docs/roadmap.md](../roadmap.md)；前置版本：`2.0.1`（2.0.0 评分体验修正，见 [2.0.1 计划](feat_2.0.1_fixes.md)）。
需求来源：2.0.0 发布后的跟读交互与流程反馈（7 条优化）。

## 目标

在不改变评分算法与归一化契约的前提下，重构跟读页的交互与完成流程，并补齐设置入口：

1. 跟读操作区固定在页面底部：录音按钮改为麦克风图标、支持点击/长按，位置不随评分结果出现而移动；上一段/下一段固定在底部并缩小。
2. 最后一句完成后播放成功动画（礼花），动画结束直接返回文章详情页；取消独立的「完成」页。
3. 新增设置页与评分开关（替代「只在跟读页提示一次」的唯一入口）。
4. 同一 `ScoreBand` 预置多条建议，展示时随机取一条。
5. 模型获取改为用户确认后从 `assets` 拷贝（与网络下载同一流程），进入跟读页不再自动拷贝。

版本号：`versionName = "2.1.0"`、`versionCode = 20100`（与 20001 单调递增），全仓仅 `app/build.gradle.kts` 一处声明。

## 范围（包含 / 不包含）

### 包含

| 项 | 现状（2.0.1 基线） | 2.1.0 目标 |
|---|---|---|
| 操作区 | 录音/回放/下一段按钮在 `ScrollView` 内容流中，评分面板出现后整体下移 | 底部固定操作栏：上一段、麦克风（点击/长按）、下一段；内容区滚动不影响按钮位置 |
| 分段导航 | 只有「下一段」（最后一段为「完成」），无「上一段」 | 上一段/下一段常驻固定栏，尺寸缩小；首段禁用上一段，末段下一段语义为「完成」 |
| 完成流程 | 末段后进入 `ALL_DONE` 空态页，需用户手动离开 | 播放礼花动画约 1.2 s 后自动 `finish()` 返回详情页；保留进度落库与完成标记 |
| 设置入口 | MINE 齿轮点击停留首页，无设置页；评分开关只在跟读页提示一次 | 新增 `SettingsActivity`，含评分开关、当前版本；仅 MINE 齿轮可进入（跟读页不加设置入口） |
| 建议文案 | 每个档位一条固定建议 | 每个档位 ≥ 3 条，评分后按档位随机取一条；「重点练」规则不变 |
| 模型获取 | `ShadowingViewModel.init` 自动 `prepare()`，进入即后台拷 339 MB | 进入不拷贝；点击 ActionBar 环 → 确认（体积与说明）→ 从 `assets` 拷贝，环形进度可见；完成后自动为当前录音评分；`assets` 缺失时返回同一占位结果 |

### 不包含

- 不改评分算法、`ScoreBand` 阈值、`SentenceNormalizer` 输出结构与 `segment_scores` schema（仍 v3）。
- 不实现真实网络下载（仍返回「暂未开放」），不新增网络依赖。
- 不改首页/详情页/历史页的信息结构；设置页不承载与评分无关的功能扩展。
- 不做阈值校准；已知限制（阈值未校准、arm64-only、真实下载未实现）继续登记。
- 2.0.0 定稿中的「不新增设置页」在 2.1.0 版本边界解禁：设置页仅承载评分开关与版本信息，原「跟读页提示一次」逻辑保留给未回答用户。

## 事实基线

| 事实 | 位置 | 说明 |
|---|---|---|
| 内容布局 | `app/src/main/res/layout/activity_shadowing.xml` | `FrameLayout` > `ScrollView` + `StateView`；按钮位于滚动内容内 |
| 阶段机 | `ShadowingStage`（`DEMO_PLAYING/AWAITING/RECORDING/RECORDED/REPLAYING/ALL_DONE`） | 2.1.0 移除 `ALL_DONE` 的可见页，保留其状态语义或改为「完成即退出」 |
| 末段结束 | `ShadowingViewModel.onNext()` | 末段时置 `ALL_DONE` 并 `persist(completed = true)` |
| 录音入口 | `ShadowingActivity` 的 `recordButton` 点击/长按逻辑 | 长按开始、松开结束；`LONG_PRESS_MS = 300` |
| 评分开关 | `PronSettings`（`pronunciation_settings`，键 `scoring_enabled` / `prompt_answered`） | 2.1.0 起设置页写入同一开关，跟读页提示仅在 `prompt_answered=false` 时出现 |
| 模型运行时 | `PronunciationModels.prepare()` + `PronunciationProvider` | 当前由 `ShadowingViewModel.init` 触发 |
| 建议文案 | `strings.xml` 的 `pron_advice_*` | 每档一条 |
| 完成标记 | `ArticleProgressRepository` / `library.db` v3 | 由 `onNext()` 末段写入 |
| 设备基线 | SM-G9500 / Android 9（arm64-v8a），`98895a454f43504c51` | 2.0.0 验收设备 |

## 设计要点

- 分层归属：跟读交互仍全部在 `ui/shadowing`（Activity + ViewModel）；设置入口新增 `ui/settings`（Activity，无独立 ViewModel，直接读写 `PronSettings`）；模型获取编排留在 `data/pronunciation`（`PronunciationModels` / `PronunciationProvider`）；建议选择器放 `domain/pronunciation`（纯逻辑）。
- 数据流方向：UI → ViewModel → 仓库（`ArticleProgressRepository`、`PronSettings`、`PronunciationProvider`）→ 数据源（`library.db`、`SharedPreferences`、`filesDir`、`assets`）；UI 不直接访问数据源。
- 状态承载：跟读阶段继续由 `ShadowingUiState` + `ShadowingStage` 承载；完成流程使用一次性事件（ViewModel 暴露 `completionEvent: StateFlow<Boolean>`，Activity 消费后置位），避免旋转重建重复播放动画或重复返回。
- 错误处理边界：模型获取用 `ModelState`（`NotPrepared/Copying/Ready/NotReady/Failed`），评分失败用 `InvalidReason`；不以 `null` 静默吞错；切换分段与退出时取消协程并清理录音。
- 资源与文案落点：新增文案进 `strings.xml`；麦克风与导航图标用 `res/drawable` 矢量；颜色沿用 `colors.xml` 与 `values-night/colors.xml`；不新增主题。
- 组件注册：新增 `SettingsActivity` 在 `AndroidManifest.xml` 注册，`exported="false"`。
- 数据结构影响：`library.db` 仍 v3，`segment_scores` 与 `article_shadowing_progress` 契约不变；设置仅写 `SharedPreferences`。
- 依赖：无新增依赖（动画自绘）；不引入 Compose，不改 Kotlin 插件。
- 测试分层：建议随机、分段边界、完成事件用 JVM 单测；设置页持久化、确认前不拷贝、完成返回用仪器测试。

## 任务拆解

### 需求条目

本版承接 7 组需求（S-06–S-12）；评分展示类需求（S-01–S-05）由 [2.0.1 计划](feat_2.0.1_fixes.md) 承接。

| 编号 | 用户场景 | 输入 / 输出 | 验收 | 非目标 | 承接任务 |
|---|---|---|---|---|---|
| S-06 | 用户在评分后继续跟读，按钮不应移位 | 输入：录音/评分/回放；输出：底部固定麦克风按钮，位置不随内容变化 | B-201、B-202、B-203 | 不改长按/点击语义 | T2 |
| S-07 | 用户需要来回切换分段 | 输入：上一段/下一段点击；输出：固定且缩小的两个导航按钮 | B-204 | 不改分段内容与进度规则 | T3 |
| S-08 | 用户不希望进入页面就被拷 339 MB 模型 | 输入：点击模型环并确认；输出：从 `assets` 拷贝，环显示进度 | B-210、B-211 | 不实现真实网络下载 | T7 |
| S-09 | 用户完成最后一句后希望直接回到文章 | 输入：末段完成；输出：自动返回 `ArticleDetailActivity` | B-205 | 不改进度/完成标记写入规则 | T4 |
| S-10 | 用户希望完成时有正反馈 | 输入：末段完成；输出：1.0–1.5 s 礼花动画 | B-205、B-206 | 不引入动画依赖 | T4 |
| S-11 | 用户想统一管理评分开关 | 输入：MINE 齿轮进入设置；输出：设置页开关持久化 | B-207、B-208 | 不新增非评分设置项 | T5 |
| S-12 | 用户不想每次看到同一句建议 | 输入：同一档位多次评分；输出：该档位内随机建议 | B-209 | 不改分数与档位判定 | T6 |

### 依赖关系

```mermaid
flowchart LR
    T1[T1 基线] --> T2[T2 底部操作栏]
    T2 --> T3[T3 上下段导航]
    T3 --> T4[T4 完成动画与返回]
    T1 --> T5[T5 设置页与开关]
    T1 --> T6[T6 建议池随机]
    T1 --> T7[T7 模型确认后拷贝]
    T4 --> T8[T8 降级与回归]
    T5 --> T8
    T6 --> T8
    T7 --> T8
    T8 --> T9[T9 测试]
    T9 --> T10[T10 发布准出]
```

### T1 分支与版本基线

- 子目标：自 2.0.1 准出提交切出 `feat/2.1.0-shadowing-ux`；版本号升到 `2.1.0 (20100)`。
- 判定要点：分支名正确；`versionName = "2.1.0"`、`versionCode = 20100`，全仓无第二处版本声明。

### T2 底部固定操作栏与麦克风按钮

- 子目标：录音与回放入口固定在屏幕底部，评分结果出现时不再位移。
- 实现要点：`activity_shadowing.xml` 改为「`LinearLayout`（`ScrollView` 占剩余高度 + 底部操作栏）+ `ConfettiView` + `StateView`」；固定栏只放「上一段 / 麦克风 / 下一段」，重播示范与回放我的录音留在可滚动内容区；录音按钮改为 `FloatingActionButton` 图标按钮（新增 `ic_mic` vector，`contentDescription` 走 `strings.xml`），保留点击开始/结束与长按跟读语义；按钮文案改为图标 + 无文字（长按提示用状态文案承担）。
- 判定要点：评分面板出现/消失、滚动到底部时，录音按钮的 `bounds` 不变（截图 + `uiautomator` 前后 bounds 对照）；长按/点击行为与 1.3.x 一致；按钮可见性与阶段联动不变。

### T3 上一段/下一段固定与缩小

- 子目标：分段导航与录音同处固定栏，尺寸缩小，首/末段边界行为明确。
- 实现要点：固定栏三区「上一段 | 麦克风 | 下一段」；新增 `onPrevious()`：`currentIndex > 0` 时回退一段并 `startSegment()`，清理未保存录音；首段禁用上一段；`onNext()` 在末段前行为不变，末段改为进入完成流程（T4）。
- 判定要点：任意分段下三段按钮位置不变；上一段后进度/示范/录音状态与首次进入一致；首段上一段禁用、末段按钮文案为「完成」；录音中切换分段需先取消录音且不产生半文件。

### T4 完成流程：礼花动画 + 返回详情

- 子目标：最后一句完成后不再停留完成页，成功动画结束自动回到文章详情页。
- 实现要点：新增自定义 View（如 `ConfettiView`，`ValueAnimator` 驱动粒子绘制，无新依赖）覆盖在内容区上方；`ShadowingActivity` 在末段完成时展示动画，`AnimatorListener` 结束后 `finish()`；进度与完成标记在动画开始前写入（`persist(lastIndex, completed = true)`），保证中途退出也已落库；`ShadowingStage.ALL_DONE` 不再驱动可见完成页（移除 `shadowing_all_done` 相关渲染分支与死字符串）。
- 判定要点：完成动画时长 1.0–1.5 s；动画结束自动回到 `ArticleDetailActivity`，返回后详情页显示「已完成跟读」；动画期间不响应录音与分段切换；动画播放中按返回键可立即返回且进度已落库；动画在 `onStop` 取消，连续进出跟读页 5 次无 ANR、无 `FATAL`。

### T5 设置页与评分开关

- 子目标：新增设置页，评分开关成为持久化配置的正式入口。
- 实现要点：新增 `ui/settings/SettingsActivity`（`UpNavigableActivity`，布局含评分开关 + 当前版本 + 评分说明），`AndroidManifest.xml` 注册（`exported="false"`）；MINE 齿轮改为 `startActivity(SettingsActivity)`；跟读页不新增设置入口；开关读写复用 `PronSettings`；跟读页提示仅在 `prompt_answered=false` 时出现，设置页操作视为已回答。
- 判定要点：开关切换后杀进程重进仍生效；关闭评分后跟读页不再显示评分面板且不触发推理；开启后录音结束自动评分；从 MINE 齿轮进入设置页，返回键回到首页 MINE；跟读页提示不再与设置页冲突（同一键值单一来源）。

### T6 同档建议随机池

- 子目标：每个档位预置多条建议，展示时随机取一条，避免每次同一句话。
- 实现要点：`pron_advice_<band>_1..3`（每档 ≥ 3 条）与「重点练」分离；新增建议选择器（如 `AdvicePicker`）接收 `Random`（注入以便单测），按 `band` 返回一条；`NormalizedSentence` 结构不改，随机发生在展示层（`ShadowingActivity`/ViewModel 读取时）。
- 判定要点：同一档位连续 20 次评分至少出现 2 条不同建议（固定种子的单测可断言分布）；`band` 与建议档位一致（不跨档）；「重点练：X」规则与 2.0.x 一致；建议文案全部来自 `strings.xml`。

### T7 模型获取改为确认后拷贝

- 子目标：进入跟读页不自动拷贝 339 MB 模型；用户点击模型环、确认后从 `assets` 拷贝。
- 实现要点：删除 `ShadowingViewModel.init` 中的自动 `models.prepare()`；ActionBar 环在 `NotPrepared` 时点击 → 确认弹窗（体积 + 无网络请求说明）→ `prepare()`；拷贝在 `Dispatchers.IO` 执行，环显示首拷不定态，完成后置满环并自动为当前 `RECORDED` 录音评分；`RemoteModelSource` 仍返回「暂未开放」（本版无线上下载），`assets` 缺失时映射为可读失败态；`PronSettings` 不保存「已拷贝」，以 `filesDir/models/model_version.txt` 为准。
- 判定要点：清数据后首次进入跟读页，`filesDir/models` 不存在且无拷贝日志；点环并确认后开始拷贝，期间录音/回放不受阻；完成后自动出分（无需手动再录）；取消确认不产生拷贝；模型已存在时环为满环且点击无副作用。

### T8 降级与回归

- 子目标：模型未拷贝、拷贝失败、关闭评分、低内存设备下，跟读主流程与 2.0.1 行为一致。
- 实现要点：`ScoringUi.Unavailable/Unsupported/Invalid` 分支保持；完成流程在任意评分状态下都能正确返回详情页；`onScreenStopped` 清理动画与评分任务。
- 判定要点：未拷贝模型时评分区域「发音评分未就绪」，示范/录音/回放/进度正常；拷贝失败可重试且无半文件；关闭评分后无推理日志；low-RAM 设备显示「本机内存不足，暂不支持发音评分」。

### T9 测试

- 子目标：交互重构与新逻辑有针对性用例，既有用例零回归。
- 实现要点：JVM 覆盖建议随机（固定种子、档位不跨档）、上一段/下一段索引边界、完成标记写入时机（用伪仓库断言动画前已写 `completed = true`）；仪器覆盖设置页开关持久化、模型确认前不拷贝、完成动画结束返回详情页（可用 `ActivityScenario`/Espresso 断言 Activity 结束）。
- 判定要点：`testDebugUnitTest` 全绿且用例数 ≥ 2.0.1 基线；`connectedDebugAndroidTest` 全绿；`lintDebug` 0 error。

### T10 发布准出与文档同步

- 子目标：产出 2.1.0 构建与验收证据，更新 roadmap / README / 版本文档索引与已知限制。
- 判定要点：`versionName` 为 `2.1.0` 的 APK 可安装；本文件验收表逐条有证据；roadmap 2.1.0 状态与完成判据更新；README 描述设置页与底部操作栏现状。

## 验收标准

每条按 [review-checklist.md](../review-checklist.md) C1–C5 编写。

| ID | 判定方式 | 阈值 / 通过条件 | 证据形式 |
|---|---|---|---|
| B-201 | 进跟读页并显示评分 | 录音按钮 `bounds` 在评分前/后完全一致 | 截图 + `uiautomator` bounds |
| B-202 | 滚动内容到底部 | 底部操作栏仍完整可见，不被内容遮挡 | 截图 |
| B-203 | 录音按钮形态 | 麦克风图标（vector），`contentDescription` 非空；点击开始/结束、长按跟读均可用 | 截图 + 操作记录 |
| B-204 | 分段切换 | 上一段/下一段位置固定；首段上一段禁用；末段显示「完成」 | 截图 ×3 |
| B-205 | 最后一句完成 | 礼花动画 1.0–1.5 s，结束后回到 `ArticleDetailActivity`；无完成空态页 | 录屏 + `dumpsys activity` |
| B-206 | 动画期间返回 | 立即回详情页；`library.db` 中 `completed=1`、`completed_at_ms` 已写 | 截图 + SQL 查询 |
| B-207 | 设置页入口 | MINE 齿轮可进入设置页；返回回到首页 MINE | 截图 ×2 |
| B-208 | 评分开关持久化 | 关闭后杀进程重进，开关仍关闭且跟读页无评分；开启后录音结束自动评分 | 截图 + `adb shell run-as ... cat shared_prefs/pronunciation_settings.xml` |
| B-209 | 建议随机 | 同档 20 次评分出现 ≥ 2 种建议；档位不跨档 | 日志 + 截图 |
| B-210 | 进入不自动拷贝 | 清数据后首次进入跟读页，`filesDir/models` 不存在、无拷贝日志 | `adb` 目录清单 + 日志 |
| B-211 | 确认后拷贝 | 点环 → 确认 → 开始拷贝（不定态环）→ 完成满环；取消确认不产生拷贝 | 录屏 + 目录清单 |
| B-212 | 拷贝完成自动评分 | 已录态下拷贝完成，无需再点即出分 | 日志 + 截图 |
| B-213 | 降级回归 | 未拷贝/失败/关闭/低内存四路径下，示范、录音、回放、进度、完成返回均正常 | 截图 + 日志 |
| B-214 | `testDebugUnitTest`、`connectedDebugAndroidTest`、`lintDebug` | 全绿，用例数 ≥ 2.0.1 基线；lint 0 error、无新增 warning | 命令输出 |
| B-215 | `assembleDebug`、`assembleRelease` | 退出码 0；release APK ≤ 60 MB 且无 `assets/models/` | 命令输出 + `unzip -l` |

### 准出证据（2026-11-21）

设备：SM-G9500 / Android 9（`98895a454f43504c51`），debug 覆盖安装 `2.1.0 (20100)`；截图与 SQL 快照存 `docs/evidence/2.1.0/`（该目录 gitignore）。

| ID | 结果 | 证据 |
|---|---|---|
| B-201 | 通过 | 录音按钮 bounds 评分前 `[456,1872][624,2040]`、评分后相同；截图 `B-201_before.png`、`B-201_scored.png` |
| B-202 | 通过 | 操作栏位于 `ScrollView` 之外的独立一行；内容下滑后三键仍完整可见（`B-202_scrolled.png`） |
| B-203 | 通过 | `recordButton`（`ImageButton`）`contentDescription` 为「开始跟读」/「结束录音」；点击开始/结束与长按 1.6 s 松开均进入「录音完成」（`B-203_longpress.png`） |
| B-204 | 通过 | 1/48 上一段 `enabled="false"`；录音后点下一段到 2/48，上一段变可用、下一段禁用，两键 bounds 不变；末段显示「完成」（`B-204_segment2.png`、`B-204_last_segment.png`） |
| B-205 | 通过 | 末段点「完成」后礼花约 1.2 s，结束自动回到 `ArticleDetailActivity`（`mResumedActivity` 实测），无完成空态页（`B-205_confetti.png`、`B-205_returned_detail.png`） |
| B-206 | 通过 | 点「完成」后 0.3 s 按返回立即回详情页；`article_shadowing_progress` 为 `completed=1`、`completed_at_ms` 非空（`b206_after.db`） |
| B-207 | 通过 | 首页 MINE 右上齿轮 → 设置页；返回键回到首页 MINE（`B-207_mine_home.png`、`B-207_settings.png`） |
| B-208 | 通过 | 关闭开关后杀进程重进仍关闭（`shared_prefs` 中 `scoring_enabled=false`、`prompt_answered=true`），录音后面板不出现且 `logcat` 无 `score segment=`；重新开启后写回 `true`，录音结束自动评分 |
| B-209 | 通过 | 同一档位（待提高）采样出现 3 种建议（`先听两遍示范…` / `建议先跟读示范…` / `从短句开始练…`），档位文字与建议档位一致；「重点练：this」不变 |
| B-210 | 通过 | 首次进入跟读页后 `files/models` 返回 `No such file or directory`，无自动拷贝 |
| B-211 | 通过 | 取消确认后目录仍不存在；确认后环转不定态，完成后 `files/models` 为 4 个文件、无 `.part`（`B-211_confirm.png`） |
| B-212 | 通过 | 已录态下确认拷贝，面板自动从「发音评分未就绪」变「评分中…」再出「整句 0 分 / 待提高」，无需再点 |
| B-213 | 通过（低内存路径未取证） | 未拷贝模型时示范/录音/回放/进度正常，评分区显示「发音评分未就绪」；`appops set RECORD_AUDIO ignore` 后显示「录音失败，请重试」且「重试」可见（`B-213_recorder_fail.png`）；关闭评分无推理日志。`isLowRamDevice=true` 本机不可构造，`ScoringUi.Unsupported` 分支仅代码审查未改 |
| B-214 | 通过 | `testDebugUnitTest` 218 例 / 0 失败 / 2 跳过；`connectedDebugAndroidTest` 20 例 / 0 失败；`lintDebug` 0 error / 29 warning（与 2.0.1 持平） |
| B-215 | 通过 | `assembleDebug`、`assembleRelease` 退出码 0；release APK 39,401,018 字节（≤ 60 MB），`unzip -l` 中 `assets/models/` 条目数 0；`dumpsys package` 为 `versionCode=20100 versionName=2.1.0`，设置页显示「版本 2.1.0」 |

限制说明：深色主题仍受 ROM 锁定夜间模式影响，未采集深色截图；礼花动画以截图（首帧）与返回时序为证，未录屏。

### 降级与失败路径

| 场景 | 期望行为 | 覆盖条目 |
|---|---|---|
| 模型未拷贝 | 环为空环 + 「未就绪」，跟读不受影响，点击可确认拷贝 | B-210、B-213 |
| 拷贝失败/空间不足 | 明确失败提示、可重试、无 `.part` 残留 | B-213 |
| 取消确认 | 不产生拷贝任务 | B-211 |
| 关闭评分 | 无面板、无推理、无建议 | B-208 |
| 低内存设备 | 「本机内存不足，暂不支持发音评分」，其余功能正常 | B-213 |
| 动画中系统返回 | 立即回详情页，进度已落库 | B-206 |

## 风险与缓解

| # | 风险 | 影响 | 缓解动作 |
|---|---|---|---|
| R1 | 底部固定栏遮挡内容或与手势导航冲突 | 文案被截断、按钮点不到 | `ScrollView` 底部内边距 = 栏高 + 24dp；`WindowInsets` 兼容手势条；B-201/B-202 断言 |
| R2 | 移除 `ALL_DONE` 可见页改变完成语义 | 进度/完成标记丢失、历史页异常 | 动画开始前写 `completed`；B-206 用 SQL 核对；历史页回归纳入 T8 |
| R3 | 「上一段」引入录音/播放竞态 | 半文件、播放串段 | 切换前 `recorder.cancel()`、取消 `segmentJob`/`scoringJob`，删除未完成录音；B-204 |
| R4 | 设置页与跟读页提示双写开关 | 状态不一致、重复提问 | 只认 `PronSettings`；提示仅在 `prompt_answered=false`；设置页操作写入 `prompt_answered=true` |
| R5 | 取消自动首拷后用户不知如何获得模型 | 评分不可用被当作缺陷 | 空环可点 + 确认弹窗说明体积与来源；固定栏不遮挡入口（ActionBar 右上角） |
| R6 | 礼花动画自绘性能/泄漏 | 卡顿、Activity 泄漏 | 单 `ValueAnimator` + 有限粒子；`onDestroy`/`onStop` 取消；无新依赖 |
| R7 | 建议随机破坏「同输入同结果」可复现性 | 测试不稳定 | 展示层随机 + 建议选择器注入 `Random`；分数与档位不受影响 |

### 注意事项

- 所有新增可见文案（设置页、长按提示、完成提示、建议池）进 `strings.xml`；新增颜色进 `colors.xml` 并同时维护 `values-night/`。
- 新 Activity 必须在 `AndroidManifest.xml` 注册；设置页 `exported="false"`。
- 不改评分字段语义与 `library.db` schema；不引入新依赖（礼花动画自绘）。
- 模型仍不入库：`resources/` 与 `app/src/debug/assets/models/` 保持 gitignore。

## 交付约定

| 约定 | 内容 |
|---|---|
| 分支 | `feat/2.1.0-shadowing-ux`，自 2.0.1 准出提交切出 |
| 提交粒度 | 一个任务一次提交，提交信息 `feat(2.1.0): T<n> …`；文档任务用 `docs(2.1.0): …` |
| 每个提交须通过 | `assembleDebug` + `testDebugUnitTest` |
| 版本口径 | `versionName = "2.1.0"`、`versionCode = 20100` |
| 准入 | 2.0.1 准出（T1–T7 完成并留证） |

## 文档同步

| 文档 | 更新点 |
|---|---|
| [docs/roadmap.md](../roadmap.md) | 新增 2.1.0 版本目标行、状态、依赖说明；2.1.0 完成后更新「当前版本」 |
| [README.md](../../README.md) | 当前状态补 2.1.0 摘要（底部操作栏、设置页、礼花完成流程、确认后拷贝） |
| [2.0.1 计划](feat_2.0.1_fixes.md) | 引用关系：2.1.0 以 2.0.1 为基线，不重复定义着色规则 |
| 本文件 | 验收证据回填至 §验收标准 |

## 变更记录

| 日期 | 变更 | 影响范围 |
|---|---|---|
| 2026-11-21 | 初版：依据 2.0.0 跟读交互与流程反馈（7 组需求）编制 2.1.0 计划（T1–T10、B-201–B-215、R1–R7） | 本文件（新增） |
| 2026-11-21 | 按流程规范修订：去掉来源文件引用，补「需求条目」（场景/输入输出/验收/非目标）与「设计要点」（分层归属、状态承载、错误边界、组件注册、资源落点、数据结构影响、无新增依赖） | 本文件 §需求条目、§设计要点、§变更记录 |
| 2026-11-21 | 实现收口：设置页入口按确认结论改为仅 MINE 齿轮（T5/B-207/S-11 同步）；T2 改为底部独立操作栏、回放按钮留在内容区；删除 `DownloadResult` 占位通道（T7）；回填 §准出证据 | 本文件 §范围、§需求条目、§任务拆解、§验收标准、§变更记录 |
