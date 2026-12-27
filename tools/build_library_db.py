#!/usr/bin/env python3
"""
Build the multi-edition offline library (library.db.bin for iOS/tools and library.db.xz for Android).

Sources (put them in .sources/):
  eng-kjv_vpl.txt        eBible.org, public domain
  eng-asv_vpl.txt        eBible.org, public domain
  eng-web_vpl.txt        eBible.org, public domain
  engylt_vpl.txt         eBible.org, public domain
  cmn-cu89s_vpl.txt      eBible.org, public domain (和合本 1919)
  tanzil.xml             Tanzil Quran Text, CC BY 3.0, verbatim only
  Chinese and English Quran revisions are read from the checked-in texts/ directory.
  sura_zh.json           QuranEnc localized surah names (zh)
  sura_ar.json           QuranEnc localized surah names (ar)
  sura_en.json           QuranEnc localized surah names (en)

Usage:
    python tools/build_library_db.py .sources app/src/main/assets

The Quran text is copied verbatim. Nothing is added to, removed from, or
reworded in the Arabic text or the supplied translations.
"""
import gzip
import hashlib
import json
import lzma
import os
import re
import sqlite3
import sys
import unicodedata
import xml.etree.ElementTree as ET

# --------------------------------------------------------------------- Bible

BIBLE_BOOKS = [
    ("GEN", "Genesis", "创世记"),
    ("EXO", "Exodus", "出埃及记"),
    ("LEV", "Leviticus", "利未记"),
    ("NUM", "Numbers", "民数记"),
    ("DEU", "Deuteronomy", "申命记"),
    ("JOS", "Joshua", "约书亚记"),
    ("JDG", "Judges", "士师记"),
    ("RUT", "Ruth", "路得记"),
    ("1SA", "1 Samuel", "撒母耳记上"),
    ("2SA", "2 Samuel", "撒母耳记下"),
    ("1KI", "1 Kings", "列王纪上"),
    ("2KI", "2 Kings", "列王纪下"),
    ("1CH", "1 Chronicles", "历代志上"),
    ("2CH", "2 Chronicles", "历代志下"),
    ("EZR", "Ezra", "以斯拉记"),
    ("NEH", "Nehemiah", "尼希米记"),
    ("EST", "Esther", "以斯帖记"),
    ("JOB", "Job", "约伯记"),
    ("PSA", "Psalms", "诗篇"),
    ("PRO", "Proverbs", "箴言"),
    ("ECC", "Ecclesiastes", "传道书"),
    ("SOL", "Song of Solomon", "雅歌"),
    ("ISA", "Isaiah", "以赛亚书"),
    ("JER", "Jeremiah", "耶利米书"),
    ("LAM", "Lamentations", "耶利米哀歌"),
    ("EZE", "Ezekiel", "以西结书"),
    ("DAN", "Daniel", "但以理书"),
    ("HOS", "Hosea", "何西阿书"),
    ("JOE", "Joel", "约珥书"),
    ("AMO", "Amos", "阿摩司书"),
    ("OBA", "Obadiah", "俄巴底亚书"),
    ("JON", "Jonah", "约拿书"),
    ("MIC", "Micah", "弥迦书"),
    ("NAH", "Nahum", "那鸿书"),
    ("HAB", "Habakkuk", "哈巴谷书"),
    ("ZEP", "Zephaniah", "西番雅书"),
    ("HAG", "Haggai", "哈该书"),
    ("ZEC", "Zechariah", "撒迦利亚书"),
    ("MAL", "Malachi", "玛拉基书"),
    ("MAT", "Matthew", "马太福音"),
    ("MAR", "Mark", "马可福音"),
    ("LUK", "Luke", "路加福音"),
    ("JOH", "John", "约翰福音"),
    ("ACT", "Acts", "使徒行传"),
    ("ROM", "Romans", "罗马书"),
    ("1CO", "1 Corinthians", "哥林多前书"),
    ("2CO", "2 Corinthians", "哥林多后书"),
    ("GAL", "Galatians", "加拉太书"),
    ("EPH", "Ephesians", "以弗所书"),
    ("PHI", "Philippians", "腓立比书"),
    ("COL", "Colossians", "歌罗西书"),
    ("1TH", "1 Thessalonians", "帖撒罗尼迦前书"),
    ("2TH", "2 Thessalonians", "帖撒罗尼迦后书"),
    ("1TI", "1 Timothy", "提摩太前书"),
    ("2TI", "2 Timothy", "提摩太后书"),
    ("TIT", "Titus", "提多书"),
    ("PHM", "Philemon", "腓利门书"),
    ("HEB", "Hebrews", "希伯来书"),
    ("JAM", "James", "雅各书"),
    ("1PE", "1 Peter", "彼得前书"),
    ("2PE", "2 Peter", "彼得后书"),
    ("1JO", "1 John", "约翰一书"),
    ("2JO", "2 John", "约翰二书"),
    ("3JO", "3 John", "约翰三书"),
    ("JUD", "Jude", "犹大书"),
    ("REV", "Revelation", "启示录"),
]
BIBLE_INDEX = {code: i + 1 for i, (code, _, _) in enumerate(BIBLE_BOOKS)}

