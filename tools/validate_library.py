#!/usr/bin/env python3
"""Validate the packaged database against every source file, without third-party packages."""
import gzip
import hashlib
import io
import json
import lzma
from pathlib import Path
import sqlite3
import xml.etree.ElementTree as ET


def validate_android(asset: Path, original: sqlite3.Connection) -> None:
    """Verify the Android deliverable against the complete indexed library."""
    db = sqlite3.connect(":memory:")
    try:
        db.deserialize(lzma.decompress(asset.read_bytes(), memlimit=16 * 1024 * 1024))
        assert db.execute("PRAGMA integrity_check").fetchone() == ("ok",)
        assert db.execute("PRAGMA user_version").fetchone() == original.execute("PRAGMA user_version").fetchone()
        for name, in original.execute(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'verses_fts%' "
            "AND name NOT LIKE 'sqlite_%'"
        ):
            query = f'SELECT * FROM "{name}" ORDER BY rowid'
            rows = zip(original.execute(query), db.execute(query), strict=True)
            assert all(old == new for old, new in rows), f"Android content differs in {name}"

        ddl = original.execute("SELECT sql FROM sqlite_master WHERE name='verses_fts'").fetchone()[0]
        db.execute(ddl)
        db.execute("INSERT INTO verses_fts(verses_fts) VALUES ('rebuild')")
        db.commit()
        assert db.execute("PRAGMA integrity_check").fetchone() == ("ok",)
        search = "SELECT rowid FROM verses_fts WHERE verses_fts MATCH ? ORDER BY rowid"
        for word in ("God", "Jesus", "光", "神", "الرحمن", "الله", "heaven"):
            expected = original.execute(search, (word,)).fetchall()
            assert expected and db.execute(search, (word,)).fetchall() == expected, word
        print("Android XZ content, integrity and multilingual search results: PASS")
    finally:
        db.close()


