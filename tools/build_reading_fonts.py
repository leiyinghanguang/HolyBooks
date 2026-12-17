#!/usr/bin/env python3
"""Build small, static reading fonts from the pinned open-font sources.

Expected inputs in app/build/tmp/font-sources:
  NotoSerifSC-variable.ttf  google/fonts blob eab063faf229160a52d3760f5555150e4eb9e5bf
  NotoSansSC-variable.ttf   google/fonts blob fb0637bafbcd804fe32152370a1225990745b4bc
  LXGWWenKai-Regular.ttf    lxgw/LxgwWenKai v1.530, SHA-256
                            2d73eea94ad808999d90c0000c239a84a33b09d4bc6ab6c5b8bbf1eda8a7fc8b

The LXGW subset is renamed to comply with its Reserved Font Name condition.
Copyright and license name-table entries are retained in every output font.
"""

from __future__ import annotations

import gzip
from pathlib import Path
import sqlite3

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "app/build/tmp/font-sources"
OUTPUT = ROOT / "app/src/main/res/font"
FONTS = [
    ("NotoSerifSC-variable.ttf", "holybooks_serif_sc.ttf", "HolyBooks Serif SC", "HolyBooksSerifSC"),
    ("NotoSansSC-variable.ttf", "holybooks_sans_sc.ttf", "HolyBooks Sans SC", "HolyBooksSansSC"),
    ("LXGWWenKai-Regular.ttf", "holybooks_reading_kai.ttf", "HolyBooks Reading Kai", "HolyBooksReadingKai"),
]


def corpus() -> str:
    database = sqlite3.connect(":memory:")
    database.deserialize(gzip.decompress((ROOT / "app/src/main/assets/library.db.bin").read_bytes()))
    text = [row[0] for row in database.execute("SELECT text FROM verses WHERE version_id IN (5, 9)")]
    text += [row[0] for row in database.execute("SELECT name_zh FROM books WHERE name_zh IS NOT NULL")]
    for resource in (ROOT / "app/src/main/res").glob("values*/*.xml"):
        text.append(resource.read_text(encoding="utf-8"))
    text.append("".join(chr(value) for value in range(0x20, 0x7F)))
    text.append("".join(chr(value) for value in range(0xA0, 0x100)))
    text.append("".join(chr(value) for value in range(0x2000, 0x2070)))
    text.append("".join(chr(value) for value in range(0x3000, 0x3030)))
    text.append("".join(chr(value) for value in range(0xFF00, 0xFF61)))
    return "\n".join(text)


def rename_font(font: TTFont, family: str, postscript: str) -> None:
    values = {
        1: family,
        3: f"{family} Regular 1.0",
        4: f"{family} Regular",
        6: f"{postscript}-Regular",
        16: family,
        17: "Regular",
    }
    names = font["name"]
    for record in list(names.names):
        if record.nameID in values:
            names.setName(values[record.nameID], record.nameID, record.platformID, record.platEncID, record.langID)


def main() -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    text = corpus()
    required_cjk = {char for char in text if "\u3400" <= char <= "\u9fff"}
    for source_name, output_name, family, postscript in FONTS:
        source = SOURCE / source_name
        if not source.exists():
            raise FileNotFoundError(f"Download the pinned source font first: {source}")
        font = TTFont(source, recalcTimestamp=False)
        if "fvar" in font:
            font = instantiateVariableFont(font, {"wght": 400}, inplace=True, updateFontNames=True)
        rename_font(font, family, postscript)
        options = subset.Options()
        options.name_IDs = ["*"]
        options.name_languages = ["*"]
        options.layout_features = ["*"]
        subsetter = subset.Subsetter(options=options)
        subsetter.populate(text=text)
        subsetter.subset(font)
        cmap = font.getBestCmap()
        missing = sorted(char for char in required_cjk if ord(char) not in cmap)
        if missing:
            raise RuntimeError(f"{source_name} misses {len(missing)} required CJK characters: {missing[:10]}")
        destination = OUTPUT / output_name
        font.save(destination)
        print(f"{destination.name}: {destination.stat().st_size:,} bytes, {len(cmap):,} glyphs")


if __name__ == "__main__":
    main()
