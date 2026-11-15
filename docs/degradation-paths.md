# 降级路径演练（M3-5）

三条路径的触发步骤、预期文案、可恢复操作与执行结果。文案键名与中文均以 `app/src/main/res/values/strings.xml` 为准。

环境说明：当前 `adb devices` 为空、无 AVD，所有设备执行项标记「未覆盖（无连接设备）」；命令与复现步骤已写入，设备可用后按 [M6-2](plan/m6-device-release.md) 执行并改为「通过」。

> 适用范围变更：本文件第 1 节记录的是 M3 时点「`MediaSource.Remote` 不支持播放」的现状。M4 将实现远程播放并新增网络错误模型（`PlayerError.RemoteFailed`），届时第 1 节必须改写为「网络不可用 / 远程音频加载失败」并按新文案重测；M4 准出前不得沿用本节结论。

## 1. 无网络 / 远程音频不可用

当前实现不支持 `MediaSource.Remote`：`MediaPlayerAudioPlayer.kt` 对 `MediaSource.Remote` 直接 `machine.fail(PlayerError.UnsupportedSource(source))`。因此该场景等价于「远程音频不可用」。

复现（听力）：

1. 临时把 `app/src/main/assets/lessons/lesson_01_greetings.json` 中任一题目的 `audio` 改为 `"https://example.com/missing.wav"`。
2. `.\gradlew.bat assembleDebug` → 安装 → 首页「开始练习」→ 进入该课。
3. 点「播放」。

预期：题目区下方出现 `playback_error_remote`「该音频需要联网播放，当前版本暂不支持」。

复现（跟读）：

1. 临时把某课 `shadowing.audio` 改为 HTTPS 地址（若该课用 LRC 分段，`lrc` 指向的音频由 `shadowing.audio` 覆盖时同样生效；无 `lrc` 时保留 `sentences[]`）。
2. 进入「口语跟读」→ 该课。

预期：示范播放失败后显示同一文案 `playback_error_remote`。

可恢复操作：错误由 `PlaybackState.error` 驱动，点「播放/重听」不会清除文案；离开课程重新进入可复位。跟读页点「重试」（`viewModel.onRetry()`）清除提示。

清理要求：演练后撤销 JSON 修改，并确认 `grep -rn "https://" app/src/main/assets` 命中 0。

执行结果：**未覆盖（无连接设备）**。

## 2. 拒绝麦克风权限

触发：

1. 进入「口语跟读」任一课（首次安装未授予 `RECORD_AUDIO`）。
2. 点「点击/长按跟读」→ 系统权限弹窗选「拒绝」。

预期：页面显示 `shadowing_error_permission`「需要录音权限才能跟读」，同时出现「前往设置」按钮（`shadowing_open_settings`）与「重试」按钮（`state_retry`）。

可恢复操作：

- 点「重试」→ `ShadowingViewModel.onRetry()` 清除文案与「前往设置」。
- 点「前往设置」→ `ShadowingActivity.openAppSettings()` 依次尝试应用详情页、系统设置页；授予权限返回后再点录音可正常录制。

执行结果：**未覆盖（无连接设备）**。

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
| 无网络 / 远程音频 | `playback_error_remote` | 离开重进；跟读页「重试」 | 未覆盖（无连接设备） |
| 拒绝麦克风权限 | `shadowing_error_permission` | 「重试」「前往设置」 | 未覆盖（无连接设备） |
| 识别服务缺失 | — | — | 不适用（`grep` 命中 0） |

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-13 | 初版 | 记录三条降级路径、文案与未覆盖状态 |
| 2026-11-15 | 范围校正 | 修正暂缓任务范围为 M2-3/4/5/7；标注第 1 节在 M4 远程播放落地后必须改写；设备项转 M6 回填；补变更记录表 |
