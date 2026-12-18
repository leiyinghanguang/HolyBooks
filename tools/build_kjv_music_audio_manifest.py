#!/usr/bin/env python3
"""Build and verify the pinned, per-chapter KJV soft-music audio catalog."""

import gzip
import json
from pathlib import Path
import sqlite3
import urllib.request


ROOT = Path(__file__).resolve().parents[1]
REPOSITORY = "leiyinghanguang/kjv-music-audio"


def github_json(path: str):
    request = urllib.request.Request(
        f"https://api.github.com/repos/{REPOSITORY}/{path}",
        headers={"Accept": "application/vnd.github+json", "User-Agent": "HolyBooks-build"},
    )
    with urllib.request.urlopen(request, timeout=60) as response:
        return json.load(response)


def main():
    import argparse

    parser = argparse.ArgumentParser()
    parser.add_argument("--commit", help="Use an already-created local commit before the first push")
    parser.add_argument("--audio-dir", type=Path, help="Validate local files instead of the remote tree")
    args = parser.parse_args()
    commit = args.commit or github_json("commits/main")["sha"]
    if args.audio_dir:
        available = {
            f"audio/{path.name}" for path in args.audio_dir.glob("*.mp3")
        }
    else:
        tree = github_json(f"git/trees/{commit}?recursive=1")
        available = {item["path"] for item in tree["tree"] if item["type"] == "blob"}
    database = sqlite3.connect(":memory:")
    database.deserialize(gzip.decompress((ROOT / "app/src/main/assets/library.db.bin").read_bytes()))
    rows = database.execute(
        "SELECT id, chapters FROM books WHERE collection_id=1 ORDER BY sort"
    ).fetchall()
    books = []
    count = 0
    for book_id, chapters in rows:
        expected = {f"audio/b{book_id:02d}c{chapter:03d}.mp3" for chapter in range(1, chapters + 1)}
        missing = expected - available
        if missing:
            raise RuntimeError(f"Book {book_id} is missing {len(missing)} chapters: {sorted(missing)[:3]}")
        count += len(expected)
        books.append({"bookId": book_id, "chapters": chapters})
    manifest = {
        "formatVersion": 1,
        "repository": REPOSITORY,
        "commit": commit,
        "baseUrl": f"https://raw.githubusercontent.com/{REPOSITORY}/{commit}/",
        "books": books,
    }
    output = ROOT / "app/src/main/assets/kjv_music_audio_manifest.json"
    output.write_text(json.dumps(manifest, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"Wrote {output} at {commit}: {count} chapters")


if __name__ == "__main__":
    main()
