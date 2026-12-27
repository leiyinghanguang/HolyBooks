# <img src="docs/holy-books.png" alt="" width="44" height="44" align="absmiddle"> Holy Books — Bible & Quran Reader with Audio

[简体中文说明](README.md) · [Readable scripture texts](texts/) · [Download Android APK](https://github.com/leiyinghanguang/HolyBooks/releases/latest)

An Android scripture reader built with Kotlin and Jetpack Compose. Five Bible editions and five standalone Quran editions. Text, search, bookmarks and offline TTS work entirely offline; optional online chapter audio is available for all five bundled Bible editions, and Arabic Quran recitation by Saad Al-Ghamdi streams from MP3Quran. No ads, analytics or accounts.

**New in Android 0.8.18** — Open **Quran · English Literal Draft** to read the new English translation. Compare it verse by verse with Arabic, either Chinese edition or DS V4 Pro English. Notes, bookmarks and reading positions remain separate for each edition.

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
- **[Chinese literal draft](texts/quran-literal-zh.txt)** (`quran_literal_zh`, r1) covers 114 surahs and 6,236 verses. AI translated it from the Tanzil Uthmani 1.1 Arabic text, consulting the earlier Chinese translation. **This first draft awaits review.** Check the wording against the Arabic. The draft uses Android text-to-speech for Chinese and has no dedicated recording.
- **[English Literal Draft](texts/quran-literal-en.txt)** (`quran_literal_en`, r1) covers 114 surahs and 6,236 verses. This new AI translation follows the Tanzil Uthmani 1.1 Arabic text and uses familiar English biblical names where applicable. It awaits review. Compare it with Arabic when checking the wording. English playback uses device speech.
- **DS V4 Pro English** — 6,236 verses. [Revision r2](texts/quran-ds-v4-pro-en.txt) updates only 2:61, 2:108, 20:77 and 38:14. The English recordings now include those revisions. If you saved older recordings, remove and download surahs 2, 20 and 38 again for each voice you use.

Each Quran edition has its own reading interface, search index, bookmarks and speech language. The Chinese and English editions do not display Arabic chapter names. The Arabic edition uses an Arabic interface and right-to-left layout. The English edition uses English chapter names, not transliterated Arabic titles.

The **[texts directory](texts/)** contains all ten editions as readable UTF-8 text files. See [texts/README.md](texts/README.md) for formats, sources and rights notices.

## Features

- Edition-specific English, Simplified Chinese, Traditional Chinese and Arabic interfaces
- A clearly marked translate icon and edition/language switcher on the reading home screen
- Each cold launch opens the edition picker and highlights the last selection. Returning from the background keeps the current screen.
- Long-press a verse and tap the other end of the passage, or switch to **One by one** for non-adjacent verses. Highlight, clear, bookmark or copy the selection.
- Chapter numbers distinguish bookmarks, notes and highlights. **Show notes** opens a column beside the text. Tap a note to find the verse, or the pencil to edit it.
- In automatic language mode, the edition picker starts in the phone's default language (English, Simplified Chinese, Traditional Chinese or Arabic; other languages fall back to English). After an edition is selected, both the picker and reader follow that edition's language. Section headings use only the active language instead of bilingual labels, with no globe icon before them, while edition names keep their native names. No copyright/source subtitles or footer text in the picker.
- Full-text search with Chinese character search and Arabic normalization. Open a verse and go back to the same spot in the results.
- Offline chapter and verse reading using installed Android text-to-speech voices
- All five built-in Bibles offer chapter recordings and verse highlighting. [ASV with Aiden and YLT with Ryan](https://github.com/leiyinghanguang/bibletext-audio/releases/tag/asv-aiden-ylt-ryan-v1) use Qwen3-TTS. Device speech remains available.
- The Arabic Quran uses Saad Al-Ghamdi’s recitation. All four translations default to device speech and also offer Arabic recitation. Serena and Uncle_Fu read the DeepSeek Flash 2 Chinese edition (r7). Aiden, Ryan and Serena read the DS V4 Pro English edition (r2). Each [translation voice](https://github.com/leiyinghanguang/quran-audio) has a built-in timing index covering 114 surahs and 6,236 ayahs.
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

All five Bible editions use GitHub chapter recordings by default. ASV and YLT fetch and verify just the requested chapter from a stored ZIP entry. The Arabic Quran uses MP3Quran. Use the bottom audio menu to select a recording or device speech. Playback follows the verse timestamps and can resume with an installed offline voice on failure. The APK includes indexes and timings. Recordings are fetched when played or saved offline.

Sources are [upverse-audio](https://github.com/leiyinghanguang/upverse-audio) (`current.json` → `kjv3b`, including verse timestamps), [kjv-music-audio](https://github.com/leiyinghanguang/kjv-music-audio) (experimental KJV soft-music narration), [bibletext-audio](https://github.com/leiyinghanguang/bibletext-audio) (WEB by David Williams, ASV by Aiden and YLT by Ryan, 1,189 chapters each), [bible-mp3-cn](https://github.com/leiyinghanguang/bible-mp3-cn) (Rock, Shepherd and Music), and [MP3Quran](https://mp3quran.net) (Saad Al-Ghamdi Arabic Quran recitation, `server7.mp3quran.net/s_gmd/`, 114 surahs and 6,236 ayah starts). Online playback connects to `raw.githubusercontent.com`; ASV, YLT, WEB and optional Quran translation narration also use `github.com` and `release-assets.githubusercontent.com`; Quran recitation uses `server7.mp3quran.net`. GitHub and MP3Quran may log requests under their own policies. Each recording has its own [verse timings](docs/verse-timings.md) in the app. The highlight starts after the introduction. The 255 recovered starts and 62 corrected neighbouring starts leave 48 gaps in the original chapter files. The playback queue covers 33 using complete chapters from another recording of the same translation, 12 by linking to another file from the same recording, and three WEB gaps using an installed English voice. Playback returns to the original recording after the passage. See the [WEB data attribution](app/src/main/assets/WEB_TIMINGS_NOTICE.txt).

For offline speech, the app selects an installed **offline** voice matching the edition's language. A suitable English, Chinese or Arabic voice must already be available on the device. If no such voice is available, the app shows a clear message. Install or enable voices in the device's text-to-speech settings; menu names vary by manufacturer.

## Android build

Open this directory in Android Studio, or use JDK 17+ and Android SDK Platform 36:

```powershell
$env:ANDROID_HOME = "C:\path\to\Android\Sdk"
.\gradlew.bat assembleDebug
```

Version `0.8.18` (`versionCode = 71`) requires Android 8.0 (API 26) or later. Release builds enable R8 minification/obfuscation and resource shrinking.

### Release signing key location

Release packages use `upload-keystore.jks` from the private repository **[HolyBooks-signing-backup](https://github.com/leiyinghanguang/HolyBooks-signing-backup)**. Authorized maintainers obtain the keystore, signing parameters and public `upload_certificate.pem` from that repository, configure them in the Git-ignored local `signing/` directory and `keystore.properties`, then run `.\gradlew.bat assembleRelease`.

This private repository is the signing-key location for release builds. Never commit private keys, passwords or local signing configuration to the main `HolyBooks` repository or public documentation. After every release build, use `apksigner verify --print-certs` to confirm that the APK certificate matches `upload_certificate.pem` from the backup repository.

Android packages `app/src/main/assets/library.db.xz`. On a fresh install, a bronze altar with animated flames appears below the opening motto during offline extraction and search indexing. Upgrading from an older library rebuilds the index and keeps reading positions, bookmarks and notes. All 234 illustrations are available offline in WebP format. New Jerusalem retains its original dimensions of 1106 × 1422 pixels. The other illustrations have a maximum long edge of 512 pixels.

The full gzip library, `library.db.bin`, remains available for iOS and content tools. Gradle excludes it from the APK and app bundle. The library contains the Arabic text and all four translations.

## iOS status

The repository includes a native SwiftUI iPhone project under [`ios/`](ios/), sharing the same verified offline library, search, bookmarks and system speech. **An installable iOS IPA cannot be produced on Windows alone.** A macOS/Xcode build and appropriate Apple signing or TestFlight distribution are required. A simulator `.app` or unsigned archive is not an installable iPhone package.

See [ios/README.md](ios/README.md) for build and signing instructions.


## Rebuild and validate

The builder reads all four Quran translations from `texts/`. Keep the original eBible files, `tanzil.xml` and auxiliary surah-name metadata in `.sources/`. Full validation also uses the original `DS V4 Pro-english.txt` to verify the four changes since r1.

```powershell
python tools/build_library_db.py .sources app/src/main/assets
python tools/validate_library.py .
```

The validator compares every Arabic verse with Tanzil, checks the 24,944 translated verses against their respective source files, verifies stable edition codes and revision metadata, compares every 50-row search page with the complete ordered result, and verifies SQLite integrity. These checks verify the imported data. Reviewing the meaning of the translations is a separate task. The app uses historical fingerprints to identify old snapshots. The retired DS V4 Pro Chinese translation remains unavailable for selection.

Use Python 3.11 or later to rebuild both library assets. Run `python tools/validate_library.py . --packaged-only` to compare the two files and check the rebuilt search results without the original source files.

When the content changes, update `user_version` and `content_version` in the builder, `LibraryInstaller.VERSION` on Android and `bundledVersion` on iOS. The library records stable edition codes, revision dates and notes. Internal version ID 7 remains retired for `quran_ds_zh`. DeepSeek Flash 2 Chinese uses ID 9 and the Chinese and English literal drafts use IDs 10 and 11 respectively. Bookmark state, note text and saved verse snapshots live in the separate user database and migrate in one transaction without clearing the old records.

## Rights and release signing

Bible and Arabic Quran source notices are listed in [texts/README.md](texts/README.md). The supplied DeepSeek Flash 2 Chinese and DS V4 Pro English files do not state their origin or redistribution licence. The Chinese and English literal drafts are AI translations based on Tanzil Uthmani 1.1 with reference to existing texts. Check redistribution rights for each edition before commercial or public distribution.

Online audio is not redistributed in this repository or APK. KJV uses the UpVerse repository's Kokoro-82M AI speech (not a human recording); WEB uses David Williams' public-domain narration; Chinese Union uses `bible-mp3-cn`; Arabic Quran recitation uses MP3Quran's Saad Al-Ghamdi recording, subject to MP3Quran's terms and the reciter's rights. The experimental KJV soft-music source is derived from `otseng/UniqueBible_MP3_KJV_soft_music`; its upstream recording/music license is unspecified and redistribution permission remains unconfirmed. Forking does not change audio rights, so upstream recording permissions must still be confirmed before commercial redistribution.

The bundled reading fonts are subsets of Noto Serif SC, Noto Sans SC and LXGW WenKai v1.530 under SIL OFL 1.1. The WenKai subset is internally renamed `HolyBooks Reading Kai` to respect its Reserved Font Name condition. See `tools/build_reading_fonts.py` and `docs/font-licenses/`.

The pinned remote catalog comes from the owner's fork of `thiagobodruk/bible`. Downloads are imported into a separate local database with an FTS4 index, leaving bundled scripture and bookmarks unchanged. The upstream MIT license covers its tooling and structure, not every Bible text.

Local signing keys and passwords under `signing/`, the original `.sources/` working directory, and generated packages are excluded from the main repository. The authorized release-key backup is stored in the private [HolyBooks-signing-backup](https://github.com/leiyinghanguang/HolyBooks-signing-backup) repository. A replacement key cannot be used to update an already published app without following the store's key-recovery process.
