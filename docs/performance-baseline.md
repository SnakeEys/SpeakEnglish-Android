# 启动与内存性能基线（M3-3）

本阶段按「静态分析」执行：只给出可由代码推导的结论与算式，不填写任何未实测的数值。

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

以下数值需要真实设备，当前 `adb devices` 为空，一律记录为「未测量 — 无连接设备」，待设备可用后追加实测值，不填推测值。

| 指标 | 状态 | 复测命令 / 步骤 |
|---|---|---|
| 冷启动耗时（`TotalTime`/`WaitTime`） | 未测量 — 无连接设备 | `adb shell am start -W -n com.english.app/.ui.home.HomeActivity` |
| 录音期间内存峰值（PSS） | 未测量 — 无连接设备 | 进入跟读页 → `adb shell dumpsys meminfo com.english.app` → 连续录制 6 轮 30 秒后再次采集，比较 `TOTAL PSS` |
| 课程列表加载耗时 | 未测量 — 无连接设备 | 进入课程列表，`adb shell dumpsys gfxinfo com.english.app` 或 `am start -W` 期间观察 |

6 轮录音步骤：进入任一跟读课 → 点「点击/长按跟读」开始 → 等待 30 秒自动停止（或提前点击停止）→ 点「下一段」→ 重复 6 次。

## M4 后的口径变化（待重测）

M4 引入远程库拉取、LRC 下载缓存与 MP3 流式播放，以下指标必须在 M6-3 重新采集，不能沿用本文件的静态结论：

| 指标 | 变化原因 | 采集方式 |
|---|---|---|
| 冷启动耗时 | 首页若在启动期触发库刷新会增加 I/O | `adb shell am start -W -n com.english.app/.ui.home.HomeActivity`；首次与二次启动各 3 次取中位数 |
| 内容库加载耗时 | 新增 HTTP 拉取与 JSON 解析（应全部在 IO 调度器） | 进入内容库时 `adb logcat` 打点或 `am start -W`（库页面） |
| 内存峰值 | 远程播放缓冲、20 条/页列表与 LRC 缓存 | `adb shell dumpsys meminfo com.english.app`，进入内容库并播放后采集 |

## 结论

本阶段的性能口径为静态基线：冷启动主线程无 I/O；录音内存与时长无关、上限恒定。运行时数值（启动耗时、内存峰值）在设备可用后按上表复测并回填；远程播放相关指标见上节。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-13 | 初版 | 冷启动路径与录音内存静态基线，运行时数值标注未测量 |
| 2026-11-15 | 范围声明 | 标注远程库/流式播放指标需在 M6-3 重新采集，旧静态结论不覆盖新路径 |
