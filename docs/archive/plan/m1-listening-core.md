# M1 计划：听力练习闭环

> 状态：**已归档**（2026-11-15 随 M3 收尾归档）。历史结论与验收结果不改写；事实性错误可修正并追加变更记录。验收证据见"实施结果与验收证据"。

上级文档：[roadmap.md](../../roadmap.md) · 流程规范：[development-process.md](../../development-process.md)

## 阶段目标

让用户能在 debug 构建上完成一次完整听力练习：选课 → 播放 → 答题 → 看到结果与进度。

## 起点事实（M1 开始前）

- `app/src/main/java/com/english/app/` 下无源码；`AndroidManifest.xml` 无任何组件。
- 已有依赖：appcompat 1.6.1、core-ktx 1.10.1、material 1.10.0。
- 无持久化组件（无 Room/DataStore 依赖）、无音频组件（无 Media3）。

## 范围

**包含**

- 启动页与课程列表页。
- 音频播放（本地原始资源或 asset 文件）。
- 单课题目作答与即时反馈。
- 练习结果与课程进度（跨会话保留）。
- 课程内容以 asset 内 JSON 提供。

**不包含**

- 录音与发音评分（M2）。
- 云端同步、账号。
- 广告、统计 SDK。

## 任务拆解

| ID | 任务 | 产出 | 依赖 | 验收要点 |
|---|---|---|---|---|
| M1-1 | 建立首个 Activity 与导航骨架 | `ui/home/HomeActivity`，`MAIN`/`LAUNCHER` intent-filter，`res/layout/` 布局 | 无 | `assembleDebug` 通过；安装后可从桌面启动 |
| M1-2 | 课程数据模型与 asset 加载 | `data/` 下课程仓库 + `assets/lessons/*.json`；`domain/` 模型类 | M1-1 | 仓库单元测试：解析合法/畸形 JSON，畸形输入返回明确错误类型而非 `null` |
| M1-3 | 课程列表页 | `ui/lessonlist/` 列表 + ViewModel（`Flow` 暴露状态） | M1-2 | 列表渲染 title/level/duration；空数据展示空态文案 |
| M1-4 | 音频播放器封装 | `data/player/` 单例播放控制器（基于 `MediaPlayer` 或 `SoundPool`，不新增依赖） | M1-1 | 单元测试覆盖状态机（idle/prepared/playing/paused）；播放中切页不崩溃 |
| M1-5 | 练习页与题目作答 | `ui/practice/` 页面 + ViewModel；题型：单选、听写填空 | M1-3、M1-4 | 答对/答错即时反馈；重复播放不叠加音轨 |
| M1-6 | 结果页与进度持久化 | `data/progress/` 基于 `SharedPreferences`（封装为仓库接口） | M1-5 | 结果页展示得分与错题；杀进程后进度仍在 |
| M1-7 | 文案与资源外部化 | 全量 `strings.xml`、`colors.xml`、night 主题 | 全阶段 | `lintDebug` 无 HardcodedText 新增 |

任务 M1-4 的播放器是 M2 示范句回放的唯一实现，接口在本阶段定型（play/pause/seek/release + 状态回调）。

## 当前事实（2026-11-11 完成）

M1-1 至 M1-7 全部落地：4 个 Activity（`ui/home`、`ui/lessonlist`、`ui/practice`、`ui/result`）与对应布局；课程来自 `app/src/main/assets/lessons/*.json`；播放器基于 `MediaPlayer` + `AudioPlayerProvider` 单例；进度写入 `SharedPreferences`（`lesson_progress`）；2 门课各 3 题，音频统一为 `assets/audio/placeholder_tone.wav`（3 秒 440 Hz 占位音）。新增依赖：gson 2.11.0（仅树模型解析）、androidx.recyclerview 1.3.2、androidx.lifecycle 2.6.2（viewmodel-ktx、runtime-ktx）、kotlinx-coroutines-android 1.7.3。

## 课程 JSON schema（唯一契约）

