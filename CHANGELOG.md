# Changelog

All notable changes to **Siren Offline Player** are documented in this file.

## [Unreleased] · 2.0.1 candidate (versionCode 11)

### Fixed
- Album details opened from Favorites or Offline now stay within the selected album. Offline playback queues only available local tracks.
- Album download preparation survives screen recreation. Catalog refreshes invalidate outdated album track lists while retaining downloads and favorites.
- The download page hides unconfirmed APK links and checksums, keeps GitHub Releases available and supports retry after a failed manifest request.
- Offline searches distinguish empty results from download totals. English track and album counts use the correct plural forms.

### Changed
- Offline lists load in the background. A retried download moves back to the top without losing its checkpoint.
- Downloads check the range, validator and expected length before appending to a partial file. If the source changes, the download restarts from the beginning.
- Clarified migration data loss, offline lyrics, sharing permissions, optional error counts and update checks. Release publication requires a matching signing certificate fingerprint.

---

## [2.0.0] - 2026-12-07 (versionCode 10)

### Breaking / Migration Notice
- **Release signing** switched from development signing to a dedicated 4096-bit RSA key with certificate SHA-256 `a5a54454626e62d77c1f5579bb17237de72dc46b3ab88fa1631f6131cfec2b32`. **Uninstalling deletes offline files, favorites and playback history.** If you use a debug-signed `v1.5.x` test build, record what you need before uninstalling and installing `v2.0.0`. Releases signed with the same certificate can update in place.

### Added
- **Serverless OTA** uses a [Cloudflare Worker](deploy/cloudflare/worker.js) to cache release files from GitHub Releases and serve successful update requests directly with `HTTP 200`.
- **GitHub Actions CI/CD**: Added automated Debug/Lint/Leak-Guard CI (`.github/workflows/ci.yml`) and signed Release + `update.json` + `SHA256SUMS.txt` + Build Provenance pipeline (`.github/workflows/release.yml`).
- **Release Optimization**: Enabled R8 minification & resource shrinking (`app/proguard-rules.pro`) and configurable `BuildConfig.UPDATE_ORIGIN`.
- **Open-Source Compliance**: Added GNU GPL-3.0 `LICENSE`, bilingual `README.md` / `README.en.md`, `PRIVACY.md`, `SECURITY.md`, `CONTRIBUTING.md`, and issue/PR templates.

### Changed
- Removed legacy direct-IP OTA fallback from `UpdateClient.java` and `deploy/Stage-Release.ps1`.

---

## [1.5.1] - 2026-12-07 (versionCode 9)

### Added
- **Landscape support** added a single-row toolbar, an album grid that adjusts to the available width, two-pane album details, a two-column song grid, split playback and lyrics controls, compact settings, display cutout support (`SHORT_EDGES`), inline search input and a landscape share-card preview.

### Fixed
- **Album Grid Scroll Restoration**: Fixed Android `GridView` touch-mode `setSelectionFromTop()` resetting to index 0 when returning from an album detail page; now restores the exact album row and pixel offset before first draw.

---

## [1.5.0] - 2026-12-07 (versionCode 8)

### Added
- Motion polish across tabs (sliding pill indicator), player sheet expand/collapse, cover-to-lyrics crossfade/scale, breathing cover scale, and status bar color transitions.
- In-place synced LRC lyrics with bilingual timestamp merging, tap-to-seek lines, and real-time SeekBar scrubbing preview.
- Redesigned dark UI across library, album detail, mini player, full player, custom Queue dialog, and Settings.

### Fixed
- Mini player artwork failing to update immediately when switching tracks.
- Synced lyrics centering offset and SeekBar drag snap-back issues.
