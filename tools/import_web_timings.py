#!/usr/bin/env python3
"""Convert BibleText's David Williams WEB timings to HolyBooks verse starts.

Source: BibleText, Copyright 2026 cubancorona (Apache License 2.0).
Modified by HolyBooks to match its verse numbering and verified recording gaps.
Run with Python 3.11+ and an output path. --source accepts a cached upstream file.
"""
import argparse
import gzip
import hashlib
import json
import sqlite3
import urllib.request
from collections import defaultdict
from contextlib import closing
from pathlib import Path

REVISION = "a440e13b332d3202066a257442caf836b1473783"
URL = f"https://raw.githubusercontent.com/cubancorona/bibletext/{REVISION}/assets/timings/web.json"
SHA256 = "d254e995106e897648eb6cd6a4db380415b1b04e9010c160a86ba1d5ee4d944d"
# Canonical {file: [size, "sha256:..."]} for all 1189 MP3s in the aligned release.
AUDIO_SHA256 = "6dca30611e3c5f1172dc8b823f3b79e25af3da611cb9cf578348a7516ea1a54e"

# Checked against the actual MP3s. A null leaves the verse number in place
# without highlighting words that are missing or recorded in another chapter.
CORRECTIONS = {
    "2:18": {27: None},  # Ends during v26
    "26:22": {22: None},  # Jumps from v21 to v23
    "41:9": {1: None, 2: 1900},  # Starts with "After six days"
    "43:8": {1: None},  # Starts with v2
    "44:3": {9: None},
    "45:14": {23: 160500, 24: None, 25: None, 26: None},  # Doxology in ch. 16
    "47:1": {20: 168700, 21: None, 22: None, 23: None, 24: None},
    "47:2": {1: 23300},  # Previous chapter's vv21-24 are read first
}


def verify_recording():
    assets = {}
    for part in ("ot", "nt"):
        tag = f"web-williams-{part}-v1"
        url = f"https://api.github.com/repos/leiyinghanguang/bibletext-audio/releases/tags/{tag}"
        with urllib.request.urlopen(url, timeout=90) as response:
            for item in json.load(response)["assets"]:
                assets[item["name"]] = [item["size"], item["digest"]]
    canonical = json.dumps(assets, sort_keys=True, separators=(",", ":")).encode()
    if hashlib.sha256(canonical).hexdigest() != AUDIO_SHA256:
        raise ValueError("WEB audio release differs from the aligned recording")


def convert(raw, library):
    if hashlib.sha256(raw).hexdigest() != SHA256:
        raise ValueError("Unexpected BibleText WEB timing file")
    source = json.loads(raw)
    verses = defaultdict(dict)
    with closing(sqlite3.connect(":memory:")) as db:
        db.deserialize(gzip.decompress(library.read_bytes()))
        for book_id, book, chapter, verse, body in db.execute("""
            SELECT b.id, b.name, v.chapter, v.verse, v.text
            FROM verses v JOIN books b ON b.id=v.book_id
            JOIN versions t ON t.id=v.version_id WHERE t.code='web'
            ORDER BY b.id, v.chapter, v.verse
        """):
            verses[book_id, book, chapter][verse] = bool(body.strip())

    result = {}
    for (book_id, book, chapter), text in verses.items():
        key = f"{book_id}:{chapter}"
        rows = source[book][str(chapter)]
        starts = {v: round(s * 1000) for v, s, _ in rows if v}
        if rows[0][0] == 0:
            if book != "Psalms":
                raise ValueError(f"Unexpected heading in {key}")
            # HolyBooks joins the psalm's superscription and verse 1.
            starts[1] = round(rows[0][1] * 1000)
        if list(starts) != [v for v, nonempty in text.items() if nonempty]:
            raise ValueError(f"WEB verse mismatch in {key}")
        starts.update(CORRECTIONS.get(key, {}))
        times = [starts.get(v) for v in range(1, max(text) + 1)]
        present = [s for s in times if s is not None]
        if not present or present[0] < 0 or sorted(set(present)) != present:
            raise ValueError(f"Invalid timestamps in {key}")
        result[key] = times
    if len(result) != 1189 or sum(t is not None for a in result.values() for t in a) != 31086:
        raise ValueError("Incomplete WEB timing data")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    parser.add_argument("--source", type=Path)
    parser.add_argument("--library", type=Path,
                         default=Path(__file__).resolve().parents[1] / "app/src/main/assets/library.db.bin")
    parser.add_argument("--verify-recording", action="store_true",
                        help="Check all GitHub release asset digests against the aligned MP3s")
    args = parser.parse_args()
    if args.verify_recording:
        verify_recording()
    if args.source:
        raw = args.source.read_bytes()
    else:
        with urllib.request.urlopen(URL, timeout=90) as response:
            raw = response.read()
    result = convert(raw, args.library)
    args.output.write_text(json.dumps(result, separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
