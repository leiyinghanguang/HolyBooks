#!/usr/bin/env python3
"""Verify the MP3Quran chapter streams and the corresponding Hafs ayah indices."""
import argparse
import gzip
import json
import sqlite3
import time
from concurrent.futures import ThreadPoolExecutor
from contextlib import closing
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"
RECITATION = "saad-ghamdi/r1"
API = "https://api.mp3quran.net/v4/recitations/" + RECITATION
BASE = "https://server7.mp3quran.net/s_gmd/"


def fetch(url, audio=False):
    for attempt in range(4):
        try:
            headers = {"User-Agent": "HolyBooks-verify/1.0"}
            if audio:
                headers["Range"] = "bytes=0-2047"
            with urlopen(Request(url, headers=headers), timeout=30) as response:
                if audio:
                    if response.status != 206 or response.headers.get_content_type() != "audio/mpeg":
                        raise ValueError(f"Stream lacks MPEG range support: {url}")
                    if len(response.read(2048)) != 2048:
                        raise ValueError(f"Short response: {url}")
                    return
                return json.load(response)["data"]
        except (HTTPError, OSError) as error:
            if attempt == 3:
                raise
            time.sleep(int(getattr(error, "headers", {}).get("Retry-After", 2 ** attempt)))


def counts():
    with closing(sqlite3.connect(":memory:")) as db:
        db.deserialize(gzip.decompress((ASSETS / "library.db.bin").read_bytes()))
        rows = db.execute("""
            SELECT book_id-1000, MAX(verse), COUNT(*), COUNT(DISTINCT version_id)
            FROM verses WHERE book_id BETWEEN 1001 AND 1114 AND chapter=1 GROUP BY book_id
            ORDER BY book_id
        """).fetchall()
        if len(rows) != 114 or sum(n for _, n, _, _ in rows) != 6236:
            raise ValueError("Unexpected Quran chapter or ayah count")
        if any(versions != 3 or total != n * 3 for _, n, total, versions in rows):
            raise ValueError("Quran edition numbering mismatch")
        return {s: n for s, n, _, _ in rows}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=ASSETS / "quran_audio_manifest.json")
    args = parser.parse_args()
    expected = counts()
    info = fetch(API)
    if info["audio"]["base"] != BASE or info["audio"]["files"]["original"] != "{surah:03d}.mp3":
        raise ValueError("Recheck audio URLs before changing the recording")
    durations = {r["surah"]: r["duration_ms"] for r in fetch(API + "/surahs?all=true")}

    def check(surah):
        chapter = fetch(f"{API}/surahs/{surah}/ayah-timings")
        # Ayah zero is an unnumbered basmala, not the first verse.
        rows = []
        for verse, start, end in chapter["ayahs"]:
            if verse == 0:
                continue
            # A repeated ayah stays highlighted. Seek to the first reading.
            if rows and rows[-1][0] == verse:
                continue
            rows.append((verse, start, end))
        if not chapter["complete"] or chapter["surah"] != surah or (
            [v for v, _, _ in rows] != list(range(1, expected[surah] + 1))
        ):
            raise ValueError(f"Missing or unexpected ayah in surah {surah}")
        starts = [start for _, start, _ in rows]
        if (starts != sorted(set(starts)) or any(type(t) is not int or t < 0 for t in starts)
                or any(start >= end for _, start, end in rows) or starts[-1] >= durations[surah]):
            raise ValueError(f"Invalid timing in surah {surah}")
        fetch(f"{BASE}{surah:03d}.mp3", audio=True)
        return starts

    with ThreadPoolExecutor(max_workers=4) as pool:
        timings = list(pool.map(check, expected))
    manifest = {"recitation": RECITATION, "baseUrl": BASE, "verseStartMs": timings}
    args.output.write_text(json.dumps(manifest, separators=(",", ":")) + "\n",
                           encoding="utf-8", newline="\n")
    print(f"Verified {len(timings)} MP3s and {sum(map(len, timings))} ayah starts.")


if __name__ == "__main__":
    main()