位置：`app/src/main/assets/lessons/<lesson_id>.json`。根对象：

| 字段 | 类型 | 约束 |
|---|---|---|
| `id` | String | 非空，匹配 `^[a-z0-9_]+$`，与文件名无关 |
| `title` | String | 非空 |
| `level` | String | 非空（如 `A1`、`A2`） |
| `durationSeconds` | Int | > 0 |
| `questions` | Array | 非空 |
| `shadowing` | Object | 可选；跟读内容（示范音频 + LRC 或自带起止毫秒），见下节 |

跟读对象（`shadowing`）：

| 字段 | 类型 | 约束 |
|---|---|---|
| `audio` | String | 媒体 URI；有 `lrc` 时必填，LRC 分段共用该音频 |
| `lrc` | String | 可选；必须是 `asset://` 路径，其他 scheme → `UNSUPPORTED_SCHEME` |
| `sentences` | Array | 可选；`lrc` 缺失时必填且非空 |

`sentences[]` 对象：`id`（非空且课内唯一，重复 → `DUPLICATE_SENTENCE_ID`）、`text`（非空）、`audio`（可选，缺省继承 `shadowing.audio`；两者皆无 → `MISSING`）、`startMs`/`endMs`（可选非负整数；`endMs <= startMs` → `OUT_OF_RANGE`；`startMs` 缺省按 0，`endMs` 缺省播放到结束）。

分段解析规则（`data/shadowing/ShadowingSegmentResolver.kt`，纯函数）：`lrc` 存在且解析出至少一行 → 每行一段，段末 = 下一行起始，最后一行播放到结束；否则回退 `sentences[]`；两者皆空 → `ShadowingLoadError.LRC_MISSING`（有 `lrc`）或 `NO_SEGMENTS`。LRC 文本格式支持 `[mm:ss]`、`[mm:ss.f]`、`[mm:ss.ff]`、`[mm:ss.fff]`；`[ar:]`/`[ti:]` 等无时间标签行与空文本行跳过（`data/shadowing/LrcParser.kt`）。

题目对象公共字段：`id`（课内唯一非空）、`type`（`single_choice` \| `dictation`）、`prompt`（非空）、`audio`（媒体 URI）、`explanation`（M5 增补，可选，存在时必须非空，空串 → `BLANK`；仅展示，不参与判分）。`single_choice` 额外：`options`（≥2 个非空字符串）、`answerIndex`（`0 ≤ i < options.size`）；`dictation` 额外：`answer`（非空）。未知字段忽略；任何字段不合法则整课加载失败。

`audio` 映射规则（`MediaSource`，定义于 `domain/model/MediaSource.kt`）：`asset://<相对路径>` → `MediaSource.Asset`；`http://` 或 `https://` → `MediaSource.Remote`；其他 scheme → `FieldErrorReason.UNSUPPORTED_SCHEME`。M1 数据统一写 `asset://audio/placeholder_tone.wav`；后续在线课程可返回 `https://` 地址，模型与解析器无需改动。`MediaSource.LocalFile(path)` 不由课程 JSON 产生，仅由录音回放（M2）创建，用于播放 `cacheDir` 下的 WAV。

占位示例：

```json
{
  "id": "lesson_01_greetings",
  "title": "日常问候",
  "level": "A1",
  "durationSeconds": 90,
  "questions": [
    {
      "id": "q1",
      "type": "single_choice",
      "prompt": "说话人如何问候对方？",
      "audio": "asset://audio/placeholder_tone.wav",
      "options": ["Good morning", "Good night", "See you"],
      "answerIndex": 0
    },
    {
      "id": "q2",
      "type": "dictation",
      "prompt": "听写你听到的句子",
      "audio": "asset://audio/placeholder_tone.wav",
      "answer": "How are you"
    }
  ]
}
```

