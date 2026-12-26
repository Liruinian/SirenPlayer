# 下载页与 OTA 代理部署 / Download site and OTA proxy

[English](#english)

[Worker](worker.js) 为 Android 客户端提供更新清单和 APK，并托管[项目下载页](public/index.html)。发行文件来自 GitHub Releases。Android 客户端通过 HTTPS 请求更新，拒绝重定向。Worker 在回源时跟随 GitHub 的重定向，对成功的更新请求直接返回 `200`。

## HTTPS 路由

以下行为适用于已正确配置的 Worker。HTTP 请求先以 `301` 转到 HTTPS。

| 路径 | GET 与 HEAD | 缓存 |
| --- | --- | --- |
| `/update.json` | 获取最新清单，限制在 32 KiB 内，校验 UTF-8、JSON、schema 和包名 | 成功后缓存 60 秒 |
| `/releases/siren-<N>.apk` | 按构建号回源。最新版本找不到时从最近 10 条发布记录中查找。若上游提供 `Content-Length` 则转发 | GET 成功后按文件名缓存一年，发布后不要复用构建号 |
| `/telemetry/v1` | 返回 `404`，未启用统计接收 | 不缓存 |
| `/`、`/index.html`、`/app.js`、`/styles.css` 与截图 | 优先使用静态资源。Worker 回退到仓库 `main` 分支的 `deploy/cloudflare/public` | 回退时 HTML 缓存 120 秒，JS 和 CSS 缓存 300 秒，截图按文件名缓存一年 |

其他路径在 Worker 中返回 `404`。GET 与 HEAD 以外的方法返回 `405`，包括 `POST /telemetry/v1`。匿名故障统计默认关闭。开启后如有错误计数，Android 客户端先发 GET 探测，只有收到 `204` 且响应头 `X-Siren-Telemetry: 1` 时才会提交报告。

## 下载页和应用内更新

- 下载页只为当前 HTTPS 域名下与构建号一致的 APK 提供直链。清单还需包含有效的版本名（`X.Y.Z`）、构建号、最低 API 级别、大小及文件 SHA-256。加载中、请求超时或校验失败时，直链和摘要均不可用。用户仍可前往 GitHub Releases，失败后还可以重试。
- 页面上的文件摘要来自清单。手动下载安装包时，使用同一发行版的 `SHA256SUMS.txt` 核对文件，另用 `apksigner` 核对签名证书指纹。
- Android 客户端在下载时核对实际字节数。响应包含长度时还会与清单比较。下载完成后，客户端会校验文件 SHA-256、包名、版本和签名证书。通过后才打开系统安装界面。

## 部署

1. 核对 [wrangler.jsonc](wrangler.jsonc) 的 `GITHUB_REPO` 和 `routes`。仓库配置已启用自定义域名 `siren.orionarm.asia`。使用自建站点时，请同步修改域名、应用与发布工作流中的更新源、网页中的仓库链接及签名证书指纹。先确认域名与 DNS 记录的归属。
2. 修改网页时，同步更新 `worker.js` 的 `SITE_REV` 和 `index.html` 引用的 JS、CSS 查询参数 `?v=`。更换长期缓存的截图时使用新文件名。
3. 在仓库根目录执行 `node --test deploy/cloudflare/site.test.mjs`。测试使用 Node.js 20+ 内置模块和本地模拟数据，无需云端账号。
4. 在本目录执行以下命令，将 Worker 和 `public/` 一同部署。

```bash
npx wrangler login
npx wrangler deploy
```

也可以通过控制台部署 `worker.js` 并设置文本变量 `GITHUB_REPO` 和自定义域名。没有 `ASSETS` 绑定时，需先将网页文件发布到配置仓库的 `main` 分支。

## 上线核验

使用发布清单中的真实构建号替换 `<N>`。在浏览器检查版本和文件摘要，模拟断网后点击“刷新”，确认直链与旧摘要消失，切换语言后仍可前往 GitHub Releases。联网后点击“重试”应恢复直链。

```bash
curl -i https://siren.orionarm.asia/update.json
curl -I "https://siren.orionarm.asia/releases/siren-<N>.apk"
curl -i https://siren.orionarm.asia/telemetry/v1           # 404
curl -i -X POST https://siren.orionarm.asia/telemetry/v1   # 405
```

## English

The Worker serves a download page and proxies GitHub Releases. The Android client rejects redirects. The Worker follows upstream redirects and returns successful HTTPS requests for the manifest and APK directly with status `200`.

- `GET` and `HEAD /update.json` use a 60-second cache. The Worker checks the 32 KiB limit, UTF-8, JSON, schema and package name. The page additionally checks the version, build, minimum API, size, checksum and exact same-origin HTTPS APK URL. While loading or after failure, only GitHub Releases is available for downloads.
- `/releases/siren-<N>.apk` serves the requested build. If the latest release lacks it, the Worker checks the ten most recent releases. Successful GET responses are cached for a year. Use a new build number for every APK. The Worker forwards `Content-Length` when available. Android checks the byte count, SHA-256, package name, version and signing certificate before opening the installer.
- HTTPS GET and HEAD requests to `/telemetry/v1` return `404`. POST returns `405`. Anonymous error counts are off by default. Even when enabled, the client only submits a report if a GET probe returns `204` with `X-Siren-Telemetry: 1`.

Check `GITHUB_REPO` and the enabled custom domain in [wrangler.jsonc](wrangler.jsonc). Keep the app and release workflow origins, repository links and signing certificate fingerprint consistent with the deployment. Update `SITE_REV` and both `?v=` asset URLs together when changing the site. Run `node --test deploy/cloudflare/site.test.mjs` from the repository root with Node.js 20 or later. Use the Wrangler commands above from this directory to deploy the Worker and static assets. Without an `ASSETS` binding, the Worker falls back to the configured repository’s `main` branch.

After deploying, check the endpoints above using the actual build number. Refresh the page’s release information while offline, switch languages and retry once online. Verify that the old checksum and APK link disappear during the outage. Compare manual downloads with the matching release’s `SHA256SUMS.txt` and check the signing certificate separately.
