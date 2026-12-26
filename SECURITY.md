# Security Policy / 安全策略

## Official Release Signing Fingerprint

Every official release APK published from this repository is signed with the following dedicated release certificate:

- **SHA-256 (colon)**: `A5:A5:44:54:62:6E:62:D7:7C:1F:55:79:BB:17:23:7D:E7:2D:C4:6B:3A:B8:8F:A1:63:1F:61:31:CF:EC:2B:32`
- **SHA-256 (hex)**: `a5a54454626e62d77c1f5579bb17237de72dc46b3ab88fa1631f6131cfec2b32`

Verify the APK with `apksigner verify --print-certs`. Check that the command succeeds and that the signer certificate SHA-256 digest matches the fingerprint above. The file digest in `SHA256SUMS.txt` identifies a specific APK and changes with each build.

## Release checks

The [release workflow](.github/workflows/release.yml) requires the GitHub Actions secret `EXPECTED_SIGNER_SHA256` to hold the expected signing certificate fingerprint. Configure 64 hexadecimal digits or 32 colon-separated hexadecimal bytes. Either letter case works. A missing or malformed value stops the job before the keystore is decoded.

After signing, the workflow runs `apksigner verify --print-certs` on the APK intended for publication. The [fingerprint check](.github/scripts/check_signer.py) requires exactly one signer certificate digest matching the configured value. Any verification failure, missing digest, extra signer or mismatch prevents manifest generation and publication. The workflow also generates a build provenance attestation for public repositories.

发布前必须设置 `EXPECTED_SIGNER_SHA256`，填写签名证书的 SHA-256 指纹。未配置或格式有误时，工作流在解码签名文件前停止。签名后，只有 APK 通过 `apksigner` 验证、签名证书唯一且指纹与配置一致，才会生成更新清单并继续发布。

## In-app update checks

[UpdateClient.java](app/src/main/java/com/siren/offline/UpdateClient.java) performs the following checks before opening the Android installer.

1. The client fetches `update.json` over HTTPS and disables automatic redirects for both manifest and APK requests. The Cloudflare Worker may follow redirects when retrieving upstream release files.
2. The client limits the manifest to 32 KiB and checks schema 1, the installed package name, a nonempty version name, a newer version code, device compatibility, the SHA-256 format and an APK size of up to 150 MiB. The APK URL must equal the configured origin followed by `/releases/siren-<versionCode>.apk`.
3. For a new download, the client requires HTTP 200 and checks `Content-Length` when supplied. It always compares the received byte count with the manifest size.
4. For downloaded and cached APKs, the client verifies the file size and SHA-256 digest, package name, version code and version name. The signing certificates reported by Android must match those of the installed app. The system installer handles installation.

客户端通过 HTTPS 获取清单和安装包，不自动跟随重定向。响应包含 `Content-Length` 时，客户端会先比对该值。下载过程中始终核对实际字节数，下载完成后校验 SHA-256、包名、版本和签名证书。复用缓存中的安装包时也会重新核验，全部通过后才打开系统安装界面。

## Reporting a Vulnerability / 报告安全漏洞

- Please **do not** open public GitHub issues for unpatched security vulnerabilities.
- Use GitHub **Security Advisories** (*Security → Report a vulnerability*) to privately disclose security issues, including reproduction steps and affected version.
- We aim to acknowledge reports within 72 hours and coordinate a fix before public disclosure.
