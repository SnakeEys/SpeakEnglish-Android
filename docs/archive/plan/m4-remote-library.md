# M4 计划：远程内容库与真实音频

> 状态：**实现完成，验收 1–7 通过**，并归档（2026-11-15）（验收 2、5 与分页/分段为 JVM 证据；验收 3、4 于设备 `98895a454f43504c51` 实测通过）。上级文档：[roadmap.md](../../roadmap.md) · 流程规范：[development-process.md](../../development-process.md) · 前置阶段：[M3 打磨与发布](../../archive/plan/m3-polish-release.md)

## 阶段目标

在保留本地听力题库的同时，接入自建 VOA 内容库 `library.json`，为跟读/精听提供真实音频：支持类目筛选、客户端分页、增量缓存、远程 MP3 流式播放，以及基于远程 LRC 的跟读。听力题库仍由本地 `assets/lessons/*.json` 提供，本地课程音频仍是占位资源 `assets/audio/placeholder_tone.wav`。

## 起点事实

- 应用有 6 个 Activity、53 个 JVM 单元测试；播放器为 `MediaPlayerAudioPlayer` + `AudioPlayerProvider` 单例。
- `MediaSource.Remote` 已建模，但 `MediaPlayerAudioPlayer.prepare()` 直接返回 `PlayerError.UnsupportedSource`。
- `AndroidManifest.xml` 未声明 `INTERNET` 权限；`app/src/androidTest/` 无测试文件。
- 跟读内容模型 `ShadowingContent(audio, lrcAssetPath, sentences)` 只支持 asset 内 LRC；分段解析为纯函数 `ShadowingSegmentResolver`。
- 远程库样例见 [reference/voa-library-sample.json](../../reference/voa-library-sample.json)（20 条，7 个类目），仅作接口样例，正式契约以本文档为准。
- 远程库不提供题目、选项与答案，只有音频、纯文本与 LRC。**因此 M4 不把远程内容接入听力答题**，只接入跟读/精听播放。

## 远程库数据契约（唯一契约）

地址：`https://voa-subscribe-1529659436.cos.ap-nanjing.myqcloud.com/voase/library.json`

根对象：

| 字段 | 类型 | 约束 |
|---|---|---|
| `updated_at` | String | ISO-8601 时间；与 `count` 共同作为缓存版本标识 |
| `count` | Int | ≥ 0；与 `items.size` 不一致时记录 `COUNT_MISMATCH` 诊断，按 `items` 展示，且本次结果不得作为「无更新」缓存的依据 |
| `categories` | Array | 元素 `{name, count}`；`name` 为本地化类目名，`count >= 0` |
| `items` | Array | 全量条目，服务端不分页；元素见下表 |

条目对象：

| 字段 | 类型 | 约束 |
|---|---|---|
| `id` | String | 非空，库内唯一；重复时保留首条并记录 `DUPLICATE_ID` 诊断 |
| `title` | String | 非空 |
| `date` | String | 非空（`YYYY-MM-DD`） |
| `category` | String | 非空；与类目筛选匹配的稳定键 |
| `category_cn` | String | 非空，列表展示用 |
| `source_page` | String | 非空，仅展示/溯源，不在应用内打开 |
| `mp3_url` | String | 必填，仅接受 `https://` |
| `txt_url` | String | 可选，仅接受 `https://` |
| `lrc_url` | String | 可选，仅接受 `https://`；缺失的条目不可跟读 |

解析规则：

- 未知字段忽略；根字段缺失或类型错误 → 整库 `MALFORMED`，保留旧缓存。`count` 与条目数不一致不视为整库失败，只记录诊断。
- 单条不合法（缺 `id`/`title`/`mp3_url`，或 scheme 非 `https`）→ 跳过该条并计数，由 UI 在列表底部提示「N 条内容格式不支持」；有效条目为 0 视为空库。
- 类目筛选与分页均在客户端完成：筛选先于分页，页大小 20，页码从 0 开始；筛选结果数量与 `categories[].count` 不一致时以实际条目为准，不阻断加载。
- 筛选项由 `items` 按首次出现顺序派生（key=`category`，label=`category_cn`）；根级 `categories[]` 只做解析校验与诊断（`COUNT_MISMATCH`），不驱动 UI。
- 网络请求（播放与 LRC 下载）对 URL 路径段做百分号编码（保留已编码的 `%XX`），缓存键仍用原始 `lrc_url` 的 sha256，展示使用原始字符串。

缓存语义（`filesDir/library/`）：