# Meaning-based Chinese surah names (the QuranEnc "zh" names are transliterations,
# e.g. 法谛海 for al-Fatihah, so they are not used as titles). Names with clear
# biblical equivalents use Chinese Union Bible spelling, e.g. 约拿 / 亚伯拉罕 / 马利亚.
QURAN_NAMES_ZH = [
    "开端章", "黄牛章", "暗兰的家属章", "妇女章", "筵席章", "牲畜章", "高处章", "战利品章",
    "忏悔章", "约拿章", "呼德章", "约瑟章", "雷霆章", "亚伯拉罕章", "石谷章", "蜜蜂章",
    "夜行章", "山洞章", "马利亚章", "塔哈章", "众先知章", "朝觐章", "信士章", "光明章",
    "准则章", "众诗人章", "蚂蚁章", "故事章", "蜘蛛章", "罗马人章", "鲁格曼章", "叩头章",
    "同盟军章", "示巴章", "创造者章", "雅辛章", "列班者章", "萨德章", "队伍章", "赦宥者章",
    "阐释章", "协商章", "金饰章", "烟雾章", "跪伏章", "沙丘章", "穆罕默德章", "胜利章",
    "寝室章", "戛弗章", "播种者章", "山岳章", "星宿章", "月亮章", "至仁主章", "大事章",
    "铁章", "辩诉者章", "放逐章", "受考验的妇人章", "列阵章", "聚礼章", "伪信者章", "相欺章",
    "离婚章", "禁戒章", "国权章", "笔章", "真灾章", "天梯章", "挪亚章", "精灵章",
    "披衣的人章", "盖被的人章", "复活章", "人章", "天使章", "消息章", "掳夺者章", "皱眉章",
    "卷起章", "破裂章", "称量不公章", "绽裂章", "十二宫章", "启明星章", "至高章", "大灾章",
    "黎明章", "地方章", "太阳章", "黑夜章", "上午章", "开拓章", "无花果章", "血块章",
    "高贵章", "明证章", "地震章", "奔驰的马队章", "大难章", "竞赛富庶章", "时光章", "诽谤者章",
    "象章", "古莱什章", "什物章", "多福章", "不信道者章", "援助章", "火焰章", "忠诚章",
    "曙光章", "世人章",
]
assert len(QURAN_NAMES_ZH) == 114, len(QURAN_NAMES_ZH)

LINE_RE = re.compile(r"^([A-Z0-9]{3}) (\d+):(\d+) (.*)$")
CJK_RE = re.compile(r"([\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff])")
ARABIC_ALEF = {"\u0622": "\u0627", "\u0623": "\u0627", "\u0625": "\u0627", "\u0671": "\u0627"}


def normalize_arabic(text: str) -> str:
    """Remove all combining marks and unify alef/ya forms for search only.

    The displayed text is never modified.
    """
    out = []
    for ch in text:
        if unicodedata.category(ch) == "Mn":
            continue
        out.append(ARABIC_ALEF.get(ch, "\u064a" if ch == "\u0649" else ch))
    return "".join(out).replace("\u0640", "")


def clean_bible(text: str) -> str:
    text = text.replace("\u00a0", " ").replace("¶", "").strip()
    # [bracketed] words are supplied words; keep the words, drop the brackets.
    text = text.replace("[", "").replace("]", "")
    return re.sub(r"[ \t]{2,}", " ", text)


