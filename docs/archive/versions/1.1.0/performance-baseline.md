# 启动与内存性能基线（1.1.0 验收证据）

> 状态：**已归档**（随 1.1.0 归档）。本文件是 1.1.0 的版本验收证据，不再作为全局文档维护；历史结论不改写，事实性错误可修正并追加变更记录。

M3 阶段按「静态分析」执行：只给出可由代码推导的结论与算式，不填写任何未实测的数值；M6-3 的真机实测值见「设备实测」节。

## 冷启动路径（静态结论）

- `AndroidManifest.xml` 的 `<application>` 未声明 `android:name`，应用**没有**自定义 `Application` 子类，启动阶段无额外初始化代码。
- 启动 Activity 为 `.ui.home.HomeActivity`；其 `onCreate` 只执行 `setContentView(R.layout.activity_home)` 与两个 `setOnClickListener`，无文件读取、无 JSON 解析、无网络。
- 首页布局为 `ScrollView` + `LinearLayout`，无列表/图片加载。
- 课程 JSON 的读取与解析发生在进入课程列表之后：`AssetLessonRepository.loadLessons()` 整体包在 `withContext(Dispatchers.IO)` 中，`assets.open(...).bufferedReader().readText()` 与 `LessonJsonParser.parse(...)` 均在 IO 调度器执行，主线程无 I/O 与解析。

结论：**冷启动主线程无 I/O 与解析**；启动耗时由 Activity 创建与主题/布局 inflate 构成。

## 录音内存（静态结论）

代码位置：`app/src/main/java/com/english/app/data/recorder/AudioRecordVoiceRecorder.kt`。

- 采样参数：`SAMPLE_RATE = 16000`、`CHANNELS = 1`、`BITS_PER_SAMPLE = 16`（每样本 2 字节）。
- `capture()` 分配一个 `ShortArray(BUFFER_SAMPLES)`，`BUFFER_SAMPLES = 3200` → 3200 × 2 B = **6 400 B**（6.25 KiB）。
- 每次 `record.read(...)` 后按实际样本数分配 `ByteArray(read * BYTES_PER_SAMPLE)`，最大 3200 × 2 B = **6 400 B**，随即 `RandomAccessFile.write(bytes)` 落盘；PCM 数据**不在内存累积**。
- `AudioRecord` 缓冲区下限 `MIN_BUFFER_BYTES = 6400`，实际取 `maxOf(minBufferBytes, 6400)`。
- 单次录音上限 `ShadowingViewModel.MAX_RECORDING_MS = 30_000`（30 秒自动停止）。
- 单次录音磁盘占用：30 s × 16000 Hz × 2 B = **960 000 B（≈ 938 KiB）**；再加 44 字节 WAV 头。
- 同一时刻只保留 1 个录音文件（`currentRecording`）；`onRecordStart`、`onNext`、`onScreenStopped`、`onCleared` 均调用 `deleteRecording()`。

结论：**录音内存为常量级（≤ 约 13 KB 缓冲），与录音时长无关**。所谓「录音 3 分钟」在实现上是 6 轮 30 秒上限的循环，每轮结束即释放/覆盖，不产生累积内存或磁盘增长。

## 未测量项

以下数值需要真实设备。M3 时 `adb devices` 为空，故当时一律记录为「未测量 — 无连接设备」；M6-3 已采集冷启动与录音内存，内容库加载见「设备实测」节，课程列表加载未单独采集。本表保留原指标与复测步骤。

| 指标 | 状态 | 复测命令 / 步骤 |
|---|---|---|
| 冷启动耗时（`TotalTime`/`WaitTime`） | M3 时未测量（M6 已测，见后文） | `adb shell am start -W -n com.english.app/.ui.home.HomeActivity` |
| 录音期间内存峰值（PSS） | M3 时未测量（M6 已测，见后文） | 进入跟读页 → `adb shell dumpsys meminfo com.english.app` → 连续录制 6 轮 30 秒后再次采集，比较 `TOTAL` 行 |
| 课程列表加载耗时 | M3 时未测量（M6 未单独采集课程列表；已采集内容库） | 进入课程列表，`adb shell dumpsys gfxinfo com.english.app` 或 `am start -W` 期间观察 |

6 轮录音步骤：进入任一跟读课 → 点「点击/长按跟读」开始 → 等待 30 秒自动停止（或提前点击停止）→ 点「下一段」→ 重复 6 次。

## M4 新增指标（冷启动/内容库已测，远程播放内存待测）

