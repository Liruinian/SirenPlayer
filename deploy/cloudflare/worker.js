/**
 * Siren Offline Player — Serverless OTA Proxy (Cloudflare Worker)
 *
 * Serves:
 *   GET|HEAD /update.json                  -> Latest GitHub Release update.json (HTTP 200, 60s edge cache)
 *   GET|HEAD /releases/siren-<N>.apk       -> Exact GitHub Release APK stream (HTTP 200, zero redirect, immutable cache)
 *   GET|HEAD /telemetry/v1                 -> 404 (telemetry disabled)
 *   GET|HEAD /, /index.html, /app.js, /styles.css, /assets/shot-*.jpg -> site
 *   Other HTTPS routes -> 404; methods other than GET and HEAD -> 405
 */

const APK_PATTERN = /^\/releases\/(siren-[0-9]+\.apk)$/;
const SITE_IMAGE_PATTERN = /^\/assets\/(shot-(?:portrait|landscape)-[a-z0-9-]+\.jpg)$/;
const SITE_REV = "r3";
const SITE_FILES = {
  "/": { file: "index.html", type: "text/html; charset=utf-8", ttl: 120 },
  "/index.html": { file: "index.html", type: "text/html; charset=utf-8", ttl: 120 },
  "/styles.css": { file: "styles.css", type: "text/css; charset=utf-8", ttl: 300 },
  "/app.js": { file: "app.js", type: "application/javascript; charset=utf-8", ttl: 300 },
};
const SITE_CSP = "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self' https://static.cloudflareinsights.com; connect-src 'self' https://cloudflareinsights.com; base-uri 'none'; frame-ancestors 'self'";
const MAX_MANIFEST_BYTES = 32768;
const PACKAGE_NAME = "com.siren.offline";

const SECURITY_HEADERS = {
  "X-Content-Type-Options": "nosniff",
  "Referrer-Policy": "no-referrer",
  "Content-Security-Policy": "default-src 'none'",
  "Strict-Transport-Security": "max-age=31536000; includeSubDomains",
};

function makeHeaders(extra = {}) {
  return new Headers({ ...SECURITY_HEADERS, ...extra });
}

function notFound() {
  return new Response("Not Found", {
    status: 404,
    headers: makeHeaders({
      "Content-Type": "text/plain; charset=utf-8",
      "Cache-Control": "no-store",
    }),
  });
}

function methodNotAllowed() {
  return new Response("Method Not Allowed", {
    status: 405,
    headers: makeHeaders({
      Allow: "GET, HEAD",
      "Content-Type": "text/plain; charset=utf-8",
      "Cache-Control": "no-store",
    }),
  });
}

function upstreamHeaders(env, accept) {
  const headers = new Headers({
    "User-Agent": "Siren-OTA-Worker/2.0",
    Accept: accept,
  });
  if (env.GITHUB_TOKEN) {
    headers.set("Authorization", `Bearer ${env.GITHUB_TOKEN}`);
  }
  return headers;
}

async function readBoundedBytes(stream, maxBytes) {
  if (!stream) return null;
  const reader = stream.getReader();
  const chunks = [];
  let total = 0;
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      total += value.byteLength;
      if (total > maxBytes) {
        await reader.cancel();
        return null;
      }
      chunks.push(value);
    }
  } finally {
    reader.releaseLock();
  }
  const merged = new Uint8Array(total);
  let offset = 0;
  for (const chunk of chunks) {
    merged.set(chunk, offset);
    offset += chunk.byteLength;
  }
  return merged;
}