def fts_text(text: str, language: str) -> str:
    if language == "zh":
        # unicode61 treats a whole Chinese sentence as one token. Split CJK
        # characters so phrase queries can match character sequences.
        return CJK_RE.sub(r" \1 ", text)
    if language == "ar":
        return normalize_arabic(text)
    return text


def load_bible(src: str, filename: str, language: str):
    path = os.path.join(src, filename)
    raw = open(path, "r", encoding="utf-8-sig", newline=None).read()
    rows = []
    seen = set()
    for line in raw.split("\n"):
        m = LINE_RE.match(line)
        if not m:
            continue
        code, chapter, verse, text = m.groups()
        if code not in BIBLE_INDEX:
            continue
        key = (code, int(chapter), int(verse))
        if key in seen:
            continue
        seen.add(key)
        rows.append(
            (
                BIBLE_INDEX[code],
                int(chapter),
                int(verse),
                clean_bible(text),
                1 if line[line.find(text):].startswith("¶") else 0,
                fts_text(clean_bible(text), language),
            )
        )
    return rows


# --------------------------------------------------------------------- Quran

def load_quran(src: str):
    tree = ET.parse(os.path.join(src, "tanzil.xml"))
    root = tree.getroot()

    names = {}
    for lang in ("zh", "ar", "en"):
        with open(os.path.join(src, f"sura_{lang}.json"), encoding="utf-8") as fh:
            names[lang] = json.load(fh)

    surahs = []      # (index, arabic_name, zh, en, ayah_count, bismillah)
    ayahs = []       # (sura, aya, text)
    bismillah = {}
    for sura in root.findall("sura"):
        index = int(sura.get("index"))
        arabic_name = sura.get("name") or names["ar"].get(str(index), "")
        ayah_nodes = sura.findall("aya")
        count = 0
        for aya in ayah_nodes:
            num = int(aya.get("index"))
            text = aya.get("text")
            if text is None:
                continue
            if aya.get("bismillah"):
                bismillah[index] = aya.get("bismillah")
            ayahs.append((index, num, text))
            count += 1
        surahs.append(
            (
                index,
                arabic_name,
                names["zh"].get(str(index), ""),
                names["en"].get(str(index), ""),
                count,
            )
        )
    return surahs, ayahs, bismillah


def load_quran_translation(src: str, filename: str):
    """Load a tab-separated sura/ayah/text file without rewriting the translation."""
    rows = []
    seen = set()
    with open(os.path.join(src, filename), encoding="utf-8-sig", newline=None) as fh:
        for line_number, line in enumerate(fh, 1):
            if not line.strip():
                continue
            fields = line.rstrip("\r\n").split("\t", 2)
            if len(fields) != 3:
                raise ValueError(f"{filename}:{line_number}: expected sura<TAB>ayah<TAB>text")
            sura, ayah, text = fields
            key = (int(sura), int(ayah))
            if not 1 <= key[0] <= 114 or key[1] < 1 or key in seen or not text.strip():
                raise ValueError(f"{filename}:{line_number}: invalid or duplicate verse")
            seen.add(key)
            rows.append((key[0], key[1], text))
    if len(rows) != 6236:
        raise ValueError(f"{filename}: expected 6236 verses, found {len(rows)}")
    return rows


def verse_fingerprint(text: str) -> str:
    """Fingerprint the exact displayed verse, without normalization."""
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def load_revision_metadata() -> dict:
    path = os.path.join(os.path.dirname(__file__), "edition_revisions.json")
    with open(path, encoding="utf-8") as fh:
        return json.load(fh)


