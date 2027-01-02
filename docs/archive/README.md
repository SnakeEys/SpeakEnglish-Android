# 归档索引

本目录保存已完成版本的计划与验收证据。归档文档保留原始结论；历史结论与验收结果不改写，事实性错误可修正并在变更记录追加说明。

## 计划文档

| 版本 | 阶段 | 计划文档 | 说明 |
|---|---|---|---|
| 1.0.0 | M0 | — | 工程基线无独立计划文档，结果并入 1.0.0 |
| 1.0.0 | M1 | [plan/m1-listening-core.md](plan/m1-listening-core.md) | 听力练习闭环 |
| 1.0.0 | M2 | [plan/m2-speaking-scoring.md](plan/m2-speaking-scoring.md) | 跟读录制与回放；评分暂缓 |
| 1.0.0 | M3 | [plan/m3-polish-release.md](plan/m3-polish-release.md) | 打磨与发布物料；设备项由 M6 关闭 |
| 1.1.0 | M4 | [plan/m4-remote-library.md](plan/m4-remote-library.md) | 远程内容库、远程 MP3 播放与远程 LRC 跟读 |
| 1.1.0 | M5 | [plan/m5-learning-experience.md](plan/m5-learning-experience.md) | 导航、切题、字号层级与题目解析 |
| 1.1.0 | M6 | [plan/m6-device-release.md](plan/m6-device-release.md) | 设备验收、仪器测试与 `1.1.0 (10100)` 发布 |

## 版本验收证据

| 版本 | 文档 | 内容 |
|---|---|---|
| 1.1.0 | [versions/1.1.0/degradation-paths.md](versions/1.1.0/degradation-paths.md) | 网络、麦克风权限、识别服务缺失的降级演练结论 |
| 1.1.0 | [versions/1.1.0/performance-baseline.md](versions/1.1.0/performance-baseline.md) | 冷启动、录音内存与内容库加载的基线及实测值 |
| 1.1.0 | [versions/1.1.0/visual-audit.md](versions/1.1.0/visual-audit.md) | 页面 × 主题视觉核对、对比度计算与设备复核 |

## 1.2.x 定版快照

1.2.0–1.2.2 无独立验收证据文档，验收结论写在计划内。下表文件是 1.2.x 的**唯一副本**：计划源文件已于 2026-11-17 从 `docs/plan/` 移入本目录（不再保留重复文件），内容为审计修正后的定版。`roadmap.md` 是长期跟踪文档，不归档、只保留活文件（见 [roadmap](../roadmap.md)）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 1.2.0 | [versions/1.2.x/1.2.0-library-home.md](versions/1.2.x/1.2.0-library-home.md) | 内容库首页与文章详情的范围、契约（含 `AudioPlayer` 位置采样扩展定义点）、里程碑 H1–H4、验收标准、U1–U5 裁决 |
| 1.2.1 | [versions/1.2.x/1.2.1-bugfixes.md](versions/1.2.x/1.2.1-bugfixes.md) | 1.2.0 的 8 条缺陷 BF1–BF8 任务拆解与 BF9 交付记录 |
| 1.2.2 | [versions/1.2.x/1.2.2-player-controls.md](versions/1.2.x/1.2.2-player-controls.md) | 详情页播放控制区重构 PC1–PC6 任务拆解、目标布局与风险 |

## 1.3.x 定版快照

1.3.0/1.3.1 无独立验收证据文档：1.3.0 的验收结论写在计划内，1.3.1 的验收证据缺口写在补丁文档 §5。下表文件是 1.3.x 的**唯一副本**（计划源文件已从 `docs/` 移入本目录，不保留重复文件）。`roadmap.md`、`README.md` 是长期跟踪文档，不归档、只保留活文件（见 [roadmap](../roadmap.md)、[README](../../README.md)）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 1.3.0 | [versions/1.3.x/1.3.0-shadowing-progress-mine.md](versions/1.3.x/1.3.0-shadowing-progress-mine.md) | 跟读进度持久化、首页自动加载与三态样式、已完成沉底、底部双 TAB、MINE、History 双列表、跟读恢复与离线提示、详情页三态标识；R1–R24 需求映射、T1–T14 任务拆解、验收标准与风险 |
| 1.3.1 | [versions/1.3.x/1.3.1-fixes.md](versions/1.3.x/1.3.1-fixes.md) | 缺陷与优化补丁：BUG-003、BUG-004、OPT-002–OPT-005 的处置、提交记录、手动验收结论与日志留档说明 |

