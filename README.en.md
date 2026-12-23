# <img src="docs/holy-books.png" alt="" width="44" height="44" align="absmiddle"> Holy Books — Bible & Quran Reader with Audio

[简体中文说明](README.md) · [Readable scripture texts](texts/) · [Download Android APK](https://github.com/leiyinghanguang/HolyBooks/releases/latest)

An Android scripture reader built with Kotlin and Jetpack Compose. Five Bible editions and three standalone Quran editions. Text, search, bookmarks and offline TTS work entirely offline; optional online chapter audio is available for KJV, WEB and Chinese Union, and Arabic Quran recitation by Saad Al-Ghamdi streams from MP3Quran. No ads, analytics or accounts.

## Editions

### Bible

- King James Version (KJV, 1769)
- American Standard Version (ASV, 1901)
- World English Bible (WEB)
- Young's Literal Translation (YLT, 1898)
- Chinese Union Version, Simplified (1919)

### Quran

- **Arabic Uthmani original** — Tanzil v1.1; 114 surahs and 6,236 verses preserved verbatim, with no bracketed annotations added.
- **DeepSeek Flash 2 Chinese** — 6,236 verses. [Revision r7](texts/quran-deepseek-flash-2-zh.txt) updates 134 verses in 39 surahs, including wording about associating others with God and the Chinese name for Ezra in 9:30. [Previous Chinese text](texts/history/quran-deepseek-flash-2-zh-r6.txt).
- **DS V4 Pro English** — 6,236 verses. [Revision r2](texts/quran-ds-v4-pro-en.txt) updates only 2:61, 2:108, 20:77 and 38:14. The English recordings now include those revisions. If you saved older recordings, remove and download surahs 2, 20 and 38 again for each voice you use.

Each Quran edition has its own reading interface, search index, bookmarks and speech language. The Chinese and English editions do not display Arabic chapter names. The Arabic edition uses an Arabic interface and right-to-left layout. The English edition uses English chapter names, not transliterated Arabic titles.

The **[texts directory](texts/)** contains all eight editions as readable UTF-8 text files. See [texts/README.md](texts/README.md) for formats, sources and rights notices.

## Features

- Edition-specific English, Simplified Chinese, Traditional Chinese and Arabic interfaces
- A clearly marked translate icon and edition/language switcher on the reading home screen
- Each cold launch opens the edition picker and highlights the last selection. Returning from the background keeps the current screen.
- Long-press a verse and tap the other end of the passage, or switch to **One by one** for non-adjacent verses. Highlight, clear, bookmark or copy the selection.
- Chapter numbers distinguish bookmarks, notes and highlights. **Show notes** opens a column beside the text. Tap a note to find the verse, or the pencil to edit it.
- In automatic language mode, the edition picker starts in the phone's default language (English, Simplified Chinese, Traditional Chinese or Arabic; other languages fall back to English). After an edition is selected, both the picker and reader follow that edition's language. Section headings use only the active language instead of bilingual labels, with no globe icon before them, while edition names keep their native names. No copyright/source subtitles or footer text in the picker.
- Full-text search, including Chinese character search and Arabic normalization
- Offline chapter and verse reading using installed Android text-to-speech voices
- Optional online chapter audio: verse highlighting for both KJV recordings, David Williams' WEB narration and three Chinese Union recordings
- Quran audio: the Arabic edition defaults to Saad Al-Ghamdi's MP3Quran recitation with ayah highlighting; the Chinese and English translations default to device TTS and can optionally play the same Arabic recitation. Chinese recordings must match the r7 text. Once available, select **Check for online narration** to get the [voice packs](https://github.com/leiyinghanguang/quran-audio). Each voice requires a validated manifest for all 114 surahs and 6,236 ayahs.
- Clear fallback to offline TTS when online audio fails, resuming at the verse that was playing rather than the verse originally selected
- Pause, resume and stop controls; while playing, a follow toggle at the far right (end side in RTL) highlights and reveals the current verse, and the separate stop icon is no longer shown (pause, Back or the back gesture stops playback)
- Bookmarks, notes, persistent text-size and font-family settings, light and dark themes
- Bundled Noto Serif SC, Noto Sans SC and a renamed LXGW WenKai reading subset for visibly distinct Chinese typography
- Choose and manage editions in the same list. Names, badges and the current edition's glow stay in place as visibility and lock icons appear.
- Tap a card to change its visibility without moving it. Done and Back collapse hidden cards. Reopen management to restore them below the visible editions.
- Search installed and 141 downloadable editions from the toolbar. Downloads highlight in place. Leaving search or the download list returns you to your previous position in the picker.
- User-selected downloads show transfer/import progress and become fully offline editions with search, bookmarks and TTS
- New Testament-only, Old Testament-only and incomplete sources are labelled before download; text rights remain with their publishers
- Verse numbers scale with the body text; Quran lists show surah numbers and numbered reader titles
- Chinese Quran person names use Chinese Union Bible equivalents where a clear correspondence exists
- Copy and share individual verses
- Optional parallel reading with a separate switch for alternating voices and verse repetition
- Independent listening progress, recording previews, offline downloads, playback rate and sleep timer
- Chapter plans, reference lookup, study guides, range highlights and illustrated verse cards
- Manual JSON backup and merge for notes, highlights and bookmarks
- Optional network access for selected editions, audio, previews and voice checks

Debug builds use a separate preview app ID and keep their own data. See the [Android guide in Chinese](docs/reading-listening.md).

## Audio and offline speech

KJV, WEB and Chinese Union chapter playback streams directly from GitHub by default, and the Arabic Quran edition streams Saad Al-Ghamdi's recitation from MP3Quran. The bottom audio-source menu selects a source or device TTS. Starting from a selected verse seeks the online recording to that verse's timestamp and continues with highlighting. If the verse has no reliable timing, online playback fails, or device TTS is selected, the app falls back to an installed offline voice; a failure during chapter playback resumes at the verse that was playing, not at the originally selected verse. Audio is not bundled in the APK and playback makes no runtime GitHub or MP3Quran API calls.

Sources are [upverse-audio](https://github.com/leiyinghanguang/upverse-audio) (`current.json` → `kjv3b`, including verse timestamps), [kjv-music-audio](https://github.com/leiyinghanguang/kjv-music-audio) (experimental KJV soft-music narration), [bibletext-audio](https://github.com/leiyinghanguang/bibletext-audio) (David Williams' public-domain WEB narration, 1,189 chapters), [bible-mp3-cn](https://github.com/leiyinghanguang/bible-mp3-cn) (Rock, Shepherd and Music), and [MP3Quran](https://mp3quran.net) (Saad Al-Ghamdi Arabic Quran recitation, `server7.mp3quran.net/s_gmd/`, 114 surahs and 6,236 ayah starts). Online playback connects to `raw.githubusercontent.com`; WEB and optional Quran translation narration also use `github.com` and `release-assets.githubusercontent.com`; Quran recitation uses `server7.mp3quran.net`. GitHub and MP3Quran may log requests under their own policies. Each recording has its own [verse timings](docs/verse-timings.md) in the app. The highlight starts after the introduction. The 255 recovered starts and 62 corrected neighbouring starts leave 48 gaps in the original chapter files. The playback queue covers 33 using complete chapters from another recording of the same translation, 12 by linking to another file from the same recording, and three WEB gaps using an installed English voice. Playback returns to the original recording after the passage. See the [WEB data attribution](app/src/main/assets/WEB_TIMINGS_NOTICE.txt).

For offline speech, the app selects an installed **offline** voice matching the edition's language. A suitable English, Chinese or Arabic voice must already be available on the device. If no such voice is available, the app shows a clear message. Install or enable voices in the device's text-to-speech settings; menu names vary by manufacturer.

## Android build

Open this directory in Android Studio, or use JDK 17+ and Android SDK Platform 36:

```powershell
$env:ANDROID_HOME = "C:\path\to\Android\Sdk"
.\gradlew.bat assembleDebug
```

Version `0.8.14` (`versionCode = 67`) requires Android 8.0 (API 26) or later. Release builds enable R8 minification/obfuscation and resource shrinking.

### Release signing key location

Release packages use `upload-keystore.jks` from the private repository **[HolyBooks-signing-backup](https://github.com/leiyinghanguang/HolyBooks-signing-backup)**. Authorized maintainers obtain the keystore, signing parameters and public `upload_certificate.pem` from that repository, configure them in the Git-ignored local `signing/` directory and `keystore.properties`, then run `.\gradlew.bat assembleRelease`.

This private repository is the signing-key location for release builds. Never commit private keys, passwords or local signing configuration to the main `HolyBooks` repository or public documentation. After every release build, use `apksigner verify --print-certs` to confirm that the APK certificate matches `upload_certificate.pem` from the backup repository.

Android packages `app/src/main/assets/library.db.xz` (about 8.86 MiB). On a fresh install, a bronze altar with animated flames appears below the opening motto during offline extraction and search indexing. Upgrading from an older library rebuilds the index and keeps reading positions, bookmarks and notes. All 234 illustrations are available offline in WebP format. New Jerusalem retains its original dimensions of 1106 × 1422 pixels. The other illustrations have a maximum long edge of 512 pixels.

The full gzip library, `library.db.bin`, remains available for iOS and content tools. Gradle excludes it from the APK and app bundle. The original Arabic and both supplied translations are preserved verbatim.

## iOS status

The repository includes a native SwiftUI iPhone project under [`ios/`](ios/), sharing the same verified offline library, search, bookmarks and system speech. **An installable iOS IPA cannot be produced on Windows alone.** A macOS/Xcode build and appropriate Apple signing or TestFlight distribution are required. A simulator `.app` or unsigned archive is not an installable iPhone package.

See [ios/README.md](ios/README.md) for build and signing instructions.


## Rebuild and validate

The builder reads both Quran translations from `texts/`. Keep the original eBible files, `tanzil.xml` and auxiliary surah-name metadata in `.sources/`. Full validation also uses the original `DS V4 Pro-english.txt` to verify the four changes since r1.

```powershell
python tools/build_library_db.py .sources app/src/main/assets
python tools/validate_library.py .
```

The validator compares every Arabic verse with Tanzil, checks every verse of both supplied translations against the source files, verifies stable edition codes and revision metadata, compares every 50-row search page with the complete ordered result, and verifies SQLite integrity. Historical fingerprints are used only to identify old snapshots; the retired DS V4 Pro Chinese translation is not a selectable edition.

Use Python 3.11 or later to rebuild both library assets. Run `python tools/validate_library.py . --packaged-only` to compare the two files and check the rebuilt search results without the original source files.

When the content changes, update `user_version` and `content_version` in the builder, `LibraryInstaller.VERSION` on Android and `bundledVersion` on iOS. Library version 12 records stable edition codes, revision dates and notes. Internal version id 7 remains permanently retired for `quran_ds_zh`; the current Flash 2 text uses id 9. Bookmark state, note text and saved verse snapshots live in the separate user database and migrate in one transaction without clearing the old records.

## Rights and release signing

Bible and Arabic Quran source notices are listed in [texts/README.md](texts/README.md). The supplied Chinese and English translation files do not state their origin or redistribution licence. Verify those rights before commercial or public distribution.

Online audio is not redistributed in this repository or APK. KJV uses the UpVerse repository's Kokoro-82M AI speech (not a human recording); WEB uses David Williams' public-domain narration; Chinese Union uses `bible-mp3-cn`; Arabic Quran recitation uses MP3Quran's Saad Al-Ghamdi recording, subject to MP3Quran's terms and the reciter's rights. The experimental KJV soft-music source is derived from `otseng/UniqueBible_MP3_KJV_soft_music`; its upstream recording/music license is unspecified and redistribution permission remains unconfirmed. Forking does not change audio rights, so upstream recording permissions must still be confirmed before commercial redistribution.

The bundled reading fonts are subsets of Noto Serif SC, Noto Sans SC and LXGW WenKai v1.530 under SIL OFL 1.1. The WenKai subset is internally renamed `HolyBooks Reading Kai` to respect its Reserved Font Name condition. See `tools/build_reading_fonts.py` and `docs/font-licenses/`.

The pinned remote catalog comes from the owner's fork of `thiagobodruk/bible`. Downloads are imported into a separate local database with an FTS4 index, leaving bundled scripture and bookmarks unchanged. The upstream MIT license covers its tooling and structure, not every Bible text.

Local signing keys and passwords under `signing/`, the original `.sources/` working directory, and generated packages are excluded from the main repository. The authorized release-key backup is stored in the private [HolyBooks-signing-backup](https://github.com/leiyinghanguang/HolyBooks-signing-backup) repository. A replacement key cannot be used to update an already published app without following the store's key-recovery process.