async function handleManifest(request, env, ctx, repo) {
  const cache = caches.default;
  const cacheKey = new Request(new URL("/update.json", request.url).toString(), { method: "GET" });
  const cached = await cache.match(cacheKey);
  if (cached) {
    return request.method === "HEAD"
      ? new Response(null, { status: cached.status, headers: cached.headers })
      : cached;
  }

  const upstreamUrl = `https://github.com/${repo}/releases/latest/download/update.json`;
  const upstream = await fetch(upstreamUrl, {
    method: "GET",
    redirect: "follow",
    headers: upstreamHeaders(env, "application/json"),
  });

  if (upstream.status !== 200) {
    console.error(JSON.stringify({ event: "manifest_upstream_error", repo, status: upstream.status }));
    return new Response("Release manifest unavailable", {
      status: upstream.status === 404 ? 404 : 502,
      headers: makeHeaders({
        "Content-Type": "text/plain; charset=utf-8",
        "Cache-Control": "no-store",
      }),
    });
  }

  const bodyBytes = await readBoundedBytes(upstream.body, MAX_MANIFEST_BYTES);
  if (!bodyBytes || bodyBytes.byteLength === 0) {
    console.error(JSON.stringify({ event: "manifest_invalid_size", repo }));
    return new Response("Invalid manifest size", {
      status: 502,
      headers: makeHeaders({ "Cache-Control": "no-store" }),
    });
  }

  let parsed;
  try {
    parsed = JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(bodyBytes));
  } catch (err) {
    console.error(JSON.stringify({ event: "manifest_malformed_json", repo, error: String(err) }));
    return new Response("Malformed manifest", {
      status: 502,
      headers: makeHeaders({ "Cache-Control": "no-store" }),
    });
  }

  if (parsed?.schema !== 1 || parsed?.packageName !== PACKAGE_NAME) {
    console.error(JSON.stringify({ event: "manifest_identity_mismatch", repo }));
    return new Response("Manifest identity mismatch", {
      status: 502,
      headers: makeHeaders({ "Cache-Control": "no-store" }),
    });
  }

  const headers = makeHeaders({
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": String(bodyBytes.byteLength),
    "Cache-Control": "public, max-age=60, s-maxage=60, must-revalidate",
  });

  const response = new Response(bodyBytes, { status: 200, headers });
  ctx.waitUntil(cache.put(cacheKey, response.clone()));
  console.log(JSON.stringify({ event: "manifest_cached", repo, versionCode: parsed.versionCode }));

  return request.method === "HEAD" ? new Response(null, { status: 200, headers }) : response;
}

async function resolveOlderAssetUrl(env, repo, filename) {
  const apiUrl = `https://api.github.com/repos/${repo}/releases?per_page=10`;
  const res = await fetch(apiUrl, {
    method: "GET",
    headers: upstreamHeaders(env, "application/vnd.github+json"),
  });
  if (res.status !== 200) return null;
  const releases = await res.json();
  if (!Array.isArray(releases)) return null;
  for (const rel of releases) {
    if (rel?.draft || !Array.isArray(rel?.assets)) continue;
    const match = rel.assets.find((a) => a?.name === filename && typeof a?.browser_download_url === "string");
    if (match) return match.browser_download_url;
  }
  return null;
}

async function handleApk(request, env, ctx, repo, filename) {
  const cache = caches.default;
  const cacheKey = new Request(new URL(`/releases/${filename}`, request.url).toString(), { method: "GET" });
  const isHead = request.method === "HEAD";

  const cached = await cache.match(cacheKey);
  if (cached) {
    return isHead ? new Response(null, { status: cached.status, headers: cached.headers }) : cached;
  }

  // Fast path: latest release asset (zero GitHub REST API calls).
  const latestUrl = `https://github.com/${repo}/releases/latest/download/${filename}`;
  let upstream = await fetch(latestUrl, {
    method: isHead ? "HEAD" : "GET",
    redirect: "follow",
    headers: upstreamHeaders(env, "application/octet-stream"),
  });

  // Fallback path: requesting a previous release asset.
  if (upstream.status === 404) {
    const olderUrl = await resolveOlderAssetUrl(env, repo, filename);
    if (!olderUrl) return notFound();
    upstream = await fetch(olderUrl, {
      method: isHead ? "HEAD" : "GET",
      redirect: "follow",
      headers: upstreamHeaders(env, "application/octet-stream"),
    });
  }

  if (upstream.status !== 200) {
    console.error(JSON.stringify({ event: "apk_upstream_error", repo, filename, status: upstream.status }));
    return new Response("Release package unavailable", {
      status: upstream.status === 404 ? 404 : 502,
      headers: makeHeaders({
        "Content-Type": "text/plain; charset=utf-8",
        "Cache-Control": "no-store",
      }),
    });
  }

  const headers = makeHeaders({
    "Content-Type": "application/vnd.android.package-archive",
    "Content-Disposition": `attachment; filename="${filename}"`,
    "Cache-Control": "public, max-age=31536000, immutable",
  });
  const contentLength = upstream.headers.get("Content-Length");
  if (contentLength) headers.set("Content-Length", contentLength);
  const etag = upstream.headers.get("ETag");
  if (etag) headers.set("ETag", etag);

  if (isHead) {
    return new Response(null, { status: 200, headers });
  }

  const response = new Response(upstream.body, { status: 200, headers });
  ctx.waitUntil(cache.put(cacheKey, response.clone()));
  console.log(JSON.stringify({ event: "apk_streamed", repo, filename, contentLength }));
  return response;
}

