# Siren Offline Player

**English** | [简体中文](README.md)

A lightweight, ad-free, open-source third-party Android music client focused on lossless playback and offline listening for the public [Monster Siren Records](https://monster-siren.hypergryph.com) catalog.

> **Disclaimer & Copyright Notice**
> - This project is an independent third-party open-source client. It has **no affiliation, partnership, or authorization** from **Hypergryph**, **Monster Siren Records**, or any respective rights holders.
> - This project **does not host, mirror, or redistribute** any audio files, lyrics, album artwork, or other copyrighted media assets. All catalog metadata, audio streams, lyrics, and artwork are fetched directly by the user's device from the official Monster Siren Records public website/API.
> - All rights in songs, recordings, compositions, lyrics, artwork, and trademarks belong to their respective owners. Please follow applicable local laws and the source site's terms of service; use strictly for personal study, research, or enjoyment, and do not redistribute or commercially exploit content without permission.
> - Rights holders with concerns may contact the maintainers via GitHub Issues for prompt resolution.

---

## Highlights

- **Lossless Streaming & Offline Library**: Built on AndroidX Media3 (ExoPlayer) with original WAV / FLAC / MP3 playback, live codec/bit-depth/sample-rate inspection, background WorkManager downloads, and local offline management.
- **In-Place Synced Lyrics**: Built-in LRC parser (merging same-timestamp bilingual lines) with cover-to-lyrics switching, vertically centered auto-scroll, tap-to-seek lines, and real-time SeekBar scrubbing preview.
- **Full Portrait & Landscape Support**:
  - Portrait: 2-column square album grid, collapsing album header, elevated mini player, cover-palette gradient full player.
  - Landscape: single-row unified toolbar, 5-column album grid, 2-pane album details, 2-column song grid, split full player & lyrics stage, edge-to-edge display cutout support.
- **Smooth Motion & Controls**: Sliding pill tabs, sheet expand/collapse transitions, swipe gestures on mini player and cover, batch select/download/favorite, lyric/track share cards with QR codes.
- **Bilingual & Verified OTA Updates**: Live English / Simplified Chinese switching; in-app updates enforce **HTTPS without redirects + exact Content-Length + SHA-256 verification + APK signing certificate matching**.

---

## Download & APK Verification

Download the latest `siren-<versionCode>.apk` and `SHA256SUMS.txt` from **GitHub Releases**.

> **Upgrading from pre-public test builds (`v1.5.x` and earlier)**
> Starting with `v2.0.0`, official releases use a dedicated release signing certificate. Earlier debug-signed test builds cannot be updated in-place; uninstall the old test build once before installing `v2.0.0`. All future releases from `v2.0.0` onward upgrade seamlessly in-place via OTA.

### Official Release Signing Certificate (SHA-256)

```text
SHA-256 (colon): A5:A5:44:54:62:6E:62:D7:7C:1F:55:79:BB:17:23:7D:E7:2D:C4:6B:3A:B8:8F:A1:63:1F:61:31:CF:EC:2B:32
SHA-256 (hex):   a5a54454626e62d77c1f5579bb17237de72dc46b3ab88fa1631f6131cfec2b32
```

Verify before installing:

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

Create a local `keystore.properties` (ignored by `.gitignore`, **never commit**):

```properties
storeFile=/absolute/path/to/your-release.p12
storePassword=your-store-password
keyAlias=siren-release
keyPassword=your-store-password
```

Or provide `SIREN_KEYSTORE_PATH`, `SIREN_KEYSTORE_PASSWORD`, `SIREN_KEY_ALIAS`, `SIREN_KEY_PASSWORD` via environment variables, then run:

```bash
./gradlew assembleRelease -PsirenVersionCode=10 -PsirenVersionName=2.0.0
```

You can also override the OTA origin at build time via `-PsirenUpdateOrigin=https://ota.example.com`.

---

## Serverless OTA Architecture

Public updates are delivered with zero origin server exposure via **GitHub Actions + GitHub Releases + Cloudflare Worker**:

1. Pushing tag `vX.Y.Z` triggers [`.github/workflows/release.yml`](.github/workflows/release.yml), building a signed R8-minified APK, verifying its certificate SHA-256 against `EXPECTED_SIGNER_SHA256`, generating `update.json` and `SHA256SUMS.txt`, and publishing to GitHub Releases.
2. The [Cloudflare Worker proxy](deploy/cloudflare/README.md) caches and streams `update.json` and `releases/siren-<N>.apk` directly at the edge (`HTTP 200`, no redirects).
3. See [PRIVACY.md](PRIVACY.md) and [SECURITY.md](SECURITY.md) for privacy and security details.

---

## License

Licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE).
