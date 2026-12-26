// Run from the repository root with node --test deploy/cloudflare/site.test.mjs
import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { setImmediate as settle } from "node:timers/promises";
import vm from "node:vm";

const source = (file) => readFileSync(new URL(file, import.meta.url), "utf8");
const html = source("public/index.html");
const script = new vm.Script(source("public/app.js"), { filename: "public/app.js" });
const workerCode = source("worker.js");
const origin = "https://example.invalid";
const release = {
  schema: 1, packageName: "com.siren.offline", versionCode: 11, versionName: "2.1.0",
  minSdk: 26, apkUrl: origin + "/releases/siren-11.apk", size: 1048576, sha256: "a".repeat(64),
  notes: "版本说明", notesEn: "Release notes",
};

// Run the whole site script, including boot, language switching, retry and copy handlers.
// Keep enough of the real markup to catch unsafe defaults even when JS doesn't run.
const noop = () => {};
const drawing = {
  setTransform: noop, clearRect: noop, beginPath: noop, moveTo: noop, lineTo: noop,
  stroke: noop, arc: noop, fillRect: noop, fillText: noop, getImageData: () => ({ data: [] }),
};

function element(attrs = "", text = "") {
  const read = (name) => attrs.match(new RegExp('\\s' + name + '="([^"]*)"'))?.[1];
  const events = {};
  return {
    id: read("id"), dataset: { copy: read("data-copy"), i18n: read("data-i18n") },
    hidden: /\shidden\b/.test(attrs), disabled: /\sdisabled\b/.test(attrs),
    href: read("href"), download: /\sdownload\b/.test(attrs) ? read("download") ?? "" : undefined,
    textContent: text.trim(), classList: { toggle: noop, add: noop, remove: noop }, style: {},
    setAttribute(k, v) { this[k] = v; }, removeAttribute(k) { delete this[k]; },
    addEventListener(type, fn) { events[type] = fn; },
    click() { if (!this.disabled) return events.click(); },
    getContext: () => drawing, appendChild: noop, querySelectorAll: () => [],
  };
}

function markup() {
  const nodes = Array.from(html.matchAll(/<\w+([^>]+)>([^<]*)/g), ([, attrs, text]) => element(attrs, text));
  const byId = Object.fromEntries(nodes.filter((n) => n.id).map((n) => [n.id, n]));
  const querySelectorAll = (selector) => {
    if (selector === "[data-copy]") return nodes.filter((n) => n.dataset.copy !== undefined);
    if (selector === "[data-i18n]") return nodes.filter((n) => n.dataset.i18n);
    return [];
  };
  const document = {
    documentElement: {}, getElementById: (id) => byId[id], querySelectorAll, createElement: () => element(),
  };
  return { document, byId };
}

function runPage(language = "zh-CN") {
  const { document, byId } = markup();
  const clipboard = [];
  const requests = [];
  let timeout;
  script.runInNewContext({
    document, location: new URL(origin), AbortController,
    navigator: { language, clipboard: { writeText: (value) => clipboard.push(value) } },
    window: { innerWidth: 1024, innerHeight: 768, addEventListener: noop },
    IntersectionObserver: class { observe() {} }, requestAnimationFrame: noop,
    setTimeout(fn, ms) { if (ms === 12000) timeout = fn; return fn; },
    clearTimeout(fn) { if (fn === timeout) timeout = undefined; },
    fetch: (url, options) => new Promise((resolve, reject) => {
      requests.push({ url, options, resolve, reject });
      options.signal.addEventListener("abort", () => reject(new Error("timeout")));
    }),
  });
  return { el: byId, requests, clipboard, expire: () => timeout() };
}

function assertFallback(el) {
  assert.equal(el.githubReleases.href, "https://github.com/Liruinian/SirenPlayer/releases/latest");
  assert.equal(el.githubReleases.hidden, false);
  for (const id of ["dlVersionBadge", "dlSpecs", "dlShaBox", "directApkBtn"]) assert.ok(el[id].hidden, id);
  for (const id of ["dlVersionBadge", "dlCode", "dlSize", "dlSdk", "dlSha"]) assert.equal(el[id].textContent, "", id);
  assert.equal(el.heroVersion.textContent, "—");
  assert.equal(el.heroSize.textContent, "—");
  assert.equal(el.directApkBtn.href, undefined);
  assert.equal(el.directApkBtn.download, undefined);
  assert.equal(el.copyApkSha.disabled, true);
  assert.equal(el.copyApkSha.dataset.copy, "");
  assert.match(el.dlNotes.textContent, /GitHub Releases/);
}

