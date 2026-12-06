(function () {
  const cfg = window.CBT_SUPABASE_CONFIG || {};
  const defaultIntervalSec = Number(cfg.REFRESH_INTERVAL_SECONDS || 10);

  const tokenBox = document.getElementById("tokenBox");
  const monitorSubtitle = document.getElementById("monitorSubtitle");
  const refreshLabel = document.getElementById("refreshLabel");
  const statusNote = document.getElementById("statusNote");
  const btnRefreshManual = document.getElementById("btnRefreshManual");

  let activeIntervalSec = defaultIntervalSec;
  let remainingSec = defaultIntervalSec;
  let isFetching = false;

  async function fetchActiveToken(forceRotate = false) {
    if (!cfg.SUPABASE_URL || !cfg.SUPABASE_PUBLISHABLE_KEY) {
      renderError("Konfigurasi Supabase belum diisi.");
      return;
    }
    if (isFetching) return;

    isFetching = true;
    if (forceRotate) {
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
        body: JSON.stringify({ p_force_rotate: Boolean(forceRotate) })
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
        tokenBox.className = "token-box";
        tokenBox.textContent = String(data.token).trim().toUpperCase();

        activeIntervalSec = Math.max(3, Number(data.rotation_interval_seconds || defaultIntervalSec));
        const serverRemaining = Number(data.seconds_until_next_rotation || activeIntervalSec);
        remainingSec = forceRotate ? activeIntervalSec : Math.max(1, Math.min(activeIntervalSec, serverRemaining));

        if (data.auto_rotate === false) {
          monitorSubtitle.textContent = "Menampilkan token verifikasi awal CBT aktif (mode token tetap).";
        } else {
          monitorSubtitle.textContent = `Halaman otomatis memuat ulang setiap ${activeIntervalSec} detik untuk memantau perubahan token.`;
        }

        const modeText = data.auto_rotate === false
          ? "Token tetap (auto-rotasi nonaktif)"
          : `Auto-rotasi random tiap ${activeIntervalSec}s`;

        statusNote.textContent = data.updated_at
          ? `${modeText} • Diperbarui: ${formatLocalTime(data.updated_at)}`
          : modeText;
      } else {
        tokenBox.className = "token-box is-paused";
        tokenBox.textContent = "NONAKTIF";
        remainingSec = activeIntervalSec;
        monitorSubtitle.textContent = "Verifikasi perangkat baru sedang dijeda oleh admin.";
        statusNote.textContent = "Verifikasi perangkat baru sedang dijeda oleh admin.";
      }

      refreshLabel.textContent = `Auto-refresh aktif (${remainingSec}s)`;
    } catch (_) {
      renderError("Koneksi terputus. Mencoba lagi otomatis...");
    } finally {
      isFetching = false;
      btnRefreshManual.disabled = false;
      btnRefreshManual.classList.remove("is-spinning");
    }
  }

  function renderError(message) {
    tokenBox.className = "token-box is-error";
    tokenBox.textContent = message;
    statusNote.textContent = "";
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
    if (isFetching) return;
    remainingSec -= 1;
    if (remainingSec <= 0) {
      remainingSec = activeIntervalSec;
      refreshLabel.textContent = `Auto-refresh aktif (${activeIntervalSec}s)`;
      fetchActiveToken(false);
    } else {
      refreshLabel.textContent = `Auto-refresh aktif (${remainingSec}s)`;
    }
  }

  btnRefreshManual.addEventListener("click", () => {
    fetchActiveToken(true);
  });

  fetchActiveToken(false);
  setInterval(tickCountdown, 1000);
})();
