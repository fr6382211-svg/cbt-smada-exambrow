(function () {
  const cfg = window.CBT_SUPABASE_CONFIG || {};
  const defaultIntervalSec = Number(cfg.REFRESH_INTERVAL_SECONDS || 10);

  const tokenBox = document.getElementById("tokenBox");
  const tokenVault = document.getElementById("tokenVault");
  const countdownFill = document.getElementById("countdownFill");
  const liveStatusPill = document.getElementById("liveStatusPill");
  const liveBadgeText = document.getElementById("liveBadgeText");
  const liveClock = document.getElementById("liveClock");
  const monitorSubtitle = document.getElementById("monitorSubtitle");
  const refreshLabel = document.getElementById("refreshLabel");
  const statusNote = document.getElementById("statusNote");
  const btnRefreshManual = document.getElementById("btnRefreshManual");
  const btnCopyToken = document.getElementById("btnCopyToken");
  const copyTokenLabel = document.getElementById("copyTokenLabel");
  const btnFullscreen = document.getElementById("btnFullscreen");
  const btnThemeToggle = document.getElementById("btnThemeToggle");
  const monitorToast = document.getElementById("monitorToast");
  const monitorCard = document.querySelector(".monitor-card");

  const btnTopbarDownload = document.getElementById("btnTopbarDownload");
  const apkDownloadBanner = document.getElementById("apkDownloadBanner");
  const apkDownloadLink = document.getElementById("apkDownloadLink");
  const apkVersionBadge = document.getElementById("apkVersionBadge");
  const apkVersionMeta = document.getElementById("apkVersionMeta");
  const apkSourceMeta = document.getElementById("apkSourceMeta");
  const btnCopyApkLink = document.getElementById("btnCopyApkLink");
  const copyApkLinkLabel = document.getElementById("copyApkLinkLabel");
  const btnApkGuide = document.getElementById("btnApkGuide");
  const apkInstallGuide = document.getElementById("apkInstallGuide");

  const DEFAULT_GITHUB_REPO = cfg.GITHUB_REPO || "fr6382211-svg/cbt-smada-exambrow";
  const GH_CACHE_KEY = "cbt_gh_latest_apk_cache_v1";
  const GH_CACHE_TTL_MS = 15 * 60 * 1000;
  const THEME_STORAGE_KEY = "cbt_smada_theme";
  const TOKEN_SCRAMBLE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const FALLBACK_APK = {
    url: "./ExamBrow-latest.apk",
    versionName: "1.1",
    versionCode: 2,
    fileName: "ExamBrow-SMADA-v1.1.apk",
    sizeText: "6,5 MB",
    notes: "Android 7.0+ • Timpa langsung tanpa uninstall",
    forceUpdate: false,
    sourceText: "Unduh langsung dari server • Tersedia 24 jam"
  };

  const USED_TOKEN_POLL_INTERVAL_SEC = 3;

  let activeIntervalSec = defaultIntervalSec;
  let remainingSec = defaultIntervalSec;
  let isFetching = false;
  let isAutoRotateEnabled = true;
  let isRotateOnUseEnabled = true;
  let currentActiveToken = "";
  let pollTickCounter = 0;
  let copyResetTimer = null;
  let copyApkResetTimer = null;
  let toastHideTimer = null;
  let scrambleTimers = [];

  function prefersReducedMotion() {
    return Boolean(window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches);
  }

  function applyTheme(theme) {
    const isDark = theme === "dark";
    if (isDark) {
      document.documentElement.setAttribute("data-theme", "dark");
    } else {
      document.documentElement.removeAttribute("data-theme");
    }
    if (btnThemeToggle) {
      const label = isDark ? "Beralih ke tema terang" : "Beralih ke tema gelap";
      btnThemeToggle.title = label;
      btnThemeToggle.setAttribute("aria-label", label);
    }
  }

  function initThemeToggle() {
    let saved = "light";
    try {
      saved = localStorage.getItem(THEME_STORAGE_KEY) === "dark" ? "dark" : "light";
    } catch (_) {
      saved = "light";
    }
    applyTheme(saved);

    if (btnThemeToggle) {
      btnThemeToggle.addEventListener("click", () => {
        const next = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
        applyTheme(next);
        try {
          localStorage.setItem(THEME_STORAGE_KEY, next);
        } catch (_) {
          // ignore storage quota/privacy denials
        }
        showToast(next === "dark" ? "Tema gelap diaktifkan" : "Tema terang diaktifkan");
      });
    }

    window.addEventListener("storage", (event) => {
      if (event.key === THEME_STORAGE_KEY) {
        applyTheme(event.newValue === "dark" ? "dark" : "light");
      }
    });
  }

  function initCardSpotlights() {
    if (prefersReducedMotion()) return;
    if (window.matchMedia && !window.matchMedia("(hover: hover) and (pointer: fine)").matches) return;
    const targets = [monitorCard, apkDownloadBanner].filter(Boolean);
    for (const el of targets) {
      el.addEventListener("mousemove", (event) => {
        const rect = el.getBoundingClientRect();
        el.style.setProperty("--mx", `${(event.clientX - rect.left).toFixed(1)}px`);
        el.style.setProperty("--my", `${(event.clientY - rect.top).toFixed(1)}px`);
      }, { passive: true });
    }
  }

  function showToast(message, variant = "") {
    if (!monitorToast || !message) return;
    clearTimeout(toastHideTimer);
    monitorToast.textContent = message;
    monitorToast.className = "floating-toast" + (variant ? ` is-${variant}` : "");
    void monitorToast.offsetWidth;
    monitorToast.classList.add("is-visible");
    toastHideTimer = setTimeout(() => {
      monitorToast.classList.remove("is-visible");
    }, 2400);
  }

  function retriggerClass(el, className, durationMs = 900) {
    if (!el || prefersReducedMotion()) return;
    const key = `_anim_${className}`;
    if (el[key]) clearTimeout(el[key]);
    el.classList.remove(className);
    void el.offsetWidth;
    el.classList.add(className);
    if (durationMs > 0) {
      el[key] = setTimeout(() => {
        el.classList.remove(className);
        el[key] = null;
      }, durationMs);
    }
  }

  function clearScrambleTimers() {
    for (const tid of scrambleTimers) {
      clearTimeout(tid);
    }
    scrambleTimers = [];
  }

  function renderTokenTiles(token, animate = true, rotatedReason = "") {
    clearScrambleTimers();
    const chars = Array.from(String(token || ""));
    const sizeClass = chars.length > 10 ? " is-compact" : (chars.length > 6 ? " is-medium" : "");
    tokenBox.className = `token-box is-tiled${sizeClass}`;
    tokenBox.setAttribute("aria-label", `Token aktif: ${chars.join(" ")}`);

    const frag = document.createDocumentFragment();
    const reduce = prefersReducedMotion();
    const shouldAnimate = animate && !reduce;

    chars.forEach((finalChar, idx) => {
      const tile = document.createElement("span");
      tile.className = shouldAnimate ? "token-char is-flipping" : "token-char";
      tile.style.setProperty("--char-i", String(idx));

      if (shouldAnimate && chars.length <= 12) {
        tile.classList.add("is-scrambling");
        tile.textContent = TOKEN_SCRAMBLE_ALPHABET[Math.floor(Math.random() * TOKEN_SCRAMBLE_ALPHABET.length)];
        const baseDelay = idx * 45;
        const steps = 3;
        for (let step = 1; step <= steps; step++) {
          const tid = setTimeout(() => {
            if (step < steps) {
              tile.textContent = TOKEN_SCRAMBLE_ALPHABET[Math.floor(Math.random() * TOKEN_SCRAMBLE_ALPHABET.length)];
            } else {
              tile.textContent = finalChar;
              tile.classList.remove("is-scrambling");
            }
          }, baseDelay + step * 44);
          scrambleTimers.push(tid);
        }
      } else {
        tile.textContent = finalChar;
      }
      frag.appendChild(tile);
    });

    tokenBox.replaceChildren(frag);

    if (shouldAnimate && tokenVault) {
      retriggerClass(tokenVault, "is-sweeping", 780);
      if (rotatedReason === "used") {
        retriggerClass(tokenVault, "is-used-flash", 1000);
        showToast("Token baru otomatis dibuat • kode sebelumnya baru dipakai", "info");
      }
    } else if (rotatedReason === "used") {
      showToast("Token baru otomatis dibuat • kode sebelumnya baru dipakai", "info");
    }
  }

  function updateClock() {
    if (!liveClock) return;
    const now = new Date();
    liveClock.textContent = now.toLocaleTimeString("id-ID", {
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit"
    });
  }

  function updateCountdownBar() {
    if (!countdownFill) return;
    if (!currentActiveToken) {
      countdownFill.style.width = "0%";
      countdownFill.classList.remove("is-ending", "is-monitoring");
      return;
    }
    if (!isAutoRotateEnabled) {
      countdownFill.style.width = "100%";
      countdownFill.classList.remove("is-ending");
      countdownFill.classList.toggle("is-monitoring", isRotateOnUseEnabled);
      return;
    }
    countdownFill.classList.remove("is-monitoring");
    const ratio = Math.max(0, Math.min(1, remainingSec / Math.max(1, activeIntervalSec)));
    countdownFill.style.width = `${(ratio * 100).toFixed(1)}%`;
    if (remainingSec <= Math.min(3, Math.ceil(activeIntervalSec * 0.3))) {
      countdownFill.classList.add("is-ending");
    } else {
      countdownFill.classList.remove("is-ending");
    }
  }

  function setStatusPill(state, text) {
    if (!liveStatusPill || !liveBadgeText) return;
    liveStatusPill.className = "live-status-pill" + (state ? ` ${state}` : "");
    liveBadgeText.textContent = text;
  }

  async function writeClipboard(text) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(text);
      return;
    }
    const tmp = document.createElement("textarea");
    tmp.value = text;
    tmp.setAttribute("readonly", "");
    tmp.style.position = "fixed";
    tmp.style.opacity = "0";
    document.body.appendChild(tmp);
    tmp.select();
    document.execCommand("copy");
    document.body.removeChild(tmp);
  }

  async function copyCurrentToken() {
    if (!currentActiveToken) return;
    try {
      await writeClipboard(currentActiveToken);
      if (btnCopyToken) btnCopyToken.classList.add("is-copied");
      if (copyTokenLabel) copyTokenLabel.textContent = "Tersalin!";
      retriggerClass(tokenVault, "is-copied-flash", 540);
      showToast(`Token ${currentActiveToken} berhasil disalin!`);
      clearTimeout(copyResetTimer);
      copyResetTimer = setTimeout(() => {
        if (btnCopyToken) btnCopyToken.classList.remove("is-copied");
        if (copyTokenLabel) copyTokenLabel.textContent = "Salin";
      }, 1800);
    } catch (_) {
      // Ignore clipboard denials in restricted contexts
    }
  }

  async function copyCurrentApkLink() {
    if (!apkDownloadLink || !apkDownloadLink.href) return;
    try {
      await writeClipboard(apkDownloadLink.href);
      if (copyApkLinkLabel) copyApkLinkLabel.textContent = "Link Tersalin!";
      showToast("Link unduh APK berhasil disalin!");
      clearTimeout(copyApkResetTimer);
      copyApkResetTimer = setTimeout(() => {
        if (copyApkLinkLabel) copyApkLinkLabel.textContent = "Salin Link";
      }, 1800);
    } catch (_) {
      // Ignore clipboard denials
    }
  }

  function formatBytesMb(bytes) {
    const num = Number(bytes || 0);
    if (!num || num <= 0) return "";
    const mb = num / (1024 * 1024);
    return `${mb.toFixed(1).replace(".", ",")} MB`;
  }

  function isSafeDownloadUrl(url) {
    return /^(\.\/|\/|https?:\/\/)/i.test(String(url || "").trim());
  }

  function isSameOriginUrl(url) {
    try {
      const resolved = new URL(url, window.location.href);
      return resolved.origin === window.location.origin;
    } catch (_) {
      return false;
    }
  }

  function applyDownloadAnchor(anchorEl, url, suggestedFileName) {
    if (!anchorEl) return;
    anchorEl.href = url;
    if (isSameOriginUrl(url)) {
      anchorEl.setAttribute("download", suggestedFileName || "ExamBrow-SMADA-latest.apk");
      anchorEl.removeAttribute("target");
      anchorEl.removeAttribute("rel");
    } else {
      anchorEl.removeAttribute("download");
      anchorEl.setAttribute("target", "_blank");
      anchorEl.setAttribute("rel", "noopener noreferrer");
    }
  }

  function renderApkDownloadCard(info) {
    if (!apkDownloadBanner || !apkDownloadLink) return;
    const safeUrl = isSafeDownloadUrl(info.url) ? info.url : FALLBACK_APK.url;
    const verName = String(info.versionName || "1.0").trim().replace(/^v/i, "") || "1.0";
    const fileName = info.fileName || `ExamBrow-SMADA-v${verName}.apk`;

    applyDownloadAnchor(apkDownloadLink, safeUrl, fileName);
    applyDownloadAnchor(btnTopbarDownload, safeUrl, fileName);

    if (btnTopbarDownload) {
      btnTopbarDownload.title = `Unduh ExamBrow Android v${verName}`;
    }

    if (apkVersionBadge) {
      apkVersionBadge.className = `apk-ver-pill${info.forceUpdate ? " is-force" : ""}`;
      apkVersionBadge.textContent = info.forceUpdate
        ? `v${verName} • Wajib Update`
        : `v${verName} • Terbaru`;
    }

    if (apkVersionMeta) {
      const parts = [];
      if (info.versionCode) parts.push(`Build ${info.versionCode}`);
      if (info.sizeText) parts.push(info.sizeText);
      if (info.notes) {
        parts.push(info.notes);
      } else {
        parts.push("Android 7.0+ • Timpa langsung tanpa uninstall");
      }
      apkVersionMeta.textContent = parts.join(" • ");
    }

    if (apkSourceMeta) {
      apkSourceMeta.textContent = info.sourceText || FALLBACK_APK.sourceText;
    }

    apkDownloadBanner.classList.remove("hidden");
  }

  async function fetchGithubLatestApk() {
    if (!DEFAULT_GITHUB_REPO) return null;
    try {
      const rawCache = localStorage.getItem(GH_CACHE_KEY);
      if (rawCache) {
        const parsed = JSON.parse(rawCache);
        if (parsed && Date.now() - Number(parsed.cachedAt || 0) < GH_CACHE_TTL_MS) {
          return parsed.data || null;
        }
      }
    } catch (_) {
      // ignore storage errors
    }

    try {
      const res = await fetch(`https://api.github.com/repos/${DEFAULT_GITHUB_REPO}/releases/latest`, {
        headers: { "Accept": "application/vnd.github+json" }
      });
      if (!res.ok) {
        try {
          localStorage.setItem(GH_CACHE_KEY, JSON.stringify({ cachedAt: Date.now(), data: null }));
        } catch (_) {
          // ignore
        }
        return null;
      }
      const rel = await res.json();
      const assets = Array.isArray(rel && rel.assets) ? rel.assets : [];
      const apkAsset = assets.find((a) => a && /\.apk$/i.test(String(a.name || "")) && /^https?:\/\//i.test(String(a.browser_download_url || "")));
      if (!apkAsset) return null;

      const verName = String((rel && rel.tag_name) || "1.0").trim().replace(/^v/i, "") || "1.0";
      const firstLineNote = String((rel && rel.body) || "")
        .split(/\r?\n/)
        .map((line) => line.replace(/^[#*\->\s]+/, "").trim())
        .find((line) => line.length > 0 && !/^cara aktifkan/i.test(line)) || "";

      const published = rel && rel.published_at ? formatLocalDate(rel.published_at) : "";
      const result = {
        url: apkAsset.browser_download_url,
        versionName: verName,
        versionCode: null,
        fileName: apkAsset.name,
        sizeText: formatBytesMb(apkAsset.size),
        notes: firstLineNote ? firstLineNote.slice(0, 96) : "Timpa langsung tanpa uninstall",
        forceUpdate: false,
        sourceText: published
          ? `Sumber: GitHub Releases • Rilis ${published}`
          : "Sumber: GitHub Releases"
      };
      try {
        localStorage.setItem(GH_CACHE_KEY, JSON.stringify({ cachedAt: Date.now(), data: result }));
      } catch (_) {
        // ignore
      }
      return result;
    } catch (_) {
      return null;
    }
  }

  async function fetchPublicApkBanner() {
    if (!apkDownloadBanner || !apkDownloadLink) return;

    // 1. Prioritas utama: link rilis yang diatur admin di Supabase Remote Config
    if (cfg.SUPABASE_URL && cfg.SUPABASE_PUBLISHABLE_KEY) {
      try {
        const res = await fetch(`${cfg.SUPABASE_URL}/rest/v1/rpc/get_app_remote_config`, {
          method: "POST",
          headers: {
            "apikey": cfg.SUPABASE_PUBLISHABLE_KEY,
            "Content-Type": "application/json",
            "Accept": "application/json"
          },
          body: "{}"
        });
        if (res.ok) {
          const data = await res.json();
          const url = String((data && data.apk_download_url) || "").trim();
          if (/^https?:\/\//i.test(url)) {
            const verName = String((data && data.latest_version_name) || "1.0").trim();
            const verCode = Number((data && data.latest_version_code) || 1);
            const notes = String((data && data.release_notes) || "").trim();
            const updated = data && data.updated_at ? formatLocalDate(data.updated_at) : "";
            renderApkDownloadCard({
              url,
              versionName: verName,
              versionCode: verCode,
              sizeText: "",
              notes: notes || "Android 7.0+ • Timpa langsung tanpa uninstall",
              forceUpdate: Boolean(data && data.force_update),
              sourceText: updated
                ? `Rilis resmi via Admin Panel • Diperbarui ${updated}`
                : "Rilis resmi via Admin Panel"
            });
            return;
          }
        }
      } catch (_) {
        // lanjut ke fallback
      }
    }

    // 2. Prioritas kedua: rilis .apk terbaru dari GitHub Releases (di-cache 15 menit)
    const ghApk = await fetchGithubLatestApk();
    if (ghApk) {
      renderApkDownloadCard(ghApk);
      return;
    }

    // 3. Fallback pasti tersedia: file APK langsung di server (GitHub Pages / Vercel CDN)
    renderApkDownloadCard(FALLBACK_APK);
  }

  async function fetchActiveToken(manualReload = false) {
    if (!cfg.SUPABASE_URL || !cfg.SUPABASE_PUBLISHABLE_KEY) {
      renderError("Konfigurasi Supabase belum diisi.");
      return;
    }
    if (isFetching) return;

    isFetching = true;
    if (manualReload) {
      btnRefreshManual.disabled = true;
      btnRefreshManual.classList.add("is-spinning");
    }

    try {
      const res = await fetch(`${cfg.SUPABASE_URL}/rest/v1/rpc/get_active_app_token`, {
        method: "POST",
        headers: {
          "apikey": cfg.SUPABASE_PUBLISHABLE_KEY,
          "Content-Type": "application/json",
          "Accept": "application/json"
        },
        // Publik hanya memuat ulang token aktif; acak paksa khusus di Panel Admin
        body: JSON.stringify({ p_force_rotate: false })
      });

      if (!res.ok) {
        const errPayload = await res.json().catch(() => ({}));
        if (res.status === 404 || errPayload.code === "PGRST202") {
          renderError("Database belum siap. Jalankan supabase/schema.sql di SQL Editor Supabase.");
          return;
        }
        renderError(`Gagal memuat token (HTTP ${res.status}).`);
        return;
      }

      const data = await res.json();
      pollTickCounter = 0;
      if (data && data.active && data.token) {
        const nextToken = String(data.token).trim().toUpperCase();
        const hadPrevToken = Boolean(currentActiveToken);
        const tokenChanged = nextToken !== currentActiveToken;
        currentActiveToken = nextToken;
        isAutoRotateEnabled = data.auto_rotate !== false;
        isRotateOnUseEnabled = data.rotate_on_use !== undefined ? Boolean(data.rotate_on_use) : true;
        const rotatedReason = String(data.last_rotated_reason || "");

        if (tokenVault) {
          tokenVault.classList.remove("is-paused", "is-error");
          tokenVault.classList.add("is-clickable");
        }
        if (btnCopyToken) btnCopyToken.disabled = false;
        if (tokenChanged) {
          renderTokenTiles(nextToken, true, hadPrevToken ? rotatedReason : "");
        } else if (!tokenBox.classList.contains("is-tiled")) {
          renderTokenTiles(nextToken, false, "");
        }

        activeIntervalSec = Math.max(3, Number(data.rotation_interval_seconds || defaultIntervalSec));
        const serverRemaining = Number(data.seconds_until_next_rotation || activeIntervalSec);
        remainingSec = Math.max(1, Math.min(activeIntervalSec, serverRemaining));

        if (!isAutoRotateEnabled && isRotateOnUseEnabled) {
          setStatusPill("", "Sekali Pakai Aktif");
          monitorSubtitle.textContent = "Token langsung berganti acak otomatis setiap kali ada perangkat yang memakainya.";
        } else if (!isAutoRotateEnabled) {
          setStatusPill("", "Token Tetap Aktif");
          monitorSubtitle.textContent = "Menampilkan token verifikasi awal CBT aktif (mode token tetap).";
        } else if (isRotateOnUseEnabled) {
          setStatusPill("", "Verifikasi Aktif");
          monitorSubtitle.textContent = `Token berganti otomatis setiap ${activeIntervalSec} detik atau langsung berubah setelah dipakai.`;
        } else {
          setStatusPill("", "Verifikasi Aktif");
          monitorSubtitle.textContent = `Token berganti acak otomatis setiap ${activeIntervalSec} detik untuk keamanan aktivasi.`;
        }

        const modeText = !isAutoRotateEnabled
          ? (isRotateOnUseEnabled ? "Ganti otomatis setelah dipakai (1x pakai)" : "Token tetap (auto-rotasi nonaktif)")
          : (isRotateOnUseEnabled ? `Auto-rotasi ${activeIntervalSec}s • 1x pakai` : `Auto-rotasi random tiap ${activeIntervalSec}s`);

        const updatedLabel = data.updated_at ? formatLocalTime(data.updated_at) : "";
        if (rotatedReason === "used" && updatedLabel) {
          statusNote.textContent = `${modeText} • Berubah setelah dipakai (${updatedLabel})`;
        } else if (updatedLabel) {
          statusNote.textContent = `${modeText} • Diperbarui: ${updatedLabel}`;
        } else {
          statusNote.textContent = modeText;
        }
      } else {
        clearScrambleTimers();
        currentActiveToken = "";
        isAutoRotateEnabled = false;
        isRotateOnUseEnabled = false;
        tokenBox.className = "token-box is-paused";
        tokenBox.setAttribute("aria-label", "Verifikasi nonaktif");
        tokenBox.textContent = "NONAKTIF";
        if (tokenVault) tokenVault.className = "token-vault is-paused";
        if (btnCopyToken) btnCopyToken.disabled = true;
        setStatusPill("is-paused", "Verifikasi Dijeda");
        remainingSec = activeIntervalSec;
        monitorSubtitle.textContent = "Verifikasi perangkat baru sedang dijeda sementara oleh admin.";
        statusNote.textContent = "Hubungi admin jika perlu mengaktifkan perangkat baru.";
      }

      refreshLabel.textContent = (!isAutoRotateEnabled && isRotateOnUseEnabled && currentActiveToken)
        ? `Sinkron pemakaian aktif (${USED_TOKEN_POLL_INTERVAL_SEC}s)`
        : `Auto-refresh aktif (${remainingSec}s)`;
      updateCountdownBar();
    } catch (_) {
      renderError("Koneksi terputus. Mencoba lagi otomatis...");
    } finally {
      isFetching = false;
      btnRefreshManual.disabled = false;
      btnRefreshManual.classList.remove("is-spinning");
    }
  }

  function renderError(message) {
    clearScrambleTimers();
    currentActiveToken = "";
    tokenBox.className = "token-box is-error";
    tokenBox.setAttribute("aria-label", message);
    tokenBox.textContent = message;
    if (tokenVault) tokenVault.className = "token-vault is-error";
    if (btnCopyToken) btnCopyToken.disabled = true;
    setStatusPill("is-error", "Gangguan Koneksi");
    statusNote.textContent = "";
    updateCountdownBar();
  }

  function formatLocalTime(iso) {
    try {
      const dt = new Date(iso);
      return dt.toLocaleString("id-ID", {
        day: "2-digit",
        month: "short",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
        second: "2-digit"
      });
    } catch (_) {
      return iso;
    }
  }

  function formatLocalDate(iso) {
    try {
      const dt = new Date(iso);
      if (Number.isNaN(dt.getTime())) return "";
      return dt.toLocaleDateString("id-ID", {
        day: "2-digit",
        month: "short",
        year: "numeric"
      });
    } catch (_) {
      return "";
    }
  }

  function tickCountdown() {
    updateClock();
    if (isFetching) return;

    const isVisible = document.visibilityState === "visible";
    if (isVisible && currentActiveToken && isRotateOnUseEnabled) {
      pollTickCounter += 1;
    }

    if (!isAutoRotateEnabled && currentActiveToken && isRotateOnUseEnabled) {
      const nextSyncIn = Math.max(1, USED_TOKEN_POLL_INTERVAL_SEC - pollTickCounter);
      if (isVisible && pollTickCounter >= USED_TOKEN_POLL_INTERVAL_SEC) {
        pollTickCounter = 0;
        refreshLabel.textContent = `Sinkron pemakaian aktif (${USED_TOKEN_POLL_INTERVAL_SEC}s)`;
        updateCountdownBar();
        fetchActiveToken(false);
      } else {
        refreshLabel.textContent = `Sinkron pemakaian aktif (${nextSyncIn}s)`;
        updateCountdownBar();
      }
      return;
    }

    remainingSec -= 1;
    if (remainingSec <= 0) {
      remainingSec = activeIntervalSec;
      pollTickCounter = 0;
      refreshLabel.textContent = `Auto-refresh aktif (${activeIntervalSec}s)`;
      updateCountdownBar();
      fetchActiveToken(false);
    } else if (isVisible && currentActiveToken && isRotateOnUseEnabled && pollTickCounter >= USED_TOKEN_POLL_INTERVAL_SEC && remainingSec > 1) {
      pollTickCounter = 0;
      refreshLabel.textContent = `Auto-refresh aktif (${remainingSec}s)`;
      updateCountdownBar();
      fetchActiveToken(false);
    } else {
      refreshLabel.textContent = `Auto-refresh aktif (${remainingSec}s)`;
      updateCountdownBar();
    }
  }

  btnRefreshManual.addEventListener("click", () => {
    fetchActiveToken(true);
  });

  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible" && !isFetching) {
      pollTickCounter = 0;
      fetchActiveToken(false);
    }
  });

  if (btnCopyToken) {
    btnCopyToken.addEventListener("click", copyCurrentToken);
  }
  if (tokenVault) {
    tokenVault.addEventListener("click", copyCurrentToken);
  }
  if (btnCopyApkLink) {
    btnCopyApkLink.addEventListener("click", copyCurrentApkLink);
  }
  if (btnApkGuide && apkInstallGuide) {
    btnApkGuide.addEventListener("click", () => {
      const isHidden = apkInstallGuide.classList.toggle("hidden");
      btnApkGuide.setAttribute("aria-expanded", String(!isHidden));
      btnApkGuide.textContent = isHidden ? "Cara Install / Update" : "Tutup Panduan";
    });
  }

  if (btnFullscreen) {
    btnFullscreen.addEventListener("click", async () => {
      try {
        if (!document.fullscreenElement) {
          await document.documentElement.requestFullscreen();
        } else {
          await document.exitFullscreen();
        }
      } catch (_) {
        document.body.classList.toggle("is-fullscreen-monitor");
      }
    });
    document.addEventListener("fullscreenchange", () => {
      const active = Boolean(document.fullscreenElement);
      document.body.classList.toggle("is-fullscreen-monitor", active);
      const label = btnFullscreen.querySelector("span");
      if (label) label.textContent = active ? "Keluar Penuh" : "Layar Penuh";
    });
  }

  initThemeToggle();
  initCardSpotlights();
  updateClock();
  fetchActiveToken(false);
  fetchPublicApkBanner();
  setInterval(tickCountdown, 1000);
  setInterval(() => {
    if (document.visibilityState === "visible") {
      fetchPublicApkBanner();
    }
  }, 60000);
})();
