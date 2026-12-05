# 词典资源约定

本目录存放**词典生成物**，不入库、不随 APK 发布。

- 生成脚本：`tools/dictionary/build_dictionary.py`
- 输入：已获授权的词库 TSV（`word<TAB>meaning`）
- 输出：`dictionary.db`、`dictionary_manifest.json`、`dictionary.zip`
- 上传：`https://voa-subscribe-1529659436.cos.ap-nanjing.myqcloud.com/voase/dictionary/`
  - 先传 `dictionary_manifest.json`，再传 `dictionary.zip`，最后核对 SHA-256
- 数据库结构：`dictionary(word TEXT PRIMARY KEY, meaning TEXT NOT NULL)`、
  `meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)`（`schema`、`dictionary_version`）

真实词库的授权与首版 DB 是 `2.11.0` 的准出前置；未满足前只交付通道与 fixture，
不得宣称词典可用。

debug 变体使用 `app/src/debug/assets/dictionary/dictionary.db` 小 fixture，
release 变体不打包任何 `assets/dictionary/`。