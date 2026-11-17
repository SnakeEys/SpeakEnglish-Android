# BUG REPORT & 优化清单

本文件是已确认缺陷与优化项的唯一追踪源。版本发布检查单只引用本文件，不重复维护清单。

排除规则：BACKLOG 中的需求、负责人明确暂缓或明确不做的事项不进入本文件；已知限制与缺陷分开记录。

## 缺陷

| ID | 级别 | 状态 | 描述 | 证据/位置 |
|---|---|---|---|---|
| BUG-001 | 低 | 待处理 | 练习页提交后「提交」按钮文案变为「下一题」，与常驻的「下一题」按钮同屏重名，可能让用户困惑 | [visual-audit.md](archive/versions/1.1.0/visual-audit.md) 观察项 |
| BUG-002 | 高 | 已修复 | 跟读页返回后无法恢复播放，点击播放按钮也不会播放音频 | BUG-002 修复：共享播放器不再被页面释放；详情页返回时重装文章音源并 seek 回原位置（1.2.2 内合入，版本号仍 10202） |

## 优化项

| ID | 级别 | 状态 | 描述 | 证据/位置 |
|---|---|---|---|---|
| OPT-001 | 中 | 待评估 | 内容库点击到内容出现约 2 秒（首帧 85 ms），远程 `library.json` 拉取与列表填充发生在首帧之后 | [performance-baseline.md](archive/versions/1.1.0/performance-baseline.md) |

## 1.3.0 实测审计（2026-11-17）

设备：`98895a454f43504c51`（SM-G9500 / Android 9），应用 `1.3.0 (10300)`。结论仅来自设备实测（`uiautomator dump`、`screencap`、`dumpsys activity/audio`、`run-as` 读取应用文件），未做代码审计。结论取值：已复现 / 未复现 / 部分复现。

| ID | 类别 | 级别 | 现象 | 复现步骤与证据 | 结论 |
|---|---|---|---|---|---|
| BUG-003 | 缺陷 | 中 | ARTICLES 列表按压时，水波纹以按压点为中心扩散为直径约 800px 的圆形，跨越上下相邻行并覆盖上方类目 chip 区域，明显超出该 item 自身宽高 | ARTICLES → 对首行区域（约 `540,700`）保持按压（`adb shell input swipe 540 700 540 700 1500`）→ 按压期间 `adb exec-out screencap -p` 截图；可见波纹圆纵跨约 3 行高度、横跨整屏 | 已复现 |
| BUG-004 | 缺陷 | 严重 | 从「已完成」列表点击已完成文章并确认「重新跟读」进入跟读页后，立即按返回退出，返回 History 后示范音频仍在继续播放 | 注入一条 `completed=1` 进度 → History「已完成」→ 点击条目 → 弹窗确认「重新跟读」→ 等 demo 播放，`dumpsys audio` 出现 `player piid:783 … state:started` → `adb shell input keyevent BACK`，`mResumedActivity` 回到 `HistoryActivity` → 3s 与 7s 后再次 `dumpsys audio`，piid:783 仍为 `state:started`，未出现 `paused`/`releasing player` | 已复现 |
| OPT-002 | 优化 | 中 | MINE 页 History / Recent 两行文本距屏幕左缘仅 16dp，行点击区域横向铺满屏幕、右侧无留白，视觉上贴边 | MINE tab → `uiautomator dump`：History bounds `[0,874][1080,1028]`、Recent `[0,1028][1080,1182]`，文本起点 x=48px（1080 宽 ≈ 16dp）；截图为证 | 已复现 |
| OPT-003 | 优化 | 低 | 仍有本地资源文案为英文：底部导航 `ARTICLES` / `MINE`、MINE 页 `History` / `Recent`；其余菜单（刷新、设置）与提示已为中文。列表类目名（如 `Science-and-Technology`）来自远端内容数据，不属本地资源文本 | 启动后截图与 `uiautomator dump`：底部导航文本 `ARTICLES`、`MINE`；MINE 页 `History`、`Recent` | 已复现 |
| OPT-004 | 优化 | 中 | 跟读页录音回放音量明显偏小。实测录音为 16kHz/16bit 单声道、3.46s，峰值 -36.5 dBFS、RMS -50.6 dBFS；回放时轨道增益 L/R/VS 均为 0 dB、媒体流设备音量 14/15，播放端已接近满增益，偏小来自录音电平本身 | 授权录音 → 跟读页录制约 3s →「回放我的录音」→ 回放期间 `dumpsys media.audio_flinger`（track `L dB/R dB/VS dB` = 0）与 `dumpsys audio`（STREAM_MUSIC speaker=14）→ `run-as` 取出 `cache/shadowing/attempt_*.wav` 计算峰值与 RMS | 已复现 |
| OPT-005 | 优化 | 低 | 网络原因导致示范音频加载失败时，跟读页仍显示红色错误文案与「重试」按钮 | 为「LRC 已缓存、音频未缓存」的文章注入进度行，`adb shell settings put global http_proxy 127.0.0.1:9` 制造网络故障 → History「未完成」→ 点击进入跟读 → 约 28s 后 `uiautomator dump`：文案「网络不可用或音频加载失败，请检查网络后重试」+「重试」按钮，截图佐证；测试后已执行 `settings put global http_proxy :0` | 已复现 |
| OPT-006 | 优化 | 低 | 跟读页可能存在音频未完整播放，导致与 LRC 不同步 | 2 轮尝试：缓存音频整段播放、正常网络下 demo 分段播放并录屏/间隔截图；未观察到音频提前结束或分段停滞（demo 正常结束并进入待录音）。设备侧无法采集音频输出做音画对齐比对，需人工听测或更长采样；2 轮尝试后仍无法确认 | 未复现 |

## 已知限制（非缺陷）

- 本地课程音频仍为占位资源 `assets/audio/placeholder_tone.wav`，非真实课程语音；内容库条目使用真实远端音频。
- release 使用本机验证密钥，不可对外分发；正式发布前更换密钥。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-15 | 初版 | 从 release-checklist 拆出已知问题与优化项；记录 BUG-001、OPT-001 与已知限制，排除 BACKLOG 项 |
| 2026-11-16 | 修复 BUG-002 | 跟读返回后恢复播放：移除 ViewModel 对共享单例播放器的 release，详情页 onStart 重装文章音源并按离开前状态续播 |
| 2026-11-17 | 1.3.0 实测审计 | 在设备 `98895a454f43504c51` 上逐条复现 1.3.0 的 2 条 BUG 与 5 条优化项：新增 BUG-003、BUG-004、OPT-002～OPT-006；结论 6 条「已复现」、1 条「未复现」（OPT-006，2 轮内无法确认，需人工听测）；不含实现层改动 |
