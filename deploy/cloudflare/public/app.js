/* ==========================================================================
   Siren Offline Player — Interactive Particle Morphing & Showcase Engine
   Inspired by Arknights (ak.hypergryph.com) Dot-Matrix World Canvas
   ========================================================================== */
(() => {
  "use strict";

  // --------------------------------------------------------------------------
  // 1. Bilingual Dictionary (ZH / EN)
  // --------------------------------------------------------------------------
  const I18N = {
    zh: {
      brandTitle: "塞壬离线",
      navIndex: "首页",
      navFeatures: "核心特性",
      navInterface: "实机界面",
      navSecurity: "安全与声明",
      navDownload: "获取安装",
      navCta: "立即下载",
      heroKicker: "OPEN SOURCE // ANDROID 8.0+ // GPL-3.0",
      heroTitle: "塞壬离线播放器",
      heroDesc: "为塞壬唱片公开曲库打造的轻量、无广告第三方 Android 客户端。支持无损原声播放、离线曲库管理、精准居中同步歌词与全界面横竖屏自适应。",
      metricVersion: "最新版本",
      metricSize: "安装包体积",
      metricAudio: "音频引擎",
      heroBtnDownload: "获取正式版 APK",
      heroBtnPreview: "浏览真机界面",
      hudHint: "移动鼠标与粒子阵列交互",
      feat1Zh: "无损直出",
      feat1Desc: "基于 AndroidX Media3（ExoPlayer）原生解码，直接播放官方 WAV / FLAC / MP3 原声，实时展示采样率、位深与码率信息。",
      feat2Zh: "离线曲库",
      feat2Desc: "WorkManager 后台下载队列，支持整张专辑或多选批量缓存，自动校验完整性并同步缓存封面与歌词，断网畅听无压力。",
      feat3Zh: "同步歌词",
      feat3Desc: "内置双语 LRC 时间轴解析，在专辑封面区域原位丝滑切换居中同步歌词，支持点击任意词句跳播与进度条实时预览。",
      feat4Zh: "横竖双态",
      feat4Desc: "竖屏 2 列精致封面卡片，横屏自动切换单行整合顶栏、5 列专辑网格、双栏详情与左右分栏播放器，并自动避让挖孔刘海。",
      feat5Zh: "安全更新",
      feat5Desc: "全链路零重定向 HTTPS 分发，客户端强制核验精确字节数、SHA-256 哈希与 APK 签名证书一致性后才允许唤起安装。",
      feat6Zh: "开源纯粹",
      feat6Desc: "GPL-3.0 协议完全开源，R8 压缩后仅 1.6 MB，零广告、零追踪、关闭云备份，所有播放记录与偏好仅存设备本地。",
      morphHint: "悬停或点击左侧条目切换粒子形态",
      uiTitle: "真机实拍 · 横竖双态美学",
      filterAll: "全部 (7)",
      filterPortrait: "竖屏 (4)",
      filterLandscape: "横屏 (3)",
      zoomHint: "点击放大查看",
      secTitle: "可验证的安全性与开源合规",
      sec1Title: "三重 OTA 强校验机制",
      sec1Body: "客户端禁用明文流量与自动跳转，下载更新前依次验证 manifest schema、精确 Content-Length、文件 SHA-256 摘要，并读取 APK 证书与当前已安装应用签名进行逐字节比对。",
      sec2Title: "无服务器全球边缘分发",
      sec2Body: "由 GitHub Actions 自动完成正式密钥签名、R8 瘦身、证书指纹门禁及 Build Provenance 构建溯源并归档至 GitHub Releases；Cloudflare 全球边缘节点缓存代理并提供 WAF 限速防护，零暴露任何个人服务器。",
      sec3Title: "本地隐私与版权免责声明",
      sec3Body: "本软件为独立开源第三方客户端（GPL-3.0），与鹰角网络（Hypergryph）、塞壬唱片（Monster Siren Records）及相关版权方无任何关联或授权关系。本站点及仓库不托管、不分发任何音频、歌词与专辑封面，全部媒体资源均由用户设备直接向官方公开接口获取。请遵守所在地法律法规，仅限个人学习、研究与欣赏。播放记录、收藏、离线文件与偏好设置均仅存设备本地（allowBackup=false），零追踪、零上报。",
      copyBtn: "复制",
      copied: "已复制到剪贴板",
      dlHeading: "获取塞壬离线播放器",
      specCode: "构建号",
      specSize: "文件大小",
      specSdk: "系统要求",
      specLicense: "开源协议",
      dlNotesLabel: "RELEASE NOTES // 更新说明",
      dlPrimaryBtn: "直接下载 APK（Cloudflare 边缘加速）",
      dlGithubBtn: "GitHub Releases 镜像",
      dlMigrationTip: "提示：自 v2.0.0 起全面启用独立正式发布签名。若手机装有早期 v1.5.x 调试签名测试版，请先卸载一次再安装正式版；此后所有新版本均可在应用内无缝 OTA 升级。",
      footerCopy: "Siren Offline Player · 非官方开源客户端 · 全部音乐、歌词与封面版权均归鹰角网络 / 塞壬唱片所有。",
    },
    en: {
      brandTitle: "Siren Offline",
      navIndex: "Home",
      navFeatures: "Features",
      navInterface: "Interface",
      navSecurity: "Security",
      navDownload: "Download",
      navCta: "Download",
      heroKicker: "OPEN SOURCE // ANDROID 8.0+ // GPL-3.0",
      heroTitle: "Siren Offline Player",
      heroDesc: "A lightweight, ad-free open-source Android client for the public Monster Siren Records catalog — featuring lossless audio, local offline caching, centered synced lyrics, and full landscape adaptation.",
      metricVersion: "Latest Release",
      metricSize: "APK Size",
      metricAudio: "Audio Engine",
      heroBtnDownload: "Download Release APK",
      heroBtnPreview: "Explore Interface",
      hudHint: "Move cursor to interact with dot matrix",
      feat1Zh: "Lossless",
      feat1Desc: "Powered by AndroidX Media3 (ExoPlayer) for native WAV / FLAC / MP3 decoding with live sample rate, bit depth, and bitrate inspection.",
      feat2Zh: "Offline Vault",
      feat2Desc: "Background WorkManager queue supporting full-album or batch downloads with artwork and lyrics cached locally for seamless offline playback.",
      feat3Zh: "Synced Lyrics",
      feat3Desc: "Built-in bilingual LRC parser with smooth cover-to-lyrics crossfade, centered auto-scroll, tap-to-seek lines, and real-time SeekBar preview.",
      feat4Zh: "Adaptive UI",
      feat4Desc: "2-column portrait album grid smoothly transforms into a unified landscape toolbar, 5-column grid, 2-pane album details, and split full player with cutout support.",
      feat5Zh: "Verified OTA",
      feat5Desc: "Zero-redirect HTTPS delivery enforcing manifest schema checks, exact Content-Length, SHA-256 verification, and byte-exact signing certificate matching.",
      feat6Zh: "Open Source",
      feat6Desc: "Fully open-source under GPL-3.0, R8-shrunk to just 1.6 MB, zero ads, zero telemetry, cloud backup disabled — everything stays on your device.",
      morphHint: "Hover or select items to morph particle matrix",
      uiTitle: "Real Device Captures · Portrait & Landscape",
      filterAll: "All (7)",
      filterPortrait: "Portrait (4)",
      filterLandscape: "Landscape (3)",
      zoomHint: "Click to enlarge",
      secTitle: "Verifiable Security & Open-Source Compliance",
      sec1Title: "Triple-Layer OTA Verification",
      sec1Body: "Cleartext traffic and HTTP redirects are disabled. Before invoking Android's installer, UpdateClient validates schema, exact Content-Length, SHA-256 checksum, and exact signing certificate match against the installed app.",
      sec2Title: "Serverless Edge Distribution",
      sec2Body: "GitHub Actions builds signed R8-minified APKs with certificate pinning and build provenance attestations, published to GitHub Releases and cached globally on Cloudflare Edge with WAF rate limiting.",
      sec3Title: "Local Privacy & Copyright Notice",
      sec3Body: "Independent open-source third-party client (GPL-3.0) with no affiliation or authorization from Hypergryph or Monster Siren Records. No audio, lyrics, or artwork are hosted or mirrored here; all media streams directly from official public endpoints. Playback history, favorites, and offline files remain exclusively on-device (allowBackup=false).",
      copyBtn: "Copy",
      copied: "Copied to clipboard",
      dlHeading: "Get Siren Offline Player",
      specCode: "Build",
      specSize: "Package Size",
      specSdk: "Minimum OS",
      specLicense: "License",
      dlNotesLabel: "RELEASE NOTES",
      dlPrimaryBtn: "Direct Download APK (Cloudflare Edge)",
      dlGithubBtn: "GitHub Releases Mirror",
      dlMigrationTip: "Note: v2.0.0 introduces a dedicated release signing certificate. Users on pre-public v1.5.x debug-signed builds should uninstall once before installing v2.0.0; all future releases update seamlessly in-app.",
      footerCopy: "Siren Offline Player · Unofficial Open-Source Client · All music & artwork rights belong to Hypergryph / Monster Siren Records.",
    },
  };

  let lang = (navigator.language || "").toLowerCase().startsWith("zh") ? "zh" : "en";
  let liveManifest = null;

  // --------------------------------------------------------------------------
  // 2. Real Device Screenshot Catalog
  // --------------------------------------------------------------------------
  const SHOTS = [
    {
      src: "/assets/shot-portrait-player.jpg",
      mode: "portrait",
      zhTitle: "无损全屏播放器",
      enTitle: "Lossless Full Player",
      zhDesc: "自动提取专辑封面主色调生成沉浸渐变背景，支持音质参数详情弹窗、左右滑切歌与底部毛玻璃工具胶囊。",
      enDesc: "Cover-derived ambient gradient background, live PCM/FLAC format badge, swipe track controls, and glass action pill.",
    },
    {
      src: "/assets/shot-portrait-lyrics.jpg",
      mode: "portrait",
      zhTitle: "居中同步滚动歌词",
      enTitle: "Centered Synced Lyrics",
      zhDesc: "点击封面或歌词按钮原位丝滑切换，自动合并同时间戳双语 LRC 歌词，支持点击任意词句跳播与进度条实时联动。",
      enDesc: "In-place cover-to-lyrics crossfade with vertically centered highlight, bilingual LRC merging, tap-to-seek, and SeekBar sync.",
    },
    {
      src: "/assets/shot-portrait-library.jpg",
      mode: "portrait",
      zhTitle: "竖屏 · 专辑曲库",
      enTitle: "Portrait · Album Library",
      zhDesc: "2 列 1:1 方形封面网格、滑动分段胶囊标签、搜索过滤与悬浮迷你播放器，离开专辑返回精准保留原滚动像素位置。",
      enDesc: "2-column square album grid, sliding pill tabs, instant search, floating mini player, and exact scroll restoration.",
    },
    {
      src: "/assets/shot-portrait-album.jpg",
      mode: "portrait",
      zhTitle: "竖屏 · 专辑详情页",
      enTitle: "Portrait · Album Detail",
      zhDesc: "封面动态取色渐变、可展开简介卡、一键播放/下载整张专辑与带编号的曲目列表，上滑时顶栏自动切显专辑名。",
      enDesc: "Dynamic palette header, expandable intro card, one-tap play/download album actions, and numbered tracklist.",
    },
    {
      src: "/assets/shot-landscape-player.jpg",
      mode: "landscape",
      zhTitle: "横屏 · 左右分栏播放器",
      enTitle: "Landscape · Split Full Player",
      zhDesc: "为手机横屏量身打造的双栏舞台：左侧方形封面与同步歌词，右侧完整播控与横向毛玻璃功能条，零裁切零拥挤。",
      enDesc: "Non-scrolling 2-pane landscape player pairing a square artwork/lyrics stage on the left with spacious controls on the right.",
    },
    {
      src: "/assets/shot-landscape-library.jpg",
      mode: "landscape",
      zhTitle: "横屏 · 5 列沉浸专辑网格",
      enTitle: "Landscape · 5-Column Grid",
      zhDesc: "标签栏、搜索框与操作按钮整合为单行紧凑顶栏，铺开 5 列整齐方形封面并开启刘海挖孔沉浸避让，视野宽阔无黑边。",
      enDesc: "Unified single-row top bar, 5-column square covers, slim mini player, and edge-to-edge display cutout handling.",
    },
    {
      src: "/assets/shot-landscape-album.jpg",
      mode: "landscape",
      zhTitle: "横屏 · 双栏专辑详情",
      enTitle: "Landscape · 2-Pane Album View",
      zhDesc: "左侧独立展示专辑封面、介绍与播放/下载按钮，右侧可独立滚动浏览曲目表，兼顾大屏信息密度与单手操作效率。",
      enDesc: "Split-screen album detail with cover, intro, and action buttons pinned left and scrollable numbered tracks on the right.",
    },
  ];

  // --------------------------------------------------------------------------
  // 3. Arknights-Style Offscreen Dot-Matrix Particle Morph Engine
  // --------------------------------------------------------------------------
  const canvas = document.getElementById("particleCanvas");
  const ctx = canvas.getContext("2d");
  const PARTICLE_COUNT = 2350;
  const AMBIENT_COUNT = 150;
  const shapesCache = new Map();

  let width = window.innerWidth;
  let height = window.innerHeight;
  let dpr = Math.min(window.devicePixelRatio || 1, 2);
  let activeShapeKey = "siren";
  let currentSection = 0;
  let resonanceBoost = true;
  let mouse = { x: -9999, y: -9999, active: false };

  function sampleShape(drawFn, step = 6) {
    const size = 460;
    const off = document.createElement("canvas");
    off.width = size;
    off.height = size;
    const g = off.getContext("2d");
    g.clearRect(0, 0, size, size);
    drawFn(g, size);
    const data = g.getImageData(0, 0, size, size).data;
    const pts = [];
    for (let y = 0; y < size; y += step) {
      for (let x = 0; x < size; x += step) {
        const idx = (y * size + x) * 4;
        const a = data[idx + 3];
        if (a > 75) {
          const r = data[idx];
          const gr = data[idx + 1];
          const b = data[idx + 2];
          const isAccent = b > 210 && r < 100 ? "cyan" : r > 220 && b < 170 ? "amber" : "white";
          pts.push({
            nx: (x - size / 2) / (size / 2),
            ny: (y - size / 2) / (size / 2),
            color: isAccent,
          });
        }
      }
    }
    return pts;
  }

  function drawBaseCaption(g, size, text) {
    g.fillStyle = "#ffffff";
    g.font = "900 36px 'Bahnschrift', 'Segoe UI', sans-serif";
    g.textAlign = "center";
    g.textBaseline = "middle";
    g.fillText(text, size / 2, size * 0.86);
    g.fillStyle = "#22d3ee";
    g.fillRect(size * 0.13, size * 0.77, size * 0.74, 6);
  }

  const SHAPE_DRAWERS = {
    siren(g, s) {
      // Tactical diamond chevron frame (nod to Arknights triangular framing)
      g.strokeStyle = "#ffffff";
      g.lineWidth = 10;
      g.beginPath();
      g.moveTo(s * 0.5, s * 0.08);
      g.lineTo(s * 0.88, s * 0.68);
      g.moveTo(s * 0.5, s * 0.08);
      g.lineTo(s * 0.12, s * 0.68);
      g.stroke();

      // Concentric acoustic arcs
      g.strokeStyle = "#22d3ee";
      g.lineWidth = 8;
      g.beginPath();
      g.arc(s * 0.5, s * 0.44, s * 0.25, -Math.PI * 0.82, -Math.PI * 0.18);
      g.stroke();

      // 7 Siren Equalizer Bars
      const heights = [0.14, 0.25, 0.36, 0.46, 0.36, 0.25, 0.14];
      const barW = s * 0.052;
      const gap = s * 0.028;
      const totalW = heights.length * barW + (heights.length - 1) * gap;
      const startX = (s - totalW) / 2;
      heights.forEach((h, i) => {
        const bh = s * h;
        g.fillStyle = i === 3 ? "#22d3ee" : i === 2 || i === 4 ? "#f0bc84" : "#ffffff";
        g.fillRect(startX + i * (barW + gap), s * 0.46 - bh / 2, barW, bh);
      });
      drawBaseCaption(g, s, "SIREN OFFLINE");
    },

    lossless(g, s) {
      // Vinyl disc + inner pulse
      g.strokeStyle = "#ffffff";
      g.lineWidth = 10;
      g.beginPath();
      g.arc(s * 0.5, s * 0.42, s * 0.28, 0, Math.PI * 2);
      g.stroke();
      g.lineWidth = 5;
      g.beginPath();
      g.arc(s * 0.5, s * 0.42, s * 0.20, 0.3, Math.PI * 1.4);
      g.stroke();
      g.strokeStyle = "#22d3ee";
      g.lineWidth = 7;
      g.beginPath();
      g.arc(s * 0.5, s * 0.42, s * 0.11, 0, Math.PI * 2);
      g.stroke();
      g.fillStyle = "#f0bc84";
      g.beginPath();
      g.arc(s * 0.5, s * 0.42, s * 0.045, 0, Math.PI * 2);
      g.fill();
      // Sine waveform across center
      g.strokeStyle = "#f0bc84";
      g.lineWidth = 6;
      g.beginPath();
      for (let x = s * 0.14; x <= s * 0.86; x += 6) {
        const t = (x - s * 0.5) / (s * 0.36);
        const y = s * 0.42 + Math.sin(t * 11) * (1 - Math.abs(t) * 0.7) * 32;
        if (x === s * 0.14) g.moveTo(x, y);
        else g.lineTo(x, y);
      }
      g.stroke();
      drawBaseCaption(g, s, "PCM · FLAC");
    },

    offline(g, s) {
      // 2x2 Album Grid + Download Arrow
      const box = s * 0.16;
      const gap = s * 0.04;
      const ox = s * 0.31;
      const oy = s * 0.14;
      g.fillStyle = "#ffffff";
      g.fillRect(ox, oy, box, box);
      g.fillRect(ox + box + gap, oy, box, box);
      g.fillRect(ox, oy + box + gap, box, box);
      g.fillStyle = "#f0bc84";
      g.fillRect(ox + box + gap, oy + box + gap, box, box);

      // Down arrow below
      g.strokeStyle = "#22d3ee";
      g.lineWidth = 10;
      g.beginPath();
      g.moveTo(s * 0.5, s * 0.53);
      g.lineTo(s * 0.5, s * 0.71);
      g.moveTo(s * 0.40, s * 0.62);
      g.lineTo(s * 0.5, s * 0.72);
      g.lineTo(s * 0.60, s * 0.62);
      g.stroke();
      drawBaseCaption(g, s, "LOCAL VAULT");
    },

    lyrics(g, s) {
      // Centered lyric bars with highlighted middle line
      const widths = [0.34, 0.50, 0.72, 0.54, 0.38];
      widths.forEach((w, i) => {
        const y = s * (0.20 + i * 0.11);
        const bw = s * w;
        const bh = i === 2 ? 18 : 10;
        g.fillStyle = i === 2 ? "#f0bc84" : i === 1 || i === 3 ? "#ffffff" : "#22d3ee";
        g.fillRect((s - bw) / 2, y, bw, bh);
      });
      // Side brackets
      g.strokeStyle = "#22d3ee";
      g.lineWidth = 7;
      g.beginPath();
      g.moveTo(s * 0.16, s * 0.18);
      g.lineTo(s * 0.11, s * 0.18);
      g.lineTo(s * 0.11, s * 0.68);
      g.lineTo(s * 0.16, s * 0.68);
      g.moveTo(s * 0.84, s * 0.18);
      g.lineTo(s * 0.89, s * 0.18);
      g.lineTo(s * 0.89, s * 0.68);
      g.lineTo(s * 0.84, s * 0.68);
      g.stroke();
      drawBaseCaption(g, s, "SYNCED LRC");
    },

    adaptive(g, s) {
      // Portrait phone on left + Landscape frame on right
      g.strokeStyle = "#ffffff";
      g.lineWidth = 8;
      g.strokeRect(s * 0.14, s * 0.18, s * 0.24, s * 0.48);
      g.fillStyle = "#f0bc84";
      g.fillRect(s * 0.18, s * 0.24, s * 0.16, s * 0.16);
      g.fillStyle = "#ffffff";
      g.fillRect(s * 0.18, s * 0.46, s * 0.16, 8);
      g.fillRect(s * 0.18, s * 0.54, s * 0.12, 8);

      g.strokeStyle = "#22d3ee";
      g.lineWidth = 8;
      g.strokeRect(s * 0.45, s * 0.28, s * 0.42, s * 0.28);
      g.fillStyle = "#f0bc84";
      g.fillRect(s * 0.49, s * 0.33, s * 0.14, s * 0.18);
      g.fillStyle = "#ffffff";
      g.fillRect(s * 0.67, s * 0.35, s * 0.16, 8);
      g.fillRect(s * 0.67, s * 0.43, s * 0.14, 8);
      g.fillRect(s * 0.67, s * 0.50, s * 0.10, 8);
      drawBaseCaption(g, s, "DUAL LAYOUT");
    },

    ota(g, s) {
      // Hexagonal cryptographic shield + checkmark
      g.strokeStyle = "#ffffff";
      g.lineWidth = 10;
      g.beginPath();
      g.moveTo(s * 0.5, s * 0.11);
      g.lineTo(s * 0.78, s * 0.22);
      g.lineTo(s * 0.78, s * 0.46);
      g.quadraticCurveTo(s * 0.78, s * 0.64, s * 0.5, s * 0.73);
      g.quadraticCurveTo(s * 0.22, s * 0.64, s * 0.22, s * 0.46);
      g.lineTo(s * 0.22, s * 0.22);
      g.closePath();
      g.stroke();

      g.strokeStyle = "#22d3ee";
      g.lineWidth = 13;
      g.beginPath();
      g.moveTo(s * 0.36, s * 0.43);
      g.lineTo(s * 0.46, s * 0.54);
      g.lineTo(s * 0.66, s * 0.32);
      g.stroke();
      drawBaseCaption(g, s, "SHA-256 OTA");
    },

    opensource(g, s) {
      // Code brackets < / > + git node
      g.strokeStyle = "#ffffff";
      g.lineWidth = 11;
      g.beginPath();
      g.moveTo(s * 0.34, s * 0.24);
      g.lineTo(s * 0.16, s * 0.42);
      g.lineTo(s * 0.34, s * 0.60);
      g.moveTo(s * 0.66, s * 0.24);
      g.lineTo(s * 0.84, s * 0.42);
      g.lineTo(s * 0.66, s * 0.60);
      g.stroke();

      g.strokeStyle = "#22d3ee";
      g.lineWidth = 10;
      g.beginPath();
      g.moveTo(s * 0.56, s * 0.20);
      g.lineTo(s * 0.44, s * 0.64);
      g.stroke();

      g.fillStyle = "#f0bc84";
      g.beginPath();
      g.arc(s * 0.56, s * 0.20, 12, 0, Math.PI * 2);
      g.arc(s * 0.44, s * 0.64, 12, 0, Math.PI * 2);
      g.fill();
      drawBaseCaption(g, s, "GPL-3.0 OSS");
    },

    constellation(g, s) {
      // Subtle diagonal acoustic arc field for gallery & security sections
      g.strokeStyle = "#22d3ee";
      g.lineWidth = 5;
      for (let r = 0.24; r <= 0.44; r += 0.10) {
        g.beginPath();
        g.arc(s * 0.5, s * 0.5, s * r, -0.7, 1.3);
        g.stroke();
      }
      g.strokeStyle = "#ffffff";
      g.lineWidth = 4;
      g.beginPath();
      g.moveTo(s * 0.12, s * 0.82);
      g.lineTo(s * 0.88, s * 0.18);
      g.stroke();
    },

    download(g, s) {
      // Beacon ring + crisp download chevron
      g.strokeStyle = "#22d3ee";
      g.lineWidth = 8;
      g.beginPath();
      g.arc(s * 0.5, s * 0.42, s * 0.28, 0, Math.PI * 2);
      g.stroke();
      g.strokeStyle = "#f0bc84";
      g.lineWidth = 12;
      g.beginPath();
      g.moveTo(s * 0.5, s * 0.22);
      g.lineTo(s * 0.5, s * 0.54);
      g.moveTo(s * 0.36, s * 0.42);
      g.lineTo(s * 0.5, s * 0.56);
      g.lineTo(s * 0.64, s * 0.42);
      g.stroke();
      g.fillStyle = "#ffffff";
      g.fillRect(s * 0.34, s * 0.62, s * 0.32, 9);
      drawBaseCaption(g, s, "RELEASE APK");
    },
  };

  function getShapePoints(key) {
    if (!shapesCache.has(key)) {
      const drawer = SHAPE_DRAWERS[key] || SHAPE_DRAWERS.siren;
      shapesCache.set(key, sampleShape(drawer, 5));
    }
    return shapesCache.get(key);
  }

  // Initialize particles near hero anchor so initial formation snaps sharply
  const particles = Array.from({ length: PARTICLE_COUNT }, (_, i) => ({
    x: width * 0.68 + (Math.random() - 0.5) * 240,
    y: height * 0.50 + (Math.random() - 0.5) * 240,
    vx: 0,
    vy: 0,
    tx: width * 0.68,
    ty: height * 0.5,
    size: 1.9 + (i % 4) * 0.26,
    color: "white",
    phase: Math.random() * Math.PI * 2,
    speed: 0.088 + Math.random() * 0.048,
    ambient: i >= PARTICLE_COUNT - AMBIENT_COUNT,
    alpha: 0.72 + Math.random() * 0.28,
  }));

  function getAnchorAndScale() {
    const mobile = width <= 980;
    if (mobile) {
      return { cx: width * 0.5, cy: height * 0.52, scale: Math.min(width, height) * 0.38, dim: 0.28 };
    }
    if (currentSection === 2) {
      return { cx: width * 0.82, cy: height * 0.52, scale: Math.min(width, height) * 0.34, dim: 0.24 };
    }
    if (currentSection === 3) {
      return { cx: width * 0.80, cy: height * 0.52, scale: Math.min(width, height) * 0.32, dim: 0.28 };
    }
    if (currentSection === 4) {
      return { cx: width * 0.78, cy: height * 0.52, scale: Math.min(width, height) * 0.28, dim: 0.85 };
    }
    // Section 0 (Hero) & Section 1 (Arknights World Features): full showcase on the right
    return {
      cx: width * 0.69,
      cy: height * 0.51,
      scale: Math.min(width * 0.24, height * 0.36),
      dim: 1,
    };
  }

  function applyShape(key, disperse = true) {
    activeShapeKey = key;
    const pts = getShapePoints(key);
    const { cx, cy, scale } = getAnchorAndScale();
    const usable = PARTICLE_COUNT - AMBIENT_COUNT;

    for (let i = 0; i < PARTICLE_COUNT; i++) {
      const p = particles[i];
      if (p.ambient || pts.length === 0) {
        p.tx = Math.random() * width;
        p.ty = Math.random() * height;
        p.color = i % 3 === 0 ? "cyan" : "white";
        continue;
      }
      const pt = pts[Math.floor((i / usable) * pts.length) % pts.length];
      p.tx = cx + pt.nx * scale;
      p.ty = cy + pt.ny * scale;
      p.color = pt.color;
      if (disperse) {
        const ang = Math.random() * Math.PI * 2;
        const kick = 2.4 + Math.random() * 5.2;
        p.vx += Math.cos(ang) * kick;
        p.vy += Math.sin(ang) * kick;
      }
    }
  }

  function resizeCanvas() {
    width = window.innerWidth;
    height = window.innerHeight;
    dpr = Math.min(window.devicePixelRatio || 1, 2);
    canvas.width = Math.floor(width * dpr);
    canvas.height = Math.floor(height * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    applyShape(activeShapeKey, false);
  }

  const COLOR_MAP = {
    white: [236, 240, 246],
    cyan: [34, 211, 238],
    amber: [240, 188, 132],
  };

  let lastTime = 0;
  function renderFrame(ts) {
    requestAnimationFrame(renderFrame);
    const dt = Math.min(32, ts - lastTime || 16) / 16.67;
    lastTime = ts;
    const t = ts * 0.0012;
    const { dim } = getAnchorAndScale();

    ctx.clearRect(0, 0, width, height);

    const mx = mouse.x;
    const my = mouse.y;
    const repelRadius = resonanceBoost ? 105 : 64;
    const repelSq = repelRadius * repelRadius;

    for (let i = 0; i < PARTICLE_COUNT; i++) {
      const p = particles[i];

      if (p.ambient) {
        p.x += Math.cos(t * 0.4 + p.phase) * 0.25 * dt;
        p.y -= (0.18 + (i % 4) * 0.05) * dt;
        if (p.y < -10) {
          p.y = height + 10;
          p.x = Math.random() * width;
        }
        const twinkle = 0.2 + 0.35 * (0.5 + 0.5 * Math.sin(t * 2.1 + p.phase));
        const rgb = COLOR_MAP[p.color] || COLOR_MAP.white;
        ctx.fillStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},${(twinkle * dim).toFixed(3)})`;
        ctx.fillRect(p.x, p.y, 1.8, 1.8);
        continue;
      }

      // Subtle living drift around dot-matrix anchor
      const wobble = resonanceBoost ? 1.5 : 0.45;
      const targetX = p.tx + Math.sin(t * 1.4 + p.phase) * wobble;
      const targetY = p.ty + Math.cos(t * 1.1 + p.phase * 1.3) * wobble;

      const dx = targetX - p.x;
      const dy = targetY - p.y;
      p.vx += dx * p.speed * dt;
      p.vy += dy * p.speed * dt;

      if (mouse.active) {
        const mdx = p.x - mx;
        const mdy = p.y - my;
        const dSq = mdx * mdx + mdy * mdy;
        if (dSq < repelSq && dSq > 0.01) {
          const dist = Math.sqrt(dSq);
          const force = ((repelRadius - dist) / repelRadius) * 4.4;
          p.vx += (mdx / dist) * force * dt;
          p.vy += (mdy / dist) * force * dt;
        }
      }

      p.vx *= 0.74;
      p.vy *= 0.74;
      p.x += p.vx * dt;
      p.y += p.vy * dt;

      const rgb = COLOR_MAP[p.color] || COLOR_MAP.white;
      const pulse = 0.80 + 0.20 * Math.sin(t * 2.4 + p.phase);
      const a = Math.min(1, p.alpha * pulse * dim);
      ctx.fillStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},${a.toFixed(3)})`;
      ctx.fillRect(p.x - p.size * 0.5, p.y - p.size * 0.5, p.size, p.size);
    }
  }

  window.addEventListener("resize", resizeCanvas);
  window.addEventListener("mousemove", (e) => {
    mouse.x = e.clientX;
    mouse.y = e.clientY;
    mouse.active = true;
  }, { passive: true });
  window.addEventListener("mouseleave", () => { mouse.active = false; });

  // --------------------------------------------------------------------------
  // 4. Section Navigation & Arknights Right Pager Sync
  // --------------------------------------------------------------------------
  const stage = document.getElementById("stage");
  const panels = Array.from(document.querySelectorAll(".panel"));
  const navItems = Array.from(document.querySelectorAll(".nav-item"));
  const rails = Array.from(document.querySelectorAll(".rail"));
  const pagerBig = document.getElementById("pagerBig");
  const pagerFrac = document.getElementById("pagerFrac");
  const pagerTag = document.getElementById("pagerTag");
  const watermark = document.getElementById("bgWatermark");
  const scrollCue = document.getElementById("scrollCue");

  const SECTION_SHAPES = ["siren", "lossless", "constellation", "ota", "download"];
  let activeFeatureShape = "lossless";

  function setActiveSection(idx) {
    if (idx < 0 || idx >= panels.length) return;
    currentSection = idx;
    const tag = panels[idx].dataset.tag || "INDEX";
    const numStr = String(idx + 1).padStart(2, "0");

    pagerBig.textContent = numStr;
    pagerFrac.textContent = `${numStr} / 0${panels.length}`;
    pagerTag.textContent = tag;
    watermark.textContent = tag;

    navItems.forEach((btn, i) => btn.classList.toggle("active", i === idx));
    rails.forEach((btn, i) => btn.classList.toggle("active", i === idx));
    scrollCue.classList.toggle("hidden", idx === panels.length - 1);

    const targetShape = idx === 1 ? activeFeatureShape : SECTION_SHAPES[idx];
    applyShape(targetShape, true);
  }

  function jumpToSection(idx) {
    const target = panels[idx];
    if (!target) return;
    target.scrollIntoView({ behavior: "smooth", block: "start" });
  }

  document.querySelectorAll("[data-section]").forEach((el) => {
    el.addEventListener("click", (e) => {
      const idx = Number(el.dataset.section);
      if (!Number.isNaN(idx)) {
        e.preventDefault();
        jumpToSection(idx);
      }
    });
  });

  scrollCue.addEventListener("click", () => {
    jumpToSection(Math.min(panels.length - 1, currentSection + 1));
  });

  const observer = new IntersectionObserver(
    (entries) => {
      let best = null;
      for (const entry of entries) {
        if (entry.isIntersecting && (!best || entry.intersectionRatio > best.intersectionRatio)) {
          best = entry;
        }
      }
      if (best) {
        const idx = Number(best.target.dataset.index);
        if (idx !== currentSection) setActiveSection(idx);
      }
    },
    { root: stage, threshold: [0.45, 0.65] }
  );
  panels.forEach((p) => observer.observe(p));

  window.addEventListener("keydown", (e) => {
    if (lightbox.classList.contains("open")) {
      if (e.key === "Escape") closeLightbox();
      return;
    }
    if (e.key === "ArrowDown" || e.key === "PageDown") {
      if (currentSection < panels.length - 1) {
        e.preventDefault();
        jumpToSection(currentSection + 1);
      }
    } else if (e.key === "ArrowUp" || e.key === "PageUp") {
      if (currentSection > 0) {
        e.preventDefault();
        jumpToSection(currentSection - 1);
      }
    } else if (currentSection === 2 && e.key === "ArrowRight") {
      stepShot(1);
    } else if (currentSection === 2 && e.key === "ArrowLeft") {
      stepShot(-1);
    }
  });

  // --------------------------------------------------------------------------
  // 5. Section 02 Feature List -> Live Particle Morph
  // --------------------------------------------------------------------------
  const featureItems = Array.from(document.querySelectorAll(".world-item"));
  const morphCode = document.getElementById("morphCode");
  const morphTitle = document.getElementById("morphTitle");

  function activateFeature(item, idx) {
    featureItems.forEach((el) => {
      const on = el === item;
      el.classList.toggle("active", on);
      el.setAttribute("aria-selected", on ? "true" : "false");
    });
    const shape = item.dataset.shape || "lossless";
    activeFeatureShape = shape;
    morphCode.textContent = `NODE // 0${idx + 1}`;
    morphTitle.textContent = item.querySelector(".world-en")?.textContent || shape.toUpperCase();
    applyShape(shape, true);
  }

  featureItems.forEach((item, idx) => {
    item.addEventListener("mouseenter", () => activateFeature(item, idx));
    item.addEventListener("click", () => activateFeature(item, idx));
    item.addEventListener("keydown", (e) => {
      if (e.key === "Enter" || e.key === " ") {
        e.preventDefault();
        activateFeature(item, idx);
      }
    });
  });

  // --------------------------------------------------------------------------
  // 6. Section 03 Screenshot Showcase & Lightbox
  // --------------------------------------------------------------------------
  const deviceFrame = document.getElementById("deviceFrame");
  const stageImage = document.getElementById("stageImage");
  const shotMode = document.getElementById("shotMode");
  const shotCounter = document.getElementById("shotCounter");
  const shotName = document.getElementById("shotName");
  const shotDesc = document.getElementById("shotDesc");
  const thumbStrip = document.getElementById("thumbStrip");
  const filterButtons = Array.from(document.querySelectorAll("#galleryFilters .pill"));

  let currentFilter = "all";
  let filteredShots = [...SHOTS];
  let currentShotIdx = 0;

  function renderThumbs() {
    thumbStrip.innerHTML = "";
    filteredShots.forEach((shot, i) => {
      const btn = document.createElement("button");
      btn.className = `thumb-btn${i === currentShotIdx ? " active" : ""}`;
      btn.innerHTML = `<img src="${shot.src}" alt="" loading="lazy" /><span>${lang === "zh" ? shot.zhTitle : shot.enTitle}</span>`;
      btn.addEventListener("click", () => selectShot(i));
      thumbStrip.appendChild(btn);
    });
  }

  function selectShot(i) {
    if (!filteredShots.length) return;
    currentShotIdx = (i + filteredShots.length) % filteredShots.length;
    const shot = filteredShots[currentShotIdx];
    deviceFrame.classList.toggle("portrait", shot.mode === "portrait");
    deviceFrame.classList.toggle("landscape", shot.mode === "landscape");
    stageImage.style.opacity = "0.2";
    setTimeout(() => {
      stageImage.src = shot.src;
      stageImage.alt = lang === "zh" ? shot.zhTitle : shot.enTitle;
      stageImage.style.opacity = "1";
    }, 90);
    shotMode.textContent = shot.mode === "portrait"
      ? (lang === "zh" ? "PORTRAIT // 竖屏界面" : "PORTRAIT MODE")
      : (lang === "zh" ? "LANDSCAPE // 横屏适配" : "LANDSCAPE MODE");
    shotCounter.textContent = `${String(currentShotIdx + 1).padStart(2, "0")} / ${String(filteredShots.length).padStart(2, "0")}`;
    shotName.textContent = lang === "zh" ? shot.zhTitle : shot.enTitle;
    shotDesc.textContent = lang === "zh" ? shot.zhDesc : shot.enDesc;
    thumbStrip.querySelectorAll(".thumb-btn").forEach((b, idx) => b.classList.toggle("active", idx === currentShotIdx));
  }

  function stepShot(delta) {
    selectShot(currentShotIdx + delta);
  }

  filterButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      currentFilter = btn.dataset.filter;
      filterButtons.forEach((b) => b.classList.toggle("active", b === btn));
      filteredShots = currentFilter === "all" ? [...SHOTS] : SHOTS.filter((s) => s.mode === currentFilter);
      currentShotIdx = 0;
      renderThumbs();
      selectShot(0);
    });
  });

  document.getElementById("prevShot").addEventListener("click", () => stepShot(-1));
  document.getElementById("nextShot").addEventListener("click", () => stepShot(1));

  // Lightbox
  const lightbox = document.getElementById("lightbox");
  const lightboxImg = document.getElementById("lightboxImg");
  const lightboxCaption = document.getElementById("lightboxCaption");

  function openLightbox() {
    const shot = filteredShots[currentShotIdx];
    if (!shot) return;
    lightboxImg.src = shot.src;
    lightboxCaption.textContent = `${lang === "zh" ? shot.zhTitle : shot.enTitle} — ${lang === "zh" ? shot.zhDesc : shot.enDesc}`;
    lightbox.classList.add("open");
    lightbox.setAttribute("aria-hidden", "false");
  }

  function closeLightbox() {
    lightbox.classList.remove("open");
    lightbox.setAttribute("aria-hidden", "true");
  }

  deviceFrame.addEventListener("click", openLightbox);
  document.getElementById("lightboxClose").addEventListener("click", closeLightbox);
  lightbox.addEventListener("click", (e) => { if (e.target === lightbox) closeLightbox(); });

  // --------------------------------------------------------------------------
  // 7. Live /update.json Sync (Always Up-To-Date Download Hub)
  // --------------------------------------------------------------------------
  function formatMB(bytes) {
    return `${(bytes / 1048576).toFixed(2)} MB`;
  }

  function renderReleaseInfo() {
    if (!liveManifest) return;
    const ver = `v${liveManifest.versionName}`;
    const sizeText = formatMB(liveManifest.size);
    document.getElementById("heroVersion").textContent = ver;
    document.getElementById("heroSize").textContent = sizeText;
    document.getElementById("dlVersionBadge").textContent = ver;
    document.getElementById("dlCode").textContent = `Build ${liveManifest.versionCode}`;
    document.getElementById("dlSize").textContent = `${sizeText} (${liveManifest.size.toLocaleString()} B)`;
    document.getElementById("dlSdk").textContent = `Android 8.0+ (API ${liveManifest.minSdk})`;
    document.getElementById("dlSha").textContent = liveManifest.sha256;
    document.getElementById("copyApkSha").dataset.copy = liveManifest.sha256;
    document.getElementById("dlNotes").textContent = lang === "en"
      ? (liveManifest.notesEn || liveManifest.notes || ver)
      : (liveManifest.notes || ver);

    const apkHref = `/releases/siren-${liveManifest.versionCode}.apk`;
    const directBtn = document.getElementById("directApkBtn");
    directBtn.href = apkHref;
    directBtn.setAttribute("download", `siren-${liveManifest.versionCode}.apk`);
  }

  async function loadManifest() {
    try {
      const res = await fetch("/update.json", { cache: "no-cache" });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = await res.json();
      if (data && data.schema === 1 && data.packageName === "com.siren.offline") {
        liveManifest = data;
        renderReleaseInfo();
        document.getElementById("dlStatus").textContent = `LIVE · v${data.versionName}`;
      }
    } catch {
      document.getElementById("dlStatus").textContent = "GITHUB MIRROR";
      document.getElementById("dlNotes").textContent = lang === "zh"
        ? "塞壬离线播放器正式版，前往 GitHub Releases 查看完整更新日志。"
        : "Official Siren Offline Player release — see GitHub Releases for full notes.";
    }
  }

  // --------------------------------------------------------------------------
  // 8. Language Toggle, Resonance Toggle & Copy Toast
  // --------------------------------------------------------------------------
  const langToggle = document.getElementById("langToggle");
  const pulseToggle = document.getElementById("pulseToggle");
  const toast = document.getElementById("toast");
  let toastTimer = null;

  function showToast(msg) {
    toast.textContent = msg;
    toast.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toast.classList.remove("show"), 2000);
  }

  function applyLanguage() {
    const dict = I18N[lang];
    document.documentElement.lang = lang === "zh" ? "zh-CN" : "en";
    langToggle.textContent = lang === "zh" ? "EN" : "中";
    document.querySelectorAll("[data-i18n]").forEach((el) => {
      const key = el.dataset.i18n;
      if (dict[key]) el.textContent = dict[key];
    });
    renderThumbs();
    selectShot(currentShotIdx);
    renderReleaseInfo();
  }

  langToggle.addEventListener("click", () => {
    lang = lang === "zh" ? "en" : "zh";
    applyLanguage();
  });

  pulseToggle.addEventListener("click", () => {
    resonanceBoost = !resonanceBoost;
    pulseToggle.classList.toggle("paused", !resonanceBoost);
    applyShape(activeShapeKey, resonanceBoost);
  });

  document.querySelectorAll("[data-copy]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const text = btn.dataset.copy;
      if (!text) return;
      try {
        await navigator.clipboard.writeText(text);
        showToast(I18N[lang].copied);
      } catch {
        showToast(text.slice(0, 16) + "…");
      }
    });
  });

  // Boot
  resizeCanvas();
  applyLanguage();
  loadManifest();
  requestAnimationFrame(renderFrame);
})();
