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
      heroKicker: "OPEN SOURCE // ANDROID // GPL-3.0",
      heroTitle: "塞壬离线播放器",
      heroDesc: "轻量、无广告的第三方 Android 播放器，不内置音频。首次使用需联网同步塞壬唱片公开曲库。提前下载歌曲，断网后也能听。",
      metricVersion: "最新版本",
      metricSize: "安装包体积",
      metricAudio: "音频引擎",
      heroBtnDownload: "获取正式版 APK",
      heroBtnPreview: "浏览真机界面",
      hudHint: "移动鼠标与粒子阵列交互",
      feat1Zh: "音频播放",
      feat1Desc: "支持播放 WAV、FLAC 和 MP3，可查看音源提供的采样率等参数。实际音质取决于音源和设备。",
      feat2Zh: "离线曲库",
      feat2Desc: "可在后台下载单曲、整张专辑或多首歌曲。应用检查文件头，并在已知大小时核对字节数。封面与歌词能否保存取决于资源和网络。",
      feat3Zh: "同步歌词",
      feat3Desc: "点按封面切换同步歌词。同一时间的双语歌词会合并显示，点按带时间戳的歌词可以跳转，拖动进度条可以预览。",
      feat4Zh: "横竖双态",
      feat4Desc: "竖屏每行显示两张专辑。宽屏会根据可用宽度调整列数，并将专辑详情和播放器分栏展示。",
      feat5Zh: "安全更新",
      feat5Desc: "应用通过 HTTPS 获取更新，不跟随重定向。核对安装包大小、SHA-256、应用身份、版本和签名证书后，才会打开系统安装界面。",
      feat6Zh: "开源与隐私",
      feat6Desc: "项目以 GPL-3.0 开源，无广告，已关闭 Android 云备份。播放记录、收藏和偏好保存在本机。匿名故障统计默认关闭。",
      morphHint: "悬停或点击左侧条目切换粒子形态",
      uiTitle: "真机实拍 · 横竖双态美学",
      filterAll: "全部 (7)",
      filterPortrait: "竖屏 (4)",
      filterLandscape: "横屏 (3)",
      zoomHint: "点击放大查看",
      secTitle: "更新、隐私与版权",
      sec1Title: "应用内更新校验",
      sec1Body: "应用通过 HTTPS 获取更新清单并拒绝重定向。下载时核对实际字节数，完成后校验文件 SHA-256、包名、版本和签名证书。全部通过后才打开系统安装界面。",
      sec2Title: "发布与分发",
      sec2Body: "GitHub Actions 构建并签名，发布到 GitHub Releases。Cloudflare Worker 在回源时跟随 GitHub 跳转，向应用直接返回清单和安装包。",
      sec3Title: "隐私与版权",
      sec3Body: "本项目独立于鹰角网络和塞壬唱片，未经其授权。音频、歌词和封面由设备直接从官方公开接口获取。请遵守来源网站条款，并在分享文件前确认拥有相应权利。播放记录、收藏和下载保存在本机。匿名故障统计默认关闭，开启后在本机按日汇总播放和下载失败次数。公开版未启用接收服务。使用支持统计的自建服务时，应用确认服务可用后才会发送版本、错误次数和单次报告编号。",
      copyBtn: "复制",
      copied: "已复制到剪贴板",
      dlHeading: "获取塞壬离线播放器",
      specCode: "构建号",
      specSize: "文件大小",
      specSdk: "系统要求",
      specLicense: "开源协议",
      dlNotesLabel: "RELEASE NOTES // 更新说明",
      dlPrimaryBtn: "下载 APK",
      dlGithubBtn: "前往 GitHub Releases",
      dlMigrationTip: "卸载会清除应用内的离线文件、收藏和播放记录。若旧版使用调试签名（如早期 v1.5.x 测试版），请先记下要保留的内容，再卸载并安装正式版。使用同一正式签名的版本可直接更新。",
      footerCopy: "塞壬离线播放器 · 非官方开源客户端 · 音乐、歌词与封面的版权归各自权利人所有。",
      signerLabel: "正式签名证书 SHA-256",
      apkShaLabel: "安装包文件 SHA-256",
      dlLoading: "正在检查版本",
      dlLoadingNotes: "正在读取最新版本信息。也可以直接前往 GitHub Releases。",
      dlFailed: "未能确认版本",
      dlFailedNotes: "暂时无法确认最新版本。请重试，或前往 GitHub Releases 下载并核对文件的 SHA-256。",
      dlReady: "已读取版本信息",
      dlRetry: "重试",
      dlRefresh: "刷新",
      dlNoNotes: "此版本未提供更新说明。",
      copyFailed: "无法访问剪贴板，请手动复制。",
    },
    en: {
      brandTitle: "Siren Offline",
      navIndex: "Home",
      navFeatures: "Features",
      navInterface: "Interface",
      navSecurity: "Security",
      navDownload: "Download",
      navCta: "Download",
      heroKicker: "OPEN SOURCE // ANDROID // GPL-3.0",
      heroTitle: "Siren Offline Player",
      heroDesc: "An unofficial, ad-free Android player with no bundled music. Connect on first use to sync the public Monster Siren Records catalog. Download tracks to listen offline.",
      metricVersion: "Latest Release",
      metricSize: "APK Size",
      metricAudio: "Audio Engine",
      heroBtnDownload: "Download Release APK",
      heroBtnPreview: "Explore Interface",
      hudHint: "Move cursor to interact with dot matrix",
      feat1Zh: "Audio playback",
      feat1Desc: "Play WAV, FLAC and MP3 files. View the sample rate and other details when available. Sound quality depends on the source and your device.",
      feat2Zh: "Offline library",
      feat2Desc: "Download tracks or albums in the background. The app checks file headers and known sizes. Artwork and lyrics depend on availability and your connection.",
      feat3Zh: "Synced Lyrics",
      feat3Desc: "Tap the cover to see synced lyrics. Lines with matching timestamps appear together. Tap a timed line to jump to it or drag the slider to preview.",
      feat4Zh: "Adaptive UI",
      feat4Desc: "Portrait shows two albums per row. Wide screens adjust the column count to fit and use split views for album details and playback.",
      feat5Zh: "Verified OTA",
      feat5Desc: "The app uses HTTPS and rejects redirects. It checks file size, SHA-256, package name, version and signing certificate before opening the installer.",
      feat6Zh: "Open source",
      feat6Desc: "GPL-3.0, ad-free, with Android cloud backup disabled. History, favorites and preferences stay on your device. Anonymous error counts are off by default.",
      morphHint: "Hover or select items to morph particle matrix",
      uiTitle: "Real Device Captures · Portrait & Landscape",
      filterAll: "All (7)",
      filterPortrait: "Portrait (4)",
      filterLandscape: "Landscape (3)",
      zoomHint: "Click to enlarge",
      secTitle: "Updates, privacy and copyright",
      sec1Title: "In-app update checks",
      sec1Body: "The app fetches the manifest over HTTPS and rejects redirects. It checks the byte count during download, then verifies the file SHA-256, package name, version and signing certificate before opening the Android installer.",
      sec2Title: "Release distribution",
      sec2Body: "GitHub Actions builds and signs the app for GitHub Releases. The Cloudflare Worker follows redirects from GitHub and serves the manifest and APK directly to the app.",
      sec3Title: "Privacy and copyright",
      sec3Body: "This independent project has no affiliation with or authorization from Hypergryph or Monster Siren Records. Your device fetches music, lyrics and artwork from official public sources. Follow their terms and check your rights before sharing files. History, favorites and downloads stay on your device. Anonymous error counts are off by default. If enabled, daily playback and download error counts are collected locally. The public service does not accept reports. A compatible self-hosted service must confirm support before the app sends its version, error counts and a per-report ID.",
      copyBtn: "Copy",
      copied: "Copied to clipboard",
      dlHeading: "Get Siren Offline Player",
      specCode: "Build",
      specSize: "Package Size",
      specSdk: "Minimum OS",
      specLicense: "License",
      dlNotesLabel: "RELEASE NOTES",
      dlPrimaryBtn: "Download APK",
      dlGithubBtn: "View GitHub Releases",
      dlMigrationTip: "Uninstalling deletes offline files, favorites and playback history. If your old build uses a debug signature, such as an early v1.5.x test build, record what you want to keep before uninstalling and installing the release build. Releases with the same signing certificate can update in place.",
      footerCopy: "Siren Offline Player · Unofficial open-source client · Music, lyrics and artwork belong to their respective rights holders.",
      signerLabel: "Release signing certificate SHA-256",
      apkShaLabel: "APK file SHA-256",
      dlLoading: "Checking release",
      dlLoadingNotes: "Fetching the latest release. You can also go straight to GitHub Releases.",
      dlFailed: "Unable to confirm release",
      dlFailedNotes: "We couldn’t confirm the latest version. Retry or download from GitHub Releases and check the file’s SHA-256.",
      dlReady: "Release loaded",
      dlRetry: "Retry",
      dlRefresh: "Refresh",
      dlNoNotes: "No release notes were provided.",
      copyFailed: "Clipboard unavailable. Please copy the text manually.",
    },
  };

  let lang = (navigator.language || "").toLowerCase().startsWith("zh") ? "zh" : "en";
  let liveManifest = null;
  let loadingManifest = false;

  // --------------------------------------------------------------------------
  // 2. Real Device Screenshot Catalog
  // --------------------------------------------------------------------------
  const SHOTS = [
    {
      src: "/assets/shot-portrait-player.jpg",
      mode: "portrait",
      zhTitle: "全屏播放器",
      enTitle: "Full-screen player",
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
      zhDesc: "宽屏时，左侧显示封面或同步歌词，右侧可切歌、拖动进度条和查看音频参数。",
      enDesc: "Non-scrolling 2-pane landscape player pairing a square artwork/lyrics stage on the left with spacious controls on the right.",
    },
    {
      src: "/assets/shot-landscape-library.jpg",
      mode: "landscape",
      zhTitle: "横屏 · 5 列沉浸专辑网格",
      enTitle: "Landscape · 5-Column Grid",
      zhDesc: "顶栏整合标签、搜索和操作按钮。此图每行显示 5 张专辑，实际列数随可用宽度调整。",
      enDesc: "Tabs, search and controls share a toolbar. This screen fits five albums per row. The column count adjusts to the available width.",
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
  // 7. Release manifest and download controls
  // --------------------------------------------------------------------------
  function validManifest(data) {
    const positive = (value) => Number.isSafeInteger(value) && value > 0;
    return data?.schema === 1 && data.packageName === "com.siren.offline"
      && positive(data.versionCode) && positive(data.minSdk)
      && typeof data.versionName === "string" && /^\d+\.\d+\.\d+$/.test(data.versionName)
      && positive(data.size) && data.size <= 150 * 1024 * 1024
      && typeof data.sha256 === "string" && /^[a-f0-9]{64}$/i.test(data.sha256)
      && location.protocol === "https:"
      && data.apkUrl === `${location.origin}/releases/siren-${data.versionCode}.apk`
      && (data.notes == null || typeof data.notes === "string")
      && (data.notesEn == null || typeof data.notesEn === "string");
  }

  function renderReleaseInfo() {
    const dict = I18N[lang];
    const byId = (id) => document.getElementById(id);
    const data = liveManifest;
    const version = data ? `v${data.versionName}` : "—";
    const size = data ? `${(data.size / 1048576).toFixed(2)} MiB` : "—";
    byId("heroVersion").textContent = version;
    byId("heroSize").textContent = size;
    byId("dlVersionBadge").textContent = data ? version : "";
    byId("dlVersionBadge").hidden = !data;
    byId("dlSpecs").hidden = !data;
    byId("dlCode").textContent = data ? String(data.versionCode) : "";
    byId("dlSize").textContent = data ? `${size} (${data.size.toLocaleString(lang)} B)` : "";
    byId("dlSdk").textContent = data ? `Android API ${data.minSdk}+` : "";
    byId("dlShaBox").hidden = !data;
    byId("dlSha").textContent = data?.sha256 ?? "";
    byId("copyApkSha").dataset.copy = data?.sha256 ?? "";
    byId("copyApkSha").disabled = !data;
    const direct = byId("directApkBtn");
    direct.hidden = !data;
    const retry = byId("retryManifest");
    retry.hidden = false;
    retry.disabled = loadingManifest;
    retry.textContent = loadingManifest || data ? dict.dlRefresh : dict.dlRetry;
    if (!data) {
      direct.removeAttribute("href");
      direct.removeAttribute("download");
      byId("dlStatus").textContent = loadingManifest ? dict.dlLoading : dict.dlFailed;
      byId("dlNotes").textContent = loadingManifest ? dict.dlLoadingNotes : dict.dlFailedNotes;
      return;
    }
    const filename = `siren-${data.versionCode}.apk`;
    direct.setAttribute("href", `/releases/${filename}`);
    direct.setAttribute("download", filename);
    byId("dlStatus").textContent = dict.dlReady;
    const notes = lang === "en" ? data.notesEn?.trim() : data.notes?.trim();
    byId("dlNotes").textContent = notes || data.notes?.trim() || data.notesEn?.trim() || dict.dlNoNotes;
  }

  async function loadManifest() {
    if (loadingManifest) return;
    loadingManifest = true;
    liveManifest = null;
    renderReleaseInfo();
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 12000);
    try {
      const res = await fetch("/update.json", {
        cache: "no-store", redirect: "error", signal: controller.signal,
      });
      if (res.status !== 200) throw new Error(`HTTP ${res.status}`);
      const data = await res.json();
      if (validManifest(data)) liveManifest = data;
    } catch {
      // Preserve the GitHub Releases fallback for network, timeout and JSON errors.
    } finally {
      clearTimeout(timeout);
      loadingManifest = false;
      renderReleaseInfo();
    }
  }

  document.getElementById("retryManifest").addEventListener("click", loadManifest);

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
        showToast(I18N[lang].copyFailed);
      }
    });
  });

  // Boot
  resizeCanvas();
  loadManifest();
  applyLanguage();
  requestAnimationFrame(renderFrame);
})();
