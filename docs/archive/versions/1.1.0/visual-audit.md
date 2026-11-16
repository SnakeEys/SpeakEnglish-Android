# 视觉与主题一致性审查（1.1.0 验收证据）

> 状态：**已归档**（随 1.1.0 归档）。本文件是 1.1.0 的版本验收证据，不再作为全局文档维护；历史结论不改写，事实性错误可修正并追加变更记录。

审查对象：`app/src/main/res/layout/` 下的页面布局。主题：`Theme.SpeakEnglish`（`values/themes.xml` 浅色 / `values-night/themes.xml` 深色）。

## 环境与证据

- 设备：`98895a454f43504c51`（SM-G9500 / `dreamqltezc` / Android 9 / SDK 28 / 1080×2220 / density 480）。
- 被测产物：release `1.1.0 (10100)`（`app-release.apk`，sha256 `feae2177…045bc7`；当前构建产物，重新构建会变化）。
- 本文件包含两部分：静态资源核对（M3 时点）与 M6 时点的设备现场核对结论。核对以逐页实际操作为准，过程材料不纳入仓库。

## 页面进入与主题切换命令（设备实测）

非启动页 Activity 全部 `android:exported="false"`，`am start -n` 会抛 `SecurityException: ... not exported from uid`，因此只有首页可用 `am start` 打开：

```bat
adb shell am start -n com.english.app/.ui.home.HomeActivity
```

其余页面一律由首页按钮点击进入（坐标取自 `adb shell uiautomator dump` 的 `bounds` 中心）：

| 目标页面 | 进入方式 |
|---|---|
| 课程列表 / 练习 / 结果 | 首页「开始练习」→ 点课程 → 答题 →「查看结果」 |
| 跟读列表 / 跟读页 | 首页「口语跟读」→ 点课程 |
| 内容库 | 首页「内容库」 |

主题与字号切换：

```bat
adb shell settings put system font_scale 1.0   :: 基准；大字号用 1.3
adb shell cmd uimode night yes                 :: 深色
adb shell cmd uimode night no                  :: 浅色
```

注意：本机 `UiModeManagerService` 的 `mNightModeLocked=true`，`cmd uimode night` 返回 `Night mode: no` 且不生效；深色需经「设置 → 显示 → 夜间模式 → 立即启用」切换（`adb shell am start -a android.settings.DISPLAY_SETTINGS` 后点击亦可）。字号用 `font_scale` 直接生效。

## 页面 × 主题矩阵

检查项统一为：文本可读性（对比度）、控件在小屏/大字号下不被裁切、空态/错误态/加载态可见且文案正确、无硬编码颜色。「核对方式」列区分设备现场核对与静态核对。

| 页面 | 主题 | 检查项 | 核对方式 | 结论 |
|---|---|---|---|---|
| 首页 `activity_home.xml` | 浅色 | 文本可读性 | 设备 | 通过 |
| 首页 | 深色 | 文本可读性 | 设备 | 通过 |
| 首页 | 浅色 1.3 | 大字号不裁切 | 设备 | 通过 |
| 课程列表 `activity_lesson_list.xml` | 浅色 | 列表文案、空态 | 设备 | 通过 |
| 课程列表 | 深色 | 列表文案、空态 | 设备 | 通过 |
| 课程列表 | 浅色 1.3 | 大字号不裁切 | 设备 | 通过 |
| 课程列表 | 浅/深 | 加载态不闪烁 | 静态 | 通过（`LessonListViewModel.refresh()` 在已有内容时不再回 `Loading`） |
| 练习页 `activity_practice.xml` | 浅色 | 答对/答错反馈颜色 | 设备 | 通过（见对比度表） |
| 练习页 | 深色 | 答对/答错反馈颜色 | 设备 | 通过（见对比度表） |
| 练习页 | 浅色 | 答题态（播放/重听/选项/提交） | 设备 | 通过 |
| 练习页 | 深色 | 答题态 | 设备 | 通过 |
| 练习页 | 浅/深 | 答后解析 + 上一题/下一题 可见 | 设备 | 通过（解析文案完整换行；切题按钮常驻可见） |
| 练习页 | 浅色 1.3 | 解析与切题不裁切 | 设备 | 通过 |
| 结果页 `activity_result.xml` | 浅色 | 分数与错题文案 | 设备 | 通过 |
| 结果页 | 深色 | 分数与错题文案 | 设备 | 通过 |
| 跟读列表 `activity_shadowing_lesson_list.xml` | 浅色 | 列表文案、空态 | 设备 | 通过 |
| 跟读列表 | 深色 | 列表文案、空态 | 设备 | 通过 |
| 跟读页 `activity_shadowing.xml` | 浅色 | 示范文案与跟读按钮 | 设备 | 通过 |
| 跟读页 | 深色 | 示范文案与跟读按钮 | 设备 | 通过 |
| 跟读页 | 浅色 1.3 | 大字号不裁切 | 设备 | 通过 |
| 跟读页 | 浅色 | 权限拒绝态（错误文案 + 重试 + 前往设置） | 设备 | 通过 |
| 内容库 `activity_library.xml`（M4） | 浅色 | 类目筛选、列表、加载更多 | 设备 | 通过 |
| 内容库（M4） | 深色 | 同上 | 设备 | 通过 |
| 内容库（M4） | 浅色 1.3 | 大字号不裁切 | 设备 | 通过 |

