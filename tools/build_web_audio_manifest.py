#!/usr/bin/env python3
"""Validate and bundle the David Williams WEB chapter-audio release catalog."""

from __future__ import annotations

import gzip
import json
import os
from pathlib import Path
import sqlite3
import time
import urllib.request


ROOT = Path(__file__).resolve().parents[1]
REPOSITORY = "leiyinghanguang/bibletext-audio"
RELEASES = {"ot": "web-williams-ot-v1", "nt": "web-williams-nt-v1"}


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


def bible_books():
    database = sqlite3.connect(":memory:")
    database.deserialize(gzip.decompress((ROOT / "app/src/main/assets/library.db.bin").read_bytes()))
    return database.execute(
        "SELECT id, chapters FROM books WHERE collection_id=1 ORDER BY sort"
    ).fetchall()


def release_assets(tag: str):
    release = github_json(f"releases/tags/{tag}")
    assets = []
    page = 1
    while True:
        batch = github_json(f"releases/{release['id']}/assets?per_page=100&page={page}")
        assets.extend(batch)
        if len(batch) < 100:
            return assets
        page += 1


def asset_name(book_id: int, chapter: int) -> str:
    return f"WEB_{book_id:02}_{chapter:03}.mp3"


def main() -> None:
    books = bible_books()
    expected = {
        asset_name(book_id, chapter)
        for book_id, chapter_count in books
        for chapter in range(1, chapter_count + 1)
    }
    actual = {}
    release_info = {}
    for key, tag in RELEASES.items():
        assets = release_assets(tag)
        unfinished = [asset["name"] for asset in assets if asset["state"] != "uploaded"]
        if unfinished:
            raise RuntimeError(f"{tag} has unfinished assets: {unfinished[:5]}")
        for asset in assets:
            if asset["name"] in actual:
                raise RuntimeError(f"Duplicate asset: {asset['name']}")
            actual[asset["name"]] = asset
        release_info[key] = {
            "tag": tag,
            "baseUrl": f"https://github.com/{REPOSITORY}/releases/download/{tag}/",
        }

    missing = sorted(expected - actual.keys())
    extra = sorted(actual.keys() - expected)
    if missing or extra:
        raise RuntimeError(f"WEB catalog mismatch: missing={missing[:5]}, extra={extra[:5]}")
    empty = [name for name in sorted(expected) if actual[name]["size"] <= 0]
    if empty:
        raise RuntimeError(f"Empty WEB assets: {empty[:5]}")

    manifest = {
        "formatVersion": 1,
        "repository": REPOSITORY,
        "narrator": "David Williams",
        "license": "Public domain",
        "releases": release_info,
        "books": [
            {
                "bookId": book_id,
                "chapters": chapter_count,
                "release": "ot" if book_id <= 39 else "nt",
            }
            for book_id, chapter_count in books
        ],
    }
    output = ROOT / "app/src/main/assets/web_audio_manifest.json"
    output.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {output}: {len(expected)} uploaded chapters, all names and sizes verified")


if __name__ == "__main__":
    main()
