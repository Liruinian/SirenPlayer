# Security Policy / 安全策略

## Official Release Signing Fingerprint

Every official release APK published from this repository is signed with the following dedicated release certificate:

- **SHA-256 (colon)**: `A5:A5:44:54:62:6E:62:D7:7C:1F:55:79:BB:17:23:7D:E7:2D:C4:6B:3A:B8:8F:A1:63:1F:61:31:CF:EC:2B:32`
- **SHA-256 (hex)**: `a5a54454626e62d77c1f5579bb17237de72dc46b3ab88fa1631f6131cfec2b32`

Any APK whose `apksigner verify --print-certs` output does not match this digest is **not** an official release build.

## In-App OTA Security Model

`UpdateClient.java` enforces defense-in-depth before invoking Android's system package installer:

1. **Cleartext Traffic Disabled**: `android:usesCleartextTraffic="false"` in `AndroidManifest.xml`; OTA connections strictly use `HttpsURLConnection` with `setInstanceFollowRedirects(false)`.
2. **Manifest Schema & URL Pinning**: Validates `schema == 1`, `packageName == "com.siren.offline"`, `versionCode > installedVersionCode`, `minSdk <= Build.VERSION.SDK_INT`, bounded manifest size (`<= 32 KB`) and APK size (`<= 150 MB`), and exact `apkUrl` prefix matching the configured HTTPS origin.
3. **Exact Byte Length & SHA-256 Verification**: Rejects truncated, oversized, or tampered downloads before finalizing the temporary file.
4. **Signing Certificate Pinning**: Reads the downloaded archive's signing certificates via `PackageManager.getPackageArchiveInfo()` and requires exact byte-for-byte equality with the currently installed app's signing certificate (`Arrays.equals(expected, actual)`).
5. **CI Provenance**: GitHub Actions `release.yml` verifies `apksigner` digest equality against `EXPECTED_SIGNER_SHA256` before publishing and attaches build provenance attestations.

## Reporting a Vulnerability / 报告安全漏洞

- Please **do not** open public GitHub issues for unpatched security vulnerabilities.
- Use GitHub **Security Advisories** (*Security → Report a vulnerability*) to privately disclose security issues, including reproduction steps and affected version.
- We aim to acknowledge reports within 72 hours and coordinate a fix before public disclosure.