M4 引入远程库拉取、LRC 下载缓存与 MP3 流式播放。冷启动与内容库加载已在 M6-3 采集；远程播放缓冲、列表与 LRC 缓存的 PSS 峰值尚未单独采集，下表保留采集方式：

| 指标 | 变化原因 | 采集方式 |
|---|---|---|
| 冷启动耗时 | 首页若在启动期触发库刷新会增加 I/O | `adb shell am start -W -n com.english.app/.ui.home.HomeActivity`；首次与二次启动各 3 次取中位数（M6-3 已测） |
| 内容库加载耗时 | 新增 HTTP 拉取与 JSON 解析（应全部在 IO 调度器） | 进入内容库时 `adb logcat` 打点或 `am start -W`（库页面）（M6-3 已测） |
| 内存峰值 | 远程播放缓冲、20 条/页列表与 LRC 缓存 | `adb shell dumpsys meminfo com.english.app`，进入内容库并播放后采集（未测） |

## 设备实测（M6-3，2026-11-15）

采集设备：`SM-G9500 / Android 9 / SDK 28 / 1080×2220`；被测产物：release `1.1.0 (10100)`；每项前先 `adb shell am force-stop com.english.app`。

| 指标 | 数值 | 设备 | 采集命令 |
|---|---|---|---|
| 冷启动 `TotalTime` | 280 / 314 / 270 ms，中位 **280 ms** | SM-G9500 / Android 9 / SDK 28 | 热身 1 次后，循环 3 次：`adb shell am force-stop com.english.app` → `adb shell am start -W -n com.english.app/.ui.home.HomeActivity` |
| 冷启动 `WaitTime` | 306 / 336 / 290 ms，中位 **306 ms** | 同上 | 同上命令输出 |
| 内容库 Activity 首帧 | 113 / 81 / 85 ms，中位 **85 ms** | 同上 | 首页点「内容库」后取 `adb logcat -d \| grep "Displayed com.english.app/.ui.library.LibraryActivity"` |
| 内容库 点击→内容出现 | 2304 / 2337 / 2365 ms，中位 **2337 ms** | 同上 | 首页点击「内容库」起计时，`adb shell uiautomator dump` 轮询到「全部」止；分辨率约 ±1 s，且每轮轮询含 dump 开销（约 1.5–2 s） |
| 录音前内存 | `TOTAL:` **76664 KB** | 同上 | 进入跟读页后 `adb shell dumpsys meminfo com.english.app` |
| 录音 6 轮后内存 | `TOTAL:` **70362 KB** | 同上 | 同一跟读段连续 6 轮「跟读 / 结束」后同上命令 |

说明：

- 该机 `dumpsys meminfo` 无 `TOTAL PSS` 字样，汇总行为 `TOTAL:    <KB>`（与 `TOTAL SWAP PSS` 同行），即 Pss(KB) 合计；本文档按该行取值。
- 6 轮后内存低于录音前，未出现累积增长；结合第五节「录音内存为常量级」的静态结论，可判定不存在录音导致的泄漏。
- 内容库两口径差异大：`Displayed` 只计 Activity 首帧，远程 `library.json` 拉取与列表填充发生在首帧之后，故点击→内容出现以秒计；优化目标是压缩这 2 s，而非首帧。

## 结论

静态基线仍成立：冷启动主线程无 I/O；录音内存与时长无关、上限恒定。M6-3 已在真机回填运行时数值（冷启动中位 280 ms、内容库首帧中位 85 ms、点击→内容出现中位 2337 ms、录音 6 轮内存未增长）；远程播放相关指标见上节。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-13 | 初版 | 冷启动路径与录音内存静态基线，运行时数值标注未测量 |
| 2026-11-15 | 范围声明 | 标注远程库/流式播放指标需在 M6-3 重新采集，旧静态结论不覆盖新路径 |
| 2026-11-15 | M6-3 设备实测 | 新增「设备实测」节：冷启动中位 280 ms、内容库首帧中位 85 ms、点击→内容出现中位 2337 ms、录音 6 轮 `TOTAL:` 76664→70362 KB；保留静态基线与「未测量项」原表 |
| 2026-11-15 | 审计修正 | 标题与结论标注 M6-3 已实测；未测量项状态改为「M3 时未测量（M6 已测）」；课程列表加载明确为未单独采集；M4 指标节区分已测（冷启动、内容库）与未测（远程播放内存） |
| 2026-11-15 | 归档 | 从全局文档移至 `docs/archive/versions/1.1.0/`，作为 1.1.0 验收证据；不再纳入全局文档清单 |