test("static HTML has no unconfirmed APK link, checksum or version", () => {
  assertFallback(markup().byId);
  assert.doesNotMatch(html, /LIVE SYNCED|\/releases\/siren-\d+\.apk/);
  assert.match(source("public/styles.css"), /\.dl-card \[hidden\]\s*\{\s*display:\s*none/);
});

test("valid manifest, language change, refresh failure and retry keep the page consistent", async () => {
  const { el, requests, clipboard } = runPage();
  assertFallback(el);
  assert.match(el.dlStatus.textContent, /正在/);
  assert.ok(el.retryManifest.disabled);
  assert.equal(requests[0].url, "/update.json");
  assert.equal(requests[0].options.redirect, "error");
  el.langToggle.click();
  assert.match(el.dlStatus.textContent, /Checking/);
  requests[0].resolve(Response.json(release));
  await settle();
  assert.equal(el.dlStatus.textContent, "Release loaded");
  assert.equal(el.heroVersion.textContent, "v2.1.0");
  assert.equal(el.dlVersionBadge.textContent, "v2.1.0");
  assert.equal(el.dlCode.textContent, "11");
  assert.equal(el.heroSize.textContent, "1.00 MiB");
  assert.match(el.dlSize.textContent, /1\.00 MiB/);
  assert.match(el.dlSdk.textContent, /26/);
  assert.equal(el.dlNotes.textContent, release.notesEn);
  assert.equal(el.dlSha.textContent, release.sha256);
  assert.equal(el.directApkBtn.href, "/releases/siren-11.apk");
  assert.equal(el.directApkBtn.download, "siren-11.apk");
  for (const id of ["dlVersionBadge", "dlSpecs", "dlShaBox", "directApkBtn"]) assert.equal(el[id].hidden, false);
  await el.copyApkSha.click();
  assert.deepEqual(clipboard, [release.sha256]);
  el.langToggle.click();
  assert.equal(el.dlNotes.textContent, release.notes);
  assert.equal(requests.length, 1);

  const refresh = el.retryManifest.click();
  el.retryManifest.click();
  assert.equal(requests.length, 2);
  assertFallback(el);
  requests[1].reject(new Error("offline"));
  await refresh;
  assertFallback(el);
  assert.equal(el.retryManifest.textContent, "重试");
  el.langToggle.click();
  assertFallback(el);
  assert.equal(el.retryManifest.textContent, "Retry");
  assert.match(el.dlStatus.textContent, /^Unable to confirm release$/i);
  await el.copyApkSha.click();
  assert.deepEqual(clipboard, [release.sha256]);

  const retry = el.retryManifest.click();
  assertFallback(el);
  requests[2].resolve(Response.json({
    ...release, versionName: "2.2.0", versionCode: 12, minSdk: 28, notesEn: null,
    apkUrl: origin + "/releases/siren-12.apk", sha256: "b".repeat(64),
  }));
  await retry;
  assert.equal(el.directApkBtn.href, "/releases/siren-12.apk");
  assert.equal(el.dlVersionBadge.textContent, "v2.2.0");
  assert.match(el.dlSdk.textContent, /28/);
  assert.equal(el.dlNotes.textContent, release.notes);
  await el.copyApkSha.click();
  assert.deepEqual(clipboard, [release.sha256, "b".repeat(64)]);
});

test("a stalled connection times out and offers retry", async () => {
  const { el, expire, requests } = runPage("en");
  expire();
  await settle();
  assert.ok(requests[0].options.signal.aborted);
  assertFallback(el);
  assert.equal(el.retryManifest.disabled, false);
  assert.equal(el.retryManifest.textContent, "Retry");
});

for (const [name, reply] of [
  ["HTTP 404", new Response(null, { status: 404 })],
  ["HTTP 503", new Response(null, { status: 503 })],
  ["incomplete HTTP response", Response.json(release, { status: 206 })],
  ["malformed JSON", new Response("{")],
  ["missing fields", Response.json({ schema: 1, packageName: release.packageName })],
  ...Object.entries({
    "wrong schema": { schema: 2 }, "wrong package": { packageName: "other.app" },
    "invalid version": { versionName: " " }, "missing version": { versionName: undefined },
    "fractional build": { versionCode: 11.5, apkUrl: origin + "/releases/siren-11.5.apk" },
    "zero size": { size: 0 }, "oversized APK": { size: 150 * 1024 * 1024 + 1 },
    "invalid SDK": { minSdk: "26" }, "bad checksum": { sha256: "g".repeat(64) },
    "wrong host": { apkUrl: "https://other.invalid/releases/siren-11.apk" },
    "wrong build URL": { apkUrl: origin + "/releases/siren-10.apk" },
    "invalid notes": { notesEn: {} },
  }).map(([name, fields]) => [name, Response.json({ ...release, ...fields })]),
]) {
  test(name + " leaves only GitHub Releases available", async () => {
    const { el, requests } = runPage();
    requests[0].resolve(reply);
    await settle();
    assertFallback(el);
    assert.equal(el.dlStatus.textContent, "未能确认版本");
    assert.equal(el.retryManifest.hidden, false);
    assert.equal(el.retryManifest.disabled, false);
  });
}

test("Worker method handling, upstream validation, cache keys and response lengths", async (t) => {
  // Import the module Worker without assuming a package.json module type on Node 20.
  const { default: worker } = await import("data:text/javascript;base64," + Buffer.from(workerCode).toString("base64"));
  const cache = new Map();
  const previous = Object.getOwnPropertyDescriptor(globalThis, "caches");
  t.after(() => {
    if (previous) Object.defineProperty(globalThis, "caches", previous);
    else delete globalThis.caches;
  });
  globalThis.caches = { default: {
    match: async (key) => cache.get(key.url)?.clone(),
    put: async (key, value) => cache.set(key.url, value),
  } };
  const replies = [];
  const fetch = t.mock.method(globalThis, "fetch", async () => {
    assert.ok(replies.length, "unexpected upstream fetch");
    return replies.shift();
  });
  t.mock.method(console, "log", noop);
  t.mock.method(console, "error", noop);
  async function get(path, method = "GET") {
    const pending = [];
    const response = await worker.fetch(new Request(origin + path, { method }),
      { GITHUB_REPO: "example/repo" }, { waitUntil: (work) => pending.push(work) });
    await Promise.all(pending);
    return response;
  }
  assert.equal((await get("/telemetry/v1")).status, 404);
  assert.equal((await get("/telemetry/v1", "HEAD")).status, 404);
  assert.equal((await get("/telemetry/v1", "POST")).status, 405);
  assert.equal((await get("/unknown")).status, 404);
  assert.equal(fetch.mock.callCount(), 0);

  replies.push(new Response("x".repeat(32769)), new Response("{"), Response.json({ ...release, packageName: "other" }));
  for (let n = 0; n < 3; n++) assert.equal((await get("/update.json")).status, 502);
  replies.push(Response.json(release));
  assert.deepEqual(await (await get("/update.json")).json(), release);
  const head = await get("/update.json", "HEAD");
  assert.equal(head.status, 200);
  assert.equal(await head.text(), "");
  assert.equal(+head.headers.get("content-length"), Buffer.byteLength(JSON.stringify(release)));
  assert.equal(fetch.mock.callCount(), 4);

  replies.push(new Response("apk", { headers: { "Content-Length": "3" } }));
  assert.equal(await (await get("/releases/siren-11.apk")).text(), "apk");
  const apk = await get("/releases/siren-11.apk", "HEAD");
  assert.equal(apk.headers.get("content-length"), "3");
  assert.equal(await apk.text(), "");
  assert.equal(fetch.mock.callCount(), 5);
  replies.push(new Response(null, { status: 404 }),
    Response.json([{ assets: [{ name: "siren-9.apk", browser_download_url: origin + "/old" }] }]),
    new Response("old"));
  const old = await get("/releases/siren-9.apk");
  assert.equal(old.status, 200);
  assert.equal(old.headers.get("content-length"), null);
  assert.equal(await old.text(), "old");
  replies.push(new Response("site"));
  assert.equal(await (await get("/")).text(), "site");
  const revision = workerCode.match(/const SITE_REV = "([^"]+)"/)[1];
  assert.ok(cache.has(origin + "/index.html?_rev=" + revision));
  assert.ok(html.includes("/app.js?v=" + revision));
  assert.ok(html.includes("/styles.css?v=" + revision));
});
