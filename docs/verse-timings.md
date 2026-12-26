# Verse timings

HolyBooks highlights the current **verse** while a chapter is playing. The highlight is
driven by per-recording start times stored in the app, not by guessing from the text
length. KJV Kokoro (`kjv3b`) keeps the `verseStartMs` values in
`app/src/main/assets/kjv_audio_manifest.json`; the other recordings use one JSON file per
source in `app/src/main/assets/verse_timings/`.

## Bundled files

| Source | Recording | Timed verses | Indexed slots | Null slots | File |
| --- | --- | ---: | ---: | ---: | --- |
| `rock` | 和合本 · 磐石版 | 31,019 / 31,021 | 31,101 | 82 | `rock.json` |
| `shepherd` | 和合本 · 好牧人版 | 31,018 / 31,021 | 31,101 | 83 | `shepherd.json` |
| `music` | 和合本 · 音乐版 | 31,020 / 31,021 | 31,101 | 81 | `music.json` |
| `kjv_music` | KJV soft-music narration | 31,072 / 31,102 | 31,102 | 30 | `kjv_music.json` |
| `web` | David Williams WEB narration | 31,086 / 31,098 | 31,103 | 17 | `web.json` |
| `asv` | ASV · Aiden (Qwen3-TTS) | 31,086 / 31,086 | 31,102 | 16 | `asv.json` |
| `ylt` | YLT · Ryan (Qwen3-TTS) | 31,102 / 31,102 | 31,102 | 0 | `ylt.json` |

### ASV and YLT

