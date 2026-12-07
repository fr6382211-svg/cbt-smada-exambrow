(function () {
  const cfg = window.CBT_SUPABASE_CONFIG || {};
  const SESSION_STORAGE_KEY = "cbt_admin_supabase_session";
  const ACTIVE_TAB_STORAGE_KEY = "cbt_admin_active_tab";
  const DEVICE_FETCH_BATCH_SIZE = 1000;
  const DEVICE_FETCH_MAX_ROWS = 5000;
  const BULK_MUTATION_BATCH_SIZE = 40;
  const SESSION_REFRESH_BUFFER_SEC = 90;

  const loginCard = document.getElementById("loginCard");
  const dashboardSection = document.getElementById("dashboardSection");
  const btnLogout = document.getElementById("btnLogout");
  const adminSessionBadge = document.getElementById("adminSessionBadge");
  const adminSessionEmail = document.getElementById("adminSessionEmail");
  const globalAlert = document.getElementById("globalAlert");

  const loginForm = document.getElementById("loginForm");
  const loginEmail = document.getElementById("loginEmail");
  const loginPassword = document.getElementById("loginPassword");
  const btnTogglePassword = document.getElementById("btnTogglePassword");
  const btnLoginSubmit = document.getElementById("btnLoginSubmit");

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
  const adminTokenCountdown = document.getElementById("adminTokenCountdown");
  const btnCopyAdminToken = document.getElementById("btnCopyAdminToken");
  const tokenForm = document.getElementById("tokenForm");
  const inputNewToken = document.getElementById("inputNewToken");
  const inputIntervalSeconds = document.getElementById("inputIntervalSeconds");
  const intervalPresetButtons = document.querySelectorAll(".interval-preset");
  const inputTokenNote = document.getElementById("inputTokenNote");
  const chkAutoRotate = document.getElementById("chkAutoRotate");
  const chkRotateOnUse = document.getElementById("chkRotateOnUse");
  const btnSaveToken = document.getElementById("btnSaveToken");
  const btnForceRotateNow = document.getElementById("btnForceRotateNow");
  const btnGenerateToken = document.getElementById("btnGenerateToken");
  const btnTogglePause = document.getElementById("btnTogglePause");

  const deviceCount = document.getElementById("deviceCount");
  const countActiveDevices = document.getElementById("countActiveDevices");
  const countRevokedDevices = document.getElementById("countRevokedDevices");
  const countOutdatedBadge = document.getElementById("countOutdatedBadge");
  const countOutdatedDevices = document.getElementById("countOutdatedDevices");
  const deviceStatusFilter = document.getElementById("deviceStatusFilter");
  const deviceVersionFilter = document.getElementById("deviceVersionFilter");
  const deviceSearch = document.getElementById("deviceSearch");
  const btnResetDeviceFilters = document.getElementById("btnResetDeviceFilters");
  const btnExportCsv = document.getElementById("btnExportCsv");
  const btnRefreshDevices = document.getElementById("btnRefreshDevices");
  const devicesTableBody = document.getElementById("devicesTableBody");
  const chkSelectAllDevices = document.getElementById("chkSelectAllDevices");
  const sortableHeaders = document.querySelectorAll("th.is-sortable[data-sort]");

  const bulkActionBar = document.getElementById("bulkActionBar");
  const bulkSelectedCount = document.getElementById("bulkSelectedCount");
  const btnSelectAllFiltered = document.getElementById("btnSelectAllFiltered");
  const btnBulkBlock = document.getElementById("btnBulkBlock");
  const btnBulkRestore = document.getElementById("btnBulkRestore");
  const btnBulkExportCsv = document.getElementById("btnBulkExportCsv");
  const btnBulkDelete = document.getElementById("btnBulkDelete");
  const btnBulkClear = document.getElementById("btnBulkClear");

  const paginationInfo = document.getElementById("paginationInfo");
  const devicePageSize = document.getElementById("devicePageSize");
  const btnPrevPage = document.getElementById("btnPrevPage");
  const pageIndicator = document.getElementById("pageIndicator");
  const btnNextPage = document.getElementById("btnNextPage");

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
  const btnSaveRemoteConfig = document.getElementById("btnSaveRemoteConfig");
  const btnReloadRemoteConfig = document.getElementById("btnReloadRemoteConfig");

  const appModalBackdrop = document.getElementById("appModalBackdrop");
  const modalIcon = document.getElementById("modalIcon");
  const modalTitle = document.getElementById("modalTitle");
  const modalMessage = document.getElementById("modalMessage");
  const modalBody = document.getElementById("modalBody");
  const modalDetailBox = document.getElementById("modalDetailBox");
  const modalInputWrap = document.getElementById("modalInputWrap");
  const modalInputLabel = document.getElementById("modalInputLabel");
  const modalInput = document.getElementById("modalInput");
  const modalInputHint = document.getElementById("modalInputHint");
  const btnModalClose = document.getElementById("btnModalClose");
  const btnModalCancel = document.getElementById("btnModalCancel");
  const btnModalConfirm = document.getElementById("btnModalConfirm");

  const MODAL_ICONS = {
    tag: '<svg class="icon icon-lg" viewBox="0 0 24 24"><path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><line x1="7" y1="7" x2="7.01" y2="7"/></svg>',
    block: '<svg class="icon icon-lg" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>',
    check: '<svg class="icon icon-lg" viewBox="0 0 24 24"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>',
    trash: '<svg class="icon icon-lg" viewBox="0 0 24 24"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/></svg>'
  };

  let currentSession = loadSession();
  let refreshSessionPromise = null;
  let sessionRefreshTimer = null;
  let lastSessionRefreshedAt = null;

  let currentTokenState = {
    token: "",
    active: false,
    autoRotate: true,
    rotateOnUse: true,
    lastRotatedReason: "init",
    intervalSeconds: 10
  };
  const btnThemeToggle = document.getElementById("btnThemeToggle");
  const THEME_STORAGE_KEY = "cbt_smada_theme";

  let isLoadingToken = false;
  let hasSyncedTokenForm = false;
  let lastRenderedAdminToken = "";
  let adminRemainingSec = 10;

  function prefersReducedMotion() {
    return Boolean(window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches);
  }

  function applyAdminTheme(theme) {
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

  function initAdminThemeToggle() {
    let saved = "light";
    try {
      saved = localStorage.getItem(THEME_STORAGE_KEY) === "dark" ? "dark" : "light";
    } catch (_) {
      saved = "light";
    }
    applyAdminTheme(saved);

    if (btnThemeToggle) {
      btnThemeToggle.addEventListener("click", () => {
        const next = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
        applyAdminTheme(next);
        try {
          localStorage.setItem(THEME_STORAGE_KEY, next);
        } catch (_) {
          // ignore storage denials
        }
      });
    }

    window.addEventListener("storage", (event) => {
      if (event.key === THEME_STORAGE_KEY) {
        applyAdminTheme(event.newValue === "dark" ? "dark" : "light");
      }
    });
  }

  function triggerElementAnim(el, className) {
    if (!el || prefersReducedMotion()) return;
    el.classList.remove(className);
    void el.offsetWidth;
    el.classList.add(className);
  }

  function animateNumericKpi(el, targetValue) {
    if (!el) return;
    const target = Math.max(0, Number(targetValue) || 0);
    const prevRaw = el.dataset.kpiNum;
    const prev = prevRaw !== undefined ? Number(prevRaw) : NaN;
    el.dataset.kpiNum = String(target);

    if (prev === target) {
      el.textContent = String(target);
      return;
    }

    if (prefersReducedMotion() || Number.isNaN(prev) || Math.abs(target - prev) <= 1) {
      el.textContent = String(target);
      if (!Number.isNaN(prev)) triggerElementAnim(el, "is-updated");
      return;
    }

    const startTime = performance.now();
    const duration = 380;
    const delta = target - prev;
    if (el._kpiRafId) cancelAnimationFrame(el._kpiRafId);

    const step = (now) => {
      const progress = Math.min(1, (now - startTime) / duration);
      const eased = 1 - Math.pow(1 - progress, 3);
      el.textContent = String(Math.round(prev + delta * eased));
      if (progress < 1) {
        el._kpiRafId = requestAnimationFrame(step);
      } else {
        el.textContent = String(target);
        el._kpiRafId = null;
        triggerElementAnim(el, "is-updated");
      }
    };
    el._kpiRafId = requestAnimationFrame(step);
  }
  let adminPreviewTimer = null;
  let adminCountdownTimer = null;
  let alertAutoHideTimer = null;

  let allDevices = [];
  let isLoadingDevices = false;
  let isBulkBusy = false;
  let latestRemoteVersionName = "";
  const selectedDeviceIds = new Set();

  let currentSort = { key: "activated_at", dir: "desc" };
  let currentPage = 1;
  let pageSize = 25;

  let activeModalResolver = null;
  let activeModalMode = "confirm";
  let previousFocusedElement = null;

  /* ==========================================================================
     JWT & Supabase Session Auto-Refresh
     ========================================================================== */
  function decodeJwtPayload(token) {
    try {
      const parts = String(token || "").split(".");
      if (parts.length < 2) return null;
      const base64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
      const padded = base64 + "=".repeat((4 - (base64.length % 4)) % 4);
      const json = atob(padded);
      return JSON.parse(json);
    } catch (_) {
      return null;
    }
  }

  function normalizeSession(rawSession, previousSession) {
    if (!rawSession || !rawSession.access_token) return null;
    const payload = decodeJwtPayload(rawSession.access_token);
    let expiresAt = Number(rawSession.expires_at || 0);
    if (!expiresAt && payload && payload.exp) {
      expiresAt = Number(payload.exp);
    }
    if (!expiresAt && rawSession.expires_in) {
      expiresAt = Math.floor(Date.now() / 1000) + Number(rawSession.expires_in);
    }
    const mergedUser =
      rawSession.user ||
      (previousSession && previousSession.user) ||
      (payload && payload.email ? { email: payload.email } : null);

    return {
      ...rawSession,
      refresh_token: rawSession.refresh_token || (previousSession && previousSession.refresh_token) || "",
      expires_at: expiresAt || 0,
      user: mergedUser
    };
  }

  function loadSession() {
    try {
      const raw = localStorage.getItem(SESSION_STORAGE_KEY);
      if (!raw) return null;
      return normalizeSession(JSON.parse(raw), null);
    } catch (_) {
      return null;
    }
  }

  function getSessionEmail(session) {
    if (!session) return "";
    if (session.user && session.user.email) return String(session.user.email);
    const payload = decodeJwtPayload(session.access_token);
    return payload && payload.email ? String(payload.email) : "Admin";
  }

  function isSessionExpiringSoon(bufferSec = SESSION_REFRESH_BUFFER_SEC) {
    if (!currentSession || !currentSession.access_token) return true;
    const exp = Number(currentSession.expires_at || 0);
    if (!exp) return false;
    return Date.now() >= (exp - bufferSec) * 1000;
  }

  function isSessionExpiredNow() {
    if (!currentSession || !currentSession.access_token) return true;
    const exp = Number(currentSession.expires_at || 0);
    if (!exp) return false;
    return Date.now() >= (exp - 5) * 1000;
  }

  function updateSessionBadge() {
    if (!adminSessionBadge || !adminSessionEmail) return;
    if (!currentSession || !currentSession.access_token) {
      adminSessionBadge.classList.add("hidden");
      return;
    }
    adminSessionEmail.textContent = getSessionEmail(currentSession);
    const exp = Number(currentSession.expires_at || 0);
    const expText = exp ? new Date(exp * 1000).toLocaleTimeString("id-ID") : "-";
    const hasRefresh = Boolean(currentSession.refresh_token);
    const refreshNote = lastSessionRefreshedAt
      ? ` • Terakhir diperpanjang ${lastSessionRefreshedAt.toLocaleTimeString("id-ID")}`
      : "";
    adminSessionBadge.title = hasRefresh
      ? `Login sebagai ${getSessionEmail(currentSession)} • Auto-refresh aktif (token s/d ${expText})${refreshNote}`
      : `Login sebagai ${getSessionEmail(currentSession)} (token s/d ${expText})`;
    adminSessionBadge.classList.remove("hidden");
  }

  function clearSessionTimers() {
    if (sessionRefreshTimer) {
      clearTimeout(sessionRefreshTimer);
      sessionRefreshTimer = null;
    }
    if (adminPreviewTimer) {
      clearTimeout(adminPreviewTimer);
      adminPreviewTimer = null;
    }
    if (adminCountdownTimer) {
      clearInterval(adminCountdownTimer);
      adminCountdownTimer = null;
    }
    hasSyncedTokenForm = false;
    lastRenderedAdminToken = "";
  }

  function scheduleSessionRefresh() {
    if (sessionRefreshTimer) {
      clearTimeout(sessionRefreshTimer);
      sessionRefreshTimer = null;
    }
    if (!currentSession || !currentSession.access_token || !currentSession.refresh_token) return;
    const exp = Number(currentSession.expires_at || 0);
    if (!exp) return;

    const targetMs = (exp - SESSION_REFRESH_BUFFER_SEC) * 1000;
    const rawDelay = targetMs - Date.now();
    const delayMs = Math.max(5000, Math.min(2147483647, rawDelay));

    sessionRefreshTimer = setTimeout(async () => {
      if (!currentSession || !currentSession.refresh_token) return;
      const result = await refreshSupabaseSession();
      if (!result.ok && result.fatal) {
        handleSessionExpired();
      } else if (!result.ok) {
        // Jaringan sempat terputus; coba lagi dalam 20 detik
        sessionRefreshTimer = setTimeout(() => {
          scheduleSessionRefresh();
        }, 20000);
      }
    }, delayMs);
  }

  function saveSession(session) {
    const normalized = session ? normalizeSession(session, currentSession) : null;
    currentSession = normalized;
    if (normalized) {
      localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(normalized));
      updateSessionBadge();
      scheduleSessionRefresh();
    } else {
      localStorage.removeItem(SESSION_STORAGE_KEY);
      lastSessionRefreshedAt = null;
      clearSessionTimers();
      updateSessionBadge();
    }
  }

  function handleSessionExpired() {
    closeActiveModal(null);
    selectedDeviceIds.clear();
    saveSession(null);
    updateAuthUi();
    showAlert("Sesi admin kedaluwarsa. Silakan login kembali.", "error");
  }

  async function refreshSupabaseSession() {
    if (!currentSession || !currentSession.refresh_token) {
      return { ok: false, fatal: true };
    }
    if (refreshSessionPromise) {
      return refreshSessionPromise;
    }

    const tokenToUse = currentSession.refresh_token;
    refreshSessionPromise = (async () => {
      try {
        const res = await fetch(`${cfg.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token`, {
          method: "POST",
          headers: {
            "apikey": cfg.SUPABASE_PUBLISHABLE_KEY,
            "Content-Type": "application/json",
            "Accept": "application/json"
          },
          body: JSON.stringify({ refresh_token: tokenToUse })
        });
        const data = await res.json().catch(() => ({}));
        if (!res.ok || !data.access_token) {
          const isAuthRejection = res.status === 400 || res.status === 401 || res.status === 403;
          return { ok: false, fatal: isAuthRejection };
        }
        lastSessionRefreshedAt = new Date();
        saveSession(data);
        return { ok: true, fatal: false };
      } catch (_) {
        return { ok: false, fatal: false };
      } finally {
        refreshSessionPromise = null;
      }
    })();

    return refreshSessionPromise;
  }

  function authHeaders() {
    return {
      "apikey": cfg.SUPABASE_PUBLISHABLE_KEY,
      "Authorization": `Bearer ${currentSession.access_token}`,
      "Content-Type": "application/json",
      "Accept": "application/json"
    };
  }

  async function apiFetch(path, options = {}, allowRetry = true) {
    if (!currentSession || !currentSession.access_token) {
      throw new Error("Unauthorized");
    }

    if (currentSession.refresh_token && isSessionExpiringSoon(30)) {
      const refreshed = await refreshSupabaseSession();
      if (!refreshed.ok && refreshed.fatal && isSessionExpiredNow()) {
        handleSessionExpired();
        throw new Error("Unauthorized");
      }
    }

    const res = await fetch(`${cfg.SUPABASE_URL}${path}`, {
      ...options,
      headers: {
        ...authHeaders(),
        ...(options.headers || {})
      }
    });

    if (res.status === 401) {
      if (allowRetry && currentSession && currentSession.refresh_token) {
        const refreshed = await refreshSupabaseSession();
        if (refreshed.ok) {
          return apiFetch(path, options, false);
        }
      }
      handleSessionExpired();
      throw new Error("Unauthorized");
    }

    return res;
  }

  /* ==========================================================================
     Alerts, Buttons & Clipboard Helpers
     ========================================================================== */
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

  function setButtonBusy(btn, busy, busyText) {
    if (!btn) return;
    if (busy) {
      if (!btn.dataset.origText) {
        btn.dataset.origText = btn.textContent;
      }
      btn.disabled = true;
      if (busyText) {
        const span = btn.querySelector("span");
        if (span) {
          if (!span.dataset.origText) span.dataset.origText = span.textContent;
          span.textContent = busyText;
        } else {
          btn.textContent = busyText;
        }
      }
    } else {
      btn.disabled = false;
      const span = btn.querySelector("span");
      if (span && span.dataset.origText) {
        span.textContent = span.dataset.origText;
        delete span.dataset.origText;
      } else if (btn.dataset.origText && !btn.querySelector("svg")) {
        btn.textContent = btn.dataset.origText;
      }
      delete btn.dataset.origText;
    }
  }

  async function copyTextToClipboard(text) {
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

  /* ==========================================================================
     Modern Reusable Modal Dialog (Pengganti prompt() & confirm())
     ========================================================================== */
  function closeActiveModal(resultValue) {
    if (!appModalBackdrop || appModalBackdrop.classList.contains("hidden")) {
      if (activeModalResolver) {
        const fn = activeModalResolver;
        activeModalResolver = null;
        fn(resultValue);
      }
      return;
    }
    appModalBackdrop.classList.add("hidden");
    document.body.classList.remove("modal-open");

    const resolver = activeModalResolver;
    activeModalResolver = null;

    if (previousFocusedElement && typeof previousFocusedElement.focus === "function") {
      try {
        previousFocusedElement.focus();
      } catch (_) {
        // ignore
      }
    }
    previousFocusedElement = null;

    if (resolver) {
      resolver(resultValue);
    }
  }

  function openModal(options) {
    if (activeModalResolver) {
      closeActiveModal(activeModalMode === "prompt" ? null : false);
    }

    previousFocusedElement = document.activeElement;
    activeModalMode = options.mode || "confirm";

    const tone = options.tone || "green";
    const iconKey = options.icon || "check";
    modalIcon.className = `modal-icon ${tone}`;
    modalIcon.innerHTML = MODAL_ICONS[iconKey] || MODAL_ICONS.check;

    modalTitle.textContent = options.title || "Konfirmasi";
    modalMessage.textContent = options.message || "";

    const hasDetail = Boolean(options.detailText);
    const hasInput = activeModalMode === "prompt";

    if (hasDetail) {
      modalDetailBox.textContent = options.detailText;
      modalDetailBox.classList.remove("hidden");
    } else {
      modalDetailBox.textContent = "";
      modalDetailBox.classList.add("hidden");
    }

    if (hasInput) {
      modalInputLabel.textContent = options.inputLabel || "Nilai";
      modalInput.value = options.defaultValue || "";
      modalInput.placeholder = options.placeholder || "";
      if (options.inputHint) {
        modalInputHint.textContent = options.inputHint;
        modalInputHint.classList.remove("hidden");
      } else {
        modalInputHint.textContent = "";
        modalInputHint.classList.add("hidden");
      }
      modalInputWrap.classList.remove("hidden");
    } else {
      modalInputWrap.classList.add("hidden");
    }

    modalBody.classList.toggle("hidden", !hasDetail && !hasInput);

    btnModalCancel.textContent = options.cancelText || "Batal";
    btnModalConfirm.textContent = options.confirmText || "Konfirmasi";
    btnModalConfirm.className = `btn ${options.confirmClass || "btn-primary"}`;

    appModalBackdrop.classList.remove("hidden");
    document.body.classList.add("modal-open");

    requestAnimationFrame(() => {
      if (hasInput) {
        modalInput.focus();
        modalInput.select();
      } else {
        btnModalConfirm.focus();
      }
    });

    return new Promise((resolve) => {
      activeModalResolver = resolve;
    });
  }

  function openConfirmModal(options) {
    return openModal({ ...options, mode: "confirm" });
  }

  function openPromptModal(options) {
    return openModal({ ...options, mode: "prompt" });
  }

  if (btnModalClose) {
    btnModalClose.addEventListener("click", () => {
      closeActiveModal(activeModalMode === "prompt" ? null : false);
    });
  }
  if (btnModalCancel) {
    btnModalCancel.addEventListener("click", () => {
      closeActiveModal(activeModalMode === "prompt" ? null : false);
    });
  }
  if (btnModalConfirm) {
    btnModalConfirm.addEventListener("click", () => {
      if (activeModalMode === "prompt") {
        closeActiveModal(modalInput.value);
      } else {
        closeActiveModal(true);
      }
    });
  }
  if (appModalBackdrop) {
    appModalBackdrop.addEventListener("click", (e) => {
      if (e.target === appModalBackdrop) {
        closeActiveModal(activeModalMode === "prompt" ? null : false);
      }
    });
  }
  if (modalInput) {
    modalInput.addEventListener("keydown", (e) => {
      if (e.key === "Enter") {
        e.preventDefault();
        closeActiveModal(modalInput.value);
      }
    });
  }
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape" && appModalBackdrop && !appModalBackdrop.classList.contains("hidden")) {
      e.preventDefault();
      closeActiveModal(activeModalMode === "prompt" ? null : false);
    }
  });

  /* ==========================================================================
     Tabs & Preset Highlight
     ========================================================================== */
  function highlightActivePreset(secValue) {
    const num = String(secValue || "");
    for (const btn of intervalPresetButtons) {
      btn.classList.toggle("is-selected", btn.getAttribute("data-sec") === num);
    }
  }

  function setActiveTab(tabName) {
    const valid = ["all", "token", "config", "devices"].includes(tabName) ? tabName : "all";
    for (const btn of tabButtons) {
      btn.classList.toggle("is-active", btn.getAttribute("data-tab") === valid);
    }
    for (const section of tabSections) {
      const key = section.getAttribute("data-section");
      const show = valid === "all" || key === valid;
      section.classList.toggle("hidden", !show);
      if (show) {
        triggerElementAnim(section, "is-tab-entering");
      }
    }
    try {
      sessionStorage.setItem(ACTIVE_TAB_STORAGE_KEY, valid);
    } catch (_) {
      // ignore
    }
  }

  function restoreActiveTab() {
    try {
      const saved = sessionStorage.getItem(ACTIVE_TAB_STORAGE_KEY);
      if (saved) setActiveTab(saved);
    } catch (_) {
      // ignore
    }
  }

  /* ==========================================================================
     Auth UI Lifecycle
     ========================================================================== */
  async function updateAuthUi() {
    if (currentSession && currentSession.access_token) {
      if (isSessionExpiredNow() && currentSession.refresh_token) {
        const res = await refreshSupabaseSession();
        if (!res.ok && res.fatal) {
          saveSession(null);
          loginCard.classList.remove("hidden");
          dashboardSection.classList.add("hidden");
          btnLogout.classList.add("hidden");
          showAlert("Sesi admin sebelumnya sudah berakhir. Silakan login kembali.", "error");
          return;
        }
      }
      loginCard.classList.add("hidden");
      dashboardSection.classList.remove("hidden");
      btnLogout.classList.remove("hidden");
      updateSessionBadge();
      scheduleSessionRefresh();
      startAdminCountdownLoop();
      loadDashboardData();
    } else {
      clearSessionTimers();
      updateSessionBadge();
      loginCard.classList.remove("hidden");
      dashboardSection.classList.add("hidden");
      btnLogout.classList.add("hidden");
    }
  }

  async function loadDashboardData() {
    await Promise.all([loadCurrentToken(), loadRemoteConfig(), loadDevices()]);
  }

  /* ==========================================================================
     Remote Config & Version Comparison
     ========================================================================== */
  function parseVersionParts(ver) {
    const clean = String(ver || "0").trim().replace(/^v/i, "");
    if (!clean) return [0];
    return clean.split(".").map((seg) => {
      const match = seg.match(/^\d+/);
      return match ? parseInt(match[0], 10) : 0;
    });
  }

  function compareVersionStrings(a, b) {
    const pa = parseVersionParts(a);
    const pb = parseVersionParts(b);
    const len = Math.max(pa.length, pb.length);
    for (let i = 0; i < len; i++) {
      const va = pa[i] || 0;
      const vb = pb[i] || 0;
      if (va < vb) return -1;
      if (va > vb) return 1;
    }
    return 0;
  }

  function isDeviceOutdated(row) {
    if (!latestRemoteVersionName) return false;
    const rowVer = String((row && row.app_version) || "1.0").trim();
    return compareVersionStrings(rowVer, latestRemoteVersionName) < 0;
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
    const latestName = String(data.latest_version_name || "1.0").trim() || "1.0";
    const minCode = Math.max(1, Number(data.min_supported_version_code || 1));
    const versionChanged = latestRemoteVersionName !== latestName;
    latestRemoteVersionName = latestName;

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

    if (versionChanged && allDevices.length > 0) {
      populateVersionFilterOptions();
      renderDevicesTable();
    }
  }

  /* ==========================================================================
     Token Management & Live Countdown
     ========================================================================== */
  function readCustomIntervalSeconds() {
    const raw = parseInt(inputIntervalSeconds.value, 10);
    if (Number.isNaN(raw)) return 10;
    return Math.min(86400, Math.max(3, raw));
  }

  function formatDurationShort(totalSec) {
    const s = Math.max(0, Math.floor(Number(totalSec) || 0));
    if (s < 60) return `${s}s`;
    const m = Math.floor(s / 60);
    const remS = s % 60;
    if (m < 60) return remS > 0 ? `${m}m ${remS}s` : `${m}m`;
    const h = Math.floor(m / 60);
    const remM = m % 60;
    return remM > 0 ? `${h}j ${remM}m` : `${h}j`;
  }

  function updateAdminCountdownBadge() {
    if (!adminTokenCountdown) return;
    if (!currentTokenState.active || !currentTokenState.autoRotate) {
      adminTokenCountdown.classList.add("hidden");
      adminTokenCountdown.classList.remove("is-ending");
      return;
    }
    const label = formatDurationShort(adminRemainingSec);
    adminTokenCountdown.textContent = `Rotasi ${label}`;
    adminTokenCountdown.classList.remove("hidden");
    const threshold = Math.min(3, Math.ceil(currentTokenState.intervalSeconds * 0.3));
    adminTokenCountdown.classList.toggle("is-ending", adminRemainingSec <= threshold);

    if (kpiTokenSub) {
      const useTag = currentTokenState.rotateOnUse ? " • 1x pakai" : "";
      kpiTokenSub.textContent = `Auto ${currentTokenState.intervalSeconds}s • ganti ${label}${useTag}`;
    }
  }

  function startAdminCountdownLoop() {
    if (adminCountdownTimer) clearInterval(adminCountdownTimer);
    adminCountdownTimer = setInterval(() => {
      if (!currentSession || !currentSession.access_token) return;
      if (!currentTokenState.active || !currentTokenState.autoRotate) return;
      if (adminRemainingSec > 1) {
        adminRemainingSec -= 1;
        updateAdminCountdownBadge();
      }
    }, 1000);
  }

  function scheduleAdminTokenRefresh(secondsUntilNext) {
    if (adminPreviewTimer) {
      clearTimeout(adminPreviewTimer);
      adminPreviewTimer = null;
    }
    if (!currentSession || !currentSession.access_token) return;
    if (!currentTokenState.active) return;
    if (!currentTokenState.autoRotate && !currentTokenState.rotateOnUse) return;

    const secs = Math.max(1, Number(secondsUntilNext || currentTokenState.intervalSeconds || 10));
    adminRemainingSec = secs;
    updateAdminCountdownBadge();

    let delayMs;
    if (currentTokenState.autoRotate) {
      const timerMs = Math.max(1200, secs * 1000 + 200);
      delayMs = currentTokenState.rotateOnUse ? Math.min(timerMs, 4000) : timerMs;
    } else {
      delayMs = 4000;
    }

    adminPreviewTimer = setTimeout(() => {
      if (document.visibilityState === "hidden") {
        scheduleAdminTokenRefresh(currentTokenState.autoRotate ? adminRemainingSec : 4);
        return;
      }
      loadCurrentToken(false, false);
    }, delayMs);
  }

  async function loadCurrentToken(forceRotate = false, forceSyncForm = false) {
    if (isLoadingToken && !forceRotate && !forceSyncForm) return false;
    isLoadingToken = true;
    try {
      const res = await apiFetch("/rest/v1/rpc/get_active_app_token", {
        method: "POST",
        body: JSON.stringify({ p_force_rotate: Boolean(forceRotate) })
      });
      if (!res.ok) {
        showAlert("Gagal memuat status token. Pastikan supabase/schema.sql sudah dijalankan.", "error");
        return false;
      }
      const data = await res.json();
      const prevState = currentTokenState;
      const intervalSec = Math.max(3, Number(data.rotation_interval_seconds || 10));
      const nextRotateOnUse = data.rotate_on_use !== undefined ? Boolean(data.rotate_on_use) : true;
      const nextReason = String(data.last_rotated_reason || "init");
      currentTokenState = {
        token: data.token || "",
        active: Boolean(data.active),
        autoRotate: data.auto_rotate !== false,
        rotateOnUse: nextRotateOnUse,
        lastRotatedReason: nextReason,
        intervalSeconds: intervalSec
      };
      adminRemainingSec = Math.max(1, Number(data.seconds_until_next_rotation || intervalSec));
      const flagsChangedOnServer = !hasSyncedTokenForm
        || prevState.autoRotate !== currentTokenState.autoRotate
        || prevState.rotateOnUse !== currentTokenState.rotateOnUse
        || prevState.intervalSeconds !== currentTokenState.intervalSeconds;
      renderCurrentToken(data, Boolean(forceSyncForm || flagsChangedOnServer));
      hasSyncedTokenForm = true;
      scheduleAdminTokenRefresh(adminRemainingSec);

      if (
        prevState.token
        && currentTokenState.token
        && prevState.token !== currentTokenState.token
        && nextReason === "used"
        && !isLoadingDevices
        && !isBulkBusy
        && selectedDeviceIds.size === 0
      ) {
        loadDevices(false);
      }
      return true;
    } catch (_) {
      return false;
    } finally {
      isLoadingToken = false;
    }
  }

  function renderCurrentToken(data, syncFormControls = true) {
    const intervalSec = Math.max(3, Number((data && data.rotation_interval_seconds) || 10));
    const isAuto = data && data.auto_rotate !== false;
    const isRotateOnUse = data && data.rotate_on_use !== undefined ? Boolean(data.rotate_on_use) : true;
    const rotatedReason = String((data && data.last_rotated_reason) || "");

    if (data && data.active && data.token) {
      const tokenChanged = lastRenderedAdminToken && lastRenderedAdminToken !== data.token;
      lastRenderedAdminToken = data.token;
      adminTokenPreview.className = "token-box-admin";
      adminTokenPreview.textContent = data.token;
      if (tokenChanged) {
        triggerElementAnim(adminTokenPreview, "admin-token-pop");
      }
      adminTokenStatusBadge.className = "badge badge-active";
      if (isAuto && isRotateOnUse) {
        adminTokenStatusBadge.textContent = `AKTIF (AUTO ${intervalSec}s • 1x PAKAI)`;
      } else if (!isAuto && isRotateOnUse) {
        adminTokenStatusBadge.textContent = "AKTIF (1x PAKAI)";
      } else if (isAuto) {
        adminTokenStatusBadge.textContent = `AKTIF (AUTO ${intervalSec}s)`;
      } else {
        adminTokenStatusBadge.textContent = "AKTIF (TETAP)";
      }
      btnTogglePause.textContent = "Jeda / Nonaktifkan Verifikasi";
      btnTogglePause.className = "btn btn-soft-danger btn-push-end";

      if (syncFormControls) {
        chkAutoRotate.checked = isAuto;
        if (chkRotateOnUse) chkRotateOnUse.checked = isRotateOnUse;
      }

      if (kpiTokenValue) {
        kpiTokenValue.textContent = data.token;
        kpiTokenValue.style.color = "";
        if (tokenChanged) {
          triggerElementAnim(kpiTokenValue, "is-updated");
        }
      }
      if (kpiTokenSub) {
        if (isAuto) {
          const useTag = isRotateOnUse ? " • 1x pakai" : "";
          kpiTokenSub.textContent = `Auto ${intervalSec}s • ganti ${formatDurationShort(adminRemainingSec)}${useTag}`;
        } else {
          kpiTokenSub.textContent = isRotateOnUse
            ? "Ganti otomatis setelah dipakai"
            : "Mode token tetap";
        }
      }

      if (syncFormControls && document.activeElement !== inputIntervalSeconds) {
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
    const baseUpdated = data && data.updated_at
      ? `Diperbarui: ${new Date(data.updated_at).toLocaleString("id-ID")}`
      : "";
    adminTokenUpdated.textContent = (baseUpdated && rotatedReason === "used")
      ? `${baseUpdated} • Otomatis berubah setelah dipakai`
      : baseUpdated;
    updateAdminCountdownBadge();
  }

  /* ==========================================================================
     Devices Fetch (Chunked >500), Filter, Sort, Pagination & Bulk Actions
     ========================================================================== */
  async function loadDevices(isManual = false) {
    if (isLoadingDevices) return;
    isLoadingDevices = true;
    if (isManual && btnRefreshDevices) {
      btnRefreshDevices.disabled = true;
      btnRefreshDevices.classList.add("is-spinning");
    }
    try {
      const collected = [];
      let offset = 0;

      while (offset < DEVICE_FETCH_MAX_ROWS) {
        const res = await apiFetch(
          `/rest/v1/app_device_activations?select=*&order=activated_at.desc&limit=${DEVICE_FETCH_BATCH_SIZE}&offset=${offset}`,
          { method: "GET" }
        );
        if (!res.ok) {
          if (offset === 0) {
            devicesTableBody.innerHTML = '<tr><td colspan="8" class="empty-cell">Gagal memuat daftar perangkat.</td></tr>';
          }
          return;
        }
        const chunk = await res.json();
        if (!Array.isArray(chunk) || chunk.length === 0) break;
        collected.push(...chunk);
        if (chunk.length < DEVICE_FETCH_BATCH_SIZE) break;
        offset += chunk.length;
      }

      allDevices = collected;

      // Pertahankan pilihan checkbox untuk device_id yang masih ada
      const validIds = new Set(allDevices.map((r) => r.device_id));
      for (const id of Array.from(selectedDeviceIds)) {
        if (!validIds.has(id)) {
          selectedDeviceIds.delete(id);
        }
      }

      populateVersionFilterOptions();
      renderDevicesTable();
    } catch (_) {
      // handled
    } finally {
      isLoadingDevices = false;
      if (btnRefreshDevices) {
        btnRefreshDevices.disabled = false;
        btnRefreshDevices.classList.remove("is-spinning");
      }
    }
  }

  function populateVersionFilterOptions() {
    if (!deviceVersionFilter) return;
    const prevValue = deviceVersionFilter.value || "all";
    const versionCounts = new Map();
    for (const row of allDevices) {
      const ver = String(row.app_version || "1.0").trim() || "1.0";
      versionCounts.set(ver, (versionCounts.get(ver) || 0) + 1);
    }

    const sortedVersions = Array.from(versionCounts.keys()).sort((a, b) => compareVersionStrings(b, a));
    deviceVersionFilter.innerHTML = "";

    const optAll = document.createElement("option");
    optAll.value = "all";
    optAll.textContent = "Semua Versi APK";
    deviceVersionFilter.appendChild(optAll);

    for (const ver of sortedVersions) {
      const opt = document.createElement("option");
      opt.value = ver;
      const count = versionCounts.get(ver);
      const isOld = latestRemoteVersionName && compareVersionStrings(ver, latestRemoteVersionName) < 0;
      opt.textContent = isOld ? `v${ver} (${count}) • lama` : `v${ver} (${count})`;
      deviceVersionFilter.appendChild(opt);
    }

    if (prevValue === "all" || versionCounts.has(prevValue)) {
      deviceVersionFilter.value = prevValue;
    } else {
      deviceVersionFilter.value = "all";
    }
  }

  function getFilteredAndSortedDevices() {
    const q = (deviceSearch.value || "").trim().toLowerCase();
    const statusMode = deviceStatusFilter ? deviceStatusFilter.value : "all";
    const versionMode = deviceVersionFilter ? deviceVersionFilter.value : "all";

    const filtered = allDevices.filter((row) => {
      if (statusMode === "active" && row.is_revoked) return false;
      if (statusMode === "revoked" && !row.is_revoked) return false;
      if (statusMode === "outdated" && !isDeviceOutdated(row)) return false;

      if (versionMode !== "all") {
        const rowVer = String(row.app_version || "1.0").trim() || "1.0";
        if (rowVer !== versionMode) return false;
      }

      if (!q) return true;
      return (
        String(row.device_id || "").toLowerCase().includes(q) ||
        String(row.device_model || "").toLowerCase().includes(q) ||
        String(row.device_label || "").toLowerCase().includes(q) ||
        String(row.activated_token || "").toLowerCase().includes(q) ||
        String(row.app_version || "").toLowerCase().includes(q)
      );
    });

    const dirMul = currentSort.dir === "asc" ? 1 : -1;
    filtered.sort((a, b) => {
      switch (currentSort.key) {
        case "model": {
          const sa = `${a.device_model || ""} ${a.device_label || ""}`.trim().toLowerCase();
          const sb = `${b.device_model || ""} ${b.device_label || ""}`.trim().toLowerCase();
          return sa.localeCompare(sb, "id-ID") * dirMul;
        }
        case "last_verified_at": {
          const ta = a.last_verified_at ? Date.parse(a.last_verified_at) || 0 : 0;
          const tb = b.last_verified_at ? Date.parse(b.last_verified_at) || 0 : 0;
          return (ta - tb) * dirMul;
        }
        case "status": {
          const ra = a.is_revoked ? 1 : 0;
          const rb = b.is_revoked ? 1 : 0;
          return (ra - rb) * dirMul;
        }
        case "activated_at":
        default: {
          const ta = a.activated_at ? Date.parse(a.activated_at) || 0 : 0;
          const tb = b.activated_at ? Date.parse(b.activated_at) || 0 : 0;
          return (ta - tb) * dirMul;
        }
      }
    });

    return filtered;
  }

  function updateSortHeaderIndicators() {
    for (const th of sortableHeaders) {
      const key = th.getAttribute("data-sort");
      const indicator = th.querySelector(".sort-indicator");
      th.classList.remove("is-sorted-asc", "is-sorted-desc");
      if (key === currentSort.key) {
        th.classList.add(currentSort.dir === "asc" ? "is-sorted-asc" : "is-sorted-desc");
        th.setAttribute("aria-sort", currentSort.dir === "asc" ? "ascending" : "descending");
        if (indicator) indicator.textContent = currentSort.dir === "asc" ? "↑" : "↓";
      } else {
        th.setAttribute("aria-sort", "none");
        if (indicator) indicator.textContent = "↕";
      }
    }
  }

  function formatRelativeTime(iso) {
    if (!iso) return { text: "", recent: false };
    const ts = Date.parse(iso);
    if (Number.isNaN(ts)) return { text: "", recent: false };
    const diffSec = Math.max(0, Math.floor((Date.now() - ts) / 1000));
    if (diffSec < 60) return { text: "Baru saja", recent: true };
    const diffMin = Math.floor(diffSec / 60);
    if (diffMin < 5) return { text: `${diffMin} mnt lalu`, recent: true };
    if (diffMin < 60) return { text: `${diffMin} mnt lalu`, recent: false };
    const diffHour = Math.floor(diffMin / 60);
    if (diffHour < 24) return { text: `${diffHour} jam lalu`, recent: false };
    const diffDay = Math.floor(diffHour / 24);
    return { text: `${diffDay} hari lalu`, recent: false };
  }

  function updateBulkBar(filteredRows, pageRows) {
    const selectedCount = selectedDeviceIds.size;
    if (bulkActionBar) {
      bulkActionBar.classList.toggle("hidden", selectedCount === 0);
    }
    if (bulkSelectedCount) {
      bulkSelectedCount.textContent = String(selectedCount);
    }

    if (chkSelectAllDevices) {
      if (pageRows.length === 0) {
        chkSelectAllDevices.checked = false;
        chkSelectAllDevices.indeterminate = false;
        chkSelectAllDevices.disabled = true;
      } else {
        chkSelectAllDevices.disabled = false;
        const pageSelectedCount = pageRows.filter((r) => selectedDeviceIds.has(r.device_id)).length;
        chkSelectAllDevices.checked = pageSelectedCount === pageRows.length;
        chkSelectAllDevices.indeterminate = pageSelectedCount > 0 && pageSelectedCount < pageRows.length;
      }
    }

    if (btnSelectAllFiltered) {
      const filteredSelectedCount = filteredRows.filter((r) => selectedDeviceIds.has(r.device_id)).length;
      const showSelectAll = selectedCount > 0 && filteredRows.length > pageRows.length && filteredSelectedCount < filteredRows.length;
      btnSelectAllFiltered.classList.toggle("hidden", !showSelectAll);
      if (showSelectAll) {
        btnSelectAllFiltered.textContent = `Pilih semua ${filteredRows.length} hasil filter`;
      }
    }

    const bulkBtns = [btnBulkBlock, btnBulkRestore, btnBulkExportCsv, btnBulkDelete, btnBulkClear];
    for (const btn of bulkBtns) {
      if (btn) btn.disabled = isBulkBusy;
    }
  }

  function hasActiveDeviceFilters() {
    const statusMode = deviceStatusFilter ? deviceStatusFilter.value : "all";
    const versionMode = deviceVersionFilter ? deviceVersionFilter.value : "all";
    const q = (deviceSearch.value || "").trim();
    return statusMode !== "all" || versionMode !== "all" || q.length > 0;
  }

  function renderDevicesTable() {
    const totalActive = allDevices.filter((r) => !r.is_revoked).length;
    const totalRevoked = allDevices.filter((r) => Boolean(r.is_revoked)).length;
    const totalOutdated = allDevices.filter((r) => isDeviceOutdated(r)).length;

    if (countActiveDevices) countActiveDevices.textContent = String(totalActive);
    if (countRevokedDevices) countRevokedDevices.textContent = String(totalRevoked);
    animateNumericKpi(kpiActiveDevices, totalActive);
    animateNumericKpi(kpiRevokedDevices, totalRevoked);
    if (countOutdatedBadge && countOutdatedDevices) {
      countOutdatedDevices.textContent = String(totalOutdated);
      countOutdatedBadge.classList.toggle("hidden", totalOutdated === 0);
    }

    if (btnResetDeviceFilters) {
      btnResetDeviceFilters.classList.toggle("hidden", !hasActiveDeviceFilters());
    }

    updateSortHeaderIndicators();

    const filtered = getFilteredAndSortedDevices();
    deviceCount.textContent = String(filtered.length);

    const totalPages = Math.max(1, Math.ceil(filtered.length / pageSize));
    if (currentPage > totalPages) currentPage = totalPages;
    if (currentPage < 1) currentPage = 1;

    const startIdx = (currentPage - 1) * pageSize;
    const pageRows = filtered.slice(startIdx, startIdx + pageSize);

    if (paginationInfo) {
      if (filtered.length === 0) {
        paginationInfo.textContent = allDevices.length === 0
          ? "Belum ada perangkat teraktivasi"
          : `Menampilkan 0 dari ${allDevices.length} perangkat`;
      } else {
        const endIdx = Math.min(filtered.length, startIdx + pageRows.length);
        const suffix = filtered.length !== allDevices.length ? ` (total ${allDevices.length})` : "";
        paginationInfo.textContent = `Menampilkan ${startIdx + 1}–${endIdx} dari ${filtered.length} perangkat${suffix}`;
      }
    }
    if (pageIndicator) pageIndicator.textContent = `${currentPage} / ${totalPages}`;
    if (btnPrevPage) btnPrevPage.disabled = currentPage <= 1;
    if (btnNextPage) btnNextPage.disabled = currentPage >= totalPages;

    updateBulkBar(filtered, pageRows);

    if (pageRows.length === 0) {
      devicesTableBody.innerHTML = '<tr><td colspan="8" class="empty-cell">Tidak ada perangkat yang cocok dengan filter.</td></tr>';
      return;
    }

    devicesTableBody.innerHTML = "";
    const fragment = document.createDocumentFragment();

    for (const row of pageRows) {
      const tr = document.createElement("tr");
      const isChecked = selectedDeviceIds.has(row.device_id);
      if (isChecked) tr.classList.add("is-selected");

      // Checkbox
      const tdCheck = document.createElement("td");
      tdCheck.className = "col-check";
      const chk = document.createElement("input");
      chk.type = "checkbox";
      chk.className = "table-checkbox";
      chk.checked = isChecked;
      chk.setAttribute("aria-label", `Pilih perangkat ${row.device_id}`);
      chk.addEventListener("change", () => {
        if (chk.checked) {
          selectedDeviceIds.add(row.device_id);
          tr.classList.add("is-selected");
        } else {
          selectedDeviceIds.delete(row.device_id);
          tr.classList.remove("is-selected");
        }
        updateBulkBar(filtered, pageRows);
      });
      tdCheck.appendChild(chk);

      // Copyable Device ID
      const tdId = document.createElement("td");
      tdId.className = "device-id-cell";
      const idBtn = document.createElement("button");
      idBtn.type = "button";
      idBtn.className = "device-id-btn";
      idBtn.title = "Klik untuk menyalin Device ID";
      const idSpan = document.createElement("span");
      idSpan.textContent = row.device_id;
      const copySvg = document.createElement("span");
      copySvg.className = "copy-mini";
      copySvg.setAttribute("aria-hidden", "true");
      copySvg.innerHTML =
        '<svg viewBox="0 0 24 24" style="width:12px;height:12px;stroke:currentColor;fill:none;stroke-width:2;stroke-linecap:round;stroke-linejoin:round;"><rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>';
      idBtn.append(idSpan, copySvg);
      idBtn.addEventListener("click", async () => {
        try {
          await copyTextToClipboard(row.device_id);
          idBtn.classList.add("is-copied");
          const orig = idSpan.textContent;
          idSpan.textContent = "Tersalin!";
          setTimeout(() => {
            idBtn.classList.remove("is-copied");
            idSpan.textContent = orig;
          }, 1200);
        } catch (_) {
          // ignore
        }
      });
      tdId.appendChild(idBtn);

      // Model, Version chip & Label
      const tdModel = document.createElement("td");
      const modelTitle = document.createElement("div");
      modelTitle.style.fontWeight = "600";
      modelTitle.style.color = "var(--text-main)";
      const modelNameNode = document.createTextNode(row.device_model || "-");
      const verChip = document.createElement("span");
      const rowVer = String(row.app_version || "1.0").trim() || "1.0";
      const outdated = isDeviceOutdated(row);
      verChip.className = `ver-chip${outdated ? " is-outdated" : ""}`;
      verChip.textContent = `v${rowVer}`;
      if (outdated) {
        verChip.title = `Versi lama — terbaru v${latestRemoteVersionName}`;
      }
      modelTitle.append(modelNameNode, verChip);
      tdModel.appendChild(modelTitle);
      if (row.device_label) {
        const labelSub = document.createElement("span");
        labelSub.className = "device-label-tag";
        labelSub.textContent = row.device_label;
        tdModel.appendChild(labelSub);
      }

      // Token
      const tdTok = document.createElement("td");
      const tokChip = document.createElement("span");
      tokChip.className = "token-chip";
      tokChip.textContent = row.activated_token || "-";
      tdTok.appendChild(tokChip);

      // Activated at
      const tdDate = document.createElement("td");
      const actMain = document.createElement("div");
      actMain.className = "time-main";
      actMain.textContent = row.activated_at
        ? new Date(row.activated_at).toLocaleString("id-ID")
        : "-";
      tdDate.appendChild(actMain);

      // Last verified at + relative time
      const tdLastSeen = document.createElement("td");
      const seenMain = document.createElement("div");
      seenMain.className = "time-main";
      seenMain.textContent = row.last_verified_at
        ? new Date(row.last_verified_at).toLocaleString("id-ID")
        : "-";
      tdLastSeen.appendChild(seenMain);
      const rel = formatRelativeTime(row.last_verified_at);
      if (rel.text) {
        const seenSub = document.createElement("div");
        seenSub.className = `time-sub${rel.recent ? " is-recent" : ""}`;
        seenSub.textContent = rel.text;
        tdLastSeen.appendChild(seenSub);
      }

      // Status
      const tdStatus = document.createElement("td");
      const badge = document.createElement("span");
      badge.className = `badge ${row.is_revoked ? "badge-revoked" : "badge-active"}`;
      badge.textContent = row.is_revoked ? "DIBLOKIR" : "TERVERIFIKASI";
      tdStatus.appendChild(badge);

      // Row actions
      const tdAct = document.createElement("td");
      const btnWrap = document.createElement("div");
      btnWrap.className = "btn-row";
      btnWrap.style.gap = "6px";
      btnWrap.style.flexWrap = "nowrap";

      const btnLabel = document.createElement("button");
      btnLabel.type = "button";
      btnLabel.className = "btn btn-sm btn-secondary";
      btnLabel.textContent = "Label";
      btnLabel.addEventListener("click", () => editDeviceLabel(row));

      const btnRevoke = document.createElement("button");
      btnRevoke.type = "button";
      btnRevoke.className = `btn btn-sm ${row.is_revoked ? "btn-primary" : "btn-soft-blue"}`;
      btnRevoke.textContent = row.is_revoked ? "Pulihkan" : "Blokir";
      btnRevoke.addEventListener("click", () => toggleDeviceRevoked(row, !row.is_revoked));

      const btnDelete = document.createElement("button");
      btnDelete.type = "button";
      btnDelete.className = "btn btn-sm btn-soft-danger";
      btnDelete.textContent = "Hapus";
      btnDelete.addEventListener("click", () => deleteDevice(row));

      btnWrap.append(btnLabel, btnRevoke, btnDelete);
      tdAct.appendChild(btnWrap);

      tr.append(tdCheck, tdId, tdModel, tdTok, tdDate, tdLastSeen, tdStatus, tdAct);
      fragment.appendChild(tr);
    }

    devicesTableBody.appendChild(fragment);
  }

  function formatDevicePreviewSummary(rows) {
    const maxPreview = 6;
    const lines = rows.slice(0, maxPreview).map((r) => {
      const label = r.device_label ? ` — ${r.device_label}` : "";
      const model = r.device_model ? ` (${r.device_model})` : "";
      return `• ${r.device_id}${model}${label}`;
    });
    if (rows.length > maxPreview) {
      lines.push(`... dan ${rows.length - maxPreview} perangkat lainnya.`);
    }
    return lines.join("\n");
  }

  function quotePostgrestInValue(value) {
    const escaped = String(value).replace(/\\/g, "\\\\").replace(/"/g, '\\"');
    return `"${escaped}"`;
  }

  function chunkArray(arr, size) {
    const chunks = [];
    for (let i = 0; i < arr.length; i += size) {
      chunks.push(arr.slice(i, i + size));
    }
    return chunks;
  }

  /* ==========================================================================
     Single-Device Mutations (Modern Modal)
     ========================================================================== */
  async function editDeviceLabel(row) {
    const deviceId = row.device_id;
    const nextLabel = await openPromptModal({
      title: "Ubah Label Perangkat",
      message: "Beri nama siswa, kelas, atau ruang agar perangkat mudah dikenali.",
      detailText: `${deviceId}${row.device_model ? ` • ${row.device_model}` : ""}`,
      inputLabel: "Label / Nama Pemilik",
      defaultValue: row.device_label || "",
      placeholder: "Misal: XII MIPA 1 - Budi Santoso",
      inputHint: "Kosongkan lalu simpan jika ingin menghapus label.",
      confirmText: "Simpan Label",
      confirmClass: "btn-primary",
      tone: "green",
      icon: "tag"
    });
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
      showAlert(`Label perangkat ${deviceId} berhasil disimpan.`, "success");
      await loadDevices();
    } catch (_) {
      // handled
    }
  }

  async function toggleDeviceRevoked(row, revoked) {
    const deviceId = row.device_id;
    const actionLabel = revoked ? "memblokir" : "memulihkan";
    if (revoked) {
      const confirmed = await openConfirmModal({
        title: "Blokir Perangkat?",
        message: "Aplikasi CBT di perangkat ini akan langsung terkunci secara real-time saat pengecekan status.",
        detailText: formatDevicePreviewSummary([row]),
        confirmText: "Ya, Blokir",
        confirmClass: "btn-danger",
        tone: "amber",
        icon: "block"
      });
      if (!confirmed) return;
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

  async function deleteDevice(row) {
    const deviceId = row.device_id;
    const confirmed = await openConfirmModal({
      title: "Hapus Aktivasi Perangkat?",
      message: "Perangkat ini akan dihapus dari daftar terverifikasi dan harus memasukkan kode aktivasi awal lagi saat membuka aplikasi.",
      detailText: formatDevicePreviewSummary([row]),
      confirmText: "Ya, Hapus",
      confirmClass: "btn-danger",
      tone: "red",
      icon: "trash"
    });
    if (!confirmed) return;

    try {
      const res = await apiFetch(
        `/rest/v1/app_device_activations?device_id=eq.${encodeURIComponent(deviceId)}`,
        { method: "DELETE" }
      );
      if (!res.ok) {
        showAlert("Gagal menghapus perangkat.", "error");
        return;
      }
      selectedDeviceIds.delete(deviceId);
      showAlert(`Perangkat ${deviceId} dihapus — aplikasi pada perangkat tersebut akan diminta verifikasi ulang.`, "success");
      await loadDevices();
    } catch (_) {
      // handled
    }
  }

  /* ==========================================================================
     Bulk Mutations (Blokir / Pulihkan / Hapus Massal)
     ========================================================================== */
  function getSelectedDeviceRows() {
    return allDevices.filter((r) => selectedDeviceIds.has(r.device_id));
  }

  async function runBulkRevoke(revoked) {
    if (isBulkBusy) return;
    const rows = getSelectedDeviceRows();
    if (rows.length === 0) return;

    const confirmed = await openConfirmModal({
      title: revoked ? `Blokir ${rows.length} Perangkat?` : `Pulihkan ${rows.length} Perangkat?`,
      message: revoked
        ? "Semua perangkat terpilih akan diblokir dan aplikasi CBT di perangkat tersebut akan langsung terkunci."
        : "Semua perangkat terpilih akan dipulihkan kembali ke status TERVERIFIKASI.",
      detailText: formatDevicePreviewSummary(rows),
      confirmText: revoked ? `Blokir (${rows.length})` : `Pulihkan (${rows.length})`,
      confirmClass: revoked ? "btn-danger" : "btn-primary",
      tone: revoked ? "amber" : "green",
      icon: revoked ? "block" : "check"
    });
    if (!confirmed) return;

    isBulkBusy = true;
    renderDevicesTable();
    let updatedCount = 0;
    let failedBatches = 0;

    try {
      const batches = chunkArray(rows.map((r) => r.device_id), BULK_MUTATION_BATCH_SIZE);
      for (const batch of batches) {
        const filter = encodeURIComponent(`(${batch.map(quotePostgrestInValue).join(",")})`);
        const res = await apiFetch(
          `/rest/v1/app_device_activations?device_id=in.${filter}`,
          {
            method: "PATCH",
            body: JSON.stringify({ is_revoked: revoked })
          }
        );
        if (res.ok) {
          updatedCount += batch.length;
        } else {
          failedBatches += 1;
        }
      }

      if (failedBatches === 0) {
        selectedDeviceIds.clear();
        showAlert(
          revoked
            ? `${updatedCount} perangkat berhasil DIBLOKIR.`
            : `${updatedCount} perangkat berhasil DIPULIHKAN.`,
          "success"
        );
      } else {
        showAlert(
          `${updatedCount} perangkat diproses, tetapi ${failedBatches} batch gagal diperbarui. Coba muat ulang dan ulangi.`,
          "error"
        );
      }
      await loadDevices();
    } catch (_) {
      // handled
    } finally {
      isBulkBusy = false;
      renderDevicesTable();
    }
  }

  async function runBulkDelete() {
    if (isBulkBusy) return;
    const rows = getSelectedDeviceRows();
    if (rows.length === 0) return;

    const confirmed = await openConfirmModal({
      title: `Hapus ${rows.length} Perangkat?`,
      message: "Tindakan ini tidak dapat dibatalkan. Semua perangkat terpilih harus memasukkan kode verifikasi awal lagi.",
      detailText: formatDevicePreviewSummary(rows),
      confirmText: `Hapus (${rows.length})`,
      confirmClass: "btn-danger",
      tone: "red",
      icon: "trash"
    });
    if (!confirmed) return;

    isBulkBusy = true;
    renderDevicesTable();
    let deletedCount = 0;
    let failedBatches = 0;

    try {
      const batches = chunkArray(rows.map((r) => r.device_id), BULK_MUTATION_BATCH_SIZE);
      for (const batch of batches) {
        const filter = encodeURIComponent(`(${batch.map(quotePostgrestInValue).join(",")})`);
        const res = await apiFetch(
          `/rest/v1/app_device_activations?device_id=in.${filter}`,
          { method: "DELETE" }
        );
        if (res.ok) {
          deletedCount += batch.length;
          for (const id of batch) selectedDeviceIds.delete(id);
        } else {
          failedBatches += 1;
        }
      }

      if (failedBatches === 0) {
        showAlert(`${deletedCount} perangkat berhasil dihapus dari daftar aktivasi.`, "success");
      } else {
        showAlert(
          `${deletedCount} perangkat terhapus, tetapi ${failedBatches} batch gagal dihapus.`,
          "error"
        );
      }
      await loadDevices();
    } catch (_) {
      // handled
    } finally {
      isBulkBusy = false;
      renderDevicesTable();
    }
  }

  /* ==========================================================================
     Export CSV (UTF-8 BOM + Formula Injection Protection)
     ========================================================================== */
  function csvCell(rawValue) {
    let str = rawValue === null || rawValue === undefined ? "" : String(rawValue);
    str = str.replace(/\r\n|\r|\n/g, " ");
    // Cegah formula injection saat dibuka di Excel / LibreOffice / Google Sheets
    if (/^[=+\-@\t\r]/.test(str)) {
      str = `'${str}`;
    }
    return `"${str.replace(/"/g, '""')}"`;
  }

  function formatCsvDate(iso) {
    if (!iso) return "";
    const dt = new Date(iso);
    if (Number.isNaN(dt.getTime())) return String(iso);
    const pad = (n) => String(n).padStart(2, "0");
    return `${dt.getFullYear()}-${pad(dt.getMonth() + 1)}-${pad(dt.getDate())} ${pad(dt.getHours())}:${pad(dt.getMinutes())}:${pad(dt.getSeconds())}`;
  }

  function exportDevicesToCsv(rows, suffixLabel) {
    if (!rows || rows.length === 0) {
      showAlert("Tidak ada data perangkat untuk diekspor.", "error");
      return;
    }

    const headers = [
      "Device ID",
      "Model Perangkat",
      "Label / Pemilik",
      "Versi APK",
      "Token Aktivasi",
      "Status",
      "Waktu Aktivasi",
      "Terakhir Aktif"
    ];

    const lines = [headers.map(csvCell).join(",")];
    for (const row of rows) {
      lines.push([
        row.device_id || "",
        row.device_model || "",
        row.device_label || "",
        `v${String(row.app_version || "1.0").trim() || "1.0"}`,
        row.activated_token || "",
        row.is_revoked ? "DIBLOKIR" : "TERVERIFIKASI",
        formatCsvDate(row.activated_at),
        formatCsvDate(row.last_verified_at)
      ].map(csvCell).join(","));
    }

    const now = new Date();
    const pad = (n) => String(n).padStart(2, "0");
    const stamp = `${now.getFullYear()}${pad(now.getMonth() + 1)}${pad(now.getDate())}-${pad(now.getHours())}${pad(now.getMinutes())}`;
    const filename = `exambrow-perangkat${suffixLabel ? `-${suffixLabel}` : ""}-${stamp}.csv`;

    const blob = new Blob(["\uFEFF" + lines.join("\r\n")], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = filename;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(url), 1000);

    showAlert(`Berhasil mengekspor ${rows.length} perangkat ke ${filename}.`, "success");
  }

  /* ==========================================================================
     Random Token Generator
     ========================================================================== */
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

  /* ==========================================================================
     Event Listeners
     ========================================================================== */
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
        await copyTextToClipboard(currentTokenState.token);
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
    setButtonBusy(btnLoginSubmit, true, "Memverifikasi...");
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
    } finally {
      setButtonBusy(btnLoginSubmit, false);
    }
  });

  btnLogout.addEventListener("click", () => {
    const token = currentSession && currentSession.access_token;
    if (token && cfg.SUPABASE_URL && cfg.SUPABASE_PUBLISHABLE_KEY) {
      fetch(`${cfg.SUPABASE_URL}/auth/v1/logout`, {
        method: "POST",
        headers: {
          "apikey": cfg.SUPABASE_PUBLISHABLE_KEY,
          "Authorization": `Bearer ${token}`
        }
      }).catch(() => {});
    }
    selectedDeviceIds.clear();
    saveSession(null);
    hideAlert();
    updateAuthUi();
  });

  btnForceRotateNow.addEventListener("click", async () => {
    hideAlert();
    btnForceRotateNow.disabled = true;
    btnForceRotateNow.classList.add("is-spinning");
    try {
      const ok = await loadCurrentToken(true);
      if (ok && currentTokenState.token) {
        showAlert(`Token random baru "${currentTokenState.token}" berhasil dibuat.`, "success");
      }
    } finally {
      btnForceRotateNow.disabled = false;
      btnForceRotateNow.classList.remove("is-spinning");
    }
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
    const rotateOnUse = Boolean(chkRotateOnUse ? chkRotateOnUse.checked : true);
    const intervalSec = readCustomIntervalSeconds();
    inputIntervalSeconds.value = String(intervalSec);
    highlightActivePreset(intervalSec);

    setButtonBusy(btnSaveToken, true, "Menyimpan...");
    try {
      const res = await apiFetch("/rest/v1/rpc/admin_set_active_token", {
        method: "POST",
        body: JSON.stringify({
          p_new_token: code,
          p_is_active: true,
          p_note: inputTokenNote.value.trim(),
          p_auto_rotate: autoRotate,
          p_rotation_interval_seconds: intervalSec,
          p_rotate_on_use: rotateOnUse
        })
      });
      if (!res.ok) {
        const errPayload = await res.json().catch(() => ({}));
        if (res.status === 404 || errPayload.code === "PGRST202") {
          showAlert("Fungsi Supabase belum diperbarui. Jalankan ulang supabase/schema.sql di SQL Editor Supabase terlebih dahulu.", "error");
        } else {
          showAlert("Gagal menyimpan token ke Supabase.", "error");
        }
        return;
      }
      const modeDesc = autoRotate
        ? (rotateOnUse
          ? `auto-rotasi tiap ${intervalSec} detik & langsung ganti setelah dipakai`
          : `auto-rotasi random tiap ${intervalSec} detik`)
        : (rotateOnUse
          ? "langsung ganti otomatis setelah dipakai (1x pakai)"
          : "token tetap");
      showAlert(`Token "${code}" aktif (${modeDesc}).`, "success");
      await loadCurrentToken(false, true);
    } catch (_) {
      // handled
    } finally {
      setButtonBusy(btnSaveToken, false);
    }
  });

  btnTogglePause.addEventListener("click", async () => {
    hideAlert();
    const targetActive = !currentTokenState.active;
    if (!targetActive) {
      const confirmed = await openConfirmModal({
        title: "Jeda Verifikasi Perangkat Baru?",
        message: "Monitor publik akan menampilkan status NONAKTIF dan perangkat baru tidak bisa diverifikasi sampai diaktifkan kembali. Perangkat yang sudah aktif tetap dapat masuk.",
        confirmText: "Ya, Jeda Verifikasi",
        confirmClass: "btn-danger",
        tone: "amber",
        icon: "block"
      });
      if (!confirmed) return;
    }

    const targetCode = (inputNewToken.value.trim() || currentTokenState.token || "VHW4F").toUpperCase();
    const intervalSec = readCustomIntervalSeconds();
    const rotateOnUse = Boolean(chkRotateOnUse ? chkRotateOnUse.checked : true);
    btnTogglePause.disabled = true;
    try {
      const res = await apiFetch("/rest/v1/rpc/admin_set_active_token", {
        method: "POST",
        body: JSON.stringify({
          p_new_token: targetCode,
          p_is_active: targetActive,
          p_note: inputTokenNote.value.trim(),
          p_auto_rotate: Boolean(chkAutoRotate.checked),
          p_rotation_interval_seconds: intervalSec,
          p_rotate_on_use: rotateOnUse
        })
      });
      if (!res.ok) {
        const errPayload = await res.json().catch(() => ({}));
        if (res.status === 404 || errPayload.code === "PGRST202") {
          showAlert("Fungsi Supabase belum diperbarui. Jalankan ulang supabase/schema.sql di SQL Editor Supabase terlebih dahulu.", "error");
        } else {
          showAlert("Gagal mengubah status aktif token.", "error");
        }
        return;
      }
      showAlert(
        targetActive ? `Token "${targetCode}" kembali AKTIF.` : "Verifikasi perangkat baru telah DIJEDA.",
        "success"
      );
      await loadCurrentToken(false, true);
    } catch (_) {
      // handled
    } finally {
      btnTogglePause.disabled = false;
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

      setButtonBusy(btnSaveRemoteConfig, true, "Menyimpan...");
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
      } finally {
        setButtonBusy(btnSaveRemoteConfig, false);
      }
    });
  }

  if (btnReloadRemoteConfig) {
    btnReloadRemoteConfig.addEventListener("click", async () => {
      hideAlert();
      btnReloadRemoteConfig.disabled = true;
      btnReloadRemoteConfig.classList.add("is-spinning");
      try {
        await loadRemoteConfig();
        showAlert("Remote Config dimuat ulang dari Supabase.", "success");
      } finally {
        btnReloadRemoteConfig.disabled = false;
        btnReloadRemoteConfig.classList.remove("is-spinning");
      }
    });
  }

  // Filter, Search, Sort & Pagination listeners
  if (deviceStatusFilter) {
    deviceStatusFilter.addEventListener("change", () => {
      currentPage = 1;
      renderDevicesTable();
    });
  }
  if (deviceVersionFilter) {
    deviceVersionFilter.addEventListener("change", () => {
      currentPage = 1;
      renderDevicesTable();
    });
  }
  deviceSearch.addEventListener("input", () => {
    currentPage = 1;
    renderDevicesTable();
  });
  if (btnResetDeviceFilters) {
    btnResetDeviceFilters.addEventListener("click", () => {
      if (deviceStatusFilter) deviceStatusFilter.value = "all";
      if (deviceVersionFilter) deviceVersionFilter.value = "all";
      deviceSearch.value = "";
      currentPage = 1;
      renderDevicesTable();
    });
  }
  if (btnExportCsv) {
    btnExportCsv.addEventListener("click", () => {
      const rows = getFilteredAndSortedDevices();
      const suffix = hasActiveDeviceFilters() ? "filter" : "semua";
      exportDevicesToCsv(rows, suffix);
    });
  }
  btnRefreshDevices.addEventListener("click", () => loadDevices(true));

  for (const th of sortableHeaders) {
    const sortBtn = th.querySelector(".sort-btn");
    if (!sortBtn) continue;
    sortBtn.addEventListener("click", () => {
      const key = th.getAttribute("data-sort");
      if (!key) return;
      if (currentSort.key === key) {
        currentSort.dir = currentSort.dir === "asc" ? "desc" : "asc";
      } else {
        currentSort.key = key;
        currentSort.dir = key === "model" ? "asc" : "desc";
      }
      currentPage = 1;
      renderDevicesTable();
    });
  }

  if (chkSelectAllDevices) {
    chkSelectAllDevices.addEventListener("change", () => {
      const filtered = getFilteredAndSortedDevices();
      const startIdx = (currentPage - 1) * pageSize;
      const pageRows = filtered.slice(startIdx, startIdx + pageSize);
      for (const row of pageRows) {
        if (chkSelectAllDevices.checked) {
          selectedDeviceIds.add(row.device_id);
        } else {
          selectedDeviceIds.delete(row.device_id);
        }
      }
      renderDevicesTable();
    });
  }

  if (btnSelectAllFiltered) {
    btnSelectAllFiltered.addEventListener("click", () => {
      const filtered = getFilteredAndSortedDevices();
      for (const row of filtered) {
        selectedDeviceIds.add(row.device_id);
      }
      renderDevicesTable();
    });
  }

  if (btnBulkBlock) btnBulkBlock.addEventListener("click", () => runBulkRevoke(true));
  if (btnBulkRestore) btnBulkRestore.addEventListener("click", () => runBulkRevoke(false));
  if (btnBulkDelete) btnBulkDelete.addEventListener("click", runBulkDelete);
  if (btnBulkExportCsv) {
    btnBulkExportCsv.addEventListener("click", () => {
      exportDevicesToCsv(getSelectedDeviceRows(), "terpilih");
    });
  }
  if (btnBulkClear) {
    btnBulkClear.addEventListener("click", () => {
      selectedDeviceIds.clear();
      renderDevicesTable();
    });
  }

  if (devicePageSize) {
    devicePageSize.addEventListener("change", () => {
      const next = parseInt(devicePageSize.value, 10);
      pageSize = [25, 50, 100, 250].includes(next) ? next : 25;
      currentPage = 1;
      renderDevicesTable();
    });
  }
  if (btnPrevPage) {
    btnPrevPage.addEventListener("click", () => {
      if (currentPage > 1) {
        currentPage -= 1;
        renderDevicesTable();
      }
    });
  }
  if (btnNextPage) {
    btnNextPage.addEventListener("click", () => {
      const totalPages = Math.max(1, Math.ceil(getFilteredAndSortedDevices().length / pageSize));
      if (currentPage < totalPages) {
        currentPage += 1;
        renderDevicesTable();
      }
    });
  }

  // Perpanjang sesi otomatis jika admin kembali ke tab setelah laptop sleep / idle lama
  document.addEventListener("visibilitychange", async () => {
    if (document.visibilityState !== "visible") return;
    if (!currentSession || !currentSession.access_token) return;
    if (currentSession.refresh_token && isSessionExpiringSoon(120)) {
      const res = await refreshSupabaseSession();
      if (!res.ok && res.fatal && isSessionExpiredNow()) {
        handleSessionExpired();
        return;
      }
    }
    loadCurrentToken(false);
    loadDevices(false);
  });

  setInterval(() => {
    if (currentSession && currentSession.access_token && document.visibilityState === "visible") {
      loadDevices(false);
    }
  }, 10000);

  initAdminThemeToggle();
  restoreActiveTab();
  highlightActivePreset(inputIntervalSeconds ? inputIntervalSeconds.value : "10");
  updateAuthUi();
})();
