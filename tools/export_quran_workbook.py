#!/usr/bin/env python3
"""
Export the Quran Arabic text into a translation workbook.

Output:
    docs/quran_translation_workbook.txt   surah, ayah, arabic, (empty chinese)
    docs/quran_surah_names.txt            114 surah names (zh / ar / en)

The Arabic column is copied verbatim from the library database (Tanzil Uthmani).
The Chinese column is intentionally empty: fill it in, keep the other three
columns unchanged, and the data can be imported with tools/import_quran_translation.py.
"""
import gzip
import os
import sqlite3
import sys

sys.stdout.reconfigure(encoding="utf-8")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSET = os.path.join(ROOT, "app", "src", "main", "assets", "library.db.bin")
DOCS = os.path.join(ROOT, "docs")


def main() -> None:
    tmp = os.path.join(DOCS, "_library_tmp.db")
    with gzip.open(ASSET, "rb") as src, open(tmp, "wb") as out:
        while True:
            chunk = src.read(1 << 20)
            if not chunk:
                break
            out.write(chunk)

    db = sqlite3.connect(tmp)
    c = db.cursor()

    rows = c.execute(
        "SELECT b.sort, v.verse, v.text "
        "FROM verses v JOIN books b ON b.id = v.book_id "
        "WHERE v.version_id = 6 ORDER BY b.sort, v.verse"
    ).fetchall()

    work = os.path.join(DOCS, "quran_translation_workbook.txt")
    with open(work, "w", encoding="utf-8", newline="\n") as fh:
        fh.write("# 古兰经逐节翻译工作簿\n")
        fh.write("# 格式：surah<TAB>ayah<TAB>arabic<TAB>chinese\n")
        fh.write("# 只填写第 4 列；surah / ayah / arabic 三列请勿改动。\n")
        fh.write("# 行数必须为 6236，节号必须与原文一致。\n")
        for surah, ayah, text in rows:
            fh.write(f"{surah}\t{ayah}\t{text}\t\n")

    names = c.execute(
        "SELECT sort, name_zh, name_ar, name FROM books "
        "WHERE collection_id = 2 ORDER BY sort"
    ).fetchall()
    naming = os.path.join(DOCS, "quran_surah_names.txt")
    with open(naming, "w", encoding="utf-8", newline="\n") as fh:
        fh.write("# surah\tchinese\tarabic\ttransliteration\n")
        for surah, zh, ar, en in names:
            fh.write(f"{surah}\t{zh}\t{ar}\t{en}\n")

    print("verses:", len(rows))
    print("workbook:", work, os.path.getsize(work), "bytes")
    print("names:", naming)
    db.close()
    os.remove(tmp)


if __name__ == "__main__":
    main()
