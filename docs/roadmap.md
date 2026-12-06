# SpeakEnglish Roadmap

本文只回答三件事：产品要做什么、版本走到哪、已完成版本各自交付了什么。版本明细见 `docs/archive/versions/`，历史章节见 [archive/roadmap-legacy.md](archive/roadmap-legacy.md)。

## 产品目标

构建一款英语口语学习应用，两条主线：

1. **听力练习**：播放英文音频，配套题目检验理解，沉淀错题与进度。
2. **口语跟读**：示范句播放 → 用户录音跟读，端侧发音评测给出整句分、词级档位与改进建议。

当前形态：首页为内容库列表（类目筛选、文章列表、详情页 LRC 高亮、手动缓存与离线可用、跟读入口）；跟读侧已具备选段、完成校验、完成页整篇评分、练习历史与筛选统计、设置页数据导入导出。听力题与跟读列表入口在内容库首页改造后不再呈现，需要时重新立项。

## 当前版本

- 最新完成：`2.12.1 (21201)` — 验收问题修复：跟读/详情页常亮、回放结束不关闭单词弹窗、无本地模型不提示版本、我的页三卡顺序、跟读历史改最近 7 天 7 格。
- 下一版本：暂无；新需求先按 [requirement-review-spec.md](requirement-review-spec.md) 评审并产出计划文档。

## 版本路线图

补丁版本（`x.y.z`，`z ≥ 1`）并入所属 `x.y` 节点，细目见下方版本概况。图中 `★` 为当前版本，纵向下行为阶段推进。

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 45, "rankSpacing": 55, "wrappingWidth": 260}}}%%
flowchart TB
    subgraph era1["1.x · 内容与听力"]
        direction LR
        v100["1.0.0 听力闭环"] --> v110["1.1.0 远程内容库"]
        v110 --> v120["1.2.x 内容库首页"]
        v120 --> v130["1.3.x 跟读与我的"]
    end
    subgraph era2["2.0–2.4 · 跟读与评分"]
        direction LR
        v200["2.0.x 端侧评测"] --> v210["2.1.x 跟读交互"]
        v210 --> v220["2.2.0 选段与校验"]
        v220 --> v230["2.3.0 完成页与评分"]
        v230 --> v240["2.4.0 我的卡片化"]
    end
    subgraph era3["2.5–2.7 · 统计、模型、录音视觉与备份"]
        direction LR
        v250["2.5.x 筛选与进度"] --> v260["2.6.0 在线下载模型"]
        v260 --> v261["2.6.1 录音视觉修正"]
        v261 --> v262["2.6.2 详情页交互"]
        v262 --> v270["2.7.0 数据导入导出"]
        v270 --> v271["2.7.1 评分失败修复"]
        v271 --> v280["2.8.0 评分可解释性"]
        v280 --> v290["2.9.0 自动录音"]
        v290 --> v2100["2.10.0 单词带读/备份 v2"]
        v2100 --> v2110["2.11.0 词典下发"]
        v2110 --> v2120["2.12.0 评分失败兜底"]
        v2120 --> v2121["2.12.1 验收问题修复 ★"]
        v2121 --> vnext["下一版本 待评审"]
    end
    era1 -->|下一阶段| era2
    era2 -->|下一阶段| era3
    classDef current stroke-width:4px,font-weight:bold
    class v2121 current
```

## 版本概况

| 版本 | 交付内容 |
|---|---|
| [1.0.0](archive/plan/m1-listening-core.md) | 听力闭环、跟读录制与回放、打磨与发布物料 |
| [1.1.0](archive/plan/m4-remote-library.md) | 远程内容库、远程播放与 LRC 跟读、设备验收与首版发布 |
| [1.2.x](archive/versions/1.2.x/1.2.0-library-home.md) | 内容库首页取代旧首页、文章详情页、手动缓存；1.2.1 修 8 条缺陷，1.2.2 详情页播放控制区重构 |
| [1.3.x](archive/versions/1.3.x/1.3.0-shadowing-progress-mine.md) | 跟读进度持久化、双 TAB / MINE / History、跟读恢复与离线提示；1.3.1 缺陷与优化补丁 6 项 |
| [2.0.x](archive/versions/2.0.x/2.0.0-integration.md) | 端侧发音评测集成（模型落地 + 评分归一化展示）；2.0.1 评分展示补丁 |
| [2.1.x](archive/versions/2.1.x/2.1.0-shadowing-ux.md) | 底部操作栏、上下段导航、设置页评分开关、建议池；2.1.1 交互与状态同步补丁 |
| [2.2.0](archive/versions/2.2.x/2.2.0-segment-select-and-completion-check.md) | 跟读选段弹窗、任意跳转、结束前逐段完成校验 |
| [2.3.0](archive/versions/2.3.x/2.3.0-shadowing-result-page.md) | 恢复独立完成页、整篇评分、最高/最低选段 |
| [2.4.0](archive/versions/2.4.x/2.4.0-mine-cards.md) | 「我的」页面卡片化：最近跟读与本月强度图 |
| [2.5.x](archive/versions/2.5.x/2.5.0-history-filter-and-progress.md) | 历史筛选页与月历着色、列表选段进度；2.5.1–2.5.8 为版式、动画、统计口径与模型来源补丁（2.5.4 起首页按日期倒序） |
| [2.6.0](archive/versions/2.6.x/2.6.0-model-download.md) | 在线下载发音模型：版本检查、断点续传、进度展示 |
| [2.6.1](archive/versions/2.6.x/2.6.1-recording-ring-and-waveform.md) | 录音视觉修正：光环改 360° 整环并贴近录音按钮、底部操作栏回落 16dp；波形改为中心向两侧对称延展、音量越大中心波峰越高 |
| [2.6.2](archive/versions/2.6.x/2.6.2-detail-playback-polish.md) | 文章详情页优化：LRC 高亮仅在离开中央带时滚动校正、标题区与顶部栏同底色且日夜可读、折叠标题入顶部栏、点击段落跳转至该段进度 |
| [2.7.0](archive/versions/2.7.x/2.7.0-data-backup-import-export.md) | 设置页数据导入导出：单文件 JSON 备份（进度、评分、完成记录、可选练习流水）、合并（幂等）与覆盖（二次确认）两档导入、四道预检与弹窗内进度 |
| [2.7.1](archive/versions/2.7.x/2.7.1-scoring-failure-fix.md) | 评分失败修复（补丁）：eSpeak 音素按空白切分与 JNI 循环取音素、逐词容错与五类失败原因、年份/日期/邮箱/缩写归一化与 token→span、功能词弱读、选段预计算与启动自检 |
| [2.8.0](archive/versions/2.8.x/2.8.0-scoring-transparency.md) | 评分可解释性：词级点击底部弹窗（词分、采用口音音标、逐音素 correct/ok-ish/wrong）、英/美双口音整句分与采用口音标注、评分文案改「标准音匹配度」 |
| [2.9.0](archive/versions/2.9.x/2.9.0-auto-recording.md) | 自动录音与静音停止：`autoRecordEnabled` 默认开、进入页面提前申请权限、播完自动录音（无倒计时）、RMS 自适应阈值与首/尾静音 3 秒停止、30 秒上限 |
| [2.10.0](archive/versions/2.10.x/2.10.0-word-reading-wordbook.md) | 单词带读、收藏与备份 v2：统一分词与点词详情（英美元音标/发音/收藏）、系统 TTS + eSpeak 合成兜底、`saved_words`（`library.db` v5）与单词本页面、备份协议 v2（`words` 分区、v1 兼容） |
| [2.11.0](archive/versions/2.11.x/2.11.0-dictionary-delivery.md) | 词典下发：debug 内置 fixture / release 按 manifest 下载（`.part` 续传、SHA-256 校验、staging 解压 + `quick_check` + 原子替换）、查词与词形回退、释义回填；真实词库授权与首版 DB 为外部前置 |
| [2.12.0](archive/versions/2.12.x/2.12.0-completion-fallback.md) | 评分失败兜底与完成判定：`SCORE_FAILED` 与 `SCORE > RECORD > SCORE_FAILED` 优先级、会话只升级不降级、`TOO_SHORT` 保持未完成、选段三态、完成提示排除失败段、备份合并按优先级 |
| [2.12.1](archive/versions/2.12.x/2.12.1-acceptance-polish.md) | 验收问题修复：跟读/详情页常亮、回放结束不关闭单词弹窗、无本地模型不提示版本、我的页三卡顺序、跟读历史改最近 7 天 7 格；A-5 按要求忽略，A-12 部分覆盖 |
