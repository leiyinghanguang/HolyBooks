#!/usr/bin/env python3
"""Validate the packaged database against every source file, without third-party packages."""
import gzip
import hashlib
import io
import json
from pathlib import Path
import sqlite3
import sys
import xml.etree.ElementTree as ET


def validate(root: Path) -> None:
    root = root.resolve()
    sources = root / ".sources"
    asset = root / "app/src/main/assets/library.db.bin"
    database = sqlite3.connect(":memory:")
    database.deserialize(gzip.decompress(asset.read_bytes()))
    assert database.execute("PRAGMA integrity_check").fetchone()[0] == "ok"
    assert database.execute("PRAGMA user_version").fetchone()[0] == 6
    assert database.execute("SELECT COUNT(*) FROM books").fetchone()[0] == 180
    assert database.execute("SELECT COUNT(*) FROM books WHERE collection_id=1").fetchone()[0] == 66
    assert database.execute("SELECT COUNT(*) FROM books WHERE collection_id=2").fetchone()[0] == 114
    assert database.execute("SELECT SUM(chapters) FROM books WHERE collection_id=1").fetchone()[0] == 1189

    editions = database.execute(
        "SELECT id, code, primary_version_id, secondary_version_id FROM editions ORDER BY id"
    ).fetchall()
    assert [row[1] for row in editions] == [
        "kjv", "asv", "web", "ylt", "cuv", "quran_ar", "quran_deepseek_zh", "quran_ds_en"
    ]
    assert all(row[3] is None for row in editions), "Every edition must be single-language"
    assert database.execute("SELECT COUNT(*) FROM versions WHERE code='quran_ds_zh'").fetchone()[0] == 0
    assert database.execute("SELECT COUNT(*) FROM editions WHERE code='quran_ds_zh'").fetchone()[0] == 0

    for sura, ayah, text in database.execute(
        "SELECT book_id-1000, verse, text FROM verses WHERE version_id=6"
    ):
        assert not any(char in text for char in "()（）[]【】"), f"Arabic bracket at {sura}:{ayah}"
        assert not any("一" <= char <= "鿿" for char in text), f"Chinese in Arabic at {sura}:{ayah}"

    # Compare every Arabic character to the authoritative source.
    tree = ET.parse(sources / "tanzil.xml")
    source_arabic = {
        (int(sura.get("index")), int(ayah.get("index"))): ayah.get("text")
        for sura in tree.getroot().findall("sura") for ayah in sura.findall("aya")
    }
    packaged_arabic = {
        (sura, ayah): text for sura, ayah, text in database.execute(
            "SELECT book_id-1000, verse, text FROM verses WHERE version_id=6"
        )
    }
    assert packaged_arabic == source_arabic, "Arabic text differs from Tanzil"

    # Each supplied verse must match byte-for-decoded-character, including punctuation.
    for version_id, filename in [(7, "deepseek-flash-quran2.txt"), (8, "DS V4 Pro-english.txt")]:
        source_rows = []
        for line in (sources / filename).read_text(encoding="utf-8-sig").splitlines():
            sura, ayah, text = line.split("\t", 2)
            source_rows.append((int(sura), int(ayah), text))
        packaged_rows = database.execute(
            "SELECT book_id-1000, verse, text FROM verses WHERE version_id=? ORDER BY book_id, verse",
            (version_id,),
        ).fetchall()
        assert packaged_rows == source_rows, f"Translation differs: {filename}"
        assert len(source_rows) == 6236
        assert len(set((sura, ayah) for sura, ayah, _ in source_rows)) == 6236

    corrected_verse = database.execute(
        "SELECT text FROM verses WHERE version_id=7 AND book_id=1002 AND verse=30"
    ).fetchone()[0]
    assert "并尊你为圣" in corrected_verse
    assert "并尊崇你" not in corrected_verse

    # The readable resources preserve the supplied translation files exactly.
    for filename, source in [
        ("quran-deepseek-flash-2-zh.txt", "deepseek-flash-quran2.txt"),
        ("quran-ds-v4-pro-en.txt", "DS V4 Pro-english.txt"),
    ]:
        assert hashlib.sha256((root / "texts" / filename).read_bytes()).digest() == hashlib.sha256(
            (sources / source).read_bytes()
        ).digest()

    for version_id, query in [(6, '"الله"*'), (7, '"上 帝"'), (8, '"God"*')]:
        count = database.execute(
            "SELECT COUNT(*) FROM verses_fts f JOIN verses v ON v.id=f.rowid "
            "WHERE v.version_id=? AND f.search_text MATCH ?", (version_id, query)
        ).fetchone()[0]
        assert count > 0, f"Search returned no results for version {version_id}"
        print(f"Search version {version_id}: {count} hits")

    counts = database.execute(
        "SELECT v.code, COUNT(s.id) FROM versions v LEFT JOIN verses s ON s.version_id=v.id "
        "GROUP BY v.id ORDER BY v.id"
    ).fetchall()
    print("Verse counts:", dict(counts))
    print("Arabic source: 6,236/6,236 verses match; no parentheses or brackets")
    print("Supplied translations: 12,472/12,472 verses match the source files")
    print("Database integrity, eight editions, 66 Bible books, 114 surahs: PASS")


if __name__ == "__main__":
    validate(Path(sys.argv[1] if len(sys.argv) > 1 else "."))