1.3.x 归档只保存版本专属文档；1.3.1 已于 2026-11-18 由负责人手动验收确认，但未留构建/测试/设备日志，如需纳入发布检查单应按该文档 §5 补跑并存证。

## 2.0.x 定版快照

2.0.0/2.0.1 无独立入库的验收证据文档：2.0.1 的结论见计划 §准出证据，2.0.0 的设备验收摘要见 README；原始截图与 DB 快照在 `docs/evidence/`（被 `.gitignore` 忽略，不入库）。下表文件是 2.0.x 的**唯一副本**（计划源文件已从 `docs/plan/` 移入本目录，不保留重复文件）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.0.0 | [versions/2.0.x/2.0.0-integration.md](versions/2.0.x/2.0.0-integration.md) | 端侧发音评测集成：模型首拷与解析、下载占位、评分接入与归一化展示、`library.db` v3；T1–T12、B-01–B-26 |
| 2.0.1 | [versions/2.0.x/2.0.1-fixes.md](versions/2.0.x/2.0.1-fixes.md) | 跟读评分体验补丁：去历史评分、过短不重试、原句按档位着色；含 §准出证据（B-101–B-112） |

## 2.1.x 定版快照

2.1.0/2.1.1 无独立入库的验收证据文档，结论与证据清单写在各自计划的 §准出证据；原始截图在 `docs/evidence/`（被 `.gitignore` 忽略，不入库）。下表文件是 2.1.x 的**唯一副本**（计划源文件已从 `docs/plan/` 移入本目录，不保留重复文件）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.1.0 | [versions/2.1.x/2.1.0-shadowing-ux.md](versions/2.1.x/2.1.0-shadowing-ux.md) | 底部操作栏、上下段导航、礼花完成返回、设置页评分开关、建议池随机、确认后拷贝；含 §准出证据（B-201–B-215） |
| 2.1.1 | [versions/2.1.x/2.1.1-fixes.md](versions/2.1.x/2.1.1-fixes.md) | 移除段内重试、麦克风图标主题色、评分与回放并发、小号提示、上下段常驻切换；含 §准出证据（B-301–B-309） |

## 2.2.x 定版快照

2.2.0 无独立入库的验收证据文档，结论与证据清单写在计划 §实现结论与准出证据；原始截图、UI XML 与拉取的 `library.db` 在 `docs/evidence/2.2.0/`（被 `.gitignore` 忽略，不入库）。下表文件是 2.2.x 的**唯一副本**（计划源文件已从 `docs/plan/` 移入本目录，不保留重复文件）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.2.0 | [versions/2.2.x/2.2.0-segment-select-and-completion-check.md](versions/2.2.x/2.2.0-segment-select-and-completion-check.md) | 跟读选段弹窗、任意跳转、结束前逐段完成校验、双模式完成判定、`library.db` v4；A-1–A-8 与设备证据 |

## 2.3.x 定版快照

2.3.0 无独立入库的验收证据文档，结论与证据清单写在计划 §实现结论与准出证据；原始截图、UI XML 与拉取的 DB 快照在 `docs/evidence/2.3.0/`（被 `.gitignore` 忽略，不入库）。下表文件是 2.3.x 的**唯一副本**（计划源文件已从 `docs/plan/` 移入本目录，不保留重复文件）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.3.0 | [versions/2.3.x/2.3.0-shadowing-result-page.md](versions/2.3.x/2.3.0-shadowing-result-page.md) | 跟读完成页、2 秒礼花、奖杯与双按钮、整篇评分、最高/最低选段、当次会话评分；A-1–A-9 与设备证据 |

## 2.4.x 定版快照

2.4.0 无独立入库的验收证据文档，结论与证据清单写在计划 §实现结论与准出证据；原始截图、UI XML 与造数 DB 在 `docs/evidence/2.4.0/`（被 `.gitignore` 忽略，不入库）。下表文件是 2.4.x 的**唯一副本**（计划源文件已从 `docs/plan/` 移入本目录，不保留重复文件）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.4.0 | [versions/2.4.x/2.4.0-mine-cards.md](versions/2.4.x/2.4.0-mine-cards.md) | 我的页面卡片化、最近跟读、本月练习强度图、标题「更多」；A-1–A-9 与设备证据 |

## 2.5.x 定版快照