解析错误类型：`LessonError.SourceMissing(sourceId)`、`MalformedJson(sourceId)`、`InvalidField(sourceId, path, reason)`；`FieldErrorReason` 取值 `MISSING`、`BLANK`、`INVALID_FORMAT`、`OUT_OF_RANGE`、`UNKNOWN_TYPE`、`DUPLICATE_QUESTION_ID`、`DUPLICATE_SENTENCE_ID`、`TOO_FEW_OPTIONS`、`UNSUPPORTED_SCHEME`。`sourceId` 是来源标识（M1 为 `lessons/<file>.json`，在线仓库可传 URL），解析器不假设它是文件名。

## 播放器接口（M2 复用契约）

定义于 `data/player/AudioPlayer.kt`，M2 不得新建第二套播放实现：

```kotlin
interface AudioPlayer {
    val state: StateFlow<PlaybackState>
    fun prepare(source: MediaSource)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun release()
}

enum class PlaybackStatus { IDLE, PREPARING, PREPARED, PLAYING, PAUSED, COMPLETED, ERROR }

data class PlaybackState(
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: PlayerError? = null,
)

sealed interface PlayerError {
    data class AssetMissing(val assetPath: String) : PlayerError
    data class FileMissing(val path: String) : PlayerError
    data class UnsupportedSource(val source: MediaSource) : PlayerError
    data class PlaybackFailed(val what: Int, val extra: Int) : PlayerError
}
```

> 接口修正（M4）：新增 `PlayerError.RemoteFailed(val url: String)`，`MediaSource.Remote` 改为真实流式播放（`RemoteUrl.encoded` + `MediaPlayer`），不再返回 `UnsupportedSource`；当前实现见 `data/player/AudioPlayer.kt`。

行为约定：`PLAYING` 时再次 `play()` 被状态机拒绝（不叠加音轨）；`COMPLETED` 后 `play()` 从 0 重新开始；`MediaSource.Asset` 走 `AssetManager.openFd`，`MediaSource.LocalFile` 走 `setDataSource(path)` 并在文件不可读时返回 `FileMissing`；`MediaSource.Remote` 在 M1 返回 `UnsupportedSource`，M4 起改为流式播放；不处理音频焦点与后台播放，切页由页面在 `onStop` 暂停，`onCleared()` 通过 `AudioPlayerProvider.release()` 释放。单测覆盖纯 JVM 状态机 `PlayerStateMachineTest`。

## 资源与文案约定

- `strings.xml` 按页面前缀：`home_*`、`lesson_*`、`practice_*`、`result_*`；格式串使用位置参数（如 `lesson_meta_format` = `级别 %1$s · %2$s`）。
- 可见文案全部引用 `strings.xml`；颜色仅 `answer_correct` / `answer_wrong` 两处新增，`values-night/colors.xml` 提供同名覆盖。
- View ID 使用 camelCase（`lessonList`、`playButton`、`submitButton`）；布局与资源名 lower_snake_case。

## 验收标准

1. 从桌面启动进入课程列表，选择任一课程进入练习，完成全部题目后到达结果页；全流程无崩溃。
2. 结果页得分 = 正确题数 / 总题数，四舍五入到整数，且与作答记录一致。
3. 退出应用重新进入，该课程显示"已完成"与上次得分。
4. 课程 JSON 缺失或字段不合法时，界面显示错误提示文案，不崩溃。
5. `.\gradlew.bat assembleDebug`、`.\gradlew.bat testDebugUnitTest`、`.\gradlew.bat lintDebug` 全部退出码 0。
6. 所有可见文案来自 `strings.xml`（`lintDebug` 的 HardcodedText 检查无新增告警）。

## 实施结果与验收证据

验收环境：Windows，设备 `CUS9SL03L1`（Android 12，1024×600，density 160）。

