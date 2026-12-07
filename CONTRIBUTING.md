# Contributing / 参与贡献

Welcome! Contributions, bug reports, translations, and UI/UX improvements are all appreciated.

## Before Opening a Pull Request

1. **Keep it clean & self-contained**: Follow the existing Java 17 style and avoid unnecessary heavy third-party dependencies.
2. **Never commit secrets or private endpoints**: Do not commit keystores (`*.p12`, `*.jks`, `keystore.properties`), personal IP addresses, or copyrighted audio/artwork files.
3. **Verify both orientations**: Test UI changes in both portrait and landscape (and in both Simplified Chinese and English locales).
4. **Run local checks**:
   ```bash
   ./gradlew assembleDebug lintDebug
   ```
5. **Respect licensing & copyright**: All code contributions are licensed under the project's [GPL-3.0](LICENSE) license. Do not add audio mirroring, DRM circumvention, or redistribution features.

## Pull Request Process

- Keep PRs focused on a single feature or bug fix.
- Include before/after screenshots for UI changes.
- Describe how you tested your change (Android version, portrait/landscape, online/offline).
