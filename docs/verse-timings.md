# Verse timings

HolyBooks highlights the current **verse** while a chapter is playing. The highlight is
driven by per-recording start times stored in the app, not by guessing from the text
length. KJV Kokoro (`kjv3b`) keeps the `verseStartMs` values in
`app/src/main/assets/kjv_audio_manifest.json`; the other recordings use one JSON file per
source in `app/src/main/assets/verse_timings/`.

## Bundled files

| Source | Recording | Timed verses | Indexed slots | Null slots | File |
| --- | --- | ---: | ---: | ---: | --- |
| `rock` | 和合本 · 磐石版 | 30,928 / 31,021 | 31,101 | 173 | `rock.json` |
| `shepherd` | 和合本 · 好牧人版 | 31,018 / 31,021 | 31,101 | 83 | `shepherd.json` |
| `music` | 和合本 · 音乐版 | 30,867 / 31,021 | 31,101 | 234 | `music.json` |
| `kjv_music` | KJV soft-music narration | 31,061 / 31,102 | 31,102 | 41 | `kjv_music.json` |
| `web` | David Williams WEB narration | 31,086 | 31,103 | 17 | `web.json` |

Every file has 1,189 chapters. The three Chinese Union sources contain 31,021 actual
verses; 80 verse numbers are absent from the source text in 61 chapters. Those numbers
still occupy a `null` slot so later verses keep their real numbers (for example Psalm 23
starts at index 0 and a gap never renumbers the following verse). `kjv_music` uses the
31,102 KJV verse slots. WEB has 31,103 slots after matching the app's verse numbering;
the 17 nulls are the checked omissions listed in `import_web_timings.py`.

`/ 31,02x` in the table counts actual verses; "Indexed slots" additionally includes
absent verse numbers. A null slot also marks a verse whose alignment confidence was too
low (omitted words, a truncated source recording, or heavy music/ASR mismatch). The app
keeps the previous highlight, or no highlight during an introduction, and resumes at the
next reliable verse. It never shifts later verse numbers.

## JSON format

```json
{"1:1":[6640,10060,18400],"1:2":[1200,null,5300]}
```

- Key: `bookId:chapter` (Protestant canon book number 1–66, chapter starting at 1).
- Value: milliseconds from the start of that chapter's MP3; element `i` is verse `i+1`.
- Values are integers, strictly increasing, and less than the audio duration when non-null.
- A leading null keeps highlighting off through the chapter heading or musical intro.
- Android `VerseTimings.kt` rejects malformed chapters (non-integer, non-increasing,
  negative, or all-null arrays) so one bad entry cannot break playback.

## Playback behavior

- The chapter play button starts an online source at the beginning of the chapter. The
  heading/music intro has no highlight; the first timed verse starts the highlight, and
  later verses follow their timestamps. Untimed verses are skipped without renumbering.
- Choosing “read from this verse” on a supported edition and online source starts the
  chapter online at that verse's timestamp. `OnlineChapterSpeaker` seeks with
  `SEEK_PREVIOUS_SYNC` before playback, so the first highlight is the chosen verse; later
  chapters continue from their beginnings. A verse whose slot is `null` has no reliable
  seek target.
- If the selected verse has no timing, the online request fails/times out, or the user
  selected “Device TTS”, playback falls back to the installed offline TTS voice starting
  from that verse. Quran editions and downloaded non-audio editions always use device TTS.

## How the timings were produced

### 1. Cache and verify recordings

`tools/cache_chapter_audio.py` resolves every chapter URL from the pinned manifests:

- CUV sources: `leiyinghanguang/bible-mp3-cn` at
  `c943bff3cd0e0b95d127915dc535cc0b7c914c8a` (Rock, Shepherd, Music).
- KJV soft music: `leiyinghanguang/kjv-music-audio` at
  `350546ea9868bbdeed34ea34ede0d8c965aa578e`.
- WEB: the `web-williams-ot-v1` / `web-williams-nt-v1` release assets checked by
  `import_web_timings.py --verify-recording`.

The 4,756 local MP3s used for alignment were verified against the Git blob SHA-1 and size
of the pinned trees (`4756/4756 checked, 0 failed`). Audio stays in a cache outside the
repository and is not committed.

### 2. Local timestamped transcription

`tools/transcribe_audio.py` runs SenseVoice (`sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17`,
`model.int8.onnx`) locally. It checks the SHA-256 of the model and `tokens.txt`, converts
the INT8 MatMul nodes for DirectML/ONNX Runtime, and batches 30-second windows with
1.5-second margins on both sides. Overlap margins are dropped when joining tokens, and
the last window is moved backwards so trailing verses are not cut off. `--cpu` selects
the CPU provider instead of DirectML.

