#!/usr/bin/env python3
"""Match timestamped SenseVoice tokens to the exact verses shipped with HolyBooks."""
import argparse
import gzip
import hashlib
import json
import re
import sqlite3
from collections import defaultdict
from contextlib import closing
from functools import cache
from pathlib import Path

from pypinyin import lazy_pinyin
from rapidfuzz.distance import Levenshtein

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"
VERSIONS = {"rock": "cuv", "shepherd": "cuv", "music": "cuv", "kjv_music": "kjv"}


def scripture():
    chapters = defaultdict(dict)
    with closing(sqlite3.connect(":memory:")) as db:
        db.deserialize(gzip.decompress((ASSETS / "library.db.bin").read_bytes()))
        for code, book, chapter, verse, text in db.execute("""
            SELECT t.code, book_id, chapter, verse, v.text FROM verses v
            JOIN versions t ON v.version_id = t.id WHERE t.code IN ('cuv', 'kjv')
            ORDER BY t.code, book_id, chapter, verse
        """):
            chapters[code, book, chapter][verse] = text
    return chapters


@cache
def syllable(char):
    # Homophones are common in names. Use the same reading for each character
    # on both sides so an ASR substitution won't displace the rest of the verse.
    return lazy_pinyin(char)[0]


def units(text, english):
    if english:
        return re.findall("[a-z]", text.lower())
    return [syllable(c) for c in re.findall(r"[\u3400-\u9fff]", text)]


def skip_title(tokens, source, book, chapter):
    """Match a spoken chapter number before aligning verse 1."""
    prefix = ""
    ends = []
    for ms, token in tokens[:40]:
        prefix += token.lower().replace("▁", " ")
        ends.append(len(prefix))
    if source == "kjv_music":
        number = (
            r"one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|"
            r"thirteen|fourteen|fifteen|sixteen|seventeen|eighteen|nineteen|"
            r"twenty|thirty|forty|fifty|sixty|seventy|eighty|ninety|hundred|\d+"
        )
        title = re.search(rf"\b(?:chapter|ps+alm)(?: *(?:{number}))+", prefix)
    else:
        title = re.search(r"^.{0,10}第[零〇一二三四五六七八九十百两\d]+[章张篇偏]", prefix)
    if title:
        return tokens[sum(i <= title.end() for i in ends):]
    if source == "music" and chapter == 1 and book != 19:
        # The musical CUV announces a book before an instrumental introduction.
        for i in range(1, min(10, len(tokens))):
            if tokens[i][0] - tokens[i - 1][0] >= 2500:
                return tokens[i:]
    return tokens


def align(source, book, chapter, verses, audio):
    english = source == "kjv_music"
    ref, spans, heard, times = [], {}, [], []
    for verse, text in verses.items():
        if book == 19 and verse == 1 and source in ("rock", "shepherd"):
            # These narrators typically skip the psalm superscription.
            text = re.sub(r"^[^ ]+(?:。|说：) ", "", text)
        if book == 22:
            text = re.sub(r"〔[^〕]+〕", "", text)
        start = len(ref)
        ref.extend(units(text, english))
        spans[verse] = start, len(ref)
    for ms, token in skip_title(audio["tokens"], source, book, chapter):
        symbols = units(token, english)
        heard.extend(symbols)
        times.extend([ms] * len(symbols))

    # Align the whole chapter, never a list of isolated fuzzy searches. That
    # keeps repeated phrases in order and permits insertions like chapter titles.
    matched = {}
    mapped = {}
    # Align backwards to prefer the reading over matching letters in a spoken title.
    for tag, ri, rend, rj, rstop in Levenshtein.opcodes(ref[::-1], heard[::-1]):
        i, end, j = len(ref) - rend, len(ref) - ri, len(heard) - rstop
        if tag in ("equal", "replace"):
            for pos in range(i, end):
                mapped[pos] = j + pos - i
                if tag == "equal":
                    matched[pos] = mapped[pos]

    starts = [None] * max(verses)
    review = []
    previous = -1
    for verse, (a, b) in spans.items():
        n = b - a
        hits = [i for i in range(a, b) if i in matched]
        score = len(hits) / max(1, n)
        first = next((i for i in range(a, b) if i in mapped), b)
        # Skip isolated accidental matches before long absent passages.
        for left, right in zip(hits, hits[1:]):
            if right - a > (28 if english else 15) or left - first >= (7 if english else 3):
                break
            if times[mapped[right]] - times[mapped[left]] > 2000 and right - left > 1:
                first = right
        if not hits or score < 0.38:
            review.append((verse, "weak", round(score, 2)))
            continue
        ms = max(0, times[mapped[first]] - (90 if english else 80))
        if ms <= previous or ms >= audio["duration"]:
            review.append((verse, "invalid", ms))
            continue
        if first - a > (5 if english else 1) or hits[0] - a > (10 if english else 4):
            review.append((verse, "prefix", first - a))
        if score < 0.58:
            review.append((verse, "match", round(score, 2)))
        if previous >= 0 and ms - previous < 800:
            review.append((verse, "short", ms - previous))
        starts[verse - 1] = ms
        previous = ms
    return starts, review


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cache", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--source", choices=VERSIONS, action="append")
    parser.add_argument("--partial", action="store_true", help="Inspect a subset offline")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    chapters = scripture()
    for src in args.source or VERSIONS:
        results, issues = {}, {}
        total = 0
        for (code, book, chapter), verses in chapters.items():
            if VERSIONS[src] != code:
                continue
            stem = f"{book:02d}_{chapter:03d}"
            path = args.cache / "result" / src / (stem + ".json")
            if not path.exists() and args.partial:
                continue
            data = json.loads(path.read_bytes())
            if not args.partial:
                mp3 = args.cache / "mp3" / src / (stem + ".mp3")
                if hashlib.sha256(mp3.read_bytes()).hexdigest() != data["hash"]:
                    raise ValueError(f"Stale transcript for {mp3}")
            key = f"{book}:{chapter}"
            starts, review = align(src, book, chapter, verses, data)
            total += len(verses)
            if any(t is not None for t in starts):
                results[key] = starts
            if review:
                issues[key] = review
        count = sum(t is not None for row in results.values() for t in row)
        print(src, len(results), count, "/", total, "review", sum(map(len, issues.values())), flush=True)
        (args.cache / f"review-{src}.json").write_text(json.dumps(issues, indent=2), encoding="utf-8")
        (args.output / f"{src}.json").write_text(
            json.dumps(results, separators=(",", ":")) + "\n", encoding="utf-8", newline="\n"
        )


if __name__ == "__main__":
    main()

