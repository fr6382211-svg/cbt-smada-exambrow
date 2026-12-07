(function () {
  const cfg = window.CBT_SUPABASE_CONFIG || {};
  const SESSION_STORAGE_KEY = "cbt_admin_supabase_session";

  const loginCard = document.getElementById("loginCard");
  const dashboardSection = document.getElementById("dashboardSection");
  const btnLogout = document.getElementById("btnLogout");
  const globalAlert = document.getElementById("globalAlert");

  const loginForm = document.getElementById("loginForm");
  const loginEmail = document.getElementById("loginEmail");
  const loginPassword = document.getElementById("loginPassword");
  const btnTogglePassword = document.getElementById("btnTogglePassword");

  const kpiTokenValue = document.getElementById("kpiTokenValue");
  const kpiTokenSub = document.getElementById("kpiTokenSub");
  const kpiActiveDevices = document.getElementById("kpiActiveDevices");
  const kpiRevokedDevices = document.getElementById("kpiRevokedDevices");
  const kpiAppVersion = document.getElementById("kpiAppVersion");
  const kpiAppVersionSub = document.getElementById("kpiAppVersionSub");

  const tabButtons = document.querySelectorAll(".tab-btn[data-tab]");
  const tabSections = document.querySelectorAll("[data-section]");

  const adminTokenPreview = document.getElementById("adminTokenPreview");
  const adminTokenStatusBadge = document.getElementById("adminTokenStatusBadge");
  const adminTokenUpdated = document.getElementById("adminTokenUpdated");
  const btnCopyAdminToken = document.getElementById("btnCopyAdminToken");
  const tokenForm = document.getElementById("tokenForm");
  const inputNewToken = document.getElementById("inputNewToken");
  const inputIntervalSeconds = document.getElementById("inputIntervalSeconds");
  const intervalPresetButtons = document.querySelectorAll(".interval-preset");
  const inputTokenNote = document.getElementById("inputTokenNote");
  const chkAutoRotate = document.getElementById("chkAutoRotate");
  const btnForceRotateNow = document.getElementById("btnForceRotateNow");
  const btnGenerateToken = document.getElementById("btnGenerateToken");
  const btnTogglePause = document.getElementById("btnTogglePause");

  const deviceCount = document.getElementById("deviceCount");
  const countActiveDevices = document.getElementById("countActiveDevices");
  const countRevokedDevices = document.getElementById("countRevokedDevices");
  const deviceStatusFilter = document.getElementById("deviceStatusFilter");
  const deviceSearch = document.getElementById("deviceSearch");
  const btnRefreshDevices = document.getElementById("btnRefreshDevices");
  const devicesTableBody = document.getElementById("devicesTableBody");

  const remoteConfigBadge = document.getElementById("remoteConfigBadge");
  const remoteConfigUpdated = document.getElementById("remoteConfigUpdated");
  const remoteConfigForm = document.getElementById("remoteConfigForm");
  const inputLatestVersionCode = document.getElementById("inputLatestVersionCode");
  const inputLatestVersionName = document.getElementById("inputLatestVersionName");
  const inputMinVersionCode = document.getElementById("inputMinVersionCode");
  const inputApkDownloadUrl = document.getElementById("inputApkDownloadUrl");
  const inputReleaseNotes = document.getElementById("inputReleaseNotes");
  const chkForceUpdate = document.getElementById("chkForceUpdate");
  const inputCbtPortalUrl = document.getElementById("inputCbtPortalUrl");
  const inputSupervisorTokenUrl = document.getElementById("inputSupervisorTokenUrl");
  const inputAnnouncementText = document.getElementById("inputAnnouncementText");
  const inputMaintenanceMessage = document.getElementById("inputMaintenanceMessage");
  const chkMaintenanceMode = document.getElementById("chkMaintenanceMode");
  const btnReloadRemoteConfig = document.getElementById("btnReloadRemoteConfig");

  let currentSession = loadSession();
  let currentTokenState = { token: "", active: false, autoRotate: true, intervalSeconds: 10 };
  let adminPreviewTimer = null;
  let alertAutoHideTimer = null;
  let allDevices = [];

  function loadSession() {
    try {
      const raw = localStorage.getItem(SESSION_STORAGE_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch (_) {
      return null;
    }
  }

  function saveSession(session) {
    currentSession = session;
    if (session) {
      localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    } else {
      localStorage.removeItem(SESSION_STORAGE_KEY);
    }
  }

  function showAlert(message, type) {
    clearTimeout(alertAutoHideTimer);
    globalAlert.innerHTML = "";
    const msgSpan = document.createElement("span");
    msgSpan.textContent = message;

    const closeBtn = document.createElement("button");
    closeBtn.type = "button";
    closeBtn.textContent = "×";
    closeBtn.setAttribute("aria-label", "Tutup notifikasi");
    closeBtn.style.cssText =
      "border:none;background:transparent;color:inherit;font-size:18px;line-height:1;cursor:pointer;padding:0 4px;font-weight:700;";
    closeBtn.addEventListener("click", hideAlert);

    globalAlert.append(msgSpan, closeBtn);
    globalAlert.className = `alert ${type === "error" ? "alert-error" : "alert-success"}`;

    if (type !== "error") {
      alertAutoHideTimer = setTimeout(hideAlert, 5000);
    }
  }

  function hideAlert() {
    clearTimeout(alertAutoHideTimer);
    globalAlert.className = "alert hidden";
  }

  function highlightActivePreset(secValue) {
    const num = String(secValue || "");
    for (const btn of intervalPresetButtons) {
      btn.classList.toggle("is-selected", btn.getAttribute("data-sec") === num);
    }
  }

  function setActiveTab(tabName) {
    for (const btn of tabButtons) {
      btn.classList.toggle("is-active", btn.getAttribute("data-tab") === tabName);
    }
    for (const section of tabSections) {
      const key = section.getAttribute("data-section");
      const show = tabName === "all" || key === tabName;
      section.classList.toggle("hidden", !show);
    }
  }

  function authHeaders() {
    return {
      "apikey": cfg.SUPABASE_PUBLISHABLE_KEY,
      "Authorization": `Bearer ${currentSession.access_token}`,
      "Content-Type": "application/json",
      "Accept": "application/json"
    };
  }

  async function apiFetch(path, options = {}) {
    const res = await fetch(`${cfg.SUPABASE_URL}${path}`, {
      ...options,
      headers: {
        ...authHeaders(),
        ...(options.headers || {})
      }
    });

    if (res.status === 401) {
      saveSession(null);
      updateAuthUi();
      showAlert("Sesi admin kedaluwarsa. Silakan login kembali.", "error");
      throw new Error("Unauthorized");
    }

    return res;
  }

  function updateAuthUi() {
    if (currentSession && currentSession.access_token) {
      loginCard.classList.add("hidden");
      dashboardSection.classList.remove("hidden");
      btnLogout.classList.remove("hidden");
      loadDashboardData();
    } else {
      loginCard.classList.remove("hidden");
      dashboardSection.classList.add("hidden");
      btnLogout.classList.add("hidden");
    }
  }

  async function loadDashboardData() {
    await Promise.all([loadCurrentToken(), loadRemoteConfig(), loadDevices()]);
  }

  async function loadRemoteConfig() {
    if (!remoteConfigForm) return;
    try {
      const res = await apiFetch("/rest/v1/rpc/get_app_remote_config", {
        method: "POST",
        body: JSON.stringify({})
      });
      if (!res.ok) {
        let code = "";
        try {
          const errBody = await res.json();
          code = errBody && errBody.code ? String(errBody.code) : "";
        } catch (_) {
          // ignore
        }
        if (remoteConfigBadge) {
          remoteConfigBadge.className = "badge badge-revoked";
          remoteConfigBadge.textContent = code === "PGRST202" ? "Jalankan SQL baru" : "Gagal memuat";
        }
        if (kpiAppVersionSub) {
          kpiAppVersionSub.textContent = code === "PGRST202" ? "Perlu jalankan schema.sql" : "Gagal sinkron";
        }
        return;
      }
      const data = await res.json();
      renderRemoteConfig(data);
    } catch (_) {
      // handled
    }
  }

  function renderRemoteConfig(data) {
    if (!data) return;
    const latestCode = Math.max(1, Number(data.latest_version_code || 1));
    const latestName = String(data.latest_version_name || "1.0");
    const minCode = Math.max(1, Number(data.min_supported_version_code || 1));

    if (inputLatestVersionCode) inputLatestVersionCode.value = String(latestCode);
    if (inputLatestVersionName) inputLatestVersionName.value = latestName;
    if (inputMinVersionCode) inputMinVersionCode.value = String(minCode);
    if (inputApkDownloadUrl) inputApkDownloadUrl.value = data.apk_download_url || "";
    if (inputReleaseNotes) inputReleaseNotes.value = data.release_notes || "";
    if (chkForceUpdate) chkForceUpdate.checked = Boolean(data.force_update);
    if (inputCbtPortalUrl) inputCbtPortalUrl.value = data.cbt_portal_url || "http://cbt1.sman2tuban.sch.id";
    if (inputSupervisorTokenUrl) inputSupervisorTokenUrl.value = data.supervisor_token_url || "http://piket.sman2tuban.sch.id/cbt/cek_token.php";
    if (inputAnnouncementText) inputAnnouncementText.value = data.announcement_text || "";
    if (inputMaintenanceMessage) {
      inputMaintenanceMessage.value =
        data.maintenance_message || "Aplikasi CBT sedang dalam pemeliharaan. Silakan tunggu instruksi pengawas.";
    }
    if (chkMaintenanceMode) chkMaintenanceMode.checked = Boolean(data.maintenance_mode);

    if (kpiAppVersion) kpiAppVersion.textContent = `v${latestName}`;
    if (kpiAppVersionSub) {
      if (data.maintenance_mode) {
        kpiAppVersionSub.textContent = `Build ${latestCode} • Maintenance`;
      } else if (data.force_update && data.apk_download_url) {
        kpiAppVersionSub.textContent = `Build ${latestCode} • Wajib update`;
      } else if (data.apk_download_url) {
        kpiAppVersionSub.textContent = `Build ${latestCode} • Link APK aktif`;
      } else {
        kpiAppVersionSub.textContent = `Build ${latestCode} • Normal`;
      }
    }

    if (remoteConfigBadge) {
      if (data.maintenance_mode) {
        remoteConfigBadge.className = "badge badge-revoked";
        remoteConfigBadge.textContent = `MAINTENANCE • v${latestName} (${latestCode})`;
      } else if (data.force_update && data.apk_download_url) {
        remoteConfigBadge.className = "badge badge-revoked";
        remoteConfigBadge.textContent = `WAJIB v${latestName} (build ${latestCode})`;
      } else {
        remoteConfigBadge.className = "badge badge-active";
        remoteConfigBadge.textContent = `v${latestName} (build ${latestCode})`;
      }
    }
    if (remoteConfigUpdated) {
      remoteConfigUpdated.textContent = data.updated_at
        ? `Diperbarui: ${new Date(data.updated_at).toLocaleString("id-ID")}`
        : "";
    }
  }

  function readCustomIntervalSeconds() {
    const raw = parseInt(inputIntervalSeconds.value, 10);
    if (Number.isNaN(raw)) return 10;
    return Math.min(86400, Math.max(3, raw));
  }

  function scheduleAdminTokenRefresh(secondsUntilNext) {
    if (adminPreviewTimer) {
      clearTimeout(adminPreviewTimer);
      adminPreviewTimer = null;
    }
    if (!currentSession || !currentSession.access_token) return;
    if (!currentTokenState.active || !currentTokenState.autoRotate) return;

    const delayMs = Math.max(3000, Number(secondsUntilNext || currentTokenState.intervalSeconds || 10) * 1000);
    adminPreviewTimer = setTimeout(() => {
      loadCurrentToken(false);
    }, delayMs);
  }

  async function loadCurrentToken(forceRotate = false) {
    try {
      const res = await apiFetch("/rest/v1/rpc/get_active_app_token", {
        method: "POST",
        body: JSON.stringify({ p_force_rotate: Boolean(forceRotate) })
      });
      if (!res.ok) {
        showAlert("Gagal memuat status token. Pastikan supabase/schema.sql sudah dijalankan.", "error");
        return;
      }
      const data = await res.json();
      const intervalSec = Math.max(3, Number(data.rotation_interval_seconds || 10));
      currentTokenState = {
        token: data.token || "",
        active: Boolean(data.active),
        autoRotate: data.auto_rotate !== false,
        intervalSeconds: intervalSec
      };
      renderCurrentToken(data);
      scheduleAdminTokenRefresh(data.seconds_until_next_rotation);
    } catch (_) {
      // handled
    }
  }

  function renderCurrentToken(data) {
    const intervalSec = Math.max(3, Number((data && data.rotation_interval_seconds) || 10));
    if (data && data.active && data.token) {
      adminTokenPreview.className = "token-box-admin";
      adminTokenPreview.textContent = data.token;
      adminTokenStatusBadge.className = "badge badge-active";
      adminTokenStatusBadge.textContent = data.auto_rotate === false
        ? "AKTIF (TETAP)"
        : `AKTIF (AUTO ${intervalSec}s)`;
      btnTogglePause.textContent = "Jeda / Nonaktifkan Verifikasi";
      btnTogglePause.className = "btn btn-soft-danger btn-push-end";
      chkAutoRotate.checked = data.auto_rotate !== false;

      if (kpiTokenValue) {
        kpiTokenValue.textContent = data.token;
        kpiTokenValue.style.color = "";
      }
      if (kpiTokenSub) {
        kpiTokenSub.textContent = data.auto_rotate === false
          ? "Mode token tetap"
          : `Auto-rotasi tiap ${intervalSec} detik`;
      }

      if (document.activeElement !== inputIntervalSeconds) {
        inputIntervalSeconds.value = String(intervalSec);
        highlightActivePreset(intervalSec);
      }
      if (!inputNewToken.value || document.activeElement !== inputNewToken) {
        inputNewToken.value = data.token;
      }
    } else {
      adminTokenPreview.className = "token-box-admin is-paused";
      adminTokenPreview.textContent = "NONAKTIF";
      adminTokenStatusBadge.className = "badge badge-revoked";
      adminTokenStatusBadge.textContent = "DIJEDA";
      btnTogglePause.textContent = "Aktifkan Kembali Token";
      btnTogglePause.className = "btn btn-primary btn-push-end";

      if (kpiTokenValue) {
        kpiTokenValue.textContent = "JEDA";
        kpiTokenValue.style.color = "var(--danger)";
      }
      if (kpiTokenSub) kpiTokenSub.textContent = "Verifikasi perangkat baru dijeda";
    }
    adminTokenUpdated.textContent = data && data.updated_at
      ? `Diperbarui: ${new Date(data.updated_at).toLocaleString("id-ID")}`
      : "";
  }

  async function loadDevices() {
    try {
      const res = await apiFetch(
        "/rest/v1/app_device_activations?select=*&order=activated_at.desc&limit=500",
        { method: "GET" }
      );
      if (!res.ok) {
        devicesTableBody.innerHTML = '<tr><td colspan="7" class="empty-cell">Gagal memuat daftar perangkat.</td></tr>';
        return;
      }
      allDevices = await res.json();
      renderDevicesTable();
    } catch (_) {
      // handled
    }
  }

  function renderDevicesTable() {
    const q = (deviceSearch.value || "").trim().toLowerCase();
    const statusMode = deviceStatusFilter ? deviceStatusFilter.value : "all";

    const totalActive = allDevices.filter((r) => !r.is_revoked).length;
    const totalRevoked = allDevices.filter((r) => Boolean(r.is_revoked)).length;
    if (countActiveDevices) countActiveDevices.textContent = String(totalActive);
    if (countRevokedDevices) countRevokedDevices.textContent = String(totalRevoked);
    if (kpiActiveDevices) kpiActiveDevices.textContent = String(totalActive);
    if (kpiRevokedDevices) kpiRevokedDevices.textContent = String(totalRevoked);

    const filtered = allDevices.filter((row) => {
      if (statusMode === "active" && row.is_revoked) return false;
      if (statusMode === "revoked" && !row.is_revoked) return false;
      if (!q) return true;
      return (
        String(row.device_id || "").toLowerCase().includes(q) ||
        String(row.device_model || "").toLowerCase().includes(q) ||
        String(row.device_label || "").toLowerCase().includes(q) ||
        String(row.activated_token || "").toLowerCase().includes(q)
      );
    });

    deviceCount.textContent = String(filtered.length);

    if (filtered.length === 0) {
      devicesTableBody.innerHTML = '<tr><td colspan="7" class="empty-cell">Tidak ada perangkat yang cocok dengan filter.</td></tr>';
      return;
    }

    devicesTableBody.innerHTML = "";
    for (const row of filtered) {
      const tr = document.createElement("tr");

      const tdId = document.createElement("td");
      tdId.className = "device-id-cell";
      tdId.textContent = row.device_id;

      const tdModel = document.createElement("td");
      const modelTitle = document.createElement("div");
      modelTitle.style.fontWeight = "600";
      modelTitle.style.color = "var(--text-main)";
      modelTitle.textContent = `${row.device_model || "-"} (v${row.app_version || "1.0"})`;
      tdModel.appendChild(modelTitle);
      if (row.device_label) {
        const labelSub = document.createElement("span");
        labelSub.className = "device-label-tag";
        labelSub.textContent = row.device_label;
        tdModel.appendChild(labelSub);
      }

      const tdTok = document.createElement("td");
      const tokChip = document.createElement("span");
      tokChip.className = "token-chip";
      tokChip.textContent = row.activated_token || "-";
      tdTok.appendChild(tokChip);

      const tdDate = document.createElement("td");
      tdDate.textContent = row.activated_at
        ? new Date(row.activated_at).toLocaleString("id-ID")
        : "-";

      const tdLastSeen = document.createElement("td");
      tdLastSeen.textContent = row.last_verified_at
        ? new Date(row.last_verified_at).toLocaleString("id-ID")
        : "-";

      const tdStatus = document.createElement("td");
      const badge = document.createElement("span");
      badge.className = `badge ${row.is_revoked ? "badge-revoked" : "badge-active"}`;
      badge.textContent = row.is_revoked ? "DIBLOKIR" : "TERVERIFIKASI";
      tdStatus.appendChild(badge);

      const tdAct = document.createElement("td");
      const btnWrap = document.createElement("div");
      btnWrap.className = "btn-row";
      btnWrap.style.gap = "6px";
      btnWrap.style.flexWrap = "nowrap";

      const btnLabel = document.createElement("button");
      btnLabel.type = "button";
      btnLabel.className = "btn btn-sm btn-secondary";
      btnLabel.textContent = "Label";
      btnLabel.addEventListener("click", () => editDeviceLabel(row.device_id, row.device_label || ""));

      const btnRevoke = document.createElement("button");
      btnRevoke.type = "button";
      btnRevoke.className = `btn btn-sm ${row.is_revoked ? "btn-primary" : "btn-soft-blue"}`;
      btnRevoke.textContent = row.is_revoked ? "Pulihkan" : "Blokir";
      btnRevoke.addEventListener("click", () => toggleDeviceRevoked(row.device_id, !row.is_revoked));

      const btnDelete = document.createElement("button");
      btnDelete.type = "button";
      btnDelete.className = "btn btn-sm btn-soft-danger";
      btnDelete.textContent = "Hapus";
      btnDelete.addEventListener("click", () => deleteDevice(row.device_id));

      btnWrap.append(btnLabel, btnRevoke, btnDelete);
      tdAct.appendChild(btnWrap);

      tr.append(tdId, tdModel, tdTok, tdDate, tdLastSeen, tdStatus, tdAct);
      devicesTableBody.appendChild(tr);
    }
  }

  async function editDeviceLabel(deviceId, currentLabel) {
    const nextLabel = prompt(`Beri label/nama pemilik untuk perangkat ${deviceId}:`, currentLabel || "");
    if (nextLabel === null) return;
    try {
      const res = await apiFetch(
        `/rest/v1/app_device_activations?device_id=eq.${encodeURIComponent(deviceId)}`,
        {
          method: "PATCH",
          body: JSON.stringify({ device_label: nextLabel.trim() })
        }
      );
      if (!res.ok) {
        showAlert("Gagal menyimpan label perangkat. Pastikan supabase/schema.sql terbaru sudah dijalankan.", "error");
        return;
      }
      showAlert(`Label perangkat ${deviceId} disimpan.`, "success");
      await loadDevices();
    } catch (_) {
      // handled
    }
  }

  async function toggleDeviceRevoked(deviceId, revoked) {
    const actionLabel = revoked ? "memblokir" : "memulihkan";
    if (revoked && !confirm(`Blokir perangkat ${deviceId}? Aplikasi di perangkat ini akan langsung terkunci.`)) {
      return;
    }
    try {
      const res = await apiFetch(
        `/rest/v1/app_device_activations?device_id=eq.${encodeURIComponent(deviceId)}`,
        {
          method: "PATCH",
          body: JSON.stringify({ is_revoked: revoked })
        }
      );
      if (!res.ok) {
        showAlert(`Gagal ${actionLabel} perangkat.`, "error");
        return;
      }
      showAlert(
        revoked
          ? `Perangkat ${deviceId} DIBLOKIR. Aplikasi pada perangkat tersebut akan otomatis terkunci.`
          : `Perangkat ${deviceId} DIPULIHKAN dan dapat digunakan kembali.`,
        "success"
      );
      await loadDevices();
    } catch (_) {
      // handled
    }
  }

  async function deleteDevice(deviceId) {
    if (!confirm(`Hapus perangkat ${deviceId}? Perangkat ini harus memasukkan kode verifikasi awal lagi saat membuka aplikasi.`)) {
      return;
    }
    try {
      const res = await apiFetch(
        `/rest/v1/app_device_activations?device_id=eq.${encodeURIComponent(deviceId)}`,
        { method: "DELETE" }
      );
      if (!res.ok) {
        showAlert("Gagal menghapus perangkat.", "error");
        return;
      }
      showAlert(`Perangkat ${deviceId} dihapus — aplikasi pada perangkat tersebut akan diminta verifikasi ulang.`, "success");
      await loadDevices();
    } catch (_) {
      // handled
    }
  }

  function generateRandomToken(len = 5) {
    const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    let out = "";
    const bytes = new Uint32Array(len);
    crypto.getRandomValues(bytes);
    for (let i = 0; i < len; i++) {
      out += alphabet[bytes[i] % alphabet.length];
    }
    return out;
  }

  if (btnTogglePassword && loginPassword) {
    btnTogglePassword.addEventListener("click", () => {
      loginPassword.type = loginPassword.type === "password" ? "text" : "password";
    });
  }

  for (const btn of tabButtons) {
    btn.addEventListener("click", () => {
      const tab = btn.getAttribute("data-tab") || "all";
      setActiveTab(tab);
    });
  }

  if (btnCopyAdminToken) {
    btnCopyAdminToken.addEventListener("click", async () => {
      if (!currentTokenState.active || !currentTokenState.token) return;
      try {
        await navigator.clipboard.writeText(currentTokenState.token);
        const span = btnCopyAdminToken.querySelector("span");
        if (span) {
          span.textContent = "Tersalin!";
          setTimeout(() => {
            span.textContent = "Salin";
          }, 1600);
        }
      } catch (_) {
        showAlert(`Token aktif: ${currentTokenState.token}`, "success");
      }
    });
  }

  loginForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    hideAlert();
    try {
      const res = await fetch(`${cfg.SUPABASE_URL}/auth/v1/token?grant_type=password`, {
        method: "POST",
        headers: {
          "apikey": cfg.SUPABASE_PUBLISHABLE_KEY,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          email: loginEmail.value.trim(),
          password: loginPassword.value
        })
      });
      const data = await res.json();
      if (!res.ok || !data.access_token) {
        showAlert(data.error_description || data.msg || "Email atau password admin salah.", "error");
        return;
      }
      saveSession(data);
      loginPassword.value = "";
      updateAuthUi();
    } catch (_) {
      showAlert("Gagal terhubung ke server Supabase Auth.", "error");
    }
  });

  btnLogout.addEventListener("click", () => {
    saveSession(null);
    hideAlert();
    updateAuthUi();
  });

  btnForceRotateNow.addEventListener("click", async () => {
    hideAlert();
    await loadCurrentToken(true);
    showAlert(`Token random baru "${currentTokenState.token}" berhasil dibuat.`, "success");
  });

  btnGenerateToken.addEventListener("click", () => {
    inputNewToken.value = generateRandomToken(5);
  });

  for (const presetBtn of intervalPresetButtons) {
    presetBtn.addEventListener("click", () => {
      const sec = presetBtn.getAttribute("data-sec");
      if (sec) {
        inputIntervalSeconds.value = sec;
        highlightActivePreset(sec);
      }
    });
  }

  if (inputIntervalSeconds) {
    inputIntervalSeconds.addEventListener("input", () => {
      highlightActivePreset(inputIntervalSeconds.value);
    });
  }

  tokenForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    hideAlert();
    const code = inputNewToken.value.trim().toUpperCase();
    if (!code) return;
    const autoRotate = Boolean(chkAutoRotate.checked);
    const intervalSec = readCustomIntervalSeconds();
    inputIntervalSeconds.value = String(intervalSec);
    highlightActivePreset(intervalSec);

    try {
      const res = await apiFetch("/rest/v1/rpc/admin_set_active_token", {
        method: "POST",
        body: JSON.stringify({
          p_new_token: code,
          p_is_active: true,
          p_note: inputTokenNote.value.trim(),
          p_auto_rotate: autoRotate,
          p_rotation_interval_seconds: intervalSec
        })
      });
      if (!res.ok) {
        showAlert("Gagal menyimpan token ke Supabase.", "error");
        return;
      }
      showAlert(
        autoRotate
          ? `Token "${code}" aktif dengan auto-rotasi random tiap ${intervalSec} detik.`
          : `Token tetap "${code}" berhasil diaktifkan.`,
        "success"
      );
      await loadCurrentToken(false);
    } catch (_) {
      // handled
    }
  });

  btnTogglePause.addEventListener("click", async () => {
    hideAlert();
    const targetActive = !currentTokenState.active;
    const targetCode = (inputNewToken.value.trim() || currentTokenState.token || "VHW4F").toUpperCase();
    const intervalSec = readCustomIntervalSeconds();
    try {
      const res = await apiFetch("/rest/v1/rpc/admin_set_active_token", {
        method: "POST",
        body: JSON.stringify({
          p_new_token: targetCode,
          p_is_active: targetActive,
          p_note: inputTokenNote.value.trim(),
          p_auto_rotate: Boolean(chkAutoRotate.checked),
          p_rotation_interval_seconds: intervalSec
        })
      });
      if (!res.ok) {
        showAlert("Gagal mengubah status aktif token.", "error");
        return;
      }
      showAlert(
        targetActive ? `Token "${targetCode}" kembali AKTIF.` : "Verifikasi perangkat baru telah DIJEDA.",
        "success"
      );
      await loadCurrentToken(false);
    } catch (_) {
      // handled
    }
  });

  if (remoteConfigForm) {
    remoteConfigForm.addEventListener("submit", async (e) => {
      e.preventDefault();
      hideAlert();
      const latestCode = Math.max(1, parseInt(inputLatestVersionCode.value, 10) || 1);
      const latestName = (inputLatestVersionName.value || "1.0").trim() || "1.0";
      const minCode = Math.max(1, Math.min(latestCode, parseInt(inputMinVersionCode.value, 10) || 1));
      const apkUrl = (inputApkDownloadUrl.value || "").trim();
      const cbtUrl = (inputCbtPortalUrl.value || "").trim();
      const tokenUrl = (inputSupervisorTokenUrl.value || "").trim();

      if (apkUrl && !/^https?:\/\//i.test(apkUrl)) {
        showAlert("URL download APK harus diawali http:// atau https://", "error");
        return;
      }
      if (!/^https?:\/\//i.test(cbtUrl) || !/^https?:\/\//i.test(tokenUrl)) {
        showAlert("URL portal CBT dan server token pengawas harus diawali http:// atau https://", "error");
        return;
      }

      inputLatestVersionCode.value = String(latestCode);
      inputMinVersionCode.value = String(minCode);

      try {
        const res = await apiFetch("/rest/v1/rpc/admin_update_app_remote_config", {
          method: "POST",
          body: JSON.stringify({
            p_latest_version_code: latestCode,
            p_latest_version_name: latestName,
            p_min_supported_version_code: minCode,
            p_apk_download_url: apkUrl,
            p_release_notes: (inputReleaseNotes.value || "").trim(),
            p_force_update: Boolean(chkForceUpdate.checked),
            p_cbt_portal_url: cbtUrl,
            p_supervisor_token_url: tokenUrl,
            p_announcement_text: (inputAnnouncementText.value || "").trim(),
            p_maintenance_mode: Boolean(chkMaintenanceMode.checked),
            p_maintenance_message: (inputMaintenanceMessage.value || "").trim()
          })
        });
        if (!res.ok) {
          let errMsg = "Gagal menyimpan Update & Remote Config. Pastikan supabase/schema.sql terbaru sudah dijalankan.";
          try {
            const errJson = await res.json();
            if (errJson && errJson.message) errMsg = errJson.message;
          } catch (_) {
            // ignore
          }
          showAlert(errMsg, "error");
          return;
        }
        const saved = await res.json();
        renderRemoteConfig(saved);
        showAlert(
          apkUrl
            ? `Update v${latestName} (build ${latestCode}) & Remote Config tersimpan. Aplikasi di HP akan langsung mendeteksi update.`
            : "Remote Config berhasil disimpan dan langsung aktif di semua HP tanpa update APK.",
          "success"
        );
      } catch (_) {
        // handled
      }
    });
  }

  if (btnReloadRemoteConfig) {
    btnReloadRemoteConfig.addEventListener("click", async () => {
      hideAlert();
      await loadRemoteConfig();
      showAlert("Remote Config dimuat ulang dari Supabase.", "success");
    });
  }

  if (deviceStatusFilter) {
    deviceStatusFilter.addEventListener("change", renderDevicesTable);
  }
  deviceSearch.addEventListener("input", renderDevicesTable);
  btnRefreshDevices.addEventListener("click", loadDevices);

  setInterval(() => {
    if (currentSession && currentSession.access_token) {
      loadDevices();
    }
  }, 10000);

  highlightActivePreset(inputIntervalSeconds ? inputIntervalSeconds.value : "10");
  updateAuthUi();
})();