2.5.0–2.5.6 均无独立入库的验收证据文档，结论与证据清单写在各自计划 §实现结论与准出证据；原始截图、UI XML 与造数 DB 在 `../evidence/2.5.x/2.5.0`、`../evidence/2.5.x/2.5.1`、`../evidence/2.5.x/2.5.2`、`../evidence/2.5.x/2.5.3`（被 `.gitignore` 忽略，不入库）；2.5.4–2.5.6 的设备证据于 2026-11-26 补齐，素材在 `docs/evidence/2.5.x/`（gitignore）。下表文件是 2.5.x 的**唯一副本**（计划源文件已从 `docs/plan/` 移入本目录，不保留重复文件）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.5.0 | [versions/2.5.x/2.5.0-history-filter-and-progress.md](versions/2.5.x/2.5.0-history-filter-and-progress.md) | 跟读记录筛选页、月历着色与当天明细、当月统计、首页/历史选段进度、刷新图标；A-1–A-11 与设备证据 |
| 2.5.1 | [versions/2.5.x/2.5.1-mine-cards-and-heatmap.md](versions/2.5.x/2.5.1-mine-cards-and-heatmap.md) | 「我的」卡片标题与内间距、强度图日号文本与空白格描边、跟读/完成双维度档位与三态双色、单行双组图例；A-1–A-12 与设备证据 |
| 2.5.2 | [versions/2.5.x/2.5.2-shadowing-result-layout.md](versions/2.5.x/2.5.2-shadowing-result-layout.md) | 结果页按钮 40dp 并排且固定底部、动画区满宽对齐 ActionBar 下沿、完成提示 6 条文案随机；A-1–A-8 与设备证据 |
| 2.5.3 | [versions/2.5.x/2.5.3-list-progress-and-ripple.md](versions/2.5.x/2.5.3-list-progress-and-ripple.md) | 列表进度文本独占一行并加大加粗（三处列表统一）、「更多」「查看更多」与筛选页年月水波纹收进控件；A-1–A-10 与设备证据（A-8 为负责人确认偏差） |
| 2.5.4 | [versions/2.5.x/2.5.4-home-sort-and-mine-version.md](versions/2.5.x/2.5.4-home-sort-and-mine-version.md) | 首页严格按 `date` 倒序（删除 `LibrarySorter` 沉底逻辑、`LibraryDateOrder` 统一首屏与刷新）、精简 SQL 排序键、移除「我的」页版本号；T1–T5 与设备实测（A-1/A-2/A-3/A-5 全部通过） |
| 2.5.5 | [versions/2.5.x/2.5.5-shadowing-mic-shadow-and-animation.md](versions/2.5.x/2.5.5-shadowing-mic-shadow-and-animation.md) | 麦克风按钮去投影（`elevation=0dp` / `stateListAnimator=@null` / `pressedTranslationZ=0dp`）、录音期间脉冲（`render()` 单一入口、`onStop()` 复位）；T1–T3 与设备实测（A-1/A-2/A-3/A-4/A-5/A-6 全部通过，A-5 口径已修订） |
| 2.5.6 | [versions/2.5.x/2.5.6-build-variant-model-source.md](versions/2.5.x/2.5.6-build-variant-model-source.md) | 模型清单抽为 `ModelFiles`、`createModelSource` 按 debug/release 源集分流、`ModelState.Unsupported` 与「当前构建未支持模型下载」；APK 取证 debug 4 / release 0，设备实测 A-2/A-5 通过 |
| 2.5.7 | [versions/2.5.x/2.5.7-auto-replay-recording.md](versions/2.5.x/2.5.7-auto-replay-recording.md) | `AutoReplayRule`（默认开启 + 一次性守卫）、`PronSettings.auto_replay_enabled`、设置页「自动回放录音」开关、录音结束复用 `onReplayRecording()` 自动回放；T1–T4 逐任务提交后 `--no-ff` 合并，设备实测 A-1–A-7 全部通过（时延最大 150 ms） |
| 2.5.8 | [versions/2.5.x/2.5.8-mic-animation-and-contribution-tier.md](versions/2.5.x/2.5.8-mic-animation-and-contribution-tier.md) | `VoiceRecorder.amplitude`（0..100）、`RecordingWaveformView`（48 柱、100dp、录音外隐藏）、`MicRingView` 光带环绕（取代 2.5.5 缩放脉冲）、`PracticeIntensity` 档位 10/20/30；T1–T5 逐任务提交后合并，设备实测 A-1–A-7、A-9 通过（A-8 未覆盖） |

## 2.6.x 定版快照