def validate(root: Path, packaged_only: bool = False) -> None:
    root = root.resolve()
    sources = root / ".sources"
    asset = root / "app/src/main/assets/library.db.bin"
    database = sqlite3.connect(":memory:")
    database.deserialize(gzip.decompress(asset.read_bytes()))
    assert database.execute("PRAGMA integrity_check").fetchone()[0] == "ok"
    validate_android(asset.with_suffix(".xz"), database)
    assert database.execute("PRAGMA user_version").fetchone()[0] == 15
    assert database.execute("SELECT value FROM meta WHERE key='content_version'").fetchone()[0] == "15"
    assert database.execute("SELECT COUNT(*) FROM books").fetchone()[0] == 180
    assert database.execute("SELECT COUNT(*) FROM books WHERE collection_id=1").fetchone()[0] == 66
    assert database.execute("SELECT COUNT(*) FROM books WHERE collection_id=2").fetchone()[0] == 114
    assert database.execute("SELECT SUM(chapters) FROM books WHERE collection_id=1").fetchone()[0] == 1189

    editions = database.execute(
        "SELECT id, code, primary_version_id, secondary_version_id, content_revision, revised_at, revision_note "
        "FROM editions ORDER BY id"
    ).fetchall()
    assert [row[1] for row in editions] == [
        "kjv", "asv", "web", "ylt", "cuv", "quran_ar", "quran_deepseek_zh", "quran_ds_en", "quran_literal_zh", "quran_literal_en"
    ]
    assert all(row[3] is None for row in editions), "Every edition must be single-language"
    assert database.execute("SELECT COUNT(*) FROM versions WHERE code='quran_ds_zh'").fetchone()[0] == 0
    assert database.execute("SELECT COUNT(*) FROM editions WHERE code='quran_ds_zh'").fetchone()[0] == 0
    assert database.execute("SELECT COUNT(*) FROM versions WHERE id=7").fetchone()[0] == 0, "Version id 7 must stay retired"
    assert all(row[4] and row[5] and row[6] for row in editions), "Every edition needs revision metadata"

    for sura, ayah, text in database.execute(
        "SELECT book_id-1000, verse, text FROM verses WHERE version_id=6"
    ):
        assert not any(char in text for char in "()（）[]【】"), f"Arabic bracket at {sura}:{ayah}"
        assert not any("一" <= char <= "鿿" for char in text), f"Chinese in Arabic at {sura}:{ayah}"

    # Validate the committed texts even on a build machine without external .sources inputs.
    for version_id, filename in [
        (6, "quran-arabic-uthmani.txt"),
        (8, "quran-ds-v4-pro-en.txt"),
        (9, "quran-deepseek-flash-2-zh.txt"),
        (10, "quran-literal-zh.txt"),
        (11, "quran-literal-en.txt"),
    ]:
        source_rows = []
        for line in (root / "texts" / filename).read_text(encoding="utf-8-sig").splitlines():
            if not line or line.startswith("#"):
                continue
            sura, ayah, text = line.split("|" if version_id == 6 else "\t", 2)
            source_rows.append((int(sura), int(ayah), text))
        packaged_rows = database.execute(
            "SELECT book_id-1000, verse, text FROM verses WHERE version_id=? ORDER BY book_id, verse",
            (version_id,),
        ).fetchall()
        assert packaged_rows == source_rows, f"Translation differs: {filename}"
        assert len(source_rows) == len({(s, a) for s, a, _ in source_rows}) == 6236

    if not packaged_only:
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

    # English r2 changes exactly four passages. Reconstruct r1 for the optional
    # original-file comparison and check the four archived bookmark fingerprints.
    assert editions[7][4] == "r2"
    changes = {
        (2, 61): ("exchange what is lower for what is better", "give up what is better for what is inferior"),
        (2, 108): ("exchanges disbelief for faith", "chooses disbelief in place of faith"),
        (20, 77): ("fear overtaking", "fear being overtaken"),
        (38, 14): ("Indeed all but denied the messengers", "Every one of them denied the messengers"),
    }
    english = {(s, a): text for s, a, text in database.execute(
        "SELECT book_id-1000, verse, text FROM verses WHERE version_id=8 ORDER BY book_id, verse"
    )}
    archived = {}
    for (s, a), (before, after) in changes.items():
        path = root / f"texts/history/quran-ds-v4-pro-en-r1-{s}-{a}.txt"
        prior = path.read_text(encoding="utf-8").rstrip("\n")
        assert prior.count(before) == 1 and english[s, a] == prior.replace(before, after), (s, a)
        archived[s, a] = hashlib.sha256(prior.encode()).hexdigest()
        english[s, a] = prior
    assert archived == {(s, a): digest for s, a, digest in database.execute(
        "SELECT book_id-1000, verse, fingerprint FROM historical_verse_fingerprints "
        "WHERE edition_code='quran_ds_en' AND revision='r1' AND chapter=1"
    )}
    original = [f"{s}\t{a}\t{text}" for (s, a), text in english.items()]
    assert hashlib.sha256("\n".join(original).encode()).hexdigest() == (
        "8c2a68f2d21004c409b07a367833301761fc72b21a68c07e0c5c747af6874860"
    ), "Unexpected change outside the four approved English corrections"
    if not packaged_only:
        assert original == (sources / "DS V4 Pro-english.txt").read_text(encoding="utf-8-sig").splitlines()
    print("English r2: four corrections and all 6,236 archived r1 verses verified")

    corrected_verse = database.execute(
        "SELECT text FROM verses WHERE version_id=9 AND book_id=1002 AND verse=30"
    ).fetchone()[0]
    assert "并尊你为圣" in corrected_verse and "并尊崇你" not in corrected_verse

    # The narration manifest must identify this exact text, including punctuation.
    chinese = {(s, a): t for s, a, t in database.execute(
        "SELECT book_id-1000, verse, text FROM verses WHERE version_id=9 ORDER BY book_id, verse"
    )}
    digest = hashlib.sha256("\n".join(chinese.values()).encode()).hexdigest()
    voices = root / "app/src/main/java/com/kjvbible/reader/data/QuranVoicePacks.kt"
    assert f'ZH_TEXT_SHA256 = "{digest}"' in voices.read_text(encoding="utf-8")
    assert editions[6][4] == "r7"
    assert digest == "974302df79b4a15737c0bbcc74414420ed4d93193c24b31a6dc275e3833cf5af"
    assert 'ZH_RELEASE_TAG = "quran-audio-zh-r7"' in voices.read_text(encoding="utf-8")
    assert chinese[19, 74] == "在他们之前，我们曾毁灭过多少世代！他们的家当和外表都更好。"
    assert "另立别神的男女" in chinese[33, 73] and "赛格尔" in chinese[54, 48]
    assert chinese[2, 38].startswith("我们说") and "我的引导" in chinese[2, 38]
    assert "我以诸东方" in chinese[70, 40] and "我们确有能力" in chinese[70, 40]
    assert "我们" not in chinese[18, 38]
    archives = {}
    for revision in ("r2", "r3", "r4", "r5", "r6"):
        archive = root / f"texts/history/quran-deepseek-flash-2-zh-{revision}.txt"
        prior = {}
        for line in archive.read_text(encoding="utf-8-sig").splitlines():
            sura, ayah, text = line.split("\t", 2)
            prior[int(sura), int(ayah)] = text
        assert prior.keys() == chinese.keys()
        archives[revision] = prior
        assert {key: hashlib.sha256(t.encode()).hexdigest() for key, t in prior.items()} == {
            (s, a): h for s, a, h in database.execute(
                "SELECT book_id-1000, verse, fingerprint FROM historical_verse_fingerprints "
                "WHERE edition_code='quran_deepseek_zh' AND revision=? AND chapter=1", (revision,)
            )
        }
    r6 = archives["r6"]
    assert hashlib.sha256("\n".join(r6.values()).encode()).hexdigest() == (
        "7e7fcb8603bdc3be17945764c037de875879b4f526ca33b3093db1d97b8c39c2"
    )
    revised = {key for key in chinese if chinese[key] != r6[key]}
    assert len(revised) == 134 and len({s for s, _ in revised}) == 39
    assert "你们不可把女子嫁给他们" in chinese[2, 221]
    assert "除了他以外，你们不可有别的神" in chinese[4, 36]
    assert "以斯拉是上帝的儿子" in chinese[9, 30]
    assert all(chinese[key] == r6[key] for key in ((4, 12), (6, 139), (4, 172), (5, 117)))
    assert database.execute(
        "SELECT revision FROM edition_revisions WHERE edition_code='quran_deepseek_zh' AND current=1"
    ).fetchall() == [("r7",)]
    previous = archives["r5"]
    assert hashlib.sha256("\n".join(previous.values()).encode()).hexdigest() == (
        "53497dc530cf679eff30080b9ad2e848fc8d228b4b5f727cc648127e64f832fc"
    )
    assert {key for key in r6 if r6[key] != previous[key]} == {(4, 172), (5, 117)}
    assert r6[4, 172] == previous[4, 172].replace(
        "弥赛亚绝不屑于做上帝的仆人，亲近的众天使也不。",
        "弥赛亚绝不会不屑于做上帝的仆人，亲近的众天使也不会。"
    )
    assert r6[5, 117] == previous[5, 117].replace("当你使我死亡时", "当你取走我时")
    changed = [key for key in previous if previous[key] != archives["r4"][key]]
    assert len(changed) == 36 and len({s for s, a in changed}) == 18
    current_text = "\n".join(chinese.values())
    for term in ("设伙伴", "欧宰尔", "讨拉特", "引支勒", "宰逋尔", "塔古特", "宰巴尼耶", "斐尔道斯", "金塔尔", "拉仪那", "拉斯的居民",
                 "《《", "》》", "乐园乐园", "一一大笔"):
        assert term not in current_text, term
    for title, count in (("《律法书》", 18), ("《福音》", 12), ("《诗篇》", 3)):
        assert current_text.count(title) == count
    assert "请越界者裁决" in chinese[4, 60] and "假神" in chinese[16, 36]
    assert "执罚者" in chinese[96, 18] and "井旁的人们" in chinese[25, 38]
    assert "乐园中的园圃" in chinese[18, 107] and "继承乐园" in chinese[23, 11]
    assert "请顾念我们" in chinese[4, 46]
    assert all("一大笔财物" in chinese[key] for key in ((3, 75), (4, 20)))
    print("Chinese r7 text (134 changes in 39 surahs) and archived r2/r3/r4/r5/r6 verified, SHA-256", digest)

    for version_id, query in [(11, '"straight path"'), (6, '"الله"*'), (10, '"正 直 的 路"'), (9, '"上 帝"'), (8, '"God"*')]:
        count = database.execute(
            "SELECT COUNT(*) FROM verses_fts f CROSS JOIN verses v ON v.id=f.rowid "
            "WHERE v.version_id=? AND f.search_text MATCH ?", (version_id, query)
        ).fetchone()[0]
        assert count > 0, f"Search returned no results for version {version_id}"
        print(f"Search version {version_id}: {count} hits")

    # Stable internal verse ids were inserted in canonical reading order. The
    # app uses v.id as the indexed page order; prove it equals canonical order.
    for version_id, _code in database.execute("SELECT id, code FROM versions ORDER BY id"):
        canonical = [row[0] for row in database.execute(
            "SELECT v.id FROM verses v JOIN books b ON b.id=v.book_id "
            "WHERE v.version_id=? ORDER BY b.sort, v.chapter, v.verse, v.book_id, v.id",
            (version_id,),
        )]
        by_id = [row[0] for row in database.execute(
            "SELECT id FROM verses WHERE version_id=? ORDER BY id", (version_id,)
        )]
        assert canonical == by_id, f"Internal verse order differs from canonical order in version {version_id}"

    # Exercise the exact order used by the page queries. Reassembling
    # 50-row pages must equal the unrestricted result stream, including after
    # the former hard limit at row 200.
    ordered_where = (
        "FROM verses_fts f CROSS JOIN verses v ON v.id=f.rowid JOIN books b ON b.id=v.book_id "
        "WHERE f.search_text MATCH ? AND v.version_id=? "
        "ORDER BY v.id"
    )
    def paged_ids(match: str, version_id: int) -> list[tuple[int, int, int, int]]:
        count = database.execute(
            "SELECT COUNT(*) FROM verses_fts f CROSS JOIN verses v ON v.id=f.rowid "
            "WHERE f.search_text MATCH ? AND v.version_id=?", (match, version_id)
        ).fetchone()[0]
        result = []
        offset = 0
        while offset < count:
            page = database.execute(
                "SELECT v.book_id, v.chapter, v.verse, v.id " + ordered_where + " LIMIT 50 OFFSET ?",
                (match, version_id, offset),
            ).fetchall()
            assert page, (match, version_id, offset, count)
            result.extend(page)
            offset += len(page)
        return result

    chinese_match = '"上 帝"'
    complete = database.execute(
        "SELECT v.book_id, v.chapter, v.verse, v.id " + ordered_where, (chinese_match, 9)
    ).fetchall()
    reassembled = paged_ids(chinese_match, 9)
    assert len(complete) > 200, len(complete)
    assert reassembled == complete, "Paged search differs from the complete ordered result"
    assert len(set(reassembled)) == len(reassembled), "A verse was repeated across pages"
    assert paged_ids('"不存在的词组xyz"', 9) == []
    one_page = paged_ids('"Habakkuk"*', 1)
    assert 0 < len(one_page) <= 50, len(one_page)

    # A book/chapter scope uses the same predicates for COUNT and pages.
    scoped_where = ordered_where.replace("ORDER BY", "AND v.book_id=? AND v.chapter=? ORDER BY")
    scoped_complete = database.execute(
        "SELECT v.book_id, v.chapter, v.verse, v.id " + scoped_where,
        (chinese_match, 9, 1002, 1),
    ).fetchall()
    assert scoped_complete
    scoped_reassembled = []
    scoped_offset = 0
    while scoped_offset < len(scoped_complete):
        scoped_page = database.execute(
            "SELECT v.book_id, v.chapter, v.verse, v.id " + scoped_where + " LIMIT 50 OFFSET ?",
            (chinese_match, 9, 1002, 1, scoped_offset),
        ).fetchall()
        assert scoped_page
        scoped_reassembled.extend(scoped_page)
        scoped_offset += len(scoped_page)
    assert scoped_reassembled == scoped_complete
    assert all(book == 1002 and chapter == 1 for book, chapter, _, _ in scoped_reassembled)
    assert len(scoped_complete) < len(complete)
    print(
        f"Paged search: {len(complete)} Chinese hits match the full ordered query; "
        f"chapter scope keeps {len(scoped_complete)} hits; zero/one-page/>200-row cases PASS"
    )

    # Historical aliases never reuse a live numeric version. Their archived
    # verse hashes make edition-id-7 migration deterministic without bundling
    # the retired translation as a selectable edition.
    legacy_count = database.execute(
        "SELECT COUNT(*) FROM historical_verse_fingerprints WHERE edition_code='quran_ds_zh'"
    ).fetchone()[0]
    assert legacy_count == 6236, legacy_count
    legacy_source = root / "texts/history/quran-ds-v4-pro-zh.txt"
    legacy_digests = {}
    for line in legacy_source.read_text(encoding="utf-8-sig").splitlines():
        if not line:
            continue
        sura, ayah, text = line.split("\t", 2)
        legacy_digests[(1000 + int(sura), 1, int(ayah))] = hashlib.sha256(text.encode("utf-8")).hexdigest()
    packaged_digests = {
        (book, chapter, verse): digest
        for book, chapter, verse, digest in database.execute(
            "SELECT book_id, chapter, verse, fingerprint FROM historical_verse_fingerprints "
            "WHERE edition_code='quran_ds_zh'"
        )
    }
    assert packaged_digests == legacy_digests, "Archived DS V4 Pro hashes differ from historical text"
    previous_2_30 = (root / "texts/history/quran-deepseek-flash-2-zh-r1-2-30.txt").read_text(encoding="utf-8").rstrip("\n")
    assert database.execute(
        "SELECT fingerprint FROM historical_verse_fingerprints WHERE edition_code='quran_deepseek_zh' "
        "AND revision='r1' AND book_id=1002 AND verse=30"
    ).fetchone()[0] == hashlib.sha256(previous_2_30.encode("utf-8")).hexdigest()

    counts = database.execute(
        "SELECT v.code, COUNT(s.id) FROM versions v LEFT JOIN verses s ON s.version_id=v.id "
        "GROUP BY v.id ORDER BY v.id"
    ).fetchall()
    print("Verse counts:", dict(counts))
    print("Arabic source: 6,236/6,236 verses match; no parentheses or brackets")
    print("Translations: 24,944/24,944 verses match the source files")
    print(f"Database integrity, {len(editions)} editions, 66 Bible books, 114 surahs: PASS")


if __name__ == "__main__":
    import argparse

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", nargs="?", default=".", type=Path)
    parser.add_argument("--packaged-only", action="store_true", help="Compare APK data to the gzip library without external .sources files")
    args = parser.parse_args()
    validate(args.root, args.packaged_only)
