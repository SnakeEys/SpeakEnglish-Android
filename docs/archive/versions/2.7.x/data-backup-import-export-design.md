# SpeakEnglish 本地数据导入导出方案

> 本文是**方案设计**，不是需求任务拆解：描述导出格式、数据映射、导入裁决与预留接口，不含任务分工、验收标准与排期。

| 项 | 值 |
|---|---|
| 状态 | 方案已评审通过，未实现 |
| 日期 | 2026-11-30 |
| 影响面 | 跟读数据读写、历史与统计读数、设置页入口 |
| 数据影响 | 不新增、不删除、不修改任何表与列，`library.db` 保持 `DATABASE_VERSION = 4` |

## 1. 目标与边界

### 目标

让跟读练习记录与进度能导出成文件，并在新装或另一台设备上恢复，避免开发期频繁卸载重装导致成果无法长期留存；同时把文件协议设计成后期可直接对接 API、可被其他平台读取的形状。

### 覆盖

- 4 张用户表：进度、句子评分、选段完成、练习事件。
- 单文件 JSON 备份协议，含协议版本号与完整性校验。
- 导出：系统文件创建器保存到用户选定位置；共享通道用于直接发往另一台设备。
- 导入：合并（默认）与覆盖（需二次确认）两种策略。
- 悬空记录的展示与自动重新关联。
- 练习事件作为可选恢复项。

### 不覆盖

- 备份加密、密码保护。
- 云同步、账号体系、服务端接口实现。
- 内容缓存（`library_items`）、音频、文本、LRC 的随包携带。
- 自动定时备份、备份文件的列表与轮转管理。
- 历史无主记录的清理入口。
- 数据库 schema 变更。

后续若需要上述任一项，按 [requirement-review-spec.md](../../../../../docs/requirement-review-spec.md) 单独评审，不在本文扩展。

## 2. 导出文件格式

单文件 UTF-8（无 BOM）JSON，扩展名 `.json`，MIME `application/json`，文件名 `speakenglish-backup-<yyyyMMdd-HHmmss>.json`（本地时间仅供人读，权威时间在包内）。不使用 zip：无媒体文件，压缩收益低，却引入额外解析层与压缩炸弹防护负担。

顶层字段：

| 键 | 类型 | 说明 |
|---|---|---|
| `format` | string | 固定 `"speakenglish.backup"`，用于拒绝误选文件 |
| `schema_version` | int | 备份协议版本，起始 1；与 `DATABASE_VERSION` 正交 |
| `app_version_name` | string | 仅诊断，不参与解析分支 |
| `app_version_code` | int | 仅诊断 |
| `exported_at_ms` | long | epoch 毫秒 UTC，全包唯一时间基准 |
| `counts` | object | 各分区条数，导入前预检与导入后核对 |
| `integrity` | string | 数据区规范化后的 SHA-256，检测截断与误改 |
| `data` | object | `progress` / `scores` / `completions` / `events` 四个数组 |

结构示意（协议样例）：

```json
{
  "format": "speakenglish.backup",
  "schema_version": 1,
  "app_version_name": "2.7.0",
  "app_version_code": 20700,
  "exported_at_ms": 1764547200000,
  "counts": { "progress": 1, "scores": 1, "completions": 1, "events": 1 },
  "integrity": "<sha256-hex>",
  "data": {
    "progress": [
      {
        "article_id": "2025-03-18-[Health-and-Lifestyle]-Wilbur-and-Orville-Wright_-The-First-Airplane",
        "last_segment_index": 3,
        "last_position_ms": 41200,
        "completed": false,
        "last_practiced_at_ms": 1764500000000,
        "completed_at_ms": null,
        "total_segments": 12
      }
    ],
    "scores": [
      {
        "article_id": "2025-03-18-[Health-and-Lifestyle]-Wilbur-and-Orville-Wright_-The-First-Airplane",
        "segment_index": 3,
        "sentence_score": 82,
        "band": "GOOD",
        "words": [ { "w": "hello", "s": 88 } ],
        "scored_at_ms": 1764500000000
      }
    ],
    "completions": [
      {
        "article_id": "2025-03-18-[Health-and-Lifestyle]-Wilbur-and-Orville-Wright_-The-First-Airplane",
        "segment_index": 3,
        "mode": "SCORE",
        "completed_at_ms": 1764500000000
      }
    ],
    "events": [
      {
        "article_id": "2025-03-18-[Health-and-Lifestyle]-Wilbur-and-Orville-Wright_-The-First-Airplane",
        "event_type": "SEGMENT_RECORDED",
        "segment_index": 3,
        "occurred_at_ms": 1764500000000
      }
    ]
  }
}
```

时间基准：一律 epoch 毫秒 UTC，不做时区转换，不写 ISO 字符串。库内已是毫秒，直接透传。

