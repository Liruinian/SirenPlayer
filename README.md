# 塞壬离线播放器（Siren Offline Player）

[English](README.en.md) | **简体中文**

一个轻量化、无广告、注重本地离线体验与无损音质的第三方 Android 音乐播放器，面向 [塞壬唱片（Monster Siren Records）](https://monster-siren.hypergryph.com) 公开曲库。

> **免责声明与版权声明**
> - 本项目为独立开源第三方客户端，与 **鹰角网络（Hypergryph）**、**塞壬唱片（Monster Siren Records）** 及相关版权方没有任何关联、合作或官方授权关系。
> - 本项目 **不托管、不分发、不中转** 任何音频、歌词、专辑封面或其他受版权保护的媒体内容；所有目录、流媒体、歌词与封面均直接来自塞壬唱片官方公开接口。
> - 歌曲、录音制品、词曲、歌词、专辑美术与商标等全部权利均归其各自权利人所有。请遵守所在地区法律法规与源站条款，仅限个人学习、研究或欣赏使用，未经权利人许可不得用于二次分发、公开播放或商业用途。
> - 如相关权利人认为本项目存在任何不当之处，请通过 GitHub Issues 联系，我们会第一时间配合处理。

---

## 核心特性

- **原声流媒体与本地离线下载**：基于 AndroidX Media3（ExoPlayer），支持原格式 WAV / FLAC / MP3 播放、实时音质与采样率显示、后台队列下载及离线曲库管理。
- **同步滚动歌词**：内置 LRC 时间戳解析（自动合并同时间戳双语歌词），在播放页内直接切换封面 / 居中同步歌词，支持点击单行跳转与拖动进度条实时预览。
- **竖屏与横屏完整适配**：
  - 竖屏：2 列方形专辑网格、专辑详情吸顶头、悬浮迷你播放器、封面取色渐变全屏播放器。
  - 横屏：单行整合顶栏、5 列专辑网格、双栏专辑详情、2 列歌曲列表、左右分栏播放器与歌词舞台、沉浸式刘海避让。
- **流畅动效与交互**：标签滑动胶囊、播放器底部弹层展开/收起、迷你播放器手势切歌/上滑展开、批量多选下载与收藏、长图/歌词卡片与官方链接二维码分享。
- **中英双语 & 安全 OTA 更新**：支持简体中文 / English 实时切换；应用内更新强制执行 **HTTPS 零重定向 + SHA-256 完整性校验 + APK 签名证书一致性比对**。

---

## 下载与安装包核验

请前往本仓库的 **GitHub Releases** 页面下载最新 `siren-<versionCode>.apk` 与 `SHA256SUMS.txt`。

> **从早期测试版（`v1.5.x` 及以前）升级的注意事项**
> 自 `v2.0.0` 起，公开发布包全面切换为独立的正式发布签名证书。早期使用调试签名的测试版无法直接覆盖安装，请先卸载旧版后再安装正式版；自 `v2.0.0` 起后续所有版本均可直接应用内 OTA 无缝升级。

### 官方正式发布签名指纹（SHA-256）

安装前可使用 Android SDK 的 `apksigner` 核对 APK 签名是否与下方官方指纹完全一致：

```text
SHA-256 (colon): A5:A5:44:54:62:6E:62:D7:7C:1F:55:79:BB:17:23:7D:E7:2D:C4:6B:3A:B8:8F:A1:63:1F:61:31:CF:EC:2B:32
SHA-256 (hex):   a5a54454626e62d77c1f5579bb17237de72dc46b3ab88fa1631f6131cfec2b32
```

核验命令示例：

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

在项目根目录创建 `keystore.properties`（已被 `.gitignore` 忽略，**切勿提交到仓库**）：

```properties
storeFile=/absolute/path/to/your-release.p12
storePassword=your-store-password
keyAlias=siren-release
keyPassword=your-store-password
```

或通过环境变量提供 `SIREN_KEYSTORE_PATH`、`SIREN_KEYSTORE_PASSWORD`、`SIREN_KEY_ALIAS`、`SIREN_KEY_PASSWORD`，然后执行：

```bash
./gradlew assembleRelease -PsirenVersionCode=10 -PsirenVersionName=2.0.0
```

如需自定义 OTA 更新源域名（例如社区自建 Fork）：

```bash
./gradlew assembleRelease -PsirenUpdateOrigin=https://ota.example.com
```

---

## 无服务器 OTA 架构

本项目默认使用 **GitHub Actions + GitHub Releases + Cloudflare Worker** 实现完全无服务器、零暴露源站 IP 的公开 OTA 分发：

1. 推送语义化标签 `vX.Y.Z` 触发 [`.github/workflows/release.yml`](.github/workflows/release.yml)，自动完成正式签名、R8 混淆瘦身、证书指纹校验、生成 `update.json` 与 `SHA256SUMS.txt` 并发布至 GitHub Releases。
2. [Cloudflare Worker 代理](deploy/cloudflare/README.md) 在边缘节点缓存代理 `update.json` 与 `releases/siren-<N>.apk`，直接向客户端返回 `HTTP 200` 与精确 `Content-Length`。
3. 详细隐私策略与安全机制请参阅 [PRIVACY.md](PRIVACY.md) 与 [SECURITY.md](SECURITY.md)。

---

## 开源协议

本项目基于 **GNU General Public License v3.0（GPL-3.0）** 开源，完整条款见 [LICENSE](LICENSE)。
