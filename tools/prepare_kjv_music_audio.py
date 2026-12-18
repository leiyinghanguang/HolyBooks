#!/usr/bin/env python3
"""Verify and unpack the upstream KJV soft-music ZIPs into chapter MP3s.

The upstream project does not include a license or identify its recording/music
rightsholders.  This tool preserves that fact in SOURCE.json; redistribution
permission must be confirmed before public/commercial distribution.
"""

from __future__ import annotations

import concurrent.futures
import gzip
import io
import json
from pathlib import Path
import re
import sqlite3
import time
import urllib.request
import zipfile


ROOT = Path(__file__).resolve().parents[1]
UPSTREAM = "otseng/UniqueBible_MP3_KJV_soft_music"
UPSTREAM_COMMIT = "acf614e5fb"  # Resolved and recorded fully by the build run.


def github_json(path: str):
    request = urllib.request.Request(
        f"https://api.github.com/repos/{UPSTREAM}/{path}",
        headers={"Accept": "application/vnd.github+json", "User-Agent": "HolyBooks-build"},
    )
    with urllib.request.urlopen(request, timeout=60) as response:
        return json.load(response)


def expected_books():
    database = sqlite3.connect(":memory:")
    database.deserialize(gzip.decompress((ROOT / "app/src/main/assets/library.db.bin").read_bytes()))
    return database.execute(
        "SELECT id, chapters FROM books WHERE collection_id=1 ORDER BY sort"
    ).fetchall()


def download(book_id: int, cache: Path):
    target = cache / f"{book_id:02d}.zip"
    if target.exists():
        try:
            with zipfile.ZipFile(target) as archive:
                if archive.testzip() is None:
                    return book_id, target.read_bytes()
        except zipfile.BadZipFile:
            pass
    url = f"https://raw.githubusercontent.com/{UPSTREAM}/{UPSTREAM_COMMIT}/{book_id:02d}.zip"
    for attempt in range(5):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "HolyBooks-build"})
            with urllib.request.urlopen(request, timeout=180) as response:
                payload = response.read()
            temporary = target.with_suffix(".part")
            temporary.write_bytes(payload)
            with zipfile.ZipFile(temporary) as archive:
                if archive.testzip() is not None:
                    raise RuntimeError(f"CRC failure in book {book_id}")
            temporary.replace(target)
            return book_id, payload
        except Exception:
            if attempt == 4:
                raise
            time.sleep(2 * (attempt + 1))
    raise AssertionError("unreachable")


def main(output: Path) -> None:
    commit = github_json("commits/main")["sha"]
    books = expected_books()
    output.mkdir(parents=True, exist_ok=True)
    audio = output / "audio"
    audio.mkdir(exist_ok=True)
    cache = output / "_zips"
    cache.mkdir(exist_ok=True)
    data = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as executor:
        futures = [executor.submit(download, book_id, cache) for book_id, _ in books]
        for future in concurrent.futures.as_completed(futures):
            book_id, payload = future.result()
            data[book_id] = payload
            print(f"Downloaded {book_id:02d}.zip ({len(payload):,} bytes)", flush=True)

    produced = set()
    for book_id, chapter_count in books:
        with zipfile.ZipFile(io.BytesIO(data[book_id])) as archive:
            if archive.testzip() is not None:
                raise RuntimeError(f"CRC failure in book {book_id}")
            entries = {}
            for info in archive.infolist():
                match = re.fullmatch(rf"{book_id:02d}_.+?(\d{{3}})\.mp3", Path(info.filename).name)
                if not match:
                    raise RuntimeError(f"Unexpected path in {book_id:02d}.zip: {info.filename}")
                chapter = int(match.group(1))
                if chapter in entries:
                    raise RuntimeError(f"Duplicate chapter {book_id}:{chapter}")
                entries[chapter] = info
            expected = set(range(1, chapter_count + 1))
            if set(entries) != expected:
                raise RuntimeError(
                    f"Book {book_id} chapter mismatch: missing={sorted(expected-set(entries))}, "
                    f"extra={sorted(set(entries)-expected)}"
                )
            for chapter, info in entries.items():
                target = audio / f"b{book_id:02d}c{chapter:03d}.mp3"
                with archive.open(info) as source, target.open("wb") as destination:
                    destination.write(source.read())
                if target.stat().st_size < 1000:
                    raise RuntimeError(f"Suspiciously small file: {target}")
                produced.add((book_id, chapter))
    if len(produced) != 1189:
        raise RuntimeError(f"Expected 1189 chapters, got {len(produced)}")
    (output / "SOURCE.json").write_text(
        json.dumps(
            {
                "upstream": f"https://github.com/{UPSTREAM}",
                "commit": commit,
                "files": len(produced),
                "license": "Unspecified upstream; redistribution permission is not established.",
            },
            indent=2,
        ) + "\n",
        encoding="utf-8",
    )
    print(f"Verified and extracted {len(produced)} chapters at upstream {commit}")


if __name__ == "__main__":
    import argparse

    parser = argparse.ArgumentParser()
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    main(args.output)