| 场景 | 行为 |
|---|---|
| 无缓存 | 拉取；成功后原子写入（临时文件 + rename） |
| 缓存存在且 `updated_at`、`count` 均未变 | 仍请求 `library.json` 对比版本（约 37 KB）；版本未变时不写盘；进程内复用已解析快照，冷启动则读取并解析磁盘缓存用于对比 |
| 任一变化 | 拉取并整体替换缓存 |
| 拉取失败但有缓存 | 使用缓存并在列表顶部提示「内容更新失败，展示离线缓存」 |
| 缓存损坏/不可读 | 忽略缓存并重新拉取；失败则进入错误态并允许重试 |

> 实现说明（2026-11-15）：缓存不可写时本次仍展示网络结果；LRC 缓存按 `lrc_url` 原始字符串的 sha256 命名。

LRC：按 `lrc_url` 下载后写入 `filesDir/lrc/<sha256(url)>.lrc`，命中缓存不重复下载；解析复用 `LrcParser`。跟读分段在仓库层归一化：每条 LRC 行生成一个 `ShadowingSentence(startMs=当前行, endMs=下一行起始)`，最后一行 `endMs=null`，`audio=MediaSource.Remote(mp3_url)`。**不修改** `ShadowingSegmentResolver` 的既有语义，远程条目走 `sentences[]` 分支。

## 范围

**包含**

- `INTERNET` 权限与 `MediaSource.Remote` 的真实播放实现。
- 远程库模型、解析、仓库、增量缓存与手动刷新。
- 内容库页面：类目筛选、客户端分页、加载/空/错误态、条目跳转跟读。
- 远程 LRC 跟读：下载、缓存、归一化为既有跟读模型。
- 错误文案：网络不可用、HTTP/解析失败、条目缺少 LRC。

**不包含**

- 远程题库、自动出题、答案生成。
- MP3 离线缓存与后台下载（仅流式播放；断网后远程音频不可用）。
- 听力练习页使用远程内容。
- 账号、收藏、播放历史（播放进度仍只保留本地课程）。
- 新增第三方依赖；网络请求使用 `HttpURLConnection`，JSON 使用现有 gson。

## 接口与分层

```mermaid
flowchart LR
    UI[ui/library + ui/shadowing] --> VM[LibraryViewModel / ShadowingViewModel]
    VM --> Repo[RemoteLibraryRepository / LessonRepository]
    Repo --> Net[HttpURLConnection]
    Repo --> Cache[filesDir/library + filesDir/lrc]
    VM --> Player[AudioPlayerProvider 单例]
    Player --> MP[MediaPlayerAudioPlayer]
```

- 新增 `data/library/`：`LibraryJsonParser`（纯函数）、`RemoteLibraryRepository`、`LibraryFetcher`（可注入假实现）。
- `MediaSource.Remote` 继续作为唯一网络音频引用；不得新增第二套播放器。
- 跟读页按来源加载：`ShadowingSource.AssetLesson(lessonId)` 与 `ShadowingSource.RemoteItem(itemId)`；两者都产出 `List<ShadowingSegment>`，UI 与录音链路复用。
- 新增 `PlayerError.RemoteFailed(url)`（`setDataSource`/`prepareAsync` 的 `IOException` 与 `onError` 映射），文案键 `playback_error_network`。`UnsupportedSource` 只保留给未知 scheme。

## 任务拆解

| ID | 任务 | 产出 | 依赖 | 验收要点 |
|---|---|---|---|---|
| M4-1 | 远程播放与错误模型 | `INTERNET` 权限；`MediaPlayerAudioPlayer` 支持 `Remote`；`PlayerError.RemoteFailed`；`PlaybackErrorMessage` 新增网络文案 | M3 准出 | 状态机单测通过；`Remote` 不再返回 `UnsupportedSource`，网络错误映射由设备验证 |
| M4-2 | 远程库模型与解析 | `data/library/LibraryJsonParser.kt` + 领域模型 | M4-1 | 单测：合法库、`count` 不符（诊断不失败）、重复 `id`、非法条目跳过、非法 scheme、空 `items` |
| M4-3 | 仓库与增量缓存 | `RemoteLibraryRepository` + 可注入 `LibraryFetcher`；原子写与缓存版本判定 | M4-2 | 单测：首次拉取、版本未变不写盘、版本变化替换、拉取失败回退缓存、缓存损坏恢复 |
| M4-4 | 内容库页面 | `ui/library/` 列表、Activity、Adapter、ViewModel；类目筛选、每页 20 条、状态组件 | M4-3 | 筛选与分页的纯逻辑单测（无重复/遗漏）；页面空/错/加载态复用 `StateView` |
| M4-5 | 远程 LRC 跟读 | LRC 下载缓存 + 归一化为 `ShadowingContent`；`ShadowingSource` 参数 | M4-3 | 单测：LRC 行 → 分段起止；缺 LRC 条目不可跟读并给出文案 |
| M4-6 | 首页入口与导航 | 首页「内容库」入口；远程条目 → 跟读页；返回层级 | M4-4、M4-5 | 入口与返回路径可复现；不新增启动页 |
| M4-7 | 质量与文档 | 单测、`assembleDebug`、`lintDebug`；同步 roadmap/README/release-checklist | 全阶段 | 命令退出码 0；文档变更记录已追加 |