Each `result/<source>/<book>_<chapter>.json` records `duration`, the MP3 `sha256`, and
`[millisecond, token]` pairs. These files are local working data and are not shipped.

### 3. Chapter-level alignment

`tools/align_verse_timings.py` reads the exact scripture text from
`app/src/main/assets/library.db.bin` and aligns the whole chapter's timestamped tokens
against the whole chapter's verse text:

- Chinese characters are converted one by one to pinyin syllables (`pypinyin`) so
  homophones and ASR substitutions do not shift the rest of the chapter.
- English is compared as lowercase letters; a spoken chapter/psalm heading is removed
  before alignment.
- Levenshtein opcodes are computed on the reversed chapter, preferring the last
  occurrence of repeated phrases. That keeps Psalm 119-style repeated wording in order and
  lets inserted/deleted words remain insertions/deletions instead of forcing a bad match.
- For Rock and Shepherd, the spoken Psalm superscription is skipped where the narrator
  omits it, matching the app text. Bracketed annotations in Song of Solomon are ignored
  for matching.
- A verse needs at least 38% of its letters/syllables aligned in order. Starts must be
  increasing and inside the audio duration; weak or invalid verses become `null` and are
  written to the local `review-<source>.json` for inspection.
- Timestamps are moved back by 80 ms (Chinese) or 90 ms (KJV) where possible, rounded to
  the nearest SenseVoice token boundary rather than used as raw token starts.

A full run (without `--partial`) checks every transcript's MP3 SHA-256 against the cached
file before accepting it. The committed files were produced by:

```powershell
python tools/align_verse_timings.py ../audio-cache --output app/src/main/assets/verse_timings
```

The full verification and alignment pass over all 4,756 files took about 20 seconds.
Output validation confirmed 1,189 chapters per source, no empty chapter, and strictly
increasing in-duration starts everywhere.

### WEB

`tools/import_web_timings.py` converts BibleText's WEB timing export (pinned revision
`a440e13b332d3202066a257442caf836b1473783`, pinned SHA-256) from seconds to milliseconds,
checks it verse by verse against the app's WEB text, merges the Psalm superscription into
verse 1, and applies the 17 hand-checked corrections for verses that are missing,
misplaced or read in the adjacent chapter. It also validates the total count (31,086
timed verses), chapter count (1,189) and monotonic ordering.

```powershell
python tools/import_web_timings.py app/src/main/assets/verse_timings/web.json --verify-recording
```

### Which source is which

| In-app source | Timings source |
| --- | --- |
| KJV Kokoro | `kjv_audio_manifest.json` (`verseStartMs`, existing upstream timestamps) |
| KJV soft music | `verse_timings/kjv_music.json` |
| WEB | `verse_timings/web.json` |
| 和合本 磐石版 (`rock`) | `verse_timings/rock.json` |
| 和合本 好牧人版 (`shepherd`) | `verse_timings/shepherd.json` |
| 和合本 音乐版 (`music`) | `verse_timings/music.json` |

## Reproducing from scratch

```powershell
python -m pip install numpy miniaudio kaldi-native-fbank onnx onnxruntime-directml pypinyin rapidfuzz
python tools/cache_chapter_audio.py --cache ../audio-cache
python tools/transcribe_audio.py ../audio-cache --model-dir ../sensevoice --workers 5
python tools/align_verse_timings.py ../audio-cache --output app/src/main/assets/verse_timings
```

`--model-dir` must contain `model.int8.onnx` and `tokens.txt` from
<https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17>.
If they are placed directly in the cache directory, omit `--model-dir`. Add `--cpu` if
DirectML is unavailable. `--output` is normally the path above; point it elsewhere for a
trial run. `--partial` skips the MP3 hash check and missing chapters and is only for
inspecting an in-progress cache.

To verify an existing cache without downloading:

```powershell
python tools/cache_chapter_audio.py --cache ../audio-cache --verify-only
```

## Known limitations

- Highlighting is per verse, not per word or per sentence inside a verse.
- A chapter's opening title/music stays unhighlighted until the first reliable verse.
- Music, unusual proper names, and differences between the recorded narration and the
  printed text can lower match confidence. Skipped verses are intentional; forcing them
  would risk highlighting the wrong verse.
- Some source recordings are themselves incomplete. For example, `kjv_music` Ezekiel 27
  (`26_027.mp3`) is only 84 seconds long and ends around verse 13, so the remaining verses
  are untimed and skipped. `music` has more weak matches (154) because of its musical
  background; `rock` and `shepherd` are above 99.7% coverage.
- The app ships only these small timing tables. Audio remains streamed from its original
  GitHub repositories and is not redistributed here.