枚举取值：`event_type` 现有 `SEGMENT_RECORDED`、`ARTICLE_COMPLETED`；`mode` 现有 `SCORE`、`RECORD`；`band` 现为 `EXCELLENT`、`GOOD`、`FAIR`、`WEAK`、`POOR`。包内写入名称而非序号，导入端按名称匹配，未知名称按第 3 节的保留告警规则处理。

命名：字段名与数据库列名完全一致（`snake_case`），映射零歧义、便于对照 DDL。

向后兼容规则：

1. `schema_version` 单调递增，只增不改语义。
2. 导入端：包版本 ≤ 本地支持版本则允许，缺失字段取列默认值；包版本 > 支持版本则拒绝并提示升级 App，不做尽力而为的降级解析。
3. 删除字段必须提升版本号，并在导入端保留读取分支，避免长期未更新的备份失效。
4. `counts` 与 `data` 实际条数不一致视为包损坏，拒绝导入而非部分导入。

## 3. 五张表的数据映射

| 表 | 是否导出 | 映射规则 |
|---|---|---|
| `library_items` | 否 | 远程内容缓存，可由 `library.json` 重建；含内容分发地址，导出无收益且引入旧地址失效问题。将来若内容离线化，另立 `content_refs` 分区，不改本表语义 |
| `article_shadowing_progress` | 是，全字段 | `article_id` 为对象身份键；`completed` 导出为布尔；`completed_at_ms` 可空则写 `null` |
| `segment_scores` | 是，全字段 | `words_json` 展开为内嵌数组 `words`，不二次转义；`band` 导出供人读，**导入时丢弃并按分数重算**，与现有 `SegmentScoreCodec`「只落盘词与分数、档位由分数推导」的策略一致 |
| `article_segment_completion` | 是，全字段 | `mode` 原样透传；未知枚举值保留并计入告警，不静默丢弃 |
| `practice_events` | 是，标记为可选分区 | 不导出 `id`；导入时由目标库重新分配自增 id |

导入端必须接受 `words` 为数组的唯一形态；对「整段转义字符串」形态做一次兼容读取，用于防御早期实验产出的文件（当前无此类文件，属纯防御）。

## 4. 导入策略与冲突裁决

两档策略，默认合并，覆盖必须二次确认。

覆盖：单事务内清空 4 张用户表后全量写入，行为可预测，适合换机与重置后首次导入。

合并：逐表裁决，保证幂等——同一包重复导入结果不变。

| 表 | 冲突键 | 裁决 |
|---|---|---|
| `progress` | `article_id` | `last_practiced_at_ms` 更晚的一方提供 `last_segment_index` 与 `last_position_ms`；`completed` 取逻辑或；`completed_at_ms` 取双方非空值的较小者（保留首次完成时间）；`total_segments` 取非零较大值 |
| `scores` | (`article_id`, `segment_index`) | `scored_at_ms` 更晚者胜；相等保留本机。`band` 一律重算 |
| `completions` | (`article_id`, `segment_index`) | 保留较早的 `completed_at_ms`；`mode` 保留本机 |
| `events` | 合成键 (`article_id`, `event_type`, `segment_index`, `occurred_at_ms`) | 已存在则跳过 |

已知代价：事件合成键会吞掉「同毫秒、同类型、同段」的真实重复事件。概率极低，换取幂等性；若要零损失需在包内引入事件唯一 id，把复杂度推给所有端，本方案不采纳。

事务边界：整个导入在单个 SQLite 事务内完成，任一条失败即回滚，库回到导入前状态，不做部分成功。进度与评分必须同事务，否则会出现「有分数无进度」的中间态。

```mermaid
flowchart TB
    A["选择备份文件"] --> B["预检 format"]
    B --> C["预检 schema_version"]
    C --> D["预检 integrity"]
    D --> E["预检 counts"]
    B -->|失败| X["拒绝导入 库保持原状"]
    C -->|过高| X
    D -->|不符| X
    E -->|不符| X
    E --> F["选择策略"]
    F -->|合并| G["逐表裁决 upsert"]
    F -->|覆盖| H["二次确认后清表全量写入"]
    G --> I["单事务提交"]
    H --> I
    G -->|任一条失败| R["回滚"]
    H -->|任一条失败| R
    I --> J["导入报告"]
```

## 5. 练习事件：导出但可选恢复

- 包内 `events` 属可选分区，导入界面提供默认关闭的勾选项：「包含练习流水（体积随使用增长，仅用于统计与热力图）」。
- 不导出 `id`：搬运自增主键会与目标库序列冲突，手工改写序列属未文档化行为且跨版本脆弱；重新分配是唯一稳健解，且 id 无业务含义。
- 按 `occurred_at_ms` 升序写入，保证新 id 与时间同序。
- 缺失 `events` 的包视为合法，统计退化为由进度与完成记录派生——这是「可选」的实现含义，不只是界面上的勾选。

## 6. 悬空 `article_id`

核心判断：悬空是查询态，不是持久态。不新增标志列、不建待关联表，避免状态维护与清理逻辑。