2.6.0 为小版本（在线下载发音模型），2.6.1 为录音视觉补丁，2.6.2 为文章详情页交互补丁；三者结论与证据写在各自计划 §实现结论与准出证据；原始截图与 `logcat` 摘录在 `docs/evidence/`（被 `.gitignore` 忽略，不入库）。下表文件是 2.6.x 的**唯一副本**（计划源文件已从 `docs/plan/` 移入本目录，不保留重复文件）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.6.0 | [versions/2.6.x/2.6.0-model-download.md](versions/2.6.x/2.6.0-model-download.md) | 云端 `model_version.txt`/`models.zip`、ISO 周检查与首页询问、`ModelDownloader` 断点续传、`ModelUnzipper` 校验与目录原子替换、`ModelDownloadManager` 进程内单任务、跟读页环形进度与设置页模型区；3 笔验收修复（包结构、ONNX keep 规则、文案）；真机下载 221 MB 后录音得评分 |
| 2.6.1 | [versions/2.6.x/2.6.1-recording-ring-and-waveform.md](versions/2.6.x/2.6.1-recording-ring-and-waveform.md) | 录音光环改 360° 整环并以 64dp 叠放贴紧 56dp 录音按钮、操作栏回落 80dp；波形改 49 柱中心对称包络（累计最小值 + 距离权重，零电平不绘制）；`WaveformEnvelope` 9 例单测；设备实测环贴合格差、24 点整环、峰值居中等对称与音量倍率 |
| 2.6.2 | [versions/2.6.x/2.6.2-detail-playback-polish.md](versions/2.6.x/2.6.2-detail-playback-polish.md) | 文章详情页：`LrcScrollPolicy` 中央带校正（带内不滚、越出回中，7 例单测）、段落点击 seek、标题区 `appbarBackground`/`appbarOnColor` 配色、标题滚出后顶部栏接管标题；设备 A-1/A-2/A-4/A-5/A-6 通过，A-3 夜间未覆盖 |

跨版本契约（`AudioPlayer.currentPositionMs()`）的唯一定义点保留在 1.2.0 计划「3.3 位置采样与 LRC 高亮」；M1/M2 归档计划不改写，引用关系以本文索引为准。

## 2.7.x 定版快照

2.7.0 为小版本（设置页数据导入导出）。结论、准出证据与审计结论写在计划内；备份文件样例与截图在 `docs/evidence/2.7.0/`（被 `.gitignore` 忽略，不入库）。下表文件是 2.7.x 的**唯一副本**（计划源文件已从 `docs/plan/` 移入本目录，不保留重复文件）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.7.0 | [versions/2.7.x/2.7.0-data-backup-import-export.md](versions/2.7.x/2.7.0-data-backup-import-export.md) | 设置页导入/导出入口与弹窗内进度；单文件 JSON 协议（`schema_version=1`、规范化 SHA-256、四分区、事件无代理主键）；合并（幂等）与覆盖（二次确认，切到覆盖自动勾选流水）两档；四道预检各有独立文案；`data/backup/` 四个类与 28 例单测；真机 SM-G9500/API 28 验收 A-1…A-12 |
| 2.7.1 | [versions/2.7.x/2.7.1-scoring-failure-fix.md](versions/2.7.x/2.7.1-scoring-failure-fix.md) | 评分链路修复（补丁）：`EspeakOutput` 空白切分与纯标点过滤、JNI 循环取音素、逐词容错与五类失败原因、`TextNormalizer`（年份/日期/邮箱/缩写）与 token→span、功能词弱读、选段预检查与启动自检；JVM 364 例与设备 G2P 5 例全绿 |

当前进行中计划：无（`docs/plan/` 已空；2.7.1–2.12.0 批次拆分总表已归档为 [versions/version-split.md](versions/version-split.md)；2.13.0 已归档至 `versions/2.13.x/`）。M0–M6 的计划归档到 `plan/`、验收证据归档到 `versions/<version>/`；1.2.x 起计划文档归档到 `versions/<version>/`（1.2.x、1.3.x、2.0.x、2.1.x、2.2.x、2.3.x、2.4.x、2.5.x、2.6.x、2.7.x、2.8.x、2.9.x、2.10.x、2.11.x、2.12.x、2.13.x），roadmap 等长期文档不归档（见上表）。

## 2.8.x 定版快照

