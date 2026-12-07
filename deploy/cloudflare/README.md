# Cloudflare Worker 无服务器 OTA 代理部署指南

本目录提供零服务器、零绑卡、纯免费的 **Cloudflare Worker**，用于将 `https://siren.orionarm.asia` 的 OTA 请求代理并缓存在 Cloudflare 全球边缘节点，上游数据源为公开的 **GitHub Releases**。

## 为什么不用直接 302 跳转 GitHub？

- 客户端 `UpdateClient.java` 开启了 `setInstanceFollowRedirects(false)` 并强制校验 `apkUrl`、精确 `Content-Length`、SHA-256 与 APK 签名证书。
- 本 Worker 在 Cloudflare 边缘服务端跟随 GitHub Releases 的 302 跳转，对手机直接返回 **`HTTP 200`** 流式响应并做长期边缘缓存，既完全不暴露个人服务器 IP，也能显著改善国内下载稳定性与抗 DDoS 能力。

## 路由行为

| 路径 | 方法 | 行为 |
| :--- | :--- | :--- |
| `/update.json` | `GET`, `HEAD` | 代理最新 GitHub Release 的 `update.json`，验证 JSON 结构后缓存 60 秒 |
| `/releases/siren-<N>.apk` | `GET`, `HEAD` | 流式代理对应版本 APK，透传精确 `Content-Length`，缓存 `immutable` |
| `/telemetry/v1` | 任意 | 返回 `404`（无后端遥测，客户端原生静默跳过） |
| 其他路径 / 其他方法 | 任意 | 返回 `404` / `405` |

## 部署步骤（两种方式任选其一）

### 方式一：命令行一键部署（推荐）

1. 确认 [`wrangler.jsonc`](wrangler.jsonc) 中的 `GITHUB_REPO` 为 `Liruinian/SirenPlayer`，如使用自定义域名则取消注释 `routes` 段。
2. 在 Cloudflare DNS 中删除 `siren.orionarm.asia` 原先指向 ECS 的 A/AAAA 记录（Cloudflare Custom Domain 会自动托管 DNS 与 TLS 证书）。
3. 在本目录执行：
   ```bash
   npx wrangler login
   npx wrangler deploy
   ```

### 方式二：Cloudflare 网页控制台部署（零本地工具）

1. 登录 Cloudflare Dashboard → **Workers & Pages** → **Create Worker**（名称如 `siren-ota-proxy`）。
2. 将 [`worker.js`](worker.js) 完整粘贴保存并点击 **Deploy**。
3. 进入 Worker 的 **Settings → Variables and Secrets**，添加普通文本变量：
   - `GITHUB_REPO` = `你的用户名/你的仓库名`
4. 进入 **Settings → Domains & Routes → Add → Custom Domain**，添加 `siren.orionarm.asia`（先确保 DNS 中没有冲突的旧 A 记录）。

## 推荐附加防护（Cloudflare 免费套餐）

- **SSL/TLS**：开启 **Always Use HTTPS** 与 **Minimum TLS Version = 1.2**。
- **Security → WAF → Rate limiting rules**：对 `URI Path starts with /releases/` 添加免费速率限制规则（如每 10 秒超过 10 次请求则拦截）。
- **Bots**：开启 **Bot Fight Mode**。

## 验证上线

发布首个正式版 GitHub Release 后执行：

```bash
curl -i https://siren.orionarm.asia/update.json
curl -I https://siren.orionarm.asia/releases/siren-10.apk
curl -i -X POST https://siren.orionarm.asia/update.json   # 应返回 405
curl -i https://siren.orionarm.asia/telemetry/v1          # 应返回 404
```
