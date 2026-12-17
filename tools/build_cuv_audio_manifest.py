#!/usr/bin/env python3
"""Build the pinned, per-chapter CUV audio catalog used by Android."""

from __future__ import annotations

import gzip
import json
import os
from pathlib import Path
import sqlite3
import time
import urllib.request


ROOT = Path(__file__).resolve().parents[1]
REPOSITORY = "leiyinghanguang/bible-mp3-cn"
REVISION = "master"
SOURCES = {
    "rock": "汉语和合本-磐石版",
    "shepherd": "汉语和合本-好牧人",
    "music": "汉语和合本-音乐版",
}


def github_json(path: str):
    for attempt in range(4):
        try:
            headers = {
                "Accept": "application/vnd.github+json",
                "Accept-Encoding": "identity",
                "User-Agent": "HolyBooks-build",
            }
            token = os.environ.get("HOLYBOOKS_GITHUB_TOKEN")
            if token:
                headers["Authorization"] = f"Bearer {token}"
            request = urllib.request.Request(
                f"https://api.github.com/repos/{REPOSITORY}/{path}",
                headers=headers,
            )
            with urllib.request.urlopen(request, timeout=60) as response:
                return json.load(response)
        except Exception:
            if attempt == 3:
                raise
            time.sleep(attempt + 1)


def bible_books():
    database = sqlite3.connect(":memory:")
    database.deserialize(gzip.decompress((ROOT / "app/src/main/assets/library.db.bin").read_bytes()))
    return database.execute(
        "SELECT id, name_zh, chapters FROM books WHERE collection_id=1 ORDER BY sort"
    ).fetchall()


def main() -> None:
    commit = github_json(f"commits/{REVISION}")["sha"]
    tree = github_json(f"git/trees/{commit}?recursive=1")
    available = {
        item["path"]
        for item in tree["tree"]
        if item["type"] == "blob" and item["path"].endswith(".mp3")
    }
    books = []
    for book_id, name, chapter_count in bible_books():
        paths = {}
        for source_id, root in SOURCES.items():
            pattern = f"{root}/{name}/{name}第{{chapter}}章.mp3"
            expected = [pattern.replace("{chapter}", str(chapter)) for chapter in range(1, chapter_count + 1)]
            missing = [path for path in expected if path not in available]
            if missing:
                raise RuntimeError(f"{source_id} {name} is missing {len(missing)} chapters: {missing[:3]}")
            paths[source_id] = pattern
        books.append({"bookId": book_id, "name": name, "chapters": chapter_count, "paths": paths})

    manifest = {
        "formatVersion": 1,
        "repository": REPOSITORY,
        "commit": commit,
        "baseUrl": f"https://raw.githubusercontent.com/{REPOSITORY}/{commit}/",
        "sources": SOURCES,
        "books": books,
    }
    output = ROOT / "app/src/main/assets/cuv_audio_manifest.json"
    output.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {output} at {commit}: {len(books)} books, {sum(book['chapters'] for book in books)} chapters per source")


if __name__ == "__main__":
    main()