2.8.0 为小版本（评分可解释性）。结论、准出证据与审计结论写在计划内；计划源文件已从 `docs/plan/` 移入本目录（唯一副本）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.8.0 | [versions/2.8.x/2.8.0-scoring-transparency.md](versions/2.8.x/2.8.0-scoring-transparency.md) | 归一化保留词级音素（`PhoneScoreView`）与英/美双口音分；词 span 可点击 + `WordScoreSheet` 底部弹窗（词分/音标/逐音素三档）；评分面板「英音 X · 美音 Y（按Z评分）」；文案改「标准音匹配度」；JVM 365 例全绿 |

## 2.9.x 定版快照

2.9.0 为小版本（自动录音与静音停止）。结论、准出证据与审计结论写在计划内；计划源文件已从 `docs/plan/` 移入本目录（唯一副本）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.9.0 | [versions/2.9.x/2.9.0-auto-recording.md](versions/2.9.x/2.9.0-auto-recording.md) | `PronSettings.autoRecordEnabled`（默认开）与设置页说明；进入页面提前申请 `RECORD_AUDIO`（拒绝只提示一次）；播完进入 AWAITING 自动录音（同段一次、无倒计时）；`SilenceDetector` 400ms 噪声底自适应阈值、首/尾静音 3s、最短 500ms、30s 上限；录音电平峰值改 RMS + 逐帧流；7 例检测器单测 |

## 2.10.x 定版快照

2.10.0 为小版本（单词带读、收藏与备份 v2）。结论、准出证据与审计结论写在计划内；计划源文件已从 `docs/plan/` 移入本目录（唯一副本）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.10.0 | [versions/2.10.x/2.10.0-word-reading-wordbook.md](versions/2.10.x/2.10.0-word-reading-wordbook.md) | `WordTokenizer` 统一点击分词；点词打开 `WordDetailSheet`（词分/音素/英美元音标/释义占位/英美元发音/收藏）；`WordSpeaker`（系统 TTS 优先、eSpeak 合成兜底）；`library.db` v5 `saved_words` + 单词本页面与「我的」入口；备份 `SCHEMA_VERSION=2` + `words` 分区（v1 兼容、按词去重）；自动备份排除词典目录；设备仪器测试 11 例（迁移 v1–v5、存储、合成） |

## 2.11.x 定版快照

2.11.0 为小版本（词典下发）。结论、准出证据与审计结论写在计划内；计划源文件已从 `docs/plan/` 移入本目录（唯一副本）。真实词库授权与首版 DB 为外部前置，验收未覆盖项已登记。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.11.0 | [versions/2.11.x/2.11.0-dictionary-delivery.md](versions/2.11.x/2.11.0-dictionary-delivery.md) | 词典独立通道：debug `AssetDictionarySource`（fixture）/ release `RemoteDictionarySource`；manifest `{version,sha256,size}`、`.part`+Range 续传、SHA/大小校验、staging 解压、`PRAGMA quick_check`、原子替换；`DictionaryRepository` 原词→小写→词形回退 + LRU；弹窗释义状态与下载入口；就绪后回填空白释义；`tools/dictionary` 生成脚本与上传约定；release APK 不含词典资产 |

## 2.12.x 定版快照

2.12.0 为小版本（评分失败兜底与完成判定），2.12.1 与 2.12.2 为补丁。结论、准出证据与审计结论写在各自计划内；计划源文件已从 `docs/plan/` 移入本目录（唯一副本）。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.12.0 | [versions/2.12.x/2.12.0-completion-fallback.md](versions/2.12.x/2.12.0-completion-fallback.md) | `CompletionMode.SCORE_FAILED` 与 `SCORE > RECORD > SCORE_FAILED` 优先级；会话完成状态改 mode 映射且只升级不降级；`TOO_SHORT` 不标记、其余不可评原因记失败；选段列表三态；完成提示排除失败段；备份合并按优先级 |
| 2.12.1 | [versions/2.12.x/2.12.1-acceptance-polish.md](versions/2.12.x/2.12.1-acceptance-polish.md) | 验收问题补丁：跟读/详情页常亮、回放结束不关闭单词弹窗、无本地模型不提示版本、我的页三卡顺序、跟读历史改最近 7 天 7 格；A-5 按要求忽略，A-12 部分覆盖 |
| 2.12.2 | [versions/2.12.x/2.12.2-pronunciation-lifecycle-fixes.md](versions/2.12.x/2.12.2-pronunciation-lifecycle-fixes.md) | 评分生命周期与单词发音补丁：旋转不中断评分、真正离开取消评分并复位、`a` 强读/弱读分开展示、`answer` 英音覆盖、TTS 按 country voice 区分；A-1 通过（手动验证），A-3 部分覆盖 |

