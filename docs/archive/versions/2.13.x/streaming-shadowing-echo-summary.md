# 流式影子跟读探针总结

- 日期：2026-12-31
- 分支：`spike/streaming-shadowing-echo`（本地，不进入正式开发）
- 设备：HUAWEI MNA-AL00（Android 12 / API 31，arm64-v8a），蓝牙 A2DP 耳机、外放
- 范围：仅 debug 探针与离线验证；正式链路 `app/src/main/java` 未改动

## 1. 最终结论

影子跟读按**耳机主路径**进入后续需求评审：用户佩戴蓝牙或有线耳机，播放与录音同时进行，不经过回声消除，按流式识别结果逐词变绿。外放场景的回声抑制/消除不纳入本期正式实现。

已确认的产品与实现口径：

- 影子跟读进入后即双音轨（示范播放 + 麦克风录音），不需要按住按钮等操作。
- 用户朗读的词按顺序变绿；未读、读错或低置信度的词不着色，不做发音评分。
- 正式产品在选择影子跟读时提示使用耳机；探针不提示。
- 正式实现首版 ASR 使用 Vosk small（`vosk-android` 0.3.75 + `vosk-model-small-en-us-0.15`，Apache 2.0，zip 40 MB / 解压 68 MB），入口使用新的 Activity。
- 正式开发前按总仓库 [requirement-review-spec.md](../../../../../docs/requirement-review-spec.md) 完成需求评审与版本计划，按 [development-process.md](../../../development-process.md) 从 `master` 切出 `feat/<version>-<slug>` 分支；本分支不直接合入。

## 2. 为什么放弃外放路线

### 2.1 外放 + AEC3 的实测结论

探针先用 WebRTC AEC3（M125，BSD-3-Clause）做外放双音轨，暴露 `GetMetrics()` 并导出参考、麦克风、线性输出、非线性输出四路音频与逐帧能量。

- AEC3 线性输出的回声残留首次实测：只播放不说话的会话中，线性输出在参考活跃帧的 RMS 为 -23.6 ~ -25.6 dBFS，麦克风原始为 -17.3 ~ -18.0 dBFS；AEC3 报告的 ERLE 中位数为 11.7 ~ 13.4 dB。线性输出只把回声压低约 6 ~ 9 dB，参考句语法约束的 Vosk 会把回声识别成参考词。
- 非线性输出静默时可把回声压到 -59 ~ -67 dBFS，但跟读时人声也被压到 -48 dBFS 左右，识别只剩碎片。
- AEC3 参数扫描 8 组（`initial_state_seconds` 200/500 ms、`delay_headroom_samples` 0/64、`conservative_hf_suppression` 开/关）后，静默场景误点亮仍为 10 ~ 14 个词，G1 未通过。
- 用 AEC3 ERLE 做点亮门的前提不成立：ERLE 高是“只有回声”、ERLE 低是“双讲”，方向相反；且门限无法把线性输出残留压到识别阈值以下。
- 示范音处理（升调 1 个半音、左右声道不同）对照未改善静默误点亮，保留原始单声道。

外放链路的主要数据（MNA-AL00）：

| 阶段 | 结果 |
|---|---|
| 初版外放探针 | ERLE 12.6 ~ 38.8 dB；活动检测 recall 0.7783 ~ 0.9342、false_alarm 0.1206 ~ 0.9450；delay_p95 10.2 ~ 18.6 ms；帧耗时 p95 7.7 ~ 8.1 ms（debug 无优化） |
| AEC3 调参 + 点亮门（26 场） | G0 数据导出通过；G1 未通过（静默误点亮 10 ~ 14）；G3 实时性通过（`proc_p95` 1.44 ~ 1.62 ms，无丢帧）；补亮延迟 B 2160 ms、D 610 ms |
| 离线回放（无线控门） | 静默：mic 15/15 误绿、linear 15/15 误绿、nonlinear 0 ~ 3/15；跟读：nonlinear 4 ~ 11/15 |
| DTLN-aec 离线对照（128 单元，MIT，TFLite） | 参考对齐 130 ms 后静默 0/15、跟读 13 ~ 15/15；不对齐静默误绿 4 ~ 6。耗时约 0.10 ~ 0.13 倍实时；但需实时对齐、逐帧推理与额外运行时，尚未集成 |

结论：外放条件下现有 AEC3 与离线 DTLN 都不能同时稳定满足“静默 0 误点亮 + 跟进识别”，不在本期实现。

### 2.2 耳机路径的实测结论

蓝牙 A2DP 耳机下，播放声不进入手机麦克风：静默会话 mic 均值约 -53.5 ~ -57.7 dBFS，对照外放 -17.7 dBFS。耳机路径完全跳过 AEC3 与回声判定，只保留麦克风采集、轻量语音门、流式识别与参考词匹配。

耳机路径（`mode=headphone`，MNA-AL00）：

| 会话 | 参考句 | 场景 | false_green | 变绿词数 | 挂起词数 | 门关闭比例 |
|---|---|---|---|---|---|---|
| `stream-20261231-154952` | wright-1 | 跟读 | — | 15/15 | 0 | — |
| `stream-20261231-161320` | wright-2 | 静默 | 0 | 0 | 0 | 1.0000 |
| `stream-20261231-161342` | wright-2 | 跟读 | 11（含门控） | 11/13 | 1 | 0.4301 |
| `stream-20261231-161418` | wright-3 | 静默 | 0 | 0 | 0 | 1.0000 |
| `stream-20261231-161440` | wright-3 | 跟读 | 9（含门控） | 9/11 | 1 | 0.4569 |

- 接入语音门前，耳机静默会因环境噪声触发 Vosk 语法幻觉，误认 `the/who`；接入后静默会话门 100% 关闭、误点亮 0。
- `ReferenceMatcher`：识别结果按顺序映射参考词，置信度 ≥ 0.35 才变绿；连字符词（`engine-powered`）全部片段匹配；跳过或读错词不补绿；单测 4 例通过。
- `MicNoiseGate`：底噪自适应（闭门帧 2% 速率收敛，范围 -80 ~ -42 dBFS），阈值 `max(-40 dBFS, 底噪 + 15 dB)`，连续 3 帧命中开门、保持 40 帧；闭门帧以零帧送 ASR；单测 4 例通过。

## 3. 探针阶段产出（保留在 git 历史，工作区已清理）

以下实现仅存在于探针分支历史提交，清理提交后不再位于工作区；正式开发按计划重新实现，不在正式分支复用 debug 文件。

| 内容 | 说明 |
|---|---|
| `ReferenceMatcher` | 参考词顺序匹配、置信度阈值、连字符多段词、跳过词不补绿 |
| `MicNoiseGate` | 耳机路径语音门，静默置零 |
| `HeadphoneShadowEngine` | 不依赖 AEC3/`EchoGate` 的耳机采集引擎（AudioTrack + AudioRecord + 语音门） |
| `isHeadphoneConnected` | 输出设备类型检测：有线耳机/耳麦、蓝牙 A2DP/SCO、USB、BLE |
| `StreamingShadowActivity` | 无按钮双音轨探针页、多参考句选句（`sentenceIndex`）、实时变绿 |
| `ReplayProbeActivity` | 离线回放 WAV 进 Vosk，复算变绿词数；支持 demo 转写切句 |
| `DtlnProbeActivity` + `DtlnAec` | 离线 DTLN-aec 对照探针（TFLite，仅 debug） |
| `EchoProbe*` / `StreamingShadowEngine`（speaker 路径） | 外放 AEC3 探针与调参入口 |
| `tools/echo-spike/*` | WebRTC/Vosk 同步脚本、离线复算脚本（`analyze.cjs`、`analyze-stream.cjs`） |
| `shadow-demo.json` | 三个参考句及时间区间；`demo.mp3` 与 Vosk 模型本机获取、不入库 |

清理提交前可用提交历史找回上述文件。

## 4. 已知限制与未覆盖项

1. 只验证 MNA-AL00 单机、单说话人；第二台不同厂商设备未验证。
2. 耳机路径跟读变绿为 11/13、9/11（约 82% ~ 85%），Vosk small 对口音/弱读词仍有漏检；未对比 ONNX 流式 ASR。
3. 静默误点亮在接入语音门后为 0，但门控会丢弃少量真实低电平人声；噪声环境与不同耳机漏音未覆盖。
4. 蓝牙耳机录音实际输入设备（手机内置麦克风还是耳机麦克风、是否触发 SCO）未在代码中固定，只在当前设备上验证可用；正式实现需固定/记录录音路由并处理耳机断开。
5. 未接入正式模型下载链路、未做正式 UI、未写版本计划，未改动 `app/src/main/java`。
6. Vosk 模型（40 MB zip / 68 MB 解压）需要走正式模型下载机制，不直接打包进 APK。

## 5. 进入正式开发的前置

1. 按 [requirement-review-spec.md](../../../../../docs/requirement-review-spec.md) 对“影子跟读（耳机流式识别）”需求做评审，输出 `docs/plan/<version>-<slug>.md`；本总结可作为需求评审的输入材料。
2. 按 [development-process.md](../../../development-process.md) 从 `master` 切出 `feat/<version>-<slug>` 分支，不在 `spike/streaming-shadowing-echo` 上继续开发或合入。
3. 正式实现范围建议：新 Activity、耳机检测与提示、AudioTrack 段播放 + AudioRecord 采集、`StreamingAsr` 接口 + Vosk 首版、`ReferenceMatcher` + `MicNoiseGate` 迁移、Vosk 模型下载与缺失态处理、路由变化处理；不包含 AEC3、DTLN、TFLite 与任何外放链路。
4. 准出门槛待需求评审确认；建议至少包含：耳机静默 `false_green=0`、跟读产出 `GREEN` 事件（当前基线 82% ~ 85% 词变绿）、构建/单测通过、无耳机被拦截、第二台设备验证。