实现状态（2026-11-15）：✅ M4-1、✅ M4-2、✅ M4-3、✅ M4-4、✅ M4-5、✅ M4-6、✅ M4-7。验收 1、2、4（分段）、5 由 JVM 测试覆盖；验收 3、4 已于设备 `98895a454f43504c51` 实测通过：线上库 40 条 / 7 类目、类目筛选 15 条与源数据一致、分页 20+20、远程 MP3（URL 含 `[` `]` `'`）流式播放、LRC 30 段、录音与回放、断网 `playback_error_network`、缺 `lrc_url` 条目显示不可跟读提示。

## 验收标准

1. 内容库展示远程库有效条目；类目筛选后条目数与该类目实际条目数一致；每页 20 条，翻页无重复、无遗漏（JVM 单测证据）。
2. `updated_at` 与 `count` 均未变时不重写缓存；任一变化时整体替换；拉取失败且存在缓存时展示缓存并提示（假 `LibraryFetcher` 的仓库单测）。
3. 远程 MP3 在设备上可播放、暂停、重听；断网或 URL 失效时展示 `playback_error_network`，不崩溃（设备证据）。
4. 远程 LRC 条目跟读分段数等于有效 LRC 行数，示范播放、录音、回放复用现有链路；缺 `lrc_url` 的条目不可进入跟读并说明原因（JVM 单测 + 设备证据）。

5. 缓存目录损坏或 JSON 不合法时，应用回到可重试错误态或空态，不崩溃（JVM 单测）。
6. `.\gradlew.bat assembleDebug`、`.\gradlew.bat testDebugUnitTest`、`.\gradlew.bat lintDebug` 全部退出码 0。
7. 全链路只有一套播放实现（`AudioPlayerProvider`）与一套分段解析（`ShadowingSegmentResolver`），无平行实现。

> 实现说明（2026-11-15）：缺 `lrc_url` 的条目仍显示在内容库列表，标记「该内容缺少跟读文本，暂不可跟读」；点击时以 Toast 提示，不进入跟读页。

设备证据要求：第 3、4 条需真机或模拟器。若阶段末仍无设备，本阶段只能标记「实现完成，验收未覆盖」，不得置为已完成；设备项由 [M6](m6-device-release.md) 统一回填。**2026-11-15 已在设备 `98895a454f43504c51` 执行第 3、4 条并通过**，M4 不再遗留设备项；M3 的其他设备项已由 M6 关闭。

## 风险与缓解

| 风险 | 影响 | 缓解 |
|---|---|---|
| 远程 URL 含 `[`、`]`、`'` 等未编码字符 | `MediaPlayer`/`HttpURLConnection` 请求失败 | 用样例 20 条逐一请求验证；失败时仅对路径段做百分号编码并保留原始字符串展示 |
| 无网络时跟读页无音频 | 用户无法完成练习 | 列表可离线、音频明确报错；不缓存 MP3，是否缓存列入 M6 决策 |
| 远程库结构变更 | 解析失败 | 根字段校验 + 解析错误文案；契约变更必须更新本文档 |
| 内容版权/来源标注 | 合规风险 | 仅使用自建库并标注来源页；发布前由负责人确认授权范围 |
| 范围蔓延到自动出题 | 阶段不可收敛 | 明确不包含；远程题库另立阶段 |

## 文档同步

远程库 schema、缓存语义、`PlayerError` 新变体、跟读来源参数变化后，必须同步更新本文档、[roadmap.md](../../roadmap.md)、[degradation-paths.md](../versions/1.1.0/degradation-paths.md)、[release-checklist.md](../../release-checklist.md)。规则见 [doc-update-policy.md](../../../../docs/doc-update-policy.md)。

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-15 | 初版 | 定义远程库契约、缓存语义、7 个任务与 7 条验收标准；明确不接入听力答题 |
| 2026-11-15 | 实现完成 | M4-1…M4-7 落地；明确版本未变仍需请求 `library.json`；筛选项由 `items` 派生；网络 URL 路径段百分号编码；验收 3、4 已在设备 `98895a454f43504c51` 通过 |
| 2026-11-15 | 归档 | 计划移入 `docs/archive/plan/`；相对链接深度由 `../` 修正为 `../../`；M6 已在设备复核内容库与远程跟读可用 |
| 2026-11-15 | 审计修正 | 修复链接标签中的转义方括号；缓存表按实现校正（冷启动解析磁盘缓存、损坏缓存为错误态）、缺 `lrc_url` 条目展示行为；阶段目标明确本地课程音频仍为占位资源 |