async function handleSiteFile(request, env, ctx, repo, cachePath, relFile, contentType, ttl, isImmutable) {
  if (env.ASSETS) {
    const local = await env.ASSETS.fetch(request);
    if (local.status === 200) return local;
  }
  const cache = caches.default;
  const cacheUrl = new URL(cachePath, request.url);
  if (!isImmutable) cacheUrl.searchParams.set("_rev", SITE_REV);
  const cacheKey = new Request(cacheUrl.toString(), { method: "GET" });
  const isHead = request.method === "HEAD";
  const cached = await cache.match(cacheKey);
  if (cached) {
    return isHead ? new Response(null, { status: cached.status, headers: cached.headers }) : cached;
  }
  const rawUrl = `https://raw.githubusercontent.com/${repo}/main/deploy/cloudflare/public/${relFile}`;
  const upstream = await fetch(rawUrl, {
    method: isHead ? "HEAD" : "GET",
    redirect: "follow",
    headers: upstreamHeaders(env, contentType.split(";")[0]),
  });
  if (upstream.status !== 200) return notFound();
  const headers = makeHeaders({
    "Content-Type": contentType,
    "Content-Security-Policy": SITE_CSP,
    "X-Frame-Options": "SAMEORIGIN",
    "Cache-Control": isImmutable
      ? "public, max-age=31536000, immutable"
      : `public, max-age=${ttl}, s-maxage=${ttl}, must-revalidate`,
  });
  const len = upstream.headers.get("Content-Length");
  if (len) headers.set("Content-Length", len);
  if (isHead) return new Response(null, { status: 200, headers });
  const response = new Response(upstream.body, { status: 200, headers });
  ctx.waitUntil(cache.put(cacheKey, response.clone()));
  return response;
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    if (url.protocol === "http:") {
      url.protocol = "https:";
      return Response.redirect(url.toString(), 301);
    }

    if (request.method !== "GET" && request.method !== "HEAD") {
      return methodNotAllowed();
    }

    const repo = (env.GITHUB_REPO || "").trim();
    if (!/^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+$/.test(repo)) {
      console.error(JSON.stringify({ event: "worker_misconfigured" }));
      return new Response("Worker GITHUB_REPO not configured", {
        status: 500,
        headers: makeHeaders({ "Cache-Control": "no-store" }),
      });
    }

    if (url.pathname === "/update.json") {
      return handleManifest(request, env, ctx, repo);
    }

    const apkMatch = APK_PATTERN.exec(url.pathname);
    if (apkMatch) {
      return handleApk(request, env, ctx, repo, apkMatch[1]);
    }

    if (url.pathname === "/telemetry/v1") {
      return notFound();
    }

    const siteEntry = SITE_FILES[url.pathname];
    if (siteEntry) {
      return handleSiteFile(
        request,
        env,
        ctx,
        repo,
        url.pathname === "/" ? "/index.html" : url.pathname,
        siteEntry.file,
        siteEntry.type,
        siteEntry.ttl,
        false
      );
    }

    const imgMatch = SITE_IMAGE_PATTERN.exec(url.pathname);
    if (imgMatch) {
      return handleSiteFile(
        request,
        env,
        ctx,
        repo,
        `/assets/${imgMatch[1]}`,
        `assets/${imgMatch[1]}`,
        "image/jpeg",
        31536000,
        true
      );
    }

    return notFound();
  },
};