设备核对范围：8 类画面（首页、课程列表、练习答题态、练习答后解析、结果、跟读列表、跟读页、内容库）× 浅/深两轮，另加 `font_scale=1.3` 的 5 页（首页、课程列表、练习答后、跟读页、内容库）与跟读页权限拒绝态。大字号核对结果：文本与按钮完整可见，无裁切、无重叠。

观察（不阻塞本次发布，未改动）：练习页提交后 `submitButton` 文案会变为「下一题」，与常驻的 `nextButton` 同名，同屏出现两个「下一题」。属 M5 既有交互设计，语义上一个是「本题已答，继续」、一个是固定导航；如需区分，指定文案变更后单独处理。

## 对比度计算

公式：WCAG 2.x 相对亮度，正文阈值 ≥ 4.5:1，大字号（≥18pt 或 ≥14pt 粗体）阈值 ≥ 3:1。背景取主题 `colorBackground`：浅色 `#FFFFFF`，深色按 Material Dark 基线 `#121212`。

| 前景 | 背景 | 用途 | 对比度 | 阈值 | 结论 |
|---|---|---|---|---|---|
| `#2E7D32`（`answer_correct`） | `#FFFFFF` | 浅色练习答对反馈 | 5.13:1 | 4.5:1 | 通过 |
| `#C62828`（`answer_wrong`） | `#FFFFFF` | 浅色答错/播放错误 | 5.62:1 | 4.5:1 | 通过 |
| `#81C784`（深色 `answer_correct`） | `#121212` | 深色练习答对反馈 | 9.31:1 | 4.5:1 | 通过 |
| `#EF9A9A`（深色 `answer_wrong`） | `#121212` | 深色答错/播放错误 | 8.71:1 | 4.5:1 | 通过 |

复核方式：对四个颜色对逐对计算（`v = c/255`；`c ≤ 0.03928` 时 `v/12.92`，否则 `((c+0.055)/1.055)^2.4`；`L = 0.2126R + 0.7152G + 0.0722B`；对比度 `(L_max+0.05)/(L_min+0.05)`）。设备核对结果与静态值一致：答对为绿、答错为红，深色下均清晰可读。

## M5 字号层级（静态 + 设备）

`app/src/main/res/values/styles.xml` 定义练习页文本样式，`res/layout/` 中不出现 `textSize`：

| 样式 | 父样式 | 字号 | 使用位置 |
|---|---|---|---|
| `TextAppearance.SpeakEnglish.PracticeProgress` | `TextAppearance.MaterialComponents.Body2` | 16sp | 题号进度 `progressText` |
| `TextAppearance.SpeakEnglish.PracticePrompt` | `TextAppearance.MaterialComponents.Headline6` | 20sp | 题干 `questionPrompt` |
| `TextAppearance.SpeakEnglish.PracticeOption` | `TextAppearance.MaterialComponents.Body1` | 16sp | 单选选项（代码创建，`setTextAppearance` 应用） |
| `TextAppearance.SpeakEnglish.PracticeExplanation` | `TextAppearance.MaterialComponents.Body1` | 16sp | 答后解析 `explanationText` |

间距 token 位于 `res/values/dimens.xml`（`spacing_small` 8dp、`spacing_medium` 12dp、`spacing_large` 16dp），当前仅练习页布局引用。

静态检查：`grep android:textSize app/src/main/res/layout/*.xml` 命中 0。设备复核：`system font_scale=1.3` 下逐页核对，无裁切、无重叠。

## 修复项

1. **首页不可滚动**：固定居中的 `LinearLayout` 在字体放大或小屏上会裁掉「口语跟读」按钮。已改为 `ScrollView`（`fillViewport=true`）+ 内部居中 `LinearLayout`（`font_scale=1.3` 设备核对通过）。
2. **状态表现分散**：两个列表页各 4 个状态 View、练习页把加载/错误写进 `progressText`/`feedbackText`、跟读页用独立 `ProgressBar`。已统一为 `ui/common/StateView.kt` + `res/layout/view_state.xml`，当前 5 个页面共用（课程列表、练习、跟读列表、跟读页、内容库）。
3. **播放错误文案不区分原因**：练习页与跟读页都只显示「音频播放失败」。已改为按 `PlayerError` 变体取文案（`ui/common/PlaybackErrorMessage.kt`）：资源缺失、远程音频不支持、网络失败、其他播放失败四类。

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
| 2026-11-15 | 范围声明 | 标注矩阵仅覆盖 M3 页面；M4/M5 新页面由 M6-2 追加并重跑 |
| 2026-11-15 | M5 字号层级 | 新增 4 个 `TextAppearance.SpeakEnglish.*` 样式（16/20/16/16sp）与 3 个间距 token 的静态说明 |
| 2026-11-15 | M6 设备复核 | 8 类画面 × 浅/深 + 大字号 5 页 + 权限拒绝态逐页核对；新增内容库、练习答后解析、切题行；修正 `am start` 进入命令（非导出 Activity 不可用）与深色切换方式（该机 night mode 被锁定）；补「两个『下一题』」观察项 |
| 2026-11-15 | 证据口径调整 | 视觉结论以设备现场核对为准，过程材料不纳入仓库；矩阵改为「核对方式（设备/静态）」列 |
| 2026-11-15 | 审计修正 | APK sha256 更新为当前产物；播放错误文案由三类改为四类（新增网络失败）；`StateView` 共用页面数更新为 5 |
| 2026-11-15 | 归档 | 从全局文档移至 `docs/archive/versions/1.1.0/`，作为 1.1.0 验收证据；引用方同步更新链接 |