- 导入时不做存在性校验：本机可能尚未拉取内容，校验会误删合法记录。
- 展示：按 `article_id` 左连接内容表，未命中的记录归入「其他内容」分组，标题显示文章 id 或占位「内容未同步」；不参与课程完成率分母，但分数与流水保留并计入历史统计。
- 自动重关联：内容库每次刷新后无需额外代码路径，查询即关联。
- 永久下架：记录保留但不再显示；清理入口留待后续，避免误删离线期数据。
- 文案：「N 条记录来自尚未同步的内容，联网刷新后自动显示」，不阻塞导入。

## 7. 生命周期

导出：

- 主路径用系统文件创建器（`ACTION_CREATE_DOCUMENT`），MIME `application/json`，建议文件名含时间戳。
- 次路径写应用缓存目录后经 `FileProvider` 共享，用于直接发往另一台设备——这是跨设备迁移的实际主路径。
- 流式写：按表逐条从游标写出，不整包构树。
- 读一致性：导出在只读事务内完成，避免与前台的练习写入交错导致跨表不一致。
- 失败或取消：写临时产物，成功后原子重命名或由系统文件创建器完成提交；半包不得成为最终产物。

导入：

- 用系统文件打开器（`ACTION_OPEN_DOCUMENT`）选择文件，流式解析。
- 预检顺序 `format` → `schema_version` → `integrity` → `counts`，任一不过即失败，并给出可区分的原因，不用笼统的「导入失败」。
- 进度回调按表计数推进，界面展示「已导入 N/M 条」。
- 不设硬编码体积上限，流式加逐条写入；仅在需要给出耗时预期时实测一次。
- 结束后给出报告：写入、跳过（重复）、冲突裁决、悬空条数。

## 8. 对接 API 与跨平台预留

对接 API：

- 包内 `data` 可直接作为同步请求体，`schema_version` 与后端契约同号，服务端拒绝更高版本。
- `article_id` 即服务端主键，天然对齐；`exported_at_ms` 作客户端时间戳；服务端复用同一套裁决规则，保证本地与远端语义一致。
- 预留顶层可选字段（缺省即本地匿名）：`user_id`、`device_id`、`source`。新增字段属向后兼容，无需提升版本号。
- 服务端暂不认的字段（`integrity`、`app_version_*`）忽略，不做严格校验。

跨平台（iOS / Web）：

- 不变量：JSON、epoch 毫秒、`snake_case` 字段名、不出现平台特有类型（不自增 id、不用 0/1 表达布尔）。
- `band` 不入契约，各端按分数自行计算，避免阈值漂移。
- `words` 的内嵌数组是跨平台共同形态。
- Web 端可直接读取同一文件做导入预览，无需迁移层。

## 9. 安全与隐私

敏感字段结论：`words_json` 实际只含词面与分数（`SegmentScoreCodec` 明确「落盘只存词与分数」），不含原始音频、不含识别转写原文、不含音高与时长等声学特征；词面来自公开课程句子。结论是无 PII，敏感度低。

加密：本方案不做。理由：无账号与后端，密钥无处托管，只能由用户自设密码，忘记即永久丢数据；加密包无法人读排障，与跨平台预留相悖；数据本身低敏感。替代措施是 SHA-256 完整性校验，并明确它不做机密性保证。若将来数据含个人信息，再引入密码与 AES-GCM，并提升 `schema_version`。

用户确认：

- 导出前告知包内容为进度、句子分数、完成记录、练习时间流水（可选），并说明不含音频与课程内容。
- 覆盖导入二次确认，文案明确「将删除本机现有练习记录」。
- 合并导入提示「相同记录按时间取新，不会删除本机数据」。

权限与日志：仅使用系统文件选择器的授权，不申请存储权限与全盘文件访问；失败日志只记计数与错误类型，不打印包内容与词面。

## 10. 设计取舍备忘

| 决策 | 取舍 |
|---|---|
| 单 JSON 而非 zip | 无媒体、无分卷需求；少一层解析与解压防护 |
| `library_items` 不导出 | 备份体积与内容地址失效风险大于重建成本 |
| `band` 不落契约 | 阈值调整后不会出现分数与档位不一致，代价是各端重复计算 |
| 事件不搬自增 id | 规避序列冲突；代价是导入后 id 与原设备不同（无业务含义） |
| 事件合成键去重 | 换取幂等；代价是极低概率吞掉真实重复事件 |
| 悬空作查询态 | 免去状态维护与清理；代价是每次列表需连接内容表 |
| 不做加密 | 无密钥托管前提下加密等于给用户增加丢数据途径 |

## 引用

- 需求评审维度与版本类型判定：[requirement-review-spec.md](../../../../../docs/requirement-review-spec.md)
- 开发流程与验证命令：[development-process.md](../../../development-process.md)
- 版本路线图：[roadmap.md](../../../roadmap.md)
- 文档维护与归档规则：[doc-update-policy.md](../../../../../docs/doc-update-policy.md)

说明：`roadmap.md` 的「当前版本 / 下一版本」尚未列入本方案对应的版本，按当前指令暂不做进一步操作。