| # | 结论 | 证据 |
|---|---|---|
| 1 | 通过 | 真机走通 首页 → 课程列表 → 练习（3 题）→ 结果 → 列表；`adb logcat` 无 FATAL/AndroidRuntime 异常；播放中返回列表再进入其他课程无崩溃 |
| 2 | 通过 | 错 q1、对 q2（输入 `How  ARE you`）、对 q3 → 结果页显示 `67 分`、`答对 2 / 3 题`、错题回顾 1 条（2/3=66.67 → 67） |
| 3 | 通过 | `adb shell am force-stop com.english.app` 后重新启动，列表显示「已完成 · 上次 67 分」 |
| 4 | 通过 | 临时加入未闭合 JSON 后重装：列表显示「课程数据加载失败，请检查课程文件」+「重试」，不崩溃；移除后恢复。无课程 JSON（仅保留非 JSON 文件使 `lessons/` 进入 APK）时显示「暂无课程内容」 |
| 5 | 通过 | `assembleDebug`、`testDebugUnitTest`、`lintDebug` 均 BUILD SUCCESSFUL（退出码 0）；27 个单元测试 0 失败（解析器 11、状态机 7、进度 3、练习会话 6） |
| 6 | 通过 | `lint-results-debug.xml` 中 `HardcodedText` 命中数 0；全部界面文案位于 `res/values/strings.xml` |

已知限制：真机验证使用 440 Hz 占位音，未验证真实语音素材；`MediaSource.Remote` 在 M1 明确返回 `UnsupportedSource`（未实现网络播放）。这两项不影响本阶段 6 条验收。后续 M4 已实现远程播放，历史限制仅用于说明 M1 时点。

## 风险与缓解

| 风险 | 影响 | 缓解 | 实际情况 |
|---|---|---|---|
| 无音频素材来源 | M1-4 无法真机验证 | 先用纯听写/自备短音频占位；素材获取列为阶段前置条件 | 已用生成的 3 秒 440 Hz WAV 验证播放/暂停/完成链路；真实语音素材仍待补入 |
| 播放器状态与生命周期错配 | 切页或后台后音轨残留 | 状态机单测 + Activity 生命周期回调集中释放；M2 前复测 | 状态机 7 条单测通过；`onStop` 暂停、`onCleared` 释放；真机切页无残留、无崩溃 |
| JSON 课程结构早期反复 | 数据模型返工 | M1-2 先定 schema 并写进本文档，后续只允许新增可选字段 | schema 已写入上文；`MediaSource` 隔离 asset/remote，后续只增字段 |
| 过早引入持久化框架 | 依赖膨胀、迁移成本 | 本阶段只用 `SharedPreferences` 抽象接口；M2 再评估替换 | 已按接口实现，未引入 Room/DataStore |

## 文档同步

本阶段完成或调整以下内容后，必须同步更新文档（规则见 [doc-update-policy.md](../../../../docs/doc-update-policy.md)）：课程 JSON schema、播放器接口、`strings.xml` 命名约定、构建命令变更。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-11 | 初版 | 定义 7 个任务与 6 条验收标准 |
| 2026-11-11 | 实施完成 | 补充课程 JSON schema、播放器接口（`AudioPlayer`/`PlaybackState`/`PlayerError`）、资源命名约定、当前事实与逐条验收证据；M1-1..M1-7 全部完成，状态置为已完成 |
| 2026-11-12 | 补齐跟读契约 | 课程 schema 新增可选 `shadowing` 对象（`audio`/`lrc`/`sentences[]` 与 `DUPLICATE_SENTENCE_ID`）；`MediaSource` 新增 `LocalFile`、`PlayerError` 新增 `FileMissing`；补充 LRC 与分段解析规则。M1 既有字段语义不变 |
| 2026-11-15 | 归档 | 文档移至 docs/archive/plan/，链接深度更新；结论不改写 |
| 2026-11-15 | 课程 schema 增补 `explanation` | M5-4 为题目对象新增可选字段 `explanation`（存在时必须为非空字符串，空串报 `BLANK`；仅展示，不参与判分）。题目字段表以 [M5 计划](../../archive/plan/m5-learning-experience.md) 为准 |
| 2026-11-15 | 审计修正 | 题目字段表补 `explanation`；播放器契约补充 M4 新增的 `PlayerError.RemoteFailed` 与远程播放实现，历史 M1 限制保留说明 |
