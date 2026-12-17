#!/usr/bin/env python3
"""Bundle the pinned UpVerse KJV chapter URLs and verse timing table."""

from __future__ import annotations

import base64
import gzip
import json
import os
from pathlib import Path
import sqlite3
import time
import urllib.request


ROOT = Path(__file__).resolve().parents[1]
REPOSITORY = "leiyinghanguang/upverse-audio"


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
                f"https://api.github.com/repos/{REPOSITORY}/{path}", headers=headers
            )
            with urllib.request.urlopen(request, timeout=60) as response:
                return json.load(response)
        except Exception:
            if attempt == 3:
                raise
            time.sleep(attempt + 1)


def content(path: str, commit: str):
    item = github_json(f"contents/{path}?ref={commit}")
    return base64.b64decode(item["content"]).decode("utf-8")


def main() -> None:
    commit = github_json("commits/main")["sha"]
    folder = json.loads(content("current.json", commit))["folder"]
    timings = json.loads(content(f"{folder}/books_audio.json", commit))
    tree = github_json(f"git/trees/{commit}?recursive=1")
    available = {item["path"] for item in tree["tree"] if item["type"] == "blob"}

    database = sqlite3.connect(":memory:")
    database.deserialize(gzip.decompress((ROOT / "app/src/main/assets/library.db.bin").read_bytes()))
    books = database.execute(
        "SELECT id, chapters FROM books WHERE collection_id=1 ORDER BY sort"
    ).fetchall()
    chapters = []
    for book_id, chapter_count in books:
        for chapter in range(1, chapter_count + 1):
            path = f"{folder}/b{book_id - 1}_c{chapter}.m4a"
            if path not in available:
                raise RuntimeError(f"Missing {path}")
            starts = timings[f"{book_id - 1}_{chapter}"]
            expected_verses = database.execute(
                "SELECT COUNT(*) FROM verses WHERE version_id=1 AND book_id=? AND chapter=?",
                (book_id, chapter),
            ).fetchone()[0]
            if len(starts) != expected_verses:
                raise RuntimeError(f"Timing count mismatch for {path}: {len(starts)} != {expected_verses}")
            chapters.append(
                {
                    "bookId": book_id,
                    "chapter": chapter,
                    "path": path,
                    "verseStartMs": [round(float(value) * 1000) for value in starts],
                }
            )

    manifest = {
        "formatVersion": 1,
        "repository": REPOSITORY,
        "commit": commit,
        "folder": folder,
        "baseUrl": f"https://raw.githubusercontent.com/{REPOSITORY}/{commit}/",
        "chapters": chapters,
    }
    output = ROOT / "app/src/main/assets/kjv_audio_manifest.json"
    output.write_text(json.dumps(manifest, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"Wrote {output} at {commit}: {len(chapters)} chapters from {folder}")


if __name__ == "__main__":
    main()
