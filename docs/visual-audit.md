# 视觉与主题一致性审查（M3-1）

审查对象：`app/src/main/res/layout/` 下的 6 个页面。主题：`Theme.SpeakEnglish`（`values/themes.xml` 浅色 / `values-night/themes.xml` 深色）。

## 环境与证据限制

- 执行环境：`adb devices` 返回空列表，未配置 AVD，因此**没有设备侧截图**。
- 本文件中的「通过」均来自静态核对：布局文件、`values/` 与 `values-night/` 资源、颜色字面量扫描。
- 设备可用后按下节命令补齐截图，并把「证据」列的静态结论替换为截图文件名；截图目录 `docs/evidence/` 由 [M6-2](plan/m6-device-release.md) 创建。
- 本矩阵只覆盖 M3 时点的 6 个页面。M4（内容库）与 M5（切题/解析/大字号）新增界面必须在 M6-2 追加页面行后重跑，未追加前本文件不能作为新页面的视觉结论。

截图命令（浅色 ↔ 深色）：

```bat
adb shell cmd uimode night no
adb exec-out screencap -p > docs/evidence/m3/home_light.png

adb shell cmd uimode night yes
adb exec-out screencap -p > docs/evidence/m3/home_dark.png
```

页面进入命令（Activity 与包名见 `AndroidManifest.xml`）：

```bat
adb shell am start -n com.english.app/.ui.home.HomeActivity
adb shell am start -n com.english.app/.ui.lessonlist.LessonListActivity
adb shell am start -n com.english.app/.ui.shadowing.ShadowingLessonListActivity
```

练习页与结果页依赖课程 ID，需从课程列表点击进入；跟读页从跟读列表点击进入。

## 页面 × 主题矩阵

检查项统一为：文本可读性（对比度）、控件在小屏/大字号下不被裁切、空态/错误态/加载态可见且文案正确、无硬编码颜色。

| 页面 | 主题 | 检查项 | 证据 | 结论 |
|---|---|---|---|---|
| 首页 `activity_home.xml` | 浅色 | 文本可读性 | 仅使用 `?attr/textAppearance*` 与主题色；无字面色值 | 通过 |
| 首页 | 深色 | 文本可读性 | 同上 | 通过 |
| 首页 | 浅/深 | 大字号不裁切 | 根节点为 `ScrollView` + `fillViewport=true`，内容 `wrap_content` | 通过（本次修复） |
| 课程列表 `activity_lesson_list.xml` | 浅色 | 列表文案、空态 | 文案全部来自 `strings.xml`；空态/错误态由 `StateView` 渲染 | 通过 |
| 课程列表 | 深色 | 列表文案、空态 | 同上 | 通过 |
| 课程列表 | 浅/深 | 加载态不闪烁 | `LessonListViewModel.refresh()` 在已有内容时不再回 `Loading` | 通过 |
| 练习页 `activity_practice.xml` | 浅色 | 答对/答错反馈颜色 | `answer_correct` = `#2E7D32`，`answer_wrong` = `#C62828` | 通过（见对比度表） |
| 练习页 | 深色 | 答对/答错反馈颜色 | `values-night/colors.xml` 覆盖为 `#81C784` / `#EF9A9A` | 通过（见对比度表） |
| 练习页 | 浅/深 | 题目区滚动 + 状态层 | 根节点 `FrameLayout`；`contentColumn` 可隐藏，`StateView` 覆盖 | 通过（本次接入） |
| 结果页 `activity_result.xml` | 浅色 | 分数与错题文案 | 仅主题文本样式，无颜色覆盖 | 通过 |
| 结果页 | 深色 | 分数与错题文案 | 同上 | 通过 |
| 跟读列表 `activity_shadowing_lesson_list.xml` | 浅色 | 列表文案、空态 | 与课程列表同构，复用 `StateView` | 通过 |
| 跟读列表 | 深色 | 列表文案、空态 | 同上 | 通过 |
| 跟读页 `activity_shadowing.xml` | 浅色 | 错误文案颜色 | `errorText` 使用 `@color/answer_wrong`（浅色 5.62:1） | 通过 |
| 跟读页 | 深色 | 错误文案颜色 | `@color/answer_wrong` 深色为 `#EF9A9A`（8.71:1） | 通过 |
| 跟读页 | 浅/深 | 页面级加载/加载失败/空态 | 由 `StateView` 渲染，`contentScroll` 整体隐藏 | 通过（本次接入） |

所有页面的设备截图：**未覆盖（无连接设备）**。

## 对比度计算

公式：WCAG 2.x 相对亮度，正文阈值 ≥ 4.5:1，大字号（≥18pt 或 ≥14pt 粗体）阈值 ≥ 3:1。背景取主题 `colorBackground`：浅色 `#FFFFFF`，深色按 Material Dark 基线 `#121212`。

| 前景 | 背景 | 用途 | 对比度 | 阈值 | 结论 |
|---|---|---|---|---|---|
| `#2E7D32`（`answer_correct`） | `#FFFFFF` | 浅色练习答对反馈 | 5.13:1 | 4.5:1 | 通过 |
| `#C62828`（`answer_wrong`） | `#FFFFFF` | 浅色答错/播放错误 | 5.62:1 | 4.5:1 | 通过 |
| `#81C784`（深色 `answer_correct`） | `#121212` | 深色练习答对反馈 | 9.31:1 | 4.5:1 | 通过 |
| `#EF9A9A`（深色 `answer_wrong`） | `#121212` | 深色答错/播放错误 | 8.71:1 | 4.5:1 | 通过 |

复核方式：对四个颜色对逐对计算（`v = c/255`；`c ≤ 0.03928` 时 `v/12.92`，否则 `((c+0.055)/1.055)^2.4`；`L = 0.2126R + 0.7152G + 0.0722B`；对比度 `(L_max+0.05)/(L_min+0.05)`）。

## M5 字号层级（静态）

`app/src/main/res/values/styles.xml` 定义练习页文本样式，`res/layout/` 中不出现 `textSize`：

| 样式 | 父样式 | 字号 | 使用位置 |
|---|---|---|---|
| `TextAppearance.SpeakEnglish.PracticeProgress` | `TextAppearance.MaterialComponents.Body2` | 16sp | 题号进度 `progressText` |
| `TextAppearance.SpeakEnglish.PracticePrompt` | `TextAppearance.MaterialComponents.Headline6` | 20sp | 题干 `questionPrompt` |
| `TextAppearance.SpeakEnglish.PracticeOption` | `TextAppearance.MaterialComponents.Body1` | 16sp | 单选选项（代码创建，`setTextAppearance` 应用） |
| `TextAppearance.SpeakEnglish.PracticeExplanation` | `TextAppearance.MaterialComponents.Body1` | 16sp | 答后解析 `explanationText` |

间距 token 位于 `res/values/dimens.xml`（`spacing_small` 8dp、`spacing_medium` 12dp、`spacing_large` 16dp），当前仅练习页布局引用。

静态检查：`grep android:textSize app/src/main/res/layout/*.xml` 命中 0。设备截图（浅/深色、大字号）仍由 [M6-2](plan/m6-device-release.md) 回填。

## 修复项

1. **首页不可滚动**：固定居中的 `LinearLayout` 在字体放大或小屏上会裁掉「口语跟读」按钮。已改为 `ScrollView`（`fillViewport=true`）+ 内部居中 `LinearLayout`。
2. **状态表现分散**：两个列表页各 4 个状态 View、练习页把加载/错误写进 `progressText`/`feedbackText`、跟读页用独立 `ProgressBar`。已统一为 `ui/common/StateView.kt` + `res/layout/view_state.xml`，四个页面共用。
3. **播放错误文案不区分原因**：练习页与跟读页都只显示「音频播放失败」。已改为按 `PlayerError` 变体取文案（`ui/common/PlaybackErrorMessage.kt`）：资源缺失、远程音频不支持、播放失败三类。

## 硬编码颜色与主题成对性核对

```bat
grep -rnE "#[0-9A-Fa-f]{6}" app/src/main/res/layout app/src/main/res/values
```

- 结果：命中仅存在于 `app/src/main/res/values/colors.xml` 与 `values-night/colors.xml`；`res/layout/` 命中 0。
- `values/themes.xml` 与 `values-night/themes.xml` 均定义 `Theme.SpeakEnglish`，父主题同为 `Theme.MaterialComponents.DayNight.DarkActionBar`，条目一一对应（`colorPrimary`、`colorPrimaryVariant`、`colorOnPrimary`、`colorSecondary`、`colorSecondaryVariant`、`colorOnSecondary`、`android:statusBarColor`）。
- `values-night/colors.xml` 只覆盖 `answer_correct` / `answer_wrong`，其余颜色共用浅色定义，属 DayNight 合法配置。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-13 | 初版 | 6 个页面的静态视觉核对、对比度计算与 3 项修复 |
| 2026-11-15 | 范围声明 | 标注矩阵仅覆盖 M3 页面；M4/M5 新页面由 M6-2 追加并重跑；截图目录由 M6 创建 |
| 2026-11-15 | M5 字号层级 | 新增 4 个 `TextAppearance.SpeakEnglish.*` 样式（16/20/16/16sp）与 3 个间距 token 的静态说明；布局中 `textSize` 命中 0；截图仍待 M6-2 |
