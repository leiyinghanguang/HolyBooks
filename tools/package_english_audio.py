"""Package verified, chapter-sized MP3s without recompression or changes to verse numbering.

python tools/package_english_audio.py PATH_TO_TTS_DIRECTORY EMPTY_RELEASE_DIRECTORY
The TTS directory contains mp3/{asv,ylt} and manifests/{asv,ylt}.json. The published
ZIPs are valid offline downloads. Android retrieves just one stored member using HTTP Range.
"""
import argparse
import hashlib
import json
import lzma
import sqlite3
import zipfile
from contextlib import closing
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"
TAG = "asv-aiden-ylt-ryan-v1"
LIMIT = 32 * 1024 * 1024
CHAPTER_LIMIT = 12 * 1024 * 1024


def packed(value):
    return json.dumps(value, ensure_ascii=False, separators=(",", ":")).encode()


def digest(data):
    return hashlib.sha256(data).hexdigest()


def require(ok, label):
    if not ok:
        raise ValueError(label)


def build(db, source, out, code, speaker, expected):
    manifest = json.loads((source / "manifests" / f"{code}.json").read_bytes())
    rows = db.execute(
        "SELECT v.book_id, v.chapter, v.verse, v.text FROM verses v JOIN editions e "
        "ON v.version_id=e.primary_version_id WHERE e.code=? ORDER BY 1,2,3", (code,)
    ).fetchall()
    require(len(rows) == 31102 and digest(packed(rows)) == manifest["sourceSha256"], "Text mismatch")
    require(manifest["edition"] == code and manifest["speaker"] == speaker, "Edition mismatch")
    verses = {}
    for b, c, v, text in rows:
        chapter = verses.setdefault((b, c), [])
        require(v == len(chapter) + 1, (b, c, v))
        chapter.append(bool(text.strip()))
    require(len(verses) == len(manifest["chapters"]) == 1189, "Chapter count")
    timings = {}
    index = []
    prefix = f"{code}-{speaker.lower()}"
    archive = None
    try:
        for (b, c), row in zip(verses, manifest["chapters"]):
            name = f"{prefix}-{b:02}-{c:03}.mp3"
            require((row["book"], row["chapter"], row["file"]) == (b, c, name), name)
            starts = row["verseStartMs"]
            actual = [t for t in starts if t is not None]
            require([t is not None for t in starts] == verses[b, c], name)
            require(actual[0] == 0 and all(type(t) is int for t in actual)
                    and all(x < y for x, y in zip(actual, actual[1:]))
                    and actual[-1] < row["durationMs"], name)
            timings[f"{b}:{c}"] = starts
            data = (source / "mp3" / code / name).read_bytes()
            require(1000 < len(data) <= CHAPTER_LIMIT and digest(data) == row["sha256"], name)
            if c == 1 or archive.fp.tell() + len(data) > LIMIT:
                if archive:
                    archive.close()
                volume = c
                archive = zipfile.ZipFile(out / f"{prefix}-{b:02}-{volume:03}.zip", "x")
            entry = zipfile.ZipInfo(name)
            archive.writestr(entry, data, compress_type=zipfile.ZIP_STORED)
            offset = archive.fp.tell() - len(data)
            require(entry.compress_size == entry.file_size == len(data), name)
            index.append(dict(book=b, chapter=c, volume=volume, offset=offset, size=len(data),
                              sha256=row["sha256"]))
    finally:
        if archive:
            archive.close()
    require(sum(t is not None for ts in timings.values() for t in ts) == expected, "Verse count")
    require(timings == json.loads((source / "manifests/verse_timings" / f"{code}.json").read_bytes()),
            "Timing discrepancies")
    info = dict(formatVersion=1, tag=TAG, edition=code, speaker=speaker,
                sourceSha256=manifest["sourceSha256"], chapters=index)
    for rel, name, obj in [(f"{code}_audio_manifest.json", f"{code}-index.json", info),
                           (f"verse_timings/{code}.json", f"{code}-verse-timings.json", timings)]:
        (ASSETS / rel).write_bytes(packed(obj) + b"\n")
        (out / name).write_bytes((ASSETS / rel).read_bytes())
    print(code, len(index), expected, "verified", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    require(not any(args.out.iterdir()), "Use an empty output directory")
    with closing(sqlite3.connect(":memory:")) as db:
        db.deserialize(lzma.decompress((ASSETS / "library.db.xz").read_bytes()))
        for args2 in (("asv", "Aiden", 31086), ("ylt", "Ryan", 31102)):
            build(db, args.source, args.out, *args2)


if __name__ == "__main__":
    main()
