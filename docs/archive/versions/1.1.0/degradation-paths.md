# 降级路径演练（1.1.0 验收证据）

> 状态：**已归档**（随 1.1.0 归档）。本文件是 1.1.0 的版本验收证据，不再作为全局文档维护；历史结论不改写，事实性错误可修正并追加变更记录。

三条路径的触发步骤、预期文案、可恢复操作与执行结果。文案键名与中文均以 `app/src/main/res/values/strings.xml` 为准。

环境说明：2026-11-15 在真机 `98895a454f43504c51`（SM-G9500 / Android 9 / SDK 28）上完成三条结论：第 1 节通过（离线缓存 + 远程音频错误文案）、第 2 节通过（拒绝麦克风权限的错误态与恢复）、第 3 节不适用（识别服务未引入）。

> 适用范围：M4 已实现远程播放与网络错误模型（`PlayerError.RemoteFailed`），第 1 节按新文案 `playback_error_network` 与内容库离线缓存重写，并已在设备复测通过；第 2 节由 M6-2 在设备演练完成。

## 1. 网络不可用 / 远程音频加载失败

M4 起 `MediaSource.Remote` 由 `MediaPlayerAudioPlayer` 通过 `RemoteUrl.encoded(url)` 流式播放；网络失败、HTTP 错误或 `prepareAsync` 抛出 `IOException` 统一映射为 `PlayerError.RemoteFailed` → `playback_error_network`「网络不可用或音频加载失败，请检查网络后重试」。`library.json` 拉取失败但存在缓存时，内容库沿用缓存并在顶部显示 `library_stale_notice`「内容更新失败，展示离线缓存」。

复现（内容库离线）：

1. 首页「内容库」首次加载成功后，打开飞行模式，在 ActionBar 点「刷新」。
2. 预期：列表保留缓存条目，顶部出现 `library_stale_notice`；类目筛选与「加载更多」仍可用。

复现（远程音频）：

1. 飞行模式下从内容库进入任一可跟读条目（该条 LRC 已缓存）。
2. 点「重播示范」。
3. 预期：跟读页显示 `playback_error_network`，不崩溃；可返回内容库再返回首页。

复现（URL 失效）：把本机 `filesDir/library/library.json` 中某条 `mp3_url` 改为 `https://invalid.invalid/x.mp3`（或断网服务端不可达），进入该条点「重播示范」，预期同样显示 `playback_error_network`。

可恢复操作：恢复网络后点跟读页「重试」（`viewModel.onRetry()`）或返回重新进入；内容库点「刷新」。跟读页不自动重试。

执行结果：**通过（设备 `98895a454f43504c51`，2026-11-15）**。飞行模式下点「刷新」，列表保留 40 条缓存并显示 `library_stale_notice`；进入已缓存 LRC 的条目后，示范播放 20 s 超时显示 `playback_error_network`，应用未崩溃。解析与离线回退的 JVM 证据见 `RemoteLibraryRepositoryTest`、`RemoteLibraryShadowingTest`。

## 2. 拒绝麦克风权限

触发：

1. 进入「口语跟读」任一课（首次安装未授予 `RECORD_AUDIO`）。
2. 点「点击/长按跟读」→ 系统权限弹窗选「拒绝」。

预期：页面显示 `shadowing_error_permission`「需要录音权限才能跟读」，同时出现「前往设置」按钮（`shadowing_open_settings`）与「重试」按钮（`state_retry`）。

可恢复操作：

- 点「重试」→ `ShadowingViewModel.onRetry()` 清除文案与「前往设置」。
- 点「前往设置」→ `ShadowingActivity.openAppSettings()` 依次尝试应用详情页、系统设置页；授予权限返回后再点录音可正常录制。

执行结果：**通过（设备 `98895a454f43504c51`，2026-11-15）**。`adb shell pm revoke com.english.app android.permission.RECORD_AUDIO` + `am force-stop` 后从首页「口语跟读」→「日常问候」→「点击/长按跟读」，系统弹窗「是否允许SpeakEnglish录制音频？」选「拒绝」；页面随即显示「需要录音权限才能跟读」+「重试」+「前往设置」。点「重试」后文案与按钮消失，重新点录音会再次弹权限窗；再次拒绝后点「前往设置」跳到 `com.android.settings/.applications.InstalledAppDetails`（应用详情页）。`pm grant` 恢复权限后返回，点录音正常进入「正在录音，点击结束」，可正常结束并回放。

## 3. 识别服务缺失

结论：**不适用**。

证据：

```bat
grep -rn "SpeechRecognizer\|RecognitionService\|RecognizerIntent" app/src/main
```

命中 0。跟读链路只使用本地 `AudioRecord` 录音 + `MediaPlayer` 回放（`AudioRecordVoiceRecorder`、`MediaPlayerAudioPlayer`），不依赖系统识别服务；M2 的评分/识别（M2-3、M2-4、M2-5、M2-7）暂缓，M3 不引入，M4–M6 也不引入。

因此本场景没有可复现的失败路径，也不产生额外文案。设备可用后无需演练。

## 结果汇总

| 路径 | 文案键 | 可恢复操作 | 结果 |
|---|---|---|---|
| 无网络 / 远程音频 | `playback_error_network`、`library_stale_notice` | 恢复网络后「刷新」/「重试」 | 通过（设备 `98895a454f43504c51`） |
| 拒绝麦克风权限 | `shadowing_error_permission`、`shadowing_open_settings`、`state_retry` | 「重试」「前往设置」（`pm grant` 后恢复） | 通过（设备 `98895a454f43504c51`） |
| 识别服务缺失 | — | — | 不适用（`grep` 命中 0） |

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-13 | 初版 | 记录三条降级路径、文案与未覆盖状态 |
| 2026-11-15 | 范围校正 | 修正暂缓任务范围为 M2-3/4/5/7；标注第 1 节在 M4 远程播放落地后必须改写；设备项转 M6 回填；补变更记录表 |
| 2026-11-15 | M4 改写第 1 节 | 远程播放落地后按 `playback_error_network` 与 `library_stale_notice` 重写网络降级路径；汇总表同步 |
| 2026-11-15 | 设备复测 | 第 1 节在设备 `98895a454f43504c51` 通过（离线缓存提示与网络音频错误文案） |
| 2026-11-15 | M6-2 第 2 节演练 | `pm revoke` → 点跟读 → 拒绝 → 错误文案 + 「重试」+「前往设置」；「重试」清除错误、「前往设置」跳应用详情页、`pm grant` 后录制恢复 |
| 2026-11-15 | 证据口径 | 第 2 节与汇总表改为设备操作步骤与界面文案记录，过程材料不纳入仓库 |
| 2026-11-15 | 归档 | 从全局文档移至 `docs/archive/versions/1.1.0/`，作为 1.1.0 验收证据；不再纳入全局文档清单 |