## 2.13.x 定版快照

2.13.0 为小版本（耳机流式影子跟读）。结论、准出证据与审计结论写在计划内；计划源文件已从 `docs/plan/` 移入本目录（唯一副本）。探针阶段总结已从 `spike/streaming-shadowing-echo` 恢复并归档至 [versions/2.13.x/streaming-shadowing-echo-summary.md](versions/2.13.x/streaming-shadowing-echo-summary.md)。

| 版本 | 归档文档 | 内容 |
|---|---|---|
| 2.13.0 | [versions/2.13.x/2.13.0-headphone-streaming-shadowing.md](versions/2.13.x/2.13.0-headphone-streaming-shadowing.md) | 统一跟读入口与设置项、耳机路径双音轨与 Vosk 流式识别逐词着色、VAD 自动续段（结束倒计时 5 秒、自动续段无开始倒计时）、共用完成界面、首次进入权限自动申请与永久拒绝「前往设置」、模型按构建变体来源（debug 内置 / release 远端）与失败可重复重试；T1–T13 + 验收反馈修订；A-1–A-23（A-8 release 远端下载、A-12 真机静默未覆盖）；JVM 438 例与仪器 46 例全绿 |

## 历史章节归档

| 文档 | 内容 |
|---|---|
| [roadmap-legacy.md](roadmap-legacy.md) | 原 `docs/roadmap.md` 在 2026-11-27 文档治理中裁掉的章节：版本目标明细、版本依赖说明、BACKLOG、迭代与版本类型约束、全局约束与非目标、归档规则、版本准入与准出总则、更新节奏、变更记录。只读，不再修改 |

## 变更记录

