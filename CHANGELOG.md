# Changelog

All notable changes to **Siren Offline Player** are documented in this file.

## [2.0.0] - 2026-12-07 (versionCode 10)

### Breaking / Migration Notice
- **Formal Release Signing Cutover**: Switched from development signing to a dedicated 4096-bit RSA release keystore (`SHA-256: a5a54454626e62d77c1f5579bb17237de72dc46b3ab88fa1631f6131cfec2b32`). Users upgrading from pre-public `v1.5.x` test builds must uninstall once before installing `v2.0.0`; all future releases upgrade in-place via OTA.

### Added
- **Serverless OTA Infrastructure**: Added Cloudflare Worker proxy ([`deploy/cloudflare/worker.js`](deploy/cloudflare/worker.js)) backed by GitHub Releases for zero-server, edge-cached `HTTP 200` OTA updates.
- **GitHub Actions CI/CD**: Added automated Debug/Lint/Leak-Guard CI (`.github/workflows/ci.yml`) and signed Release + `update.json` + `SHA256SUMS.txt` + Build Provenance pipeline (`.github/workflows/release.yml`).
- **Release Optimization**: Enabled R8 minification & resource shrinking (`app/proguard-rules.pro`) and configurable `BuildConfig.UPDATE_ORIGIN`.
- **Open-Source Compliance**: Added GNU GPL-3.0 `LICENSE`, bilingual `README.md` / `README.en.md`, `PRIVACY.md`, `SECURITY.md`, `CONTRIBUTING.md`, and issue/PR templates.

### Changed
- Removed legacy direct-IP OTA fallback from `UpdateClient.java` and `deploy/Stage-Release.ps1`.

---

## [1.5.1] - 2026-12-07 (versionCode 9)

### Added
- **Full Landscape Adaptation**: Unified single-row top bar, 5-column square album grid, 2-pane album detail view, 2-column songs grid, split full player with centered synced lyrics stage, compact settings layout, edge-to-edge display cutout (`SHORT_EDGES`) support, non-extract landscape search IME, and balanced landscape share-card preview dialog.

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
