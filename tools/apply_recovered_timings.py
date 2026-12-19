#!/usr/bin/env python3
"""Re-apply checked timings recovered after the 0.7.0 alignment audit.

The initial chapter-level alignment left some verses weak around audio gaps.
Overrides for the Chinese Union sources (rock, shepherd, music) were recovered
by re-running timestamped transcription over the affected gap (original,
denoised and ITN variants) and accepting only matching onsets that agree across
variants, with difficult boundaries checked against the waveform. The
kjv_music entries come from faster-whisper word timestamps on the affected
chapters, checked against pauses and neighbouring verses. Run after
align_verse_timings.py so a future full alignment keeps these corrections.
"""
import argparse
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets/verse_timings"
DEFAULT_OVERRIDES = Path(__file__).resolve().parent / "recovered_timings.json"


def apply(source: str, table: dict, overrides: dict) -> tuple[int, int]:
    filled = corrected = 0
    for key, verses in overrides.get(source, {}).items():
        if key not in table:
            raise ValueError(f"Unknown chapter {source} {key}")
        row = table[key]
        for verse, timestamp in verses.items():
            index = int(verse) - 1
            if not 0 <= index < len(row) or not isinstance(timestamp, int) or timestamp < 0:
                raise ValueError(f"Invalid override {source} {key}:{verse}={timestamp}")
            if row[index] is None:
                filled += 1
            elif row[index] != timestamp:
                corrected += 1
            row[index] = timestamp
        present = [value for value in row if value is not None]
        if present != sorted(set(present)):
            raise ValueError(f"Non-monotonic timings after override in {source} {key}")
    return filled, corrected


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--timings-dir", type=Path, default=ASSETS)
    parser.add_argument("--overrides", type=Path, default=DEFAULT_OVERRIDES)
    args = parser.parse_args()
    overrides = json.loads(args.overrides.read_text(encoding="utf-8"))
    for source, chapters in overrides.items():
        path = args.timings_dir / f"{source}.json"
        table = json.loads(path.read_text(encoding="utf-8"))
        filled, corrected = apply(source, table, overrides)
        path.write_text(json.dumps(table, separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")
        print(f"{source}: {len(chapters)} chapters, filled {filled}, corrected {corrected}")


if __name__ == "__main__":
    main()