def export_quran_text(out_dir: str, surahs, ayahs, bismillah):
    """Publish a human-readable Arabic source, not only the app's compressed DB."""
    os.makedirs(out_dir, exist_ok=True)
    arabic = {(sura, ayah): text for sura, ayah, text in ayahs}
    names = {index: name for index, name, _, _, _ in surahs}
    lines = [
        "# 古兰经 · 阿拉伯语原文 / Quran · Arabic original",
        "# Tanzil Quran Text (Uthmani) v1.1 · CC BY 3.0 · https://tanzil.net",
        "# 原文件未使用正文括号；格式为：章号 | 节号 | 阿拉伯语原文。",
        "# 1:1 单独显示；其他章太思米位于章首注释行，不计入节号。",
        "",
    ]
    for index, _, _, _, _ in surahs:
        lines.append(f"## {index}. {names[index]}")
        if index not in (1, 9) and index in bismillah:
            lines.append(f"# 太思米 / Bismillah: {bismillah[index]}")
        ayah = 1
        while (index, ayah) in arabic:
            lines.append(f"{index}|{ayah}|{arabic[index, ayah]}")
            ayah += 1
        lines.append("")
    with open(os.path.join(out_dir, "quran-arabic-uthmani.txt"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write("\n".join(lines))
    if any(ch in "()（）[]【】" for _, _, text in ayahs for ch in text):
        raise ValueError("Unexpected parentheses or brackets in the Arabic text")
    if len(ayahs) != 6236:
        raise ValueError(f"Arabic: expected 6236 verses, found {len(ayahs)}")


# ---------------------------------------------------------------------- build

def write_android_library(gz_path: str) -> None:
    """Keep all text. Android creates the derived full-text search index once."""
    with gzip.open(gz_path, "rb") as source:
        db = sqlite3.connect(":memory:")
        try:
            db.deserialize(source.read())
            db.execute("DROP TABLE verses_fts")
            # Return scratch pages to the filesystem when Android commits the FTS rebuild.
            db.execute("PRAGMA auto_vacuum=FULL")
            db.execute("VACUUM")
            if db.execute("PRAGMA integrity_check").fetchone()[0] != "ok":
                raise ValueError("Invalid compact library")
            compact = db.serialize()
        finally:
            db.close()

    # Preset 6 uses an 8 MiB dictionary, under the Android decoder's 16 MiB limit.
    payload = lzma.compress(compact, format=lzma.FORMAT_XZ, preset=6)
    if lzma.decompress(payload) != compact:
        raise ValueError("XZ library verification failed")
    target = os.path.splitext(gz_path)[0] + ".xz"
    with open(target + ".tmp", "wb") as out:
        out.write(payload)
    os.replace(target + ".tmp", target)
    print(f"android: {len(compact)} bytes, XZ: {len(payload)} bytes")


def build(src: str, out_dir: str) -> None:
    os.makedirs(out_dir, exist_ok=True)
    db_path = os.path.join(out_dir, "library.db")
    if os.path.exists(db_path):
        os.remove(db_path)

    db = sqlite3.connect(db_path)
    cur = db.cursor()
    cur.executescript(
        """
        PRAGMA journal_mode = DELETE;
        PRAGMA page_size = 4096;

        CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL);
        CREATE TABLE collections (
            id INTEGER PRIMARY KEY, code TEXT UNIQUE, name TEXT NOT NULL, sort INTEGER NOT NULL
        );
        CREATE TABLE versions (
            id INTEGER PRIMARY KEY, code TEXT UNIQUE, language TEXT NOT NULL,
            script TEXT NOT NULL, direction TEXT NOT NULL
        );
        CREATE TABLE editions (
            id INTEGER PRIMARY KEY, code TEXT UNIQUE, collection_id INTEGER NOT NULL,
            name TEXT NOT NULL, short_name TEXT NOT NULL, subtitle TEXT NOT NULL,
            language TEXT NOT NULL, primary_version_id INTEGER NOT NULL,
            secondary_version_id INTEGER, sort INTEGER NOT NULL,
            content_revision TEXT NOT NULL DEFAULT '', revised_at TEXT NOT NULL DEFAULT '',
            revision_note TEXT NOT NULL DEFAULT ''
        );
        CREATE TABLE edition_revisions (
            edition_code TEXT NOT NULL, revision TEXT NOT NULL,
            revised_at TEXT NOT NULL, note TEXT NOT NULL,
            current INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (edition_code, revision)
        );
        CREATE TABLE historical_verse_fingerprints (
            edition_code TEXT NOT NULL, revision TEXT NOT NULL,
            book_id INTEGER NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL,
            fingerprint TEXT NOT NULL,
            PRIMARY KEY (edition_code, revision, book_id, chapter, verse)
        );
        CREATE TABLE books (
            id INTEGER PRIMARY KEY, collection_id INTEGER NOT NULL,
            name TEXT NOT NULL, name_zh TEXT, name_ar TEXT,
            abbrev TEXT NOT NULL, chapters INTEGER NOT NULL,
            verse_count INTEGER NOT NULL DEFAULT 0, sort INTEGER NOT NULL
        );
        CREATE TABLE verses (
            id INTEGER PRIMARY KEY, version_id INTEGER NOT NULL, book_id INTEGER NOT NULL,
            chapter INTEGER NOT NULL, verse INTEGER NOT NULL, text TEXT NOT NULL,
            para INTEGER NOT NULL DEFAULT 0, search_text TEXT NOT NULL,
            UNIQUE (version_id, book_id, chapter, verse)
        );
        CREATE VIRTUAL TABLE verses_fts USING fts4(
            content='verses', search_text, tokenize=unicode61 "remove_diacritics=1"
        );
        CREATE TABLE quran_bismillah (book_id INTEGER PRIMARY KEY, text TEXT NOT NULL);
        """
    )

    cur.executemany(
        "INSERT INTO collections (id, code, name, sort) VALUES (?,?,?,?)",
        [(1, "bible", "Bible", 1), (2, "quran", "Quran", 2)],
    )

    # Version 7 belonged to quran_ds_zh and is deliberately never reused. The
    # current Flash 2 translation receives a fresh version id (9). User records
    # use stable edition codes; the numeric ids remain internal content keys.
    cur.executemany(
        "INSERT INTO versions (id, code, language, script, direction) VALUES (?,?,?,?,?)",
        [
            (1, "kjv", "en", "latin", "ltr"),
            (2, "asv", "en", "latin", "ltr"),
            (3, "web", "en", "latin", "ltr"),
            (4, "ylt", "en", "latin", "ltr"),
            (5, "cuv", "zh", "hans", "ltr"),
            (6, "quran_ar", "ar", "arabic", "rtl"),
            (8, "quran_ds_en", "en", "latin", "ltr"),
            (9, "quran_deepseek_zh", "zh", "hans", "ltr"),
            (10, "quran_literal_zh", "zh", "hans", "ltr"),
            (11, "quran_literal_en", "en", "latin", "ltr"),
        ],
    )

    # books: 1..66 Bible, 1001..1114 Quran
    cur.executemany(
        "INSERT INTO books (id, collection_id, name, name_zh, name_ar, abbrev, chapters, verse_count, sort) "
        "VALUES (?,?,?,?,?,?,?,?,?)",
        [
            (i + 1, 1, en, zh, None, code, 0, 0, i + 1)
            for i, (code, en, zh) in enumerate(BIBLE_BOOKS)
        ],
    )

    # verses
    verse_id = 1
    counts = {}
    verse_counts = {}

    bible_sources = [
        (1, "eng-kjv_vpl.txt", "en"),
        (2, "eng-asv_vpl.txt", "en"),
        (3, "eng-web_vpl.txt", "en"),
        (4, "engylt_vpl.txt", "en"),
        (5, "cmn-cu89s_vpl.txt", "zh"),
    ]
    chapter_sets = {}
    for version_id, filename, language in bible_sources:
        rows = load_bible(src, filename, language)
        counts[version_id] = len(rows)
        for book_id, chapter, verse, text, para, s_text in rows:
            chapter_sets.setdefault(book_id, set()).add(chapter)
            if version_id == 1:
                verse_counts[book_id] = verse_counts.get(book_id, 0) + 1
            cur.execute(
                "INSERT INTO verses (id, version_id, book_id, chapter, verse, text, para, search_text) "
                "VALUES (?,?,?,?,?,?,?,?)",
                (verse_id, version_id, book_id, chapter, verse, text, para, s_text),
            )
            verse_id += 1

    for book_id, chapters in chapter_sets.items():
        cur.execute(
            "UPDATE books SET chapters = ?, verse_count = ? WHERE id = ?",
            (len(chapters), verse_counts.get(book_id, 0), book_id),
        )

    # Quran
    surahs, ayahs, bismillah = load_quran(src)
    for index, arabic_name, zh, en, count in surahs:
        cur.execute(
            "INSERT INTO books (id, collection_id, name, name_zh, name_ar, abbrev, chapters, verse_count, sort) "
            "VALUES (?,?,?,?,?,?,?,?,?)",
            (1000 + index, 2, f"Surah {index}", QURAN_NAMES_ZH[index - 1], arabic_name, f"S{index}", 1, count, index),
        )
        if index in bismillah:
            cur.execute(
                "INSERT INTO quran_bismillah (book_id, text) VALUES (?,?)",
                (1000 + index, bismillah[index]),
            )

    for sura, aya, text in ayahs:
        cur.execute(
            "INSERT INTO verses (id, version_id, book_id, chapter, verse, text, para, search_text) "
            "VALUES (?,?,?,?,?,?,?,?)",
            (verse_id, 6, 1000 + sura, 1, aya, text, 0, fts_text(text, "ar")),
        )
        verse_id += 1

    translations = os.path.join(os.path.dirname(__file__), "..", "texts")
    chinese = load_quran_translation(translations, "quran-deepseek-flash-2-zh.txt")
    literal_zh = load_quran_translation(translations, "quran-literal-zh.txt")
    literal_en = load_quran_translation(translations, "quran-literal-en.txt")
    english = load_quran_translation(translations, "quran-ds-v4-pro-en.txt")
    reference = {(sura, ayah) for sura, ayah, _ in ayahs}
    if any(reference != {(s, a) for s, a, _ in rows} for rows in (chinese, english, literal_zh, literal_en)):
        raise ValueError("Supplied translations must have exactly the same verse coordinates as the Arabic source")
    for version_id, rows, language in ((9, chinese, "zh"), (8, english, "en"), (10, literal_zh, "zh"), (11, literal_en, "en")):
        for sura, aya, text in rows:
            cur.execute(
                "INSERT INTO verses (id, version_id, book_id, chapter, verse, text, para, search_text) "
                "VALUES (?,?,?,?,?,?,?,?)",
                (verse_id, version_id, 1000 + sura, 1, aya, text, 0, fts_text(text, language)),
            )
            verse_id += 1

    export_quran_text(os.path.join(out_dir, "texts"), surahs, ayahs, bismillah)

    counts[6] = len(ayahs)
    counts[9] = len(chinese)
    counts[8] = len(english)
    counts[10] = len(literal_zh)
    counts[11] = len(literal_en)

    revision_metadata = load_revision_metadata()
    current_revisions = revision_metadata["current"]
    cur.executemany(
        "INSERT INTO edition_revisions (edition_code, revision, revised_at, note, current) "
        "VALUES (?,?,?,?,1)",
        [
            (code, meta["revision"], meta["revised_at"], meta["note"])
            for code, meta in current_revisions.items()
        ],
    )
    for historical in revision_metadata["historical"]:
        code = historical["edition_code"]
        revision = historical["revision"]
        cur.execute(
            "INSERT INTO edition_revisions (edition_code, revision, revised_at, note, current) "
            "VALUES (?,?,?,?,0)",
            (code, revision, historical["revised_at"], historical["note"]),
        )
        fingerprints = []
        if "translation" in historical:
            translation = historical["translation"]
            rows = load_quran_translation(src, os.path.basename(translation["path"])) \
                if translation["path"].startswith(".sources") else None
            if rows is None:
                path = os.path.join(os.path.dirname(__file__), "..", translation["path"])
                rows = []
                with open(path, encoding="utf-8-sig", newline=None) as fh:
                    for line in fh:
                        if line.strip():
                            sura, ayah, text = line.rstrip("\r\n").split("\t", 2)
                            rows.append((int(sura), int(ayah), text))
            if len(rows) != 6236:
                raise ValueError(f"Historical translation must have 6236 verses: {code}")
            fingerprints.extend(
                (code, revision, 1000 + sura, 1, ayah, verse_fingerprint(text))
                for sura, ayah, text in rows
            )
        for snapshot in historical.get("snapshots", []):
            path = os.path.join(os.path.dirname(__file__), "..", snapshot["path"])
            with open(path, encoding="utf-8", newline=None) as fh:
                text = fh.read().rstrip("\r\n")
            fingerprints.append((
                code, revision, snapshot["book_id"], snapshot["chapter"],
                snapshot["verse"], verse_fingerprint(text),
            ))
        cur.executemany(
            "INSERT INTO historical_verse_fingerprints "
            "(edition_code, revision, book_id, chapter, verse, fingerprint) VALUES (?,?,?,?,?,?)",
            fingerprints,
        )

    # editions: what the user picks
    cur.executemany(
        "INSERT INTO editions (id, code, collection_id, name, short_name, subtitle, language, "
        "primary_version_id, secondary_version_id, sort) VALUES (?,?,?,?,?,?,?,?,?,?)",
        [
            (1, "kjv", 1, "King James Version", "KJV", "1769 · Public domain", "en", 1, None, 1),
            (2, "asv", 1, "American Standard Version", "ASV", "1901 · Public domain", "en", 2, None, 2),
            (3, "web", 1, "World English Bible", "WEB", "Public domain", "en", 3, None, 3),
            (4, "ylt", 1, "Young's Literal Translation", "YLT", "1898 · Public domain", "en", 4, None, 4),
            (5, "cuv", 1, "和合本（简体）", "CUV", "1919 · 公有领域", "zh", 5, None, 5),
            (6, "quran_ar", 2, "القرآن الكريم", "العربية", "", "ar", 6, None, 6),
            (9, "quran_literal_zh", 2, "古兰经 · 中文直译稿", "直译稿", "", "zh", 10, None, 7),
            (7, "quran_deepseek_zh", 2, "古兰经 · DeepSeek Flash 2", "中文", "", "zh", 9, None, 8),
            (10, "quran_literal_en", 2, "Quran · English Literal Draft", "Literal EN", "", "en", 11, None, 9),
            (8, "quran_ds_en", 2, "Quran · DS V4 Pro", "English", "", "en", 8, None, 10),
        ],
    )
    for (edition_id,) in cur.execute("SELECT id FROM editions ORDER BY id").fetchall():
        code = cur.execute("SELECT code FROM editions WHERE id=?", (edition_id,)).fetchone()[0]
        meta = current_revisions[code]
        cur.execute(
            "UPDATE editions SET content_revision=?, revised_at=?, revision_note=? WHERE id=?",
            (meta["revision"], meta["revised_at"], meta["note"], edition_id),
        )

    cur.executemany(
        "INSERT INTO meta (key, value) VALUES (?,?)",
        [
            ("content_version", "15"),
            ("built_from", "eBible.org · Tanzil Project · quran-literal-zh.txt · quran-literal-en.txt · quran-deepseek-flash-2-zh.txt · quran-ds-v4-pro-en.txt"),
            ("quran_arabic", "Tanzil Quran Text (Uthmani) v1.1, CC BY 3.0, verbatim"),
            ("quran_literal_zh", "quran-literal-zh.txt, Chinese literal draft r1"),
            ("quran_literal_en", "quran-literal-en.txt, English literal draft r1"),
            ("quran_chinese", "quran-deepseek-flash-2-zh.txt, Chinese revision r7"),
            ("quran_english", "quran-ds-v4-pro-en.txt, English revision r2"),
        ],
    )

    db.commit()
    cur.execute("INSERT INTO verses_fts (verses_fts) VALUES ('rebuild')")
    cur.execute("PRAGMA user_version = 15")
    db.commit()
    cur.execute("VACUUM")
    db.commit()

    integrity = cur.execute("PRAGMA integrity_check").fetchone()[0]
    db.close()

    print("counts:", counts)
    print("quran surahs:", len(surahs), "bismillah:", len(bismillah))
    print("integrity:", integrity)
    print(f"db: {os.path.getsize(db_path) / 1024 / 1024:.2f} MB")

    gz_path = db_path + ".bin"
    with open(db_path, "rb") as raw, gzip.open(gz_path, "wb", compresslevel=9) as out:
        while True:
            chunk = raw.read(1024 * 1024)
            if not chunk:
                break
            out.write(chunk)
    print(f"gz: {os.path.getsize(gz_path) / 1024 / 1024:.2f} MB")
    write_android_library(gz_path)

    if os.path.exists(db_path):
        os.remove(db_path)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(1)
    build(sys.argv[1], sys.argv[2])
