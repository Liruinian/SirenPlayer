# Siren Offline Player

**English** | [简体中文](README.md)

A lightweight, ad-free, open-source Android player for the public [Monster Siren Records](https://monster-siren.hypergryph.com) catalog.

**Connect to the internet on first use to sync the catalog.** The app contains no bundled music. Download songs in advance, then play them from the Offline tab without a connection.

> **Disclaimer & Copyright Notice**
> - This project is an independent third-party open-source client. It has **no affiliation, partnership, or authorization** from **Hypergryph**, **Monster Siren Records**, or any respective rights holders.
> - The project repository and update service do not host or proxy the music catalog. Your device fetches catalog data, audio, lyrics and artwork directly from the official Monster Siren Records public API and CDN.
> - Rights in songs, recordings, compositions, lyrics, artwork and trademarks belong to their respective owners. Follow local laws and the source site's terms. Use the content for personal study, research or listening. Obtain permission before redistribution, public playback or commercial use.
> - Rights holders with concerns may contact the maintainers via GitHub Issues for prompt resolution.

---

## Highlights

- **Audio playback** uses AndroidX Media3 (ExoPlayer) for WAV, FLAC and MP3. You can inspect the sample rate and bit depth when available. Sound quality depends on the source and your device.
- **Offline library** supports background downloads of tracks, albums and multiple selections. The app checks file structure and compares byte counts when the expected size is known. Offline album playback queues only available local tracks from that album. Clearing the streaming cache keeps your offline downloads.
- **Synced lyrics** merge bilingual LRC lines with matching timestamps. Tap the cover to switch views, tap a timed line to jump to it, or drag the slider to preview. Artwork and lyrics depend on the source and connection. Offline playback uses cached lyrics only.
- **Portrait and landscape layouts** adapt to the available space.
  - Portrait shows two albums per row, a collapsing album header, a floating mini player and a full player with colors derived from the cover.
  - Wide screens adjust the album column count to fit. They use a single toolbar, split album and player views, and two columns of tracks.
- **Controls and sharing** include swipe gestures on the mini player and batch favorites. Prefer official links or track cards. Before sharing a downloaded audio file via Android, confirm that you have permission.
- **Languages and updates** include English and Simplified Chinese. In-app updates check the APK size, SHA-256, package name, version and signing certificate before opening the system installer.

---

## Download & APK Verification

Download `siren-<versionCode>.apk` and `SHA256SUMS.txt` from the same release on [GitHub Releases](https://github.com/Liruinian/SirenPlayer/releases/latest). You can use this link even when the download page cannot confirm the latest version.

> **Upgrading from pre-public test builds (`v1.5.x` and earlier)**
>
> **Uninstalling deletes the app’s offline files, favorites and playback history.** Starting with `v2.0.0`, this project uses a dedicated release signing certificate. If your test build was signed with a debug key, record what you want to keep before uninstalling it and installing the release build. Releases with the same signing certificate can update in place.

### Project Release Signing Certificate (SHA-256)

Check the APK file against `SHA256SUMS.txt`, then verify the signature with the Android SDK’s `apksigner`. The signing certificate’s SHA-256 fingerprint should match the value below. The APK file digest can change with each build.

```text
SHA-256 (colon): A5:A5:44:54:62:6E:62:D7:7C:1F:55:79:BB:17:23:7D:E7:2D:C4:6B:3A:B8:8F:A1:63:1F:61:31:CF:EC:2B:32
SHA-256 (hex):   a5a54454626e62d77c1f5579bb17237de72dc46b3ab88fa1631f6131cfec2b32
```

The example uses build 10. Substitute the filename for your release.

```bash
sha256sum -c SHA256SUMS.txt
apksigner verify --print-certs siren-10.apk
```

---

## Building from Source

### Prerequisites
- **JDK 17**
- **Android SDK** (`compileSdk 34`, `minSdk 26`, `build-tools 34.0.0`)

### Debug Build

```bash
./gradlew assembleDebug
```

### Signed Release Build

Create `keystore.properties` in the project root. The file is ignored by Git. **Never commit it.**

```properties
storeFile=/absolute/path/to/your-release.p12
storePassword=your-store-password
keyAlias=siren-release
keyPassword=your-store-password
```

Alternatively, set `SIREN_KEYSTORE_PATH`, `SIREN_KEYSTORE_PASSWORD`, `SIREN_KEY_ALIAS` and `SIREN_KEY_PASSWORD` in the environment. Once signing is configured, run the release build.

```bash
./gradlew assembleRelease -PsirenVersionCode=10 -PsirenVersionName=2.0.0
```

You can also override the OTA origin at build time via `-PsirenUpdateOrigin=https://ota.example.com`.

---

## Serverless OTA Architecture

Public updates use **GitHub Actions, GitHub Releases and a Cloudflare Worker**.

1. Pushing a `vX.Y.Z` tag triggers the [release workflow](.github/workflows/release.yml). It builds an R8-minified APK, verifies the signature and checks the certificate against `EXPECTED_SIGNER_SHA256`. A missing, malformed or mismatched fingerprint blocks publication. After verification, the workflow generates `update.json` and `SHA256SUMS.txt` and publishes them with the APK on GitHub Releases.
2. The [Cloudflare Worker](deploy/cloudflare/README.md) caches the manifest and APK. It follows upstream redirects from GitHub, returns `HTTP 200` on success and forwards the APK’s `Content-Length` when available.
3. The app requests the manifest and APK over HTTPS and rejects redirects. It compares `Content-Length` with the manifest when present and always checks the actual byte count. After downloading, it verifies the file SHA-256, package name, version and signing certificate before opening the Android installer.

Automatic update checks are enabled by default and run at startup at least 24 hours after the previous successful check. Anonymous error counts are off by default. The public service does not accept reports. See the [privacy policy](PRIVACY.md) and [security policy](SECURITY.md) for details.

---

## License

Licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE).
