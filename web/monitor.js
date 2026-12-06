(function () {
  const cfg = window.CBT_SUPABASE_CONFIG || {};
  const intervalSec = Number(cfg.REFRESH_INTERVAL_SECONDS || 10);

  const tokenBox = document.getElementById("tokenBox");
  const refreshLabel = document.getElementById("refreshLabel");
  const statusNote = document.getElementById("statusNote");

  let remainingSec = intervalSec;

  async function fetchActiveToken() {
    if (!cfg.SUPABASE_URL || !cfg.SUPABASE_PUBLISHABLE_KEY) {
      renderError("Konfigurasi Supabase belum diisi.");
      return;
    }

    try {
      const res = await fetch(`${cfg.SUPABASE_URL}/rest/v1/rpc/get_active_app_token`, {
        method: "POST",
        headers: {
          "apikey": cfg.SUPABASE_PUBLISHABLE_KEY,
          "Content-Type": "application/json",
          "Accept": "application/json"
        },
        body: "{}"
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
        statusNote.textContent = data.updated_at
          ? `Terakhir diperbarui: ${formatLocalTime(data.updated_at)}`
          : "";
      } else {
        tokenBox.className = "token-box is-paused";
        tokenBox.textContent = "NONAKTIF";
        statusNote.textContent = "Verifikasi perangkat baru sedang dijeda oleh admin.";
      }
    } catch (err) {
      renderError("Koneksi terputus. Mencoba lagi otomatis...");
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
    remainingSec -= 1;
    if (remainingSec <= 0) {
      remainingSec = intervalSec;
      refreshLabel.textContent = `Auto-refresh aktif (${intervalSec}s)`;
      fetchActiveToken();
    } else {
      refreshLabel.textContent = `Auto-refresh aktif (${remainingSec}s)`;
    }
  }

  fetchActiveToken();
  setInterval(tickCountdown, 1000);
})();
