#!/usr/bin/env python3
"""
Validate a filled Quran translation workbook.

Usage:
    python tools/validate_quran_translation.py docs/quran_translation_workbook.txt

It checks:
  - exactly 6236 verse lines
  - every line has 4 tab-separated columns
  - surah/ayah sequence matches 1:1 .. 114:6
  - the Chinese column is not empty
  - Arabic column is unchanged (compared with the library database)

Exit code 0 means the file can be imported.
"""
import gzip
import os
import sqlite3
import sys

sys.stdout.reconfigure(encoding="utf-8")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSET = os.path.join(ROOT, "app", "src", "main", "assets", "library.db.bin")


def load_arabic():
    tmp = os.path.join(ROOT, "docs", "_validate_tmp.db")
    with gzip.open(ASSET, "rb") as src, open(tmp, "wb") as out:
        out.write(src.read())
    db = sqlite3.connect(tmp)
    rows = db.execute(
        "SELECT b.sort, v.verse, v.text FROM verses v JOIN books b ON b.id = v.book_id "
        "WHERE v.version_id = 6 ORDER BY b.sort, v.verse"
    ).fetchall()
    db.close()
    os.remove(tmp)
    return rows


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__)
        return 2
    path = sys.argv[1]
    expected = load_arabic()
    problems = []
    seen = 0

    with open(path, encoding="utf-8") as fh:
        data = [line.rstrip("\n") for line in fh if line.strip() and not line.startswith("#")]

    if len(data) != len(expected):
        problems.append(f"line count {len(data)} != {len(expected)}")

    for i, (line, (surah, ayah, arabic)) in enumerate(zip(data, expected), start=1):
        parts = line.split("\t")
        if len(parts) != 4:
            problems.append(f"line {i}: {len(parts)} columns")
            continue
        s, a, ar, zh = parts
        if (s, a) != (str(surah), str(ayah)):
            problems.append(f"line {i}: reference {s}:{a} != {surah}:{ayah}")
        if ar.strip() != arabic:
            problems.append(f"line {i}: arabic text differs from source")
        if not zh.strip():
            problems.append(f"line {i}: chinese column is empty")
        seen += 1

    if problems:
        print(f"FAILED: {len(problems)} problem(s)")
        for p in problems[:30]:
            print(" -", p)
        if len(problems) > 30:
            print(f" ... and {len(problems) - 30} more")
        return 1

    print(f"OK: {seen} verses, references and Arabic text match the source.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