| 日期 | 变更 | 说明 |
|---|---|---|
| 2026-11-15 | 初版 | 建立 M0–M3 归档索引 |
| 2026-11-15 | 指向新计划 | 增加 M4 起计划的入口说明；归档状态不变 |
| 2026-11-15 | 归档 M4–M6 | 新增 M4/M5/M6 三行；M3 的设备相关项记录为由 M6 关闭 |
| 2026-11-15 | 审计修正 | 将「`docs/plan/` 当前为空」改为目录不存在、无进行中计划 |
| 2026-11-15 | 版本化调整 | 索引按版本分组；新增 1.1.0 验收证据目录（含 visual-audit）；M0 不再链接 roadmap 基线章节 |
| 2026-11-17 | 归档 1.2.x | 新增 `versions/1.2.x/`：1.2.0/1.2.1/1.2.2 计划与 roadmap、bug-report 定版快照（`1.2.2 (10202)` 含 BUG-002 修复），逐字节复制、不改写原文；补跨版本契约（`currentPositionMs()`）定义点引用；归档规则补 1.2.x 起计划随版本目录归档 |
| 2026-11-17 | 同步审计修正 | 1.2.0/1.2.2 计划与 roadmap 按审计结论修正（BUG-002 播放器交接口径、125 用例、lint 26 warning、浅色截图口径），归档快照随之重同步，仍与 `docs/` 下同名文件逐字节一致；bug-report、1.2.1 计划无变化 |
| 2026-11-17 | 计划文档移入（去重） | 1.2.0/1.2.1/1.2.2 计划源文件从 `docs/plan/` 移入 `versions/1.2.x/`，删除重复副本；索引去掉「对应源文件」列；归档内 roadmap 快照的计划链接改为同目录相对链接 |
| 2026-11-17 | 去掉长期文档快照 | 删除 `versions/1.2.x/roadmap.md`、`versions/1.2.x/bug-report.md`：二者为长期跟踪文档，快照与活文件重复且立即过期；归档仅保存已终结的计划文档，索引改为指向活文件 |
| 2026-11-18 | 归档 1.3.x | 新增 1.3.x 分组：1.3.0 计划从 `docs/1.3.0-plan.md` **移动**到 `versions/1.3.x/1.3.0-shadowing-progress-mine.md`（唯一副本，文首 BACKLOG 链接改跨目录相对路径）；新增 `versions/1.3.1-fixes.md` 记录 1.3.1 的 6 项缺陷/优化修复与验收证据缺口；按既有规则不放 roadmap/bug-report/README 快照 |
| 2026-11-22 | 归档 2.x | 新增 2.0.x/2.1.x 定版快照：四个计划自 `docs/plan/` 移入并更名（唯一副本），同步相对链接与跨计划引用；证据仍留 `docs/evidence/`（gitignore），未归档 roadmap/bug-report/README |
| 2026-11-23 | 2.2.0 暂不归档 | 2.2.0 代码与自动化完成，但无设备导致验收未覆盖；计划保留在 `docs/plan/`，索引的「当前进行中计划」改指该文件，待设备验收补齐后再归档 |
| 2026-11-23 | 归档 2.2.x | 设备验收补齐后新增 2.2.x 分组：2.2.0 计划自 `docs/plan/` 移入（唯一副本），同步上级文档相对链接；索引恢复「当前无进行中计划」并注明 2.3.0–2.5.0 仍在 `docs/plan/` |
| 2026-11-23 | 归档 2.3.x | 2.3.0 完成并验收后新增 2.3.x 分组：计划自 `docs/plan/` 移入（唯一副本），同步上级文档相对链接；索引注明 2.4.0–2.5.0 仍在 `docs/plan/` |
| 2026-11-24 | 归档 2.4.x | 2.4.0 完成并验收后新增 2.4.x 分组：计划自 `docs/plan/` 移入（唯一副本），同步上级文档相对链接；当前进行中计划改为仅 2.5.0 |
| 2026-11-24 | 归档 2.5.x | 2.5.0 完成并验收后新增 2.5.x 分组：计划自 `docs/plan/` 移入（唯一副本），同步上级文档相对链接；当前无进行中计划 |
| 2026-11-24 | 归档 2.5.1 | 2.5.1 完成并验收后 2.5.x 表新增一行：计划自 `docs/plan/` 移入（唯一副本），同步上级文档相对链接与确认口径/准出证据；当前进行中计划改为仅 2.5.2、2.5.3 |
| 2026-11-24 | 归档 2.5.2 | 2.5.2 完成并验收后 2.5.x 表新增一行：计划自 `docs/plan/` 移入（唯一副本），同步上级文档相对链接与确认口径/准出证据；当前进行中计划改为仅 2.5.3 |
| 2026-11-24 | 归档 2.5.3 | 2.5.3 完成并验收后 2.5.x 表新增一行：计划自 `docs/plan/` 移入（唯一副本），同步上级文档相对链接与确认口径/准出证据（A-8 记为负责人确认偏差）；「当前进行中计划」改为「当前无进行中计划」（`docs/plan/` 已空） |
| 2026-11-25 | 登记进行中计划 | 「当前进行中计划」改为 `docs/plan/` 下的 2.5.4、2.5.5、2.5.6 三份补丁计划；三者尚未准出，不进入 2.5.x 定版快照表 |
| 2026-11-25 | 归档 2.5.4–2.5.6 | 三份补丁计划自 `docs/plan/` 移入 `versions/2.5.x/`（唯一副本）并追加 §实现结论与准出证据；2.5.x 表新增三行；三版于同一次 `2.5.6 (20506)` 构建内交付，无独立产物；「当前进行中计划」恢复「当前无进行中计划」 |
| 2026-11-26 | 2.5.4–2.5.6 设备验收补齐 | 设备 `SM-G9500`（API 28）复测后更新三行说明：2.5.4 A-1/A-2/A-3/A-5 全部通过；2.5.5 A-1/A-2/A-3/A-4/A-5/A-6 全部通过（A-5 口径经负责人裁定修订）；2.5.6 A-2/A-5 通过；`connectedDebugAndroidTest` 31 例全绿 |
| 2026-11-26 | 归档 2.5.7 | 2.5.7 完成并验收后 2.5.x 表新增一行：计划自 `docs/plan/` 移入 `versions/2.5.x/`（唯一副本）并追加 §实现结论与准出证据；「当前进行中计划」改为 2.5.8、2.6.0 |
| 2026-11-26 | 归档 2.5.8 | 2.5.8 完成并验收后 2.5.x 表新增一行：计划自 `docs/plan/` 移入 `versions/2.5.x/`（唯一副本）并追加 §实现结论与准出证据；「当前进行中计划」改为仅 2.6.0 |
| 2026-11-26 | 归档 2.6.0 | 2.6.0 完成并验收后新增 2.6.x 分组：计划自 `docs/plan/` 移入 `versions/2.6.x/`（唯一副本）并追加 §实现结论与准出证据；「当前进行中计划」改为「当前无进行中计划」 |
| 2026-11-27 | 归档 2.6.1 | 2.6.1 完成并验收后 2.6.x 表新增一行：计划自 `docs/plan/` 移入 `versions/2.6.x/`（唯一副本）并追加 §实现结论与准出证据与审计结论；「当前进行中计划」保持「当前无进行中计划」 |
| 2026-11-27 | 归档 2.6.2 | 2.6.2 完成并验收后 2.6.x 表新增一行：计划自 `docs/plan/` 移入 `versions/2.6.x/`（唯一副本）并追加 §实现结论与准出证据与审计结论；「当前进行中计划」保持「当前无进行中计划」 |
| 2026-11-30 | 归档 2.7.0 | 2.7.0 完成并验收后新增 2.7.x 分组：计划自 `docs/plan/` 移入 `versions/2.7.x/`（唯一副本）并追加 §实现结论与准出证据与审计结论；`docs/plan/` 仅保留数据导入导出设计方案（非版本计划）；「当前进行中计划」保持「当前无进行中计划」 |
| 2026-11-30 | 2.7.0 审计补记 | 规范修订后按新 A1 口径补记：2.7.0 提交粒度为 2 次，按现行规则应判不通过，历史结论保留；规则改动见 `development-process` §3 与 `audit-spec` A1 |
| 2026-12-05 | 归档 2.7.1 | 2.7.1 完成并审计后 2.7.x 表新增一行：计划自 `docs/plan/` 移入 `versions/2.7.x/`（唯一副本）并追加 §实现结论与准出证据与审计结论；本批 2.7.1–2.12.0 计划文档随 2.7.1 分支入库，`docs/plan/` 仍保留 2.8.0–2.12.0 计划与拆分总表 |
| 2026-12-05 | 归档 2.8.0 | 2.8.0 完成并审计后新增 2.8.x 分组：计划移入 `versions/2.8.x/`（唯一副本）并追加 §实现结论与准出证据与审计结论；「当前进行中计划」改为 2.9.0–2.12.0 |
| 2026-12-05 | 归档 2.9.0 | 2.9.0 完成并审计后新增 2.9.x 分组：计划移入 `versions/2.9.x/`（唯一副本）并追加 §实现结论与准出证据与审计结论；「当前进行中计划」改为 2.10.0–2.12.0 |
| 2026-12-05 | 归档 2.10.0 | 2.10.0 完成并审计后新增 2.10.x 分组：计划移入 `versions/2.10.x/`（唯一副本）并追加 §实现结论与准出证据与审计结论；备份协议升 v2（`words` 分区）；「当前进行中计划」改为 2.11.0、2.12.0 |
| 2026-12-05 | 归档 2.11.0 | 2.11.0 实现完成、验收未覆盖（真实词库授权与首版 DB 为外部前置）：新增 2.11.x 分组，计划移入 `versions/2.11.x/` 并追加结论；「当前进行中计划」改为 2.12.0 |
| 2026-12-05 | 归档 2.12.0 | 2.12.0 完成并审计后新增 2.12.x 分组：计划移入 `versions/2.12.x/` 并追加结论；「当前进行中计划」恢复为「无」；本批 2.7.1–2.12.0 全部归档 |
| 2026-12-05 | 归档批次拆分总表 | `docs/plan/version-split.md` 移入 `versions/version-split.md`（唯一副本），本批 2.7.1–2.12.0 的拆分索引与依赖关系随归档保留 |
| 2026-12-06 | 归档 2.12.1 | 2.12.1 完成并审计后 2.12.x 表新增一行：计划自 `docs/plan/` 移入 `versions/2.12.x/`（唯一副本）并追加实现与审计结论；A-5 按负责人要求忽略，A-12 部分覆盖 |
| 2026-12-07 | 归档 2.12.2 | 2.12.2 完成并审计后 2.12.x 表新增一行：计划自 `docs/plan/` 移入 `versions/2.12.x/`（唯一副本）并追加实现证据与审计结论；A-1 负责人手动验证通过，A-3 部分覆盖（换段取消已验证；返回/完成路径未单独复现） |
| 2027-01-02 | 归档 2.13.0 | 2.13.0 验收通过并审计后新增 2.13.x 分组：计划自 `docs/plan/` 移入 `versions/2.13.x/`（唯一副本）并追加实现与审计结论；「当前进行中计划」保持「当前无进行中计划」 |
| 2027-01-02 | 恢复 2.13.0 探针总结 | 自 `spike/streaming-shadowing-echo` 恢复探针总结并归档为 `versions/2.13.x/streaming-shadowing-echo-summary.md`（`docs/reference/` 已忽略，不入主干），归档计划中两处探针总结死链（D4）改为指向该归档文件；随后删除本地 spike 分支 |
