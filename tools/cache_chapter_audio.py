#!/usr/bin/env python3
"""Cache pinned chapter recordings for local alignment, outside the checkout.

python tools/cache_chapter_audio.py --cache ../audio-cache --source rock --book 1 --chapter 1
python tools/cache_chapter_audio.py --cache ../audio-cache --verify-only
"""

import argparse
from concurrent.futures import ThreadPoolExecutor, as_completed
from hashlib import sha1
from http.client import HTTPException
import json
from pathlib import Path
import re
import sys
from tempfile import NamedTemporaryFile
import time
from urllib.parse import quote
from urllib.request import Request, urlopen


ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
SOURCES = ("rock", "shepherd", "music", "kjv_music")


def matches(data, size, digest):
    return len(data) == size and sha1(f"blob {size}\0".encode() + data).hexdigest() == digest


def fetch(url, size=None, digest=None):
    for attempt in range(3):
        try:
            request = Request(url, headers={"User-Agent": "HolyBooks-alignment"})
            with urlopen(request, timeout=60) as response:
                data = response.read() if size is None else response.read(size + 1)
            if size is not None and not matches(data, size, digest):
                raise ValueError("download does not match pinned Git blob")
            return data
        except (OSError, HTTPException, ValueError):
            if attempt == 2:
                raise
            time.sleep(2 ** attempt)


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    with NamedTemporaryFile(dir=path.parent, delete=False) as temp:
        temp.write(data)
    try:
        Path(temp.name).replace(path)
    finally:
        Path(temp.name).unlink(missing_ok=True)


def catalog(cache, edition, sources):
    manifest = json.loads((ASSETS / f"{edition}_audio_manifest.json").read_bytes())
    repo, commit = manifest["repository"], manifest["commit"]
    base = f"https://raw.githubusercontent.com/{repo}/{commit}/"
    if not re.fullmatch(r"[0-9a-f]{40}", commit) or manifest["baseUrl"] != base:
        raise ValueError(f"{edition} manifest is not pinned to a Git commit")
    tree_file = cache / f"{edition}-{commit}.json"
    url = f"https://api.github.com/repos/{repo}/git/trees/{commit}?recursive=1"
    raw = tree_file.read_bytes() if tree_file.exists() else fetch(url)
    tree = json.loads(raw)
    if tree["sha"] != commit or tree["truncated"]:
        raise ValueError(f"Wrong or truncated Git tree for {repo} at {commit}")
    blobs = {node["path"]: node for node in tree["tree"] if node["type"] == "blob"}
    result = {}
    for source in sources:
        for book in manifest["books"]:
            b = book["bookId"]
            for c in range(1, book["chapters"] + 1):
                path = (f"audio/b{b:02d}c{c:03d}.mp3" if source == "kjv_music"
                        else book["paths"][source].format(chapter=c))
                node = blobs[path]
                if node["size"] <= 0 or not re.fullmatch(r"[0-9a-f]{40}", node["sha"]):
                    raise ValueError(f"Invalid Git blob for {path}")
                result[source, b, c] = (base + quote(path), node["size"], node["sha"])
    if len(result) != len(sources) * 1189:
        raise ValueError(f"Incomplete {edition} chapter catalog")
    if not tree_file.exists():
        save(tree_file, raw)
    return result


def ensure(path, url, size, digest, verify_only):
    if path.is_file() and path.stat().st_size == size and matches(path.read_bytes(), size, digest):
        return False
    if verify_only:
        raise ValueError("missing or corrupt cached MP3")
    save(path, fetch(url, size, digest))
    return True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache", required=True, type=Path)
    parser.add_argument("--source", choices=SOURCES, action="append", help="Repeat to select several")
    parser.add_argument("--book", type=int, help="Canonical book number (1-66)")
    parser.add_argument("--chapter", type=int, help="Chapter in the selected book")
    parser.add_argument("--workers", type=int, default=6)
    parser.add_argument("--verify-only", action="store_true",
                        help="Check local MP3s only. Fetch Git metadata if not cached.")
    args = parser.parse_args()
    cache = args.cache.expanduser().resolve()
    if cache.is_relative_to(ROOT):
        parser.error("Choose a cache directory outside the repository")
    if args.chapter is not None and args.book is None:
        parser.error("--chapter requires --book")
    if args.workers < 1:
        parser.error("--workers must be positive")

    jobs = {}
    for edition, options in (("cuv", SOURCES[:3]), ("kjv_music", SOURCES[3:])):
        selected = [s for s in options if not args.source or s in args.source]
        if not selected:
            continue
        for (source, book, chapter), info in catalog(cache, edition, selected).items():
            if args.book not in (None, book) or args.chapter not in (None, chapter):
                continue
            jobs[cache / "mp3" / source / f"{book:02d}_{chapter:03d}.mp3"] = info
    if not jobs:
        parser.error("No such book or chapter")

    failed = downloaded = 0
    with ThreadPoolExecutor(args.workers) as pool:
        tasks = {pool.submit(ensure, path, *info, args.verify_only): path for path, info in jobs.items()}
        for done, future in enumerate(as_completed(tasks), 1):
            try:
                downloaded += future.result()
            except Exception as exc:
                failed += 1
                print(f"{tasks[future]}: {exc}", file=sys.stderr)
            if done % 100 == 0 or done == len(tasks):
                print(f"{done}/{len(tasks)} checked, {downloaded} downloaded, {failed} failed", flush=True)
    return int(failed > 0)


if __name__ == "__main__":
    sys.exit(main())
