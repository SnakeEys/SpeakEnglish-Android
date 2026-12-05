#!/usr/bin/env python3
"""词典 DB 生成脚本：TSV/CSV 词条 → dictionary.db + manifest + zip。

外部前置（不得绕过）：
- 词库来源与再分发授权必须已确认；未授权内容不得上传。
- 生成物不提交到 git（`resources/dictionary/` 已在 .gitignore）。

用法：
    python tools/dictionary/build_dictionary.py \
        --input words.tsv --version 1 --out resources/dictionary

输入：UTF-8 TSV，两列 `word<TAB>meaning`，首行可为 `word\tmeaning` 表头。
输出：
    resources/dictionary/dictionary.db               # SQLite（dictionary + meta 两表）
    resources/dictionary/dictionary_manifest.json    # {version, sha256, size}
    resources/dictionary/dictionary.zip              # 仅含 dictionary.db

上传约定：`dictionary.zip` 与 `dictionary_manifest.json` 上传到
`https://voa-subscribe-1529659436.cos.ap-nanjing.myqcloud.com/voase/dictionary/`，
清单先传、zip 后传，最后核对 SHA-256。
"""

import argparse
import hashlib
import json
import os
import sqlite3
import zipfile


def build_db(input_path: str, version: int, db_path: str) -> int:
    if os.path.exists(db_path):
        os.remove(db_path)
    connection = sqlite3.connect(db_path)
    try:
        connection.executescript(
            """
            CREATE TABLE dictionary(word TEXT PRIMARY KEY NOT NULL, meaning TEXT NOT NULL);
            CREATE TABLE meta(key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL);
            """
        )
        rows = 0
        with open(input_path, encoding="utf-8") as source:
            for line_no, line in enumerate(source):
                line = line.rstrip("\n")
                if not line.strip():
                    continue
                parts = line.split("\t")
                if len(parts) < 2:
                    raise SystemExit(f"第 {line_no + 1} 行缺少释义")
                word, meaning = parts[0].strip().lower(), parts[1].strip()
                if line_no == 0 and word == "word":
                    continue
                if not word or not meaning:
                    continue
                connection.execute(
                    "INSERT OR REPLACE INTO dictionary(word, meaning) VALUES(?, ?)",
                    (word, meaning),
                )
                rows += 1
        connection.execute("INSERT INTO meta(key, value) VALUES('schema', '1')")
        connection.execute(
            "INSERT INTO meta(key, value) VALUES('dictionary_version', ?)",
            (str(version),),
        )
        connection.commit()
        return rows
    finally:
        connection.close()


def build_manifest(db_path: str, version: int, manifest_path: str) -> None:
    digest = hashlib.sha256()
    with open(db_path, "rb") as source:
        for chunk in iter(lambda: source.read(64 * 1024), b""):
            digest.update(chunk)
    manifest = {
        "version": version,
        "sha256": digest.hexdigest(),
        "size": os.path.getsize(db_path),
    }
    with open(manifest_path, "w", encoding="utf-8") as sink:
        json.dump(manifest, sink, ensure_ascii=False, indent=2)


def build_zip(db_path: str, zip_path: str) -> None:
    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        # 包内只允许 dictionary.db（安装器拒绝其它路径）。
        archive.write(db_path, arcname="dictionary.db")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--input", required=True, help="词条 TSV（word<TAB>meaning）")
    parser.add_argument("--version", required=True, type=int)
    parser.add_argument("--out", default="resources/dictionary")
    args = parser.parse_args()

    os.makedirs(args.out, exist_ok=True)
    db_path = os.path.join(args.out, "dictionary.db")
    manifest_path = os.path.join(args.out, "dictionary_manifest.json")
    zip_path = os.path.join(args.out, "dictionary.zip")

    rows = build_db(args.input, args.version, db_path)
    build_manifest(db_path, args.version, manifest_path)
    build_zip(db_path, zip_path)
    print(f"built {rows} entries, version={args.version}")
    print(db_path)
    print(manifest_path)
    print(zip_path)


if __name__ == "__main__":
    main()