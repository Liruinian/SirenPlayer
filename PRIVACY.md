# Privacy Policy / 隐私政策

## 中文说明

**塞壬离线播放器（Siren Offline Player）** 坚持「本地优先、最小联网」原则：

1. **本地保存的数据（永不上传）**
   - 播放记录与上次播放进度、收藏（喜欢）列表、单曲循环统计、离线下载的音频/封面/歌词缓存、应用语言与偏好设置均仅保存在你的设备本地私有目录中，不会上传到任何第三方服务器。
   - 应用清单中已显式关闭 Android 云备份（`android:allowBackup="false"`）。
2. **必要的网络请求**
   - **曲库与播放**：仅在同步曲库、在线试听、查看歌词或下载歌曲时直接访问塞壬唱片官方公开接口（`https://monster-siren.hypergryph.com` 及其官方 CDN）。
   - **版本更新检查**：仅在开启「启动时检查更新」或你手动点击「检查更新」时，向公开 OTA 静态源请求 `update.json`（不附带任何设备唯一标识、账号或用户数据）。
3. **匿名错误统计**
   - 应用内「发送匿名错误计数」默认关闭；且公开版无服务器 OTA 托管已默认关闭 `/telemetry/v1` 接收端（返回 `404`），客户端不会收集、存储或上报任何个人身份信息。

---

## English Summary

**Siren Offline Player** is designed to be local-first and privacy-preserving:

1. **On-Device Only**: Playback history, favorites, single-track repeat statistics, caches, offline downloads, and app preferences stay exclusively on your device (`android:allowBackup="false"`).
2. **Direct Official Media Requests**: Catalog metadata, streaming audio, lyrics, and artwork are fetched directly from official Monster Siren Records endpoints (`https://monster-siren.hypergryph.com`).
3. **Stateless Update Checks**: Update checks only fetch a static `update.json` manifest over HTTPS with no device identifiers or tracking tokens.
4. **Telemetry**: Opt-in anonymous error counts are disabled by default, and the serverless public OTA worker disables `/telemetry/v1` (returns `404`), storing zero user or device data.
