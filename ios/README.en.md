# iPhone / iOS

[简体中文说明](README.md)

## Status

This directory contains a **native SwiftUI iPhone app**, sharing the Android scripture content. It supports edition-specific interface languages, full-text search, bookmarks, notes and system speech.

**There is no installable IPA yet.** Windows cannot run Xcode, and the repository has no Apple signing credentials. A simulator `.app` or unsigned `.xcarchive` is not an installable iPhone package.

Version **0.5.3 (build 8)**, iOS 16+, iPhone only. The English edition does not add Arabic Bismillah text; English surah names are meaning-based, not transliterations.

## Install from a Mac

Requirements: macOS, Xcode 16+, and an Apple ID. Free personal provisioning is normally valid for only seven days; ongoing distribution requires Apple Developer Program provisioning.

1. Install XcodeGen: `brew install xcodegen`.
2. From the repository root, run `python3 tools/prepare_ios_library.py` to generate the iOS resource from the committed compressed library. This is a build artifact, not a duplicate committed database.
3. Run `xcodegen generate` here and open `HolyBooks.xcodeproj`.
3. Select the `HolyBooks` target → **Signing & Capabilities** → enable **Automatically manage signing** and select your Team.
4. If `com.kjvbible.reader` is unavailable, choose a unique Bundle ID owned by your account.
5. Connect and trust your iPhone, enable Developer Mode, select the device and Run.
6. Follow any iPhone prompt to trust the developer certificate.

Alternatively, create an iOS App in Xcode and add the Swift files, Info.plist and Resources to the app target. Do not include `project.yml` as an application resource.

## Compilation checks

The **Android and iOS builds** workflow runs the following on macOS:

```bash
cd ios
xcodegen generate
xcodebuild -project HolyBooks.xcodeproj -scheme HolyBooks \
  -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' \
  -configuration Debug CODE_SIGNING_ALLOWED=NO build
xcodebuild -project HolyBooks.xcodeproj -scheme HolyBooks \
  -destination 'platform=iOS Simulator,name=iPhone 16' test
xcodebuild -project HolyBooks.xcodeproj -scheme HolyBooks \
  -sdk iphoneos -configuration Release -archivePath "$RUNNER_TEMP/HolyBooks.xcarchive" \
  CODE_SIGNING_ALLOWED=NO archive
```

These checks validate compilation only. **They do not sign an installable IPA or replace on-device testing.**

The Windows development environment cannot run Xcode. `HolyBooksTests` (one-shot target positioning, missing-target fallback and chapter changes) has only source and static checks; run the `xcodebuild test` command above on a Mac or simulator CI.

## Installable ad-hoc IPA

`.github/workflows/ios-ipa.yml` is a manually triggered signing template. **It is not enabled or tested yet.** The project owner must first create Apple signing assets and register the target device.

Repository Variables:

- `IOS_SIGNING_ENABLED=true`: explicitly enable the configured signing job.
- `IOS_BUNDLE_ID`: Bundle ID matching the provisioning profile.
- `IOS_DEVELOPMENT_TEAM`: Apple Team ID.
- `IOS_PROFILE_NAME`: Ad Hoc profile name.
- `IOS_CERTIFICATE_NAME`: certificate name in the runner keychain, for example `Apple Distribution: …`.

Repository Secrets:

- `IOS_CERTIFICATES_P12`: Base64-encoded P12 containing the signing certificate and private key.
- `IOS_CERTIFICATES_PASSWORD`: P12 export password.

The certificate is imported into a temporary macOS runner keychain by `apple-actions/import-codesign-certs`. Never commit a P12, private key or password to the repository or expose it in an issue or chat. Remove the Secrets after use if desired.

Preparation:

1. Enrol in the Apple Developer Program and create an App ID.
2. Register the target iPhone's UDID under **Certificates, Identifiers & Profiles → Devices**.
3. Create an Apple Distribution certificate and an **Ad Hoc provisioning profile** containing that device, and download them on a Mac.
4. Export the certificate and private key from macOS Keychain Access as a P12 and store it securely in the GitHub Secrets above.
5. Configure the Variables, manually run **iOS ad-hoc IPA**, and download the IPA from Artifacts.
6. Install it with Xcode Devices, Apple Configurator or another signing-aware installer. The IPA only installs on devices registered in its profile; it is not an App Store package.

TestFlight/App Store distribution additionally requires App Store Connect, an App Store profile and an upload workflow. An Ad Hoc build does not automatically publish to TestFlight.

## Content and data

- `HolyBooks/Resources/library.db` contains the same eight editions as Android.
- Arabic: Arabic interface, RTL layout and Arabic surah names.
- DeepSeek Flash 2 Chinese: Chinese interface and chapter names without Arabic subtitles.
- DS V4 Pro English: English interface and meaning-based chapter names.
- User bookmark state, notes and saved verse snapshots are separate from the scripture library. The old database migrates in one transaction, and ambiguous legacy edition-id-7 records stay marked as historical with an unconfirmed source.
- Search displays the real total in 50-row pages. Search results and saved entries pass the verse number to the reader, which scrolls once to the actual row ID after that chapter is ready.
- Platform changes never rewrite scripture text. Speech uses installed system voices; Arabic speech requires device support.