The 16 empty ASV source slots are silent. The next verse keeps its printed number.
The [original MP3s](https://github.com/leiyinghanguang/bibletext-audio/releases/tag/asv-aiden-ylt-ryan-v1)
are stored without recompression in ZIP volumes. Each chapter has a distinct cache key.
Both online listening and offline downloads request its exact byte range and verify the
response range, size and SHA-256 before playback. The two most recent chapters can be
reused during verse repetition and parallel reading. The permanent offline library is separate.

To rebuild the release from the narration output, run
`python tools/package_english_audio.py PATH_TO_TTS_DIRECTORY EMPTY_RELEASE_DIRECTORY`.
It checks the text hash against the Android library before generating the packaged indexes
and copies each recording unchanged. The app also includes the five Quran translation
timing manifests in `assets/quran_voices/` for first use without a network lookup.

### Timing gaps

Every file has 1,189 chapters. The three Chinese Union sources contain 31,021 actual
verses; 80 verse numbers are absent from the source text in 61 chapters. Those numbers
still occupy a `null` slot so later verses keep their real numbers (for example Psalm 23
starts at index 0 and a gap never renumbers the following verse). `kjv_music` uses the
31,102 KJV verse slots. WEB has 31,103 slots after matching the app's verse numbering;
the 17 nulls include five blank text entries and 12 gaps in the corresponding chapter files.

`/ 31,02x` in the table counts actual verses; "Indexed slots" additionally includes
absent verse numbers. A null slot also marks a verse whose alignment confidence was too
low (omitted words, a truncated source recording, or heavy music/ASR mismatch). The playback plan handles known missing passages separately. An unknown gap keeps the
previous highlight until the next reliable start. Verse numbers never shift.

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
  later verses follow their timestamps. The queue uses the repairs described below.
- Choosing “read from this verse” on a supported edition and online source starts the
  chapter online at that verse's timestamp. `OnlineChapterSpeaker` seeks with
  `SEEK_PREVIOUS_SYNC` before playback, so the first highlight is the chosen verse; later
  chapters continue from their beginnings. A verse whose slot is `null` has no reliable
  seek target in that chapter file. The queue resolves known gaps before seeking.
- If no recording contains a known timing for the selected verse, the online request fails/times out, or the user
  selected “Device TTS”, playback falls back to the installed offline TTS voice starting
  from that verse. An online failure during chapter playback resumes offline speech at the
  verse that was playing; only a failure before the first successful seek uses the
  originally requested verse. Downloaded non-audio editions always use device TTS.
- The Arabic Quran edition defaults to the Saad Al-Ghamdi recitation from MP3Quran, with
  ayah highlighting. Chinese and English Quran translations default to device TTS and can
  optionally play the same Arabic recitation instead; the translation text stays visible
  while the Arabic ayah is highlighted. The audio menu can also check for translated
  narration from [quran-audio](https://github.com/leiyinghanguang/quran-audio). The app
  fetches a timing manifest only when asked. It validates its edition, voice, file names
  and all 114 surahs against the bundled ayah counts, then caches the manifest locally.
  The v1 release uses `manifest-{pack}.json` and `quran-{pack}-{surah:03d}.mp3`.
  Chinese supports `zh_serena` and `zh_unclefu`. English supports `en_aiden`,
  `en_ryan` and `en_serena`. A voice appears only after its own manifest passes validation.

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

### 4. Recovered timings

The first chapter-level pass left 303 text-bearing verses untimed across the six Bible
sources: 250 CUV verses (`rock` 93, `shepherd` 3, `music` 154; the larger raw null counts
also include CUV verse numbers that have no text), 12 WEB verses and 41 KJV soft-music
verses. After auditing the recordings, `tools/apply_recovered_timings.py` applies
`tools/recovered_timings.json` to `rock.json`, `shepherd.json`, `music.json` and
`kjv_music.json`:

- 255 previously untimed verses receive a start: 91 in `rock`, 153 in `music`, and 11 in
  `kjv_music` (Shepherd's three missing verses are not recoverable from its recording).
- 62 existing starts next to those gaps are corrected (27 `rock`, 28 `music`, 1
  `shepherd`, 6 `kjv_music`), generally moving them earlier by 0.3–7.5 seconds to the true
  verse onset.
- For the three CUV sources, the gap around each missing verse was transcribed again with
  three SenseVoice variants (original, light denoise and ITN), the matching first syllables
  of the target verse were compared against the transcript, and a start was accepted only
  when independent variants agreed. A small set of difficult boundaries was checked
  against the waveform and neighbouring verses.
- For `kjv_music`, the affected chapters were transcribed with `faster-whisper` (`base.en`,
  word timestamps), aligned against the KJV text, and checked against the pause structure
  and neighbouring SenseVoice timings. This recovered 1 Chronicles 6:7–8 and 20–27, all of
  chapter 10:23's remaining verses, and corrected nearby starts in 10:23, 13:6 and 26:28.
- The script is idempotent, rejects out-of-range or non-monotonic results, and must be run
  after any future full alignment pass.

```powershell
python tools/apply_recovered_timings.py
```

After this pass the six Bible sources have 48 text-bearing verses without a start out of
186,365: WEB 12, KJV soft music 30, `rock` 2, `shepherd` 3 and `music` 1. The remaining
gaps are directly attributable to the source recordings:

- CUV: `rock` Exodus 16:36 and 1 Chronicles 22:1, `shepherd` Exodus 16:36, Joshua 7:1 and
  1 Chronicles 22:1, and `music` 1 Chronicles 22:1 are omitted or read in an adjacent
  chapter.
- `kjv_music`: Ezekiel 27:13–36 is cut off by the 84-second source file; Ezekiel 28:14–15,
  2 Kings 12:14 and 18, Proverbs 23:9, and Isaiah 49:22 are omitted from the narration.
- WEB: the 12 entries in `CORRECTIONS` in `tools/import_web_timings.py` are omitted from,
  or read in another chapter of, the David Williams recording.

### Resolving the 48 gaps during playback

The tables above describe the original files. [PlaybackPlan](../app/src/main/java/com/kjvbible/reader/data/PlaybackPlan.kt)
builds the same ordered queue for direct verse selection and continuous playback.

- **33 gaps** use complete chapters from another recording of the same translation.
  KJV soft music switches to Kokoro for 2 Kings 12, Proverbs 23, Isaiah 49 and Ezekiel
  27–28. Rock and Shepherd use Music for Exodus 16. Shepherd uses Rock for Joshua 7.
  The status bar shows the actual source. The next unaffected chapter returns to the
  chosen voice.
- **12 gaps** use the same narrator in a different file. In all three CUV sources,
  1 Chronicles 22:1 ends chapter 21. WEB Mark 9:1 and John 8:1 end the preceding
  files. Romans 14:24–26 is recorded at the end of chapter 16. In 2 Corinthians,
  1:21–24 starts the chapter 2 file. Segment boundaries keep the printed order and
  prevent duplicate playback. The offsets come from the corresponding audio and
  pauses and must be checked again if a recording changes.
- **3 gaps** use installed English speech for WEB Exodus 18:27, Ezekiel 22:22
  and Acts 3:9. Exodus 18:26 also uses speech because its recording cuts off mid-verse.
  If speech is unavailable, the player warns the listener, retains the available audio
  and continues from the next recorded passage. A stop or a new selection cancels
  pending playback.

The queue tests check ordered coverage of all 186,365 text-bearing entries across six
sources. This counts the playback plan including device speech. It does not measure
the accuracy of every spoken onset.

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
| KJV soft music | `verse_timings/kjv_music.json` + `tools/recovered_timings.json` |
| WEB | `verse_timings/web.json` |
| 和合本 磐石版 (`rock`) | `verse_timings/rock.json` + `tools/recovered_timings.json` |
| 和合本 好牧人版 (`shepherd`) | `verse_timings/shepherd.json` + `tools/recovered_timings.json` |
| 和合本 音乐版 (`music`) | `verse_timings/music.json` + `tools/recovered_timings.json` |
| 古兰经阿拉伯语 (`quran_ar`, MP3Quran) | `quran_audio_manifest.json` (`verseStartMs`) |

### Quran audio (MP3Quran)

`app/src/main/assets/quran_audio_manifest.json` stores the start time of every ayah for
the Saad Al-Ghamdi recitation (`saad-ghamdi/r1`) on MP3Quran's `server7.mp3quran.net/s_gmd/`
chapter streams. `tools/build_quran_audio_manifest.py` builds it from the MP3Quran v4 API:
it checks the base URL and file naming, verifies that every surah has byte-range MP3
streams, skips ayah 0 (the unnumbered basmala introduction), uses the first reading when an
ayah is repeated, checks the 6,236 ayah count and CUV-independent Quran text numbering,
and rejects missing, negative, non-increasing or out-of-duration starts. There are 114
surahs and 6,236 timed ayahs. The API is only contacted by the build tool; the app reads
the bundled manifest and streams directly from `server7.mp3quran.net`. The Quran
recitation is not included in the APK.

## Reproducing from scratch

```powershell
python -m pip install numpy miniaudio kaldi-native-fbank onnx onnxruntime-directml pypinyin rapidfuzz
python tools/cache_chapter_audio.py --cache ../audio-cache
python tools/transcribe_audio.py ../audio-cache --model-dir ../sensevoice --workers 5
python tools/align_verse_timings.py ../audio-cache --output app/src/main/assets/verse_timings
python tools/apply_recovered_timings.py
python tools/build_quran_audio_manifest.py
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
- Raw in-file coverage is 99.974% (186,317 of 186,365 text-bearing entries). Complete
  playback of the three missing WEB passages requires an installed English voice.
- The app ships only these small timing tables. Audio remains streamed from its original
  GitHub repositories or MP3Quran and is not redistributed here.
