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

  const apkDownloadBanner = document.getElementById("apkDownloadBanner");
  const apkDownloadLink = document.getElementById("apkDownloadLink");
  const apkVersionMeta = document.getElementById("apkVersionMeta");

  let activeIntervalSec = defaultIntervalSec;
  let remainingSec = defaultIntervalSec;
  let isFetching = false;
  let isAutoRotateEnabled = true;
  let currentActiveToken = "";
  let copyResetTimer = null;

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
      countdownFill.classList.remove("is-ending");
      return;
    }
    if (!isAutoRotateEnabled) {
      countdownFill.style.width = "100%";
      countdownFill.classList.remove("is-ending");
      return;
    }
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

  function triggerTokenPop() {
    tokenBox.classList.remove("token-pop");
    void tokenBox.offsetWidth;
    tokenBox.classList.add("token-pop");
  }

  async function copyCurrentToken() {
    if (!currentActiveToken) return;
    try {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        await navigator.clipboard.writeText(currentActiveToken);
      } else {
        const tmp = document.createElement("textarea");
        tmp.value = currentActiveToken;
        tmp.setAttribute("readonly", "");
        tmp.style.position = "fixed";
        tmp.style.opacity = "0";
        document.body.appendChild(tmp);
        tmp.select();
        document.execCommand("copy");
        document.body.removeChild(tmp);
      }
      if (btnCopyToken) btnCopyToken.classList.add("is-copied");
      if (copyTokenLabel) copyTokenLabel.textContent = "Tersalin!";
      clearTimeout(copyResetTimer);
      copyResetTimer = setTimeout(() => {
        if (btnCopyToken) btnCopyToken.classList.remove("is-copied");
        if (copyTokenLabel) copyTokenLabel.textContent = "Salin";
      }, 1800);
    } catch (_) {
      // Ignore clipboard denials in restricted contexts
    }
  }

  async function fetchPublicApkBanner() {
    if (!apkDownloadBanner || !apkDownloadLink || !cfg.SUPABASE_URL || !cfg.SUPABASE_PUBLISHABLE_KEY) {
      return;
    }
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
      if (!res.ok) return;
      const data = await res.json();
      const url = String((data && data.apk_download_url) || "").trim();
      if (!/^https?:\/\//i.test(url)) {
        apkDownloadBanner.classList.add("hidden");
        return;
      }
      const verName = String((data && data.latest_version_name) || "1.0").trim();
      const verCode = Number((data && data.latest_version_code) || 1);
      apkDownloadLink.href = url;
      if (apkVersionMeta) {
        const notes = String((data && data.release_notes) || "").trim();
        apkVersionMeta.textContent = notes
          ? `v${verName} (build ${verCode}) • ${notes}`
          : `Versi v${verName} (build ${verCode}) • Timpa langsung tanpa uninstall`;
      }
      apkDownloadBanner.classList.remove("hidden");
    } catch (_) {
      // Optional banner: fail silently
    }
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
      if (data && data.active && data.token) {
        const nextToken = String(data.token).trim().toUpperCase();
        const tokenChanged = nextToken !== currentActiveToken;
        currentActiveToken = nextToken;
        isAutoRotateEnabled = data.auto_rotate !== false;

        tokenBox.className = "token-box";
        tokenBox.textContent = nextToken;
        if (tokenVault) tokenVault.className = "token-vault is-clickable";
        if (btnCopyToken) btnCopyToken.disabled = false;
        if (tokenChanged) triggerTokenPop();

        activeIntervalSec = Math.max(3, Number(data.rotation_interval_seconds || defaultIntervalSec));
        const serverRemaining = Number(data.seconds_until_next_rotation || activeIntervalSec);
        remainingSec = Math.max(1, Math.min(activeIntervalSec, serverRemaining));

        if (!isAutoRotateEnabled) {
          setStatusPill("", "Token Tetap Aktif");
          monitorSubtitle.textContent = "Menampilkan token verifikasi awal CBT aktif (mode token tetap).";
        } else {
          setStatusPill("", "Verifikasi Aktif");
          monitorSubtitle.textContent = `Token berganti acak otomatis setiap ${activeIntervalSec} detik untuk keamanan aktivasi.`;
        }

        const modeText = !isAutoRotateEnabled
          ? "Token tetap (auto-rotasi nonaktif)"
          : `Auto-rotasi random tiap ${activeIntervalSec}s`;

        statusNote.textContent = data.updated_at
          ? `${modeText} • Diperbarui: ${formatLocalTime(data.updated_at)}`
          : modeText;
      } else {
        currentActiveToken = "";
        isAutoRotateEnabled = false;
        tokenBox.className = "token-box is-paused";
        tokenBox.textContent = "NONAKTIF";
        if (tokenVault) tokenVault.className = "token-vault is-paused";
        if (btnCopyToken) btnCopyToken.disabled = true;
        setStatusPill("is-paused", "Verifikasi Dijeda");
        remainingSec = activeIntervalSec;
        monitorSubtitle.textContent = "Verifikasi perangkat baru sedang dijeda sementara oleh admin.";
        statusNote.textContent = "Hubungi admin jika perlu mengaktifkan perangkat baru.";
      }

      refreshLabel.textContent = `Auto-refresh aktif (${remainingSec}s)`;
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
    currentActiveToken = "";
    tokenBox.className = "token-box is-error";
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

  function tickCountdown() {
    updateClock();
    if (isFetching) return;
    remainingSec -= 1;
    if (remainingSec <= 0) {
      remainingSec = activeIntervalSec;
      refreshLabel.textContent = `Auto-refresh aktif (${activeIntervalSec}s)`;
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

  if (btnCopyToken) {
    btnCopyToken.addEventListener("click", copyCurrentToken);
  }
  if (tokenVault) {
    tokenVault.addEventListener("click", copyCurrentToken);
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

  updateClock();
  fetchActiveToken(false);
  fetchPublicApkBanner();
  setInterval(tickCountdown, 1000);
})();
