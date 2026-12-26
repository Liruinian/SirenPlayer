# 塞壬离线播放器（Siren Offline Player）

[English](README.en.md) | **简体中文**

轻量、无广告的第三方 Android 音乐播放器，面向 [塞壬唱片（Monster Siren Records）](https://monster-siren.hypergryph.com) 公开曲库。

**首次使用需联网同步曲库，应用不内置音乐。** 提前下载歌曲，下载完成后即可从“离线”页断网播放。

> **免责声明与版权声明**
> - 本项目为独立开源第三方客户端，与 **鹰角网络（Hypergryph）**、**塞壬唱片（Monster Siren Records）** 及相关版权方没有任何关联、合作或官方授权关系。
> - 项目仓库和更新服务不提供曲库媒体下载或中转。设备直接从塞壬唱片官方公开接口及其 CDN 获取目录、音频、歌词和封面。
> - 歌曲、录音制品、词曲、歌词、专辑美术与商标等全部权利均归其各自权利人所有。请遵守所在地区法律法规与源站条款，仅限个人学习、研究或欣赏使用，未经权利人许可不得用于二次分发、公开播放或商业用途。
> - 如相关权利人认为本项目存在任何不当之处，请通过 GitHub Issues 联系，我们会第一时间配合处理。

---

## 核心特性

- **音频播放**　基于 AndroidX Media3（ExoPlayer），支持 WAV、FLAC、MP3，可查看音源提供的采样率、位深等信息。实际音质取决于音源与设备。
- **离线曲库**　支持在后台下载单曲、整张专辑或多选曲目。下载时检查文件结构，已知总大小时核对字节数。离线整专播放只将本专辑中已下载且文件可用的曲目加入队列。清理临时播放缓存会保留离线下载。
- **同步滚动歌词**　点按封面切换歌词，自动合并同时间戳的双语 LRC 歌词。点按带时间戳的歌词可跳转，拖动进度条可预览。封面、歌词能否保存取决于源站和网络，离线播放仅使用本地歌词。
- **竖屏与横屏布局**
  - 竖屏每行显示两张专辑，支持专辑详情吸顶标题、悬浮迷你播放器与封面取色渐变背景。
  - 宽屏按可用宽度自动调整专辑列数，支持单行顶栏、双栏专辑详情、双列歌曲列表和分栏播放器。
- **手势与分享**　可在迷你播放器上滑展开、左右滑动切歌，也可批量收藏。推荐分享官方链接或曲目卡片。通过 Android 分享已下载的音频原文件前，请先确认有权分享。
- **中英双语与更新**　支持切换简体中文和英文。应用内更新在打开系统安装界面前核对安装包大小、文件 SHA-256、应用身份、版本和签名证书。

---

## 下载与安装包核验

请从 [GitHub Releases](https://github.com/Liruinian/SirenPlayer/releases/latest) 下载同一发行版的 `siren-<versionCode>.apk` 与 `SHA256SUMS.txt`。下载页无法确认最新版本时，也可直接前往此处。

> **从早期测试版（`v1.5.x` 及以前）升级的注意事项**
>
> **卸载会清除应用内的离线文件、收藏和播放记录。** 从 `v2.0.0` 起，本项目采用独立的正式发布签名。若旧版使用调试签名，请先记下要保留的内容，再卸载旧版并安装正式版。使用同一正式签名的版本可直接更新。

### 本项目正式发布签名指纹（SHA-256）

安装前先用 `SHA256SUMS.txt` 核对 APK 文件摘要，再用 Android SDK 的 `apksigner` 验证签名。签名证书的 SHA-256 指纹应与下方一致。每个构建的文件摘要可能不同。

```text
SHA-256 (colon): A5:A5:44:54:62:6E:62:D7:7C:1F:55:79:BB:17:23:7D:E7:2D:C4:6B:3A:B8:8F:A1:63:1F:61:31:CF:EC:2B:32
SHA-256 (hex):   a5a54454626e62d77c1f5579bb17237de72dc46b3ab88fa1631f6131cfec2b32
```

以下以构建号 10 为例。核验其他版本时请替换文件名。

```bash
sha256sum -c SHA256SUMS.txt
apksigner verify --print-certs siren-10.apk
```

---

## 本地从源码构建

### 环境要求
- **JDK 17**
- **Android SDK**（`compileSdk 34`，`minSdk 26`，`build-tools 34.0.0`）

### 编译调试版（Debug）

```bash
./gradlew assembleDebug
# Windows:
.\gradlew.bat assembleDebug
```

### 编译正式签名版（Release）

在项目根目录创建 `keystore.properties`。`.gitignore` 已忽略此文件，**切勿提交到仓库**。

```properties
storeFile=/absolute/path/to/your-release.p12
storePassword=your-store-password
keyAlias=siren-release
keyPassword=your-store-password
```

也可通过环境变量提供 `SIREN_KEYSTORE_PATH`、`SIREN_KEYSTORE_PASSWORD`、`SIREN_KEY_ALIAS`、`SIREN_KEY_PASSWORD`。配置好签名后，执行以下构建命令。

```bash
./gradlew assembleRelease -PsirenVersionCode=10 -PsirenVersionName=2.0.0
```

自建版本可在构建时指定 OTA 更新源域名。

```bash
./gradlew assembleRelease -PsirenUpdateOrigin=https://ota.example.com
```

---

## 无服务器 OTA 架构

本项目通过 **GitHub Actions、GitHub Releases 和 Cloudflare Worker** 分发更新。

1. 推送标签 `vX.Y.Z` 触发[发布工作流](.github/workflows/release.yml)。工作流构建经 R8 压缩的签名 APK，验证签名并与预设的 `EXPECTED_SIGNER_SHA256` 比对。指纹未配置、格式错误或比对失败都会阻止发布。核验通过后生成 `update.json` 与 `SHA256SUMS.txt`，连同 APK 发布到 GitHub Releases。
2. [Cloudflare Worker](deploy/cloudflare/README.md) 缓存清单与安装包。回源时可跟随 GitHub 的重定向，成功时直接向客户端返回 `HTTP 200`。上游提供 `Content-Length` 时，Worker 会转发该值。
3. 客户端通过 HTTPS 获取清单和 APK，不跟随重定向。下载时若有 `Content-Length`，会先与清单比较。无论是否有此响应头，都核对实际字节数。下载完成后校验 SHA-256、包名、版本和签名证书，全部通过后才打开系统安装界面。

启动时自动检查更新默认开启，距上次成功检查满 24 小时后再查。匿名故障统计默认关闭，公开版未启用接收服务。详见[隐私政策](PRIVACY.md)与[安全策略](SECURITY.md)。

---

## 开源协议

本项目基于 **GNU General Public License v3.0（GPL-3.0）** 开源，完整条款见 [LICENSE](LICENSE)。
