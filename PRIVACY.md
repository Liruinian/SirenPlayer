# Privacy Policy / 隐私政策

## 中文说明

**塞壬离线播放器（Siren Offline Player）** 将个人曲库和偏好保存在设备上。以下说明应用何时联网、发送哪些信息，以及你可以控制哪些选项。

1. **本地数据与清理**
   - 上次播放的曲目和进度、收藏、单曲循环次数、离线文件、封面和歌词、应用语言与偏好保存在应用私有目录。应用不会自动将这些数据同步到云端。Android 云备份已关闭（`android:allowBackup="false"`）。
   - 可以关闭播放记忆、清除循环统计、按类别清理临时缓存，或在“离线”页删除下载。清理临时播放缓存会保留已下载的音频。**卸载会清除应用内的离线文件、收藏和播放记录。** 更换签名需要卸载时，请先记下要保留的内容。
2. **曲库与播放**
   - 首次同步、刷新目录、查看专辑、在线播放、获取封面和歌词、下载歌曲时，设备会按需请求[塞壬唱片](https://monster-siren.hypergryph.com)的公开接口及其 CDN。请求可能包含曲目或专辑编号、相应资源的地址。生成分享图时也可能需要获取封面或歌词。
   - 从“离线”页播放时，音频和歌词只使用本地文件。排队中的下载、更新检查等独立任务仍可能联网。
3. **版本更新**
   - “启动时自动检查更新”默认开启，距上次成功检查满 24 小时后再查，也可手动检查。应用向配置的更新源请求 `update.json`，不附带账号、设备唯一标识或播放记录。
   - 下载更新时会请求带构建号的 APK 文件。自动下载默认关闭，开启后仅在非计费网络上自动下载。联网时，接收请求的服务可能看到 IP 地址等连接信息。
4. **匿名故障统计**
   - 默认关闭。开启后，应用在本机累计播放与下载失败次数。后台任务按日调度，有待发送的计数时先向更新源的 `/telemetry/v1` 发起 GET 探测。公开版 Worker 对 GET 返回 `404`，客户端到此停止，直接 POST 会得到 `405`。
   - 仅当兼容的自建服务返回 `204` 和响应头 `X-Siren-Telemetry: 1` 时，客户端才会提交报告。报告包含格式版本、应用构建号、两类失败次数和每份报告的随机编号。重试沿用同一编号，不含曲目、播放记录或设备标识。关闭统计会清空本地计数和待发送报告，并取消定时任务。
5. **主动分享**
   - 通过 Android 分享面板，你可以将官方链接、曲目卡片、歌词图或下载的音频交给选定的应用。接收应用按其自身规则处理这些内容。推荐分享官方链接或曲目卡片。发送文件前，请先确认拥有相应权利。

---

## English Summary

**Siren Offline Player** keeps your library and preferences on your device. The following sections cover storage, network requests and the choices available to you.

1. **Local data and removal**
   - The app stores your last track and position, favorites, repeat counts, downloads, artwork, lyrics, language and preferences in private app storage. It does not automatically sync them to the cloud. Android cloud backup is disabled (`android:allowBackup="false"`).
   - You can turn off playback memory, clear repeat counts, clear temporary caches by category or delete downloads in the Offline tab. Clearing the streaming cache preserves downloaded audio. **Uninstalling deletes offline files, favorites and playback history.** Record what you need before uninstalling to switch signing certificates.
2. **Catalog and playback**
   - Your device contacts the [Monster Siren Records](https://monster-siren.hypergryph.com) public API and CDN to sync or refresh the catalog, view albums, stream music, fetch artwork or lyrics and download songs. Requests may contain track or album IDs and resource URLs. Creating a share image can also fetch artwork or lyrics.
   - Playback from the Offline tab uses local audio and lyrics only. Separate tasks such as queued downloads and update checks may still use the network.
3. **Updates**
   - Automatic checks are on by default and run at startup at least 24 hours after the previous successful check. Manual checks are also available. Requests for `update.json` include no account, unique device ID or playback history.
   - Update downloads request an APK by build number. Automatic downloads are off by default. When enabled, they use unmetered networks only. Services receiving network requests may see connection details such as your IP address.
4. **Anonymous error counts**
   - This option is off by default. When enabled, the app counts playback and download failures locally. A daily background task checks for pending counts before probing `/telemetry/v1` with GET. The public Worker returns `404` for GET, so the client stops there. A direct POST returns `405`.
   - The app sends a report only if a compatible self-hosted service returns `204` with `X-Siren-Telemetry: 1`. Reports contain the schema version, app build number, both error counts and a random per-report ID reused on retries. They exclude tracks, history and device identifiers. Turning the option off clears local counters and pending reports and cancels the scheduled task.
5. **Sharing**
   - Through the Android share sheet, you can send an official link, track card, lyric image or downloaded audio to an app you choose. The receiving app applies its own policies. Prefer official links or track cards. Confirm you have permission before sharing a file.
