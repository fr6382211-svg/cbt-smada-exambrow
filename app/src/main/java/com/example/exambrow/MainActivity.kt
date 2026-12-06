package com.example.exambrow

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: View
    private lateinit var layoutInput: LinearLayout
    private lateinit var scrollInput: ScrollView
    private lateinit var layoutWebView: LinearLayout
    private lateinit var layoutBlokir: LinearLayout
    private lateinit var scrollBlokir: ScrollView
    private lateinit var headerContainer: LinearLayout

    private lateinit var cardVerifiedPopup: MaterialCardView
    private lateinit var cardActivation: MaterialCardView
    private lateinit var tvActivationDeviceId: TextView
    private lateinit var etActivationCode: EditText
    private lateinit var tvActivationError: TextView
    private lateinit var btnVerifyActivation: MaterialButton
    private lateinit var progressActivation: ProgressBar
    private lateinit var cardDeviceBlocked: MaterialCardView
    private lateinit var tvBlockedDeviceMessage: TextView
    private lateinit var tvBlockedDeviceId: TextView
    private lateinit var btnRecheckDeviceStatus: MaterialButton
    private lateinit var progressRecheckStatus: ProgressBar

    private lateinit var btnMasukUjian: MaterialButton
    private lateinit var btnRefresh: ImageButton
    private lateinit var btnKeluarUjian: MaterialButton
    private lateinit var btnBukaBlokir: MaterialButton

    private lateinit var tvClock: TextView
    private lateinit var tvBattery: TextView
    private lateinit var tvNetworkStatus: TextView
    private lateinit var tvNetworkSpeed: TextView
    private lateinit var tvUserAgent: TextView
    private lateinit var tvJudulBlokir: TextView
    private lateinit var tvPesanBlokir: TextView

    private lateinit var progressBar: ProgressBar
    private lateinit var webView: BackAwareWebView
    private lateinit var etPasswordBuka: BackAwareEditText

    private val examPinningController = ExamPinningController()
    private val headerControlHelper = HeaderControlHelper()
    private val lockTaskShortcutDetector = LockTaskShortcutDetector()
    private val volumeDownDoublePressDetector = VolumeDownDoublePressDetector()
    private val volumeDownTriplePressDetector = VolumeDownTriplePressDetector()

    private val deviceActivationStore: DeviceActivationStore by lazy {
        DeviceActivationStore(applicationContext)
    }
    private var currentDeviceId: String = ""

    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeDialogs = LinkedHashSet<Dialog>()
    private var openWebDialogCount = 0

    private val requestQueue: RequestQueue by lazy {
        Volley.newRequestQueue(applicationContext)
    }

    private var isUjianAktif = false
    private var isProsesKeluarResmi = false
    private var isSedangBukaBlokir = false
    private var needReloadAfterUnlock = false
    private var modePasswordSekarang = MODE_BUKA_BLOKIR
    private var urlTerakhirDimuat = ""
    private var currentStatusBarInsetTop = 0

    private var hasShownVerifiedPopupOnLaunch = false
    private var lastTrafficSampleBytes = -1L
    private var lastTrafficSampleAtMs = -1L
    private var isCurrentNetworkConnected = false

    private var lastVolumeDownEventTime = Long.MIN_VALUE
    private var isTelemetryRegistered = false
    private var isNetworkCallbackRegistered = false
    private var isDisplayListenerRegistered = false
    private var isSpeedTickerActive = false

    private var displayManager: DisplayManager? = null
    private var connectivityManager: ConnectivityManager? = null

    private val clearUnlockGraceRunnable = Runnable {
        isSedangBukaBlokir = false
    }

    private val hideVerifiedPopupRunnable = Runnable {
        hideVerifiedPopupBanner()
    }

    private val networkSpeedRunnable = object : Runnable {
        override fun run() {
            updateNetworkSpeedDisplay()
            if (isSpeedTickerActive) {
                mainHandler.postDelayed(this, NETWORK_SPEED_INTERVAL_MS)
            }
        }
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateClockDisplay()
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateBatteryDisplay(intent)
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            runOnUiThread {
                refreshNetworkDisplay()
                if (deviceActivationStore.isActivatedForDevice(currentDeviceId) ||
                    deviceActivationStore.isRevokedForDevice(currentDeviceId)
                ) {
                    syncDeviceStatusWithServer(showUserFeedback = false)
                }
            }
        }

        override fun onLost(network: Network) {
            runOnUiThread { refreshNetworkDisplay() }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            runOnUiThread {
                applyNetworkState(DeviceTelemetryHelper.computeNetworkState(networkCapabilities))
            }
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            checkExternalDisplaySecurity()
        }

        override fun onDisplayRemoved(displayId: Int) {
            // No action required on display removal
        }

        override fun onDisplayChanged(displayId: Int) {
            checkExternalDisplaySecurity()
        }
    }

    @SuppressLint("SourceLockedOrientationActivity")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        WindowCompat.setDecorFitsSystemWindows(window, false)
        headerControlHelper.configureDisplayCutout(window)
        setContentView(R.layout.activity_main)

        currentDeviceId = resolveUniqueDeviceId()

        bindViews()
        setupInsetsAndHeader()
        setupWebView()
        setupControls()
        setupBackNavigation()
        setupEnvironmentSecurityListeners()
        refreshActivationUiState(showVerifiedPopup = !hasShownVerifiedPopupOnLaunch)

        periksaIzinOverlay(showToastWhenMissing = false)
    }

    private fun bindViews() {
        rootContainer = findViewById(R.id.rootContainer)
        layoutInput = findViewById(R.id.layoutInput)
        scrollInput = findViewById(R.id.scrollInput)
        layoutWebView = findViewById(R.id.layoutWebView)
        layoutBlokir = findViewById(R.id.layoutBlokir)
        scrollBlokir = findViewById(R.id.scrollBlokir)
        headerContainer = findViewById(R.id.headerContainer)

        cardVerifiedPopup = findViewById(R.id.cardVerifiedPopup)
        cardActivation = findViewById(R.id.cardActivation)
        tvActivationDeviceId = findViewById(R.id.tvActivationDeviceId)
        etActivationCode = findViewById(R.id.etActivationCode)
        tvActivationError = findViewById(R.id.tvActivationError)
        btnVerifyActivation = findViewById(R.id.btnVerifyActivation)
        progressActivation = findViewById(R.id.progressActivation)
        cardDeviceBlocked = findViewById(R.id.cardDeviceBlocked)
        tvBlockedDeviceMessage = findViewById(R.id.tvBlockedDeviceMessage)
        tvBlockedDeviceId = findViewById(R.id.tvBlockedDeviceId)
        btnRecheckDeviceStatus = findViewById(R.id.btnRecheckDeviceStatus)
        progressRecheckStatus = findViewById(R.id.progressRecheckStatus)

        btnMasukUjian = findViewById(R.id.btnMasukUjian)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnKeluarUjian = findViewById(R.id.btnKeluarUjian)
        btnBukaBlokir = findViewById(R.id.btnBukaBlokir)

        tvClock = findViewById(R.id.tvClock)
        tvBattery = findViewById(R.id.tvBattery)
        tvNetworkStatus = findViewById(R.id.tvNetworkStatus)
        tvNetworkSpeed = findViewById(R.id.tvNetworkSpeed)
        tvUserAgent = findViewById(R.id.tvUserAgent)
        tvJudulBlokir = findViewById(R.id.tvJudulBlokir)
        tvPesanBlokir = findViewById(R.id.tvPesanBlokir)

        progressBar = findViewById(R.id.progressBar)
        webView = findViewById(R.id.webView)
        etPasswordBuka = findViewById(R.id.etPasswordBuka)
    }

    private fun setupInsetsAndHeader() {
        headerControlHelper.applyCompactHeaderStyle(
            context = this,
            headerContainer = headerContainer,
            refreshButton = btnRefresh,
            exitButton = btnKeluarUjian
        )
        currentStatusBarInsetTop = resolveFallbackStatusBarHeight()

        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { _, windowInsets ->
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val statusBars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars())
            val imeInsets = windowInsets.getInsets(WindowInsetsCompat.Type.ime())

            if (statusBars.top > 0) {
                currentStatusBarInsetTop = statusBars.top
            }

            val bottomInsetWithIme = maxOf(systemBars.bottom, imeInsets.bottom)

            layoutInput.setPadding(
                0,
                systemBars.top,
                0,
                bottomInsetWithIme
            )

            val popupLp = cardVerifiedPopup.layoutParams as? ViewGroup.MarginLayoutParams
            if (popupLp != null) {
                val extraTop = (16f * resources.displayMetrics.density).toInt()
                popupLp.topMargin = maxOf(systemBars.top, currentStatusBarInsetTop) + extraTop
                cardVerifiedPopup.layoutParams = popupLp
            }

            headerControlHelper.applyHeaderLayout(
                headerContainer = headerContainer,
                layoutWebView = layoutWebView,
                isPinned = examPinningController.isPinned,
                statusBarTopInsetPx = currentStatusBarInsetTop
            )
            val webBottomPad = if (examPinningController.isPinned) {
                imeInsets.bottom
            } else {
                bottomInsetWithIme
            }
            layoutWebView.setPadding(
                layoutWebView.paddingLeft,
                layoutWebView.paddingTop,
                layoutWebView.paddingRight,
                webBottomPad
            )

            layoutBlokir.setPadding(
                0,
                if (examPinningController.isPinned) 0 else currentStatusBarInsetTop,
                0,
                bottomInsetWithIme
            )

            if (imeInsets.bottom > 0) {
                if (layoutInput.visibility == View.VISIBLE && cardActivation.visibility == View.VISIBLE) {
                    scrollInput.post {
                        scrollInput.smoothScrollTo(0, btnVerifyActivation.bottom)
                    }
                } else if (layoutBlokir.visibility == View.VISIBLE) {
                    scrollBlokir.post {
                        scrollBlokir.smoothScrollTo(0, btnBukaBlokir.bottom)
                    }
                }
            }

            windowInsets
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        val unreducedUserAgent = DeviceUserAgentHelper.buildUnreducedUserAgent(settings.userAgentString)
        settings.userAgentString = unreducedUserAgent
        tvUserAgent.text = DeviceUserAgentHelper.formatHeaderUserAgent(unreducedUserAgent)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.onKeyPreImeListener = { _, event ->
            handleShortcutKeyEvent(event)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                progressBar.visibility = View.GONE
                val title = view?.title
                if (!ExamSecurityHelper.shouldFallbackToDefaultPortal(url, title) && !url.isNullOrBlank()) {
                    urlTerakhirDimuat = url
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame != true) return

                progressBar.visibility = View.GONE
                val failingUrl = request.url?.toString()
                if (!failingUrl.isNullOrBlank() && !failingUrl.equals("about:blank", ignoreCase = true)) {
                    urlTerakhirDimuat = failingUrl
                }

                if (isUjianAktif && examPinningController.isPinned) {
                    needReloadAfterUnlock = true
                    webView.loadUrl("about:blank")
                    runOnUiThread {
                        tampilkanLayarBlokir(
                            titleResId = R.string.title_koneksi_terputus,
                            messageResId = R.string.msg_gagal_muat,
                            mode = MODE_BUKA_BLOKIR
                        )
                    }
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                if (result == null) return false
                showJsAlertDialog(message, result)
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                if (result == null) return false
                showJsConfirmDialog(message, result)
                return true
            }
        }
    }

    private fun setupControls() {
        btnVerifyActivation.setOnClickListener {
            verifyInitialActivationCode()
        }

        btnRecheckDeviceStatus.setOnClickListener {
            syncDeviceStatusWithServer(showUserFeedback = true)
        }

        cardVerifiedPopup.setOnClickListener {
            hideVerifiedPopupBanner()
        }

        etActivationCode.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                scrollInput.postDelayed({
                    if (cardActivation.visibility == View.VISIBLE) {
                        scrollInput.smoothScrollTo(0, btnVerifyActivation.bottom)
                    }
                }, 180L)
            }
        }

        etActivationCode.setOnEditorActionListener { _, actionId, event ->
            val isDoneAction = actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_SEND
            val isEnterKey = event != null &&
                event.keyCode == KeyEvent.KEYCODE_ENTER &&
                event.action == KeyEvent.ACTION_DOWN
            if (isDoneAction || isEnterKey) {
                verifyInitialActivationCode()
                true
            } else {
                false
            }
        }

        btnMasukUjian.setOnClickListener {
            if (!deviceActivationStore.isActivatedForDevice(currentDeviceId)) {
                refreshActivationUiState()
                val msgRes = if (deviceActivationStore.isRevokedForDevice(currentDeviceId)) {
                    R.string.msg_device_still_blocked
                } else {
                    R.string.msg_activation_empty
                }
                showToast(msgRes)
                return@setOnClickListener
            }
            if (!periksaIzinOverlay(showToastWhenMissing = true)) {
                return@setOnClickListener
            }
            hideVerifiedPopupBanner(immediate = true)
            mulaiUjian()
            syncDeviceStatusWithServer(showUserFeedback = false)
        }

        btnRefresh.setOnClickListener {
            refreshHalamanAktif()
        }

        btnKeluarUjian.setOnClickListener {
            tampilkanLayarBlokir(
                titleResId = R.string.title_konfirmasi_keluar,
                messageResId = R.string.msg_konfirmasi_keluar,
                mode = MODE_KELUAR_APLIKASI
            )
        }

        btnBukaBlokir.setOnClickListener {
            prosesSubmitPassword()
        }

        etPasswordBuka.onKeyPreImeListener = { _, event ->
            handleShortcutKeyEvent(event)
        }

        etPasswordBuka.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                scrollBlokir.postDelayed({
                    if (isBlokirTerbuka()) {
                        scrollBlokir.smoothScrollTo(0, btnBukaBlokir.bottom)
                    }
                }, 180L)
            }
        }

        etPasswordBuka.setOnEditorActionListener { _, actionId, event ->
            val isDoneAction = actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_SEND
            val isEnterKey = event != null &&
                event.keyCode == KeyEvent.KEYCODE_ENTER &&
                event.action == KeyEvent.ACTION_DOWN
            if (isDoneAction || isEnterKey) {
                prosesSubmitPassword()
                true
            } else {
                false
            }
        }
    }

    @SuppressLint("HardwareIds")
    private fun resolveUniqueDeviceId(): String {
        val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
            ?.trim()
            .orEmpty()
        return if (androidId.isNotEmpty() && !androidId.equals("9774d56d682e549c", ignoreCase = true)) {
            androidId
        } else {
            deviceActivationStore.getOrCreateFallbackInstallId()
        }
    }

    private fun refreshActivationUiState(showVerifiedPopup: Boolean = false) {
        val shortId = AppActivationClient.formatShortDeviceId(currentDeviceId)
        val isRevoked = deviceActivationStore.isRevokedForDevice(currentDeviceId)
        val isActivated = deviceActivationStore.isActivatedForDevice(currentDeviceId)

        when {
            isRevoked -> {
                hideVerifiedPopupBanner(immediate = true)
                cardDeviceBlocked.visibility = View.VISIBLE
                cardActivation.visibility = View.GONE
                btnMasukUjian.visibility = View.GONE
                btnMasukUjian.isEnabled = false

                val reason = deviceActivationStore.getRevokedReason()
                tvBlockedDeviceMessage.text = reason.ifEmpty {
                    getString(R.string.blocked_device_default_msg)
                }
                tvBlockedDeviceId.text = getString(R.string.activation_device_id_format, shortId)

                if (isUjianAktif) {
                    keluarKeLayarUtamaKarenaBlokirAdmin()
                }
            }
            isActivated -> {
                cardDeviceBlocked.visibility = View.GONE
                cardActivation.visibility = View.GONE
                btnMasukUjian.visibility = View.VISIBLE
                btnMasukUjian.isEnabled = true

                if (showVerifiedPopup && !isUjianAktif && layoutInput.visibility == View.VISIBLE) {
                    hasShownVerifiedPopupOnLaunch = true
                    showVerifiedPopupBanner()
                }
            }
            else -> {
                hideVerifiedPopupBanner(immediate = true)
                cardDeviceBlocked.visibility = View.GONE
                cardActivation.visibility = View.VISIBLE
                btnMasukUjian.visibility = View.GONE
                btnMasukUjian.isEnabled = false
                tvActivationDeviceId.text = getString(R.string.activation_device_id_format, shortId)

                if (isUjianAktif) {
                    keluarKeLayarUtamaKarenaBlokirAdmin()
                }
            }
        }
    }

    private fun showVerifiedPopupBanner() {
        mainHandler.removeCallbacks(hideVerifiedPopupRunnable)
        cardVerifiedPopup.animate().cancel()
        cardVerifiedPopup.alpha = 0f
        cardVerifiedPopup.translationY = -24f
        cardVerifiedPopup.visibility = View.VISIBLE
        cardVerifiedPopup.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(240L)
            .start()
        mainHandler.postDelayed(hideVerifiedPopupRunnable, VERIFIED_POPUP_DURATION_MS)
    }

    private fun hideVerifiedPopupBanner(immediate: Boolean = false) {
        mainHandler.removeCallbacks(hideVerifiedPopupRunnable)
        cardVerifiedPopup.animate().cancel()
        if (cardVerifiedPopup.visibility != View.VISIBLE) return
        if (immediate) {
            cardVerifiedPopup.visibility = View.GONE
            return
        }
        cardVerifiedPopup.animate()
            .alpha(0f)
            .translationY(-16f)
            .setDuration(220L)
            .withEndAction {
                cardVerifiedPopup.visibility = View.GONE
            }
            .start()
    }

    private fun keluarKeLayarUtamaKarenaBlokirAdmin() {
        mainHandler.removeCallbacks(clearUnlockGraceRunnable)
        isUjianAktif = false
        isSedangBukaBlokir = false
        examPinningController.releaseForOfficialExit(this, activeDialogs)
        layoutWebView.visibility = View.GONE
        layoutBlokir.visibility = View.GONE
        layoutInput.visibility = View.VISIBLE
        ViewCompat.requestApplyInsets(rootContainer)
    }

    private fun setRecheckLoading(loading: Boolean) {
        btnRecheckDeviceStatus.isEnabled = !loading
        progressRecheckStatus.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun syncDeviceStatusWithServer(showUserFeedback: Boolean) {
        val wasActivated = deviceActivationStore.isActivatedForDevice(currentDeviceId)
        val wasRevoked = deviceActivationStore.isRevokedForDevice(currentDeviceId)
        if (!wasActivated && !wasRevoked && !showUserFeedback) return

        if (showUserFeedback) {
            setRecheckLoading(true)
        }

        val supabaseUrl = getString(R.string.supabase_url)
        val publishableKey = getString(R.string.supabase_publishable_key)
        val rpcUrl = AppActivationClient.buildCheckStatusRpcUrl(supabaseUrl)
        val payloadJson = AppActivationClient.buildCheckStatusRequestJson(currentDeviceId)

        val request = object : StringRequest(
            Request.Method.POST,
            rpcUrl,
            { response ->
                if (showUserFeedback) setRecheckLoading(false)
                when (val result = AppActivationClient.parseDeviceStatusResponse(response)) {
                    is AppActivationClient.DeviceStatusResult.Active -> {
                        if (wasRevoked) {
                            deviceActivationStore.setRevokedForDevice(currentDeviceId, false)
                            refreshActivationUiState(showVerifiedPopup = true)
                            showToast(R.string.msg_device_restored)
                        } else if (!wasActivated && result.activatedAt.isNotEmpty()) {
                            deviceActivationStore.saveActivation(
                                deviceId = currentDeviceId,
                                tokenCode = "SYNCED",
                                activatedAt = result.activatedAt
                            )
                            refreshActivationUiState(showVerifiedPopup = true)
                        }
                    }
                    is AppActivationClient.DeviceStatusResult.Revoked -> {
                        deviceActivationStore.setRevokedForDevice(
                            deviceId = currentDeviceId,
                            revoked = true,
                            reason = result.message
                        )
                        refreshActivationUiState()
                        if (showUserFeedback || wasActivated) {
                            Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                    is AppActivationClient.DeviceStatusResult.NotFound -> {
                        deviceActivationStore.clearActivation()
                        refreshActivationUiState()
                        if (wasActivated || wasRevoked || showUserFeedback) {
                            showToast(R.string.msg_device_reset_by_admin)
                        }
                    }
                    is AppActivationClient.DeviceStatusResult.Error -> {
                        if (showUserFeedback) {
                            val msg = if (result.code == "PGRST202") {
                                getString(R.string.msg_activation_server_unconfigured)
                            } else {
                                result.message
                            }
                            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            },
            {
                if (showUserFeedback) {
                    setRecheckLoading(false)
                    showToast(R.string.msg_activation_network_error)
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> {
                return hashMapOf(
                    "apikey" to publishableKey,
                    "Accept" to "application/json"
                )
            }

            override fun getBodyContentType(): String = "application/json; charset=utf-8"

            override fun getBody(): ByteArray = payloadJson.toByteArray(Charsets.UTF_8)
        }

        request.setShouldCache(false)
        request.tag = ACTIVATION_REQUEST_TAG
        requestQueue.add(request)
    }

    private fun setActivationLoading(loading: Boolean) {
        btnVerifyActivation.isEnabled = !loading
        etActivationCode.isEnabled = !loading
        progressActivation.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun showActivationError(message: String) {
        tvActivationError.text = message
        tvActivationError.visibility = View.VISIBLE
    }

    private fun verifyInitialActivationCode() {
        val code = etActivationCode.text?.toString()?.trim()?.uppercase().orEmpty()
        if (code.isEmpty()) {
            showActivationError(getString(R.string.msg_activation_empty))
            return
        }

        tvActivationError.visibility = View.GONE
        setActivationLoading(true)

        val supabaseUrl = getString(R.string.supabase_url)
        val publishableKey = getString(R.string.supabase_publishable_key)
        val rpcUrl = AppActivationClient.buildVerifyRpcUrl(supabaseUrl)
        val appVersion = resolveAppVersionName()
        val deviceModel = "${Build.MANUFACTURER.orEmpty().trim()} ${Build.MODEL.orEmpty().trim()}".trim()
        val payloadJson = AppActivationClient.buildVerifyRequestJson(
            tokenCode = code,
            deviceId = currentDeviceId,
            deviceModel = deviceModel,
            appVersion = appVersion
        )

        val request = object : StringRequest(
            Request.Method.POST,
            rpcUrl,
            { response ->
                setActivationLoading(false)
                when (val result = AppActivationClient.parseVerifyResponse(response)) {
                    is AppActivationClient.ActivationResult.Success -> {
                        deviceActivationStore.saveActivation(
                            deviceId = currentDeviceId,
                            tokenCode = code,
                            activatedAt = result.activatedAt
                        )
                        etActivationCode.text?.clear()
                        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.hideSoftInputFromWindow(etActivationCode.windowToken, 0)
                        refreshActivationUiState(showVerifiedPopup = true)
                    }
                    is AppActivationClient.ActivationResult.Rejected -> {
                        showActivationError(result.message)
                    }
                    is AppActivationClient.ActivationResult.ServerError -> {
                        val msg = if (result.code == "PGRST202") {
                            getString(R.string.msg_activation_server_unconfigured)
                        } else {
                            result.message
                        }
                        showActivationError(msg)
                    }
                }
            },
            { error ->
                setActivationLoading(false)
                val rawBody = error.networkResponse?.data?.toString(Charsets.UTF_8)
                val parsed = AppActivationClient.parseVerifyResponse(rawBody)
                when {
                    parsed is AppActivationClient.ActivationResult.ServerError && parsed.code == "PGRST202" -> {
                        showActivationError(getString(R.string.msg_activation_server_unconfigured))
                    }
                    parsed is AppActivationClient.ActivationResult.Rejected -> {
                        showActivationError(parsed.message)
                    }
                    else -> {
                        showActivationError(getString(R.string.msg_activation_network_error))
                    }
                }
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> {
                return hashMapOf(
                    "apikey" to publishableKey,
                    "Accept" to "application/json"
                )
            }

            override fun getBodyContentType(): String = "application/json; charset=utf-8"

            override fun getBody(): ByteArray = payloadJson.toByteArray(Charsets.UTF_8)
        }

        request.setShouldCache(false)
        request.tag = ACTIVATION_REQUEST_TAG
        requestQueue.add(request)
    }

    private fun resolveAppVersionName(): String {
        return try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (isBlokirTerbuka()) {
                        if (examPinningController.isPinned) {
                            showToast(R.string.msg_kembali_dikunci)
                        } else {
                            tutupLayarBlokirKembaliKeUjian(repinIfNeeded = false)
                        }
                        return
                    }

                    if (layoutWebView.visibility == View.VISIBLE) {
                        if (webView.canGoBack()) {
                            webView.goBack()
                            return
                        }
                        if (examPinningController.isPinned) {
                            showToast(R.string.msg_kembali_dikunci)
                        } else {
                            finish()
                        }
                        return
                    }

                    if (examPinningController.isPinned) {
                        showToast(R.string.msg_kembali_dikunci)
                    } else {
                        finish()
                    }
                }
            }
        )
    }

    private fun setupEnvironmentSecurityListeners() {
        addOnMultiWindowModeChangedListener { info ->
            if (info.isInMultiWindowMode) {
                triggerSecurityBlockIfPinned(
                    titleResId = R.string.title_aksi_diblokir,
                    messageResId = R.string.msg_multi_window_terdeteksi
                )
            }
        }

        addOnPictureInPictureModeChangedListener { info ->
            if (info.isInPictureInPictureMode) {
                triggerSecurityBlockIfPinned(
                    titleResId = R.string.title_aksi_diblokir,
                    messageResId = R.string.msg_multi_window_terdeteksi
                )
            }
        }

        displayManager = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

    private fun periksaIzinOverlay(showToastWhenMissing: Boolean = true): Boolean {
        if (Settings.canDrawOverlays(this)) {
            return true
        }
        if (showToastWhenMissing) {
            Toast.makeText(this, R.string.msg_izin_overlay, Toast.LENGTH_LONG).show()
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            } catch (_: Exception) {
                // Device lacks overlay settings activity
            }
        }
        return false
    }

    private fun mulaiUjian() {
        layoutInput.visibility = View.GONE
        layoutBlokir.visibility = View.GONE
        layoutWebView.visibility = View.VISIBLE

        isUjianAktif = true
        isProsesKeluarResmi = false
        needReloadAfterUnlock = false

        mulaiJedaAmanTransisi(UNLOCK_GRACE_PERIOD_MS)
        examPinningController.enterPinnedMode(this, activeDialogs)
        headerControlHelper.restoreHeaderForPinnedMode(headerContainer, layoutWebView)
        ViewCompat.requestApplyInsets(rootContainer)

        loadExamPortalFresh()
        kembalikanFokusKeWebView()
        checkEnvironmentSecurityNow()
    }

    private fun mulaiJedaAmanTransisi(durationMs: Long) {
        mainHandler.removeCallbacks(clearUnlockGraceRunnable)
        isSedangBukaBlokir = true
        mainHandler.postDelayed(clearUnlockGraceRunnable, durationMs)
    }

    private fun loadExamPortalFresh(targetUrl: String = getString(R.string.url_cbt_default)) {
        val url = targetUrl.ifBlank { getString(R.string.url_cbt_default) }
        urlTerakhirDimuat = url
        webView.clearCache(true)
        progressBar.visibility = View.VISIBLE
        webView.loadUrl(url, ANTI_CACHE_HEADERS)
    }

    private fun refreshHalamanAktif() {
        btnRefresh.animate().cancel()
        btnRefresh.animate()
            .rotationBy(360f)
            .setDuration(450L)
            .start()

        webView.clearCache(true)
        val activeUrl = webView.url
        val activeTitle = webView.title

        if (ExamSecurityHelper.shouldFallbackToDefaultPortal(activeUrl, activeTitle)) {
            loadExamPortalFresh()
        } else {
            progressBar.visibility = View.VISIBLE
            webView.loadUrl(activeUrl!!, ANTI_CACHE_HEADERS)
        }
    }

    private fun showJsAlertDialog(message: String?, result: JsResult) {
        if (isFinishing || isDestroyed) {
            result.cancel()
            return
        }
        val handled = AtomicBoolean(false)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_web_title)
            .setMessage(message.orEmpty())
            .setCancelable(false)
            .setPositiveButton(R.string.dialog_ok) { _, _ ->
                if (handled.compareAndSet(false, true)) {
                    result.confirm()
                }
            }
            .setOnCancelListener {
                if (handled.compareAndSet(false, true)) {
                    result.cancel()
                }
            }
            .create()

        showManagedWebDialog(dialog) {
            if (handled.compareAndSet(false, true)) {
                result.cancel()
            }
        }
    }

    private fun showJsConfirmDialog(message: String?, result: JsResult) {
        if (isFinishing || isDestroyed) {
            result.cancel()
            return
        }
        val handled = AtomicBoolean(false)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_web_confirm_title)
            .setMessage(message.orEmpty())
            .setCancelable(false)
            .setPositiveButton(R.string.dialog_ok) { _, _ ->
                if (handled.compareAndSet(false, true)) {
                    result.confirm()
                }
            }
            .setNegativeButton(R.string.dialog_cancel) { _, _ ->
                if (handled.compareAndSet(false, true)) {
                    result.cancel()
                }
            }
            .setOnCancelListener {
                if (handled.compareAndSet(false, true)) {
                    result.cancel()
                }
            }
            .create()

        showManagedWebDialog(dialog) {
            if (handled.compareAndSet(false, true)) {
                result.cancel()
            }
        }
    }

    private fun showManagedWebDialog(dialog: Dialog, onFinalizeResult: () -> Unit) {
        openWebDialogCount++
        activeDialogs.add(dialog)
        dialog.setOnDismissListener {
            onFinalizeResult()
            activeDialogs.remove(dialog)
            openWebDialogCount = (openWebDialogCount - 1).coerceAtLeast(0)
            if (examPinningController.isPinned) {
                examPinningController.enableImmersiveMode(window)
            }
        }
        dialog.show()
        examPinningController.applySecureFlagToWindow(dialog.window, examPinningController.isPinned)
    }

    private fun isBlokirTerbuka(): Boolean = layoutBlokir.visibility == View.VISIBLE

    private fun shouldEnforceAntiCheat(): Boolean {
        return isUjianAktif &&
            examPinningController.isAntiCheatActive &&
            !isProsesKeluarResmi &&
            !isSedangBukaBlokir &&
            openWebDialogCount == 0
    }

    private fun triggerSecurityBlockIfPinned(titleResId: Int, messageResId: Int) {
        if (!shouldEnforceAntiCheat()) return
        runOnUiThread {
            if (!isBlokirTerbuka()) {
                tampilkanLayarBlokir(titleResId, messageResId, MODE_BUKA_BLOKIR)
            }
        }
    }

    private fun tampilkanLayarBlokir(titleResId: Int, messageResId: Int, mode: String) {
        modePasswordSekarang = mode
        tvJudulBlokir.setText(titleResId)
        tvPesanBlokir.setText(messageResId)
        etPasswordBuka.text?.clear()

        volumeDownTriplePressDetector.reset()
        volumeDownDoublePressDetector.reset()

        layoutWebView.visibility = View.GONE
        layoutBlokir.visibility = View.VISIBLE
        ViewCompat.requestApplyInsets(rootContainer)
        pemicuLayarDanKeyboard(etPasswordBuka)
    }

    private fun tutupLayarBlokirKembaliKeUjian(repinIfNeeded: Boolean) {
        sembunyikanKeyboard()
        etPasswordBuka.text?.clear()

        mainHandler.removeCallbacks(clearUnlockGraceRunnable)
        isSedangBukaBlokir = true

        volumeDownDoublePressDetector.reset()
        volumeDownTriplePressDetector.reset()

        layoutBlokir.visibility = View.GONE
        layoutWebView.visibility = View.VISIBLE

        if (repinIfNeeded && examPinningController.isPinned) {
            examPinningController.ensurePinnedIfRequired(this, activeDialogs)
            headerControlHelper.restoreHeaderForPinnedMode(headerContainer, layoutWebView)
        } else {
            headerControlHelper.applyHeaderLayout(
                headerContainer = headerContainer,
                layoutWebView = layoutWebView,
                isPinned = examPinningController.isPinned,
                statusBarTopInsetPx = currentStatusBarInsetTop
            )
        }

        kembalikanFokusKeWebView()

        if (needReloadAfterUnlock) {
            needReloadAfterUnlock = false
            val target = urlTerakhirDimuat.ifBlank { getString(R.string.url_cbt_default) }
            loadExamPortalFresh(target)
        }

        mainHandler.postDelayed(clearUnlockGraceRunnable, UNLOCK_GRACE_PERIOD_MS)
    }

    private fun prosesSubmitPassword() {
        val inputPass = etPasswordBuka.text?.toString()?.trim().orEmpty()
        if (inputPass.isEmpty()) {
            showToast(R.string.msg_password_kosong)
            return
        }
        verifikasiPasswordDatabase(inputPass)
    }

    private fun verifikasiPasswordDatabase(inputPassword: String) {
        val url = getString(R.string.url_cek_token_server)
        btnBukaBlokir.isEnabled = false

        val request = object : StringRequest(
            Request.Method.POST,
            url,
            { response ->
                btnBukaBlokir.isEnabled = true
                when (val result = SupervisorTokenParser.parseVerificationResponse(response)) {
                    is SupervisorTokenParser.VerificationResult.Valid -> {
                        tanganiVerifikasiBerhasil()
                    }
                    is SupervisorTokenParser.VerificationResult.Invalid -> {
                        val msg = result.message ?: getString(R.string.msg_password_salah)
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                    is SupervisorTokenParser.VerificationResult.ParseError -> {
                        showToast(R.string.msg_parse_error)
                    }
                }
            },
            {
                btnBukaBlokir.isEnabled = true
                showToast(R.string.msg_server_error)
            }
        ) {
            override fun getParams(): MutableMap<String, String> {
                return hashMapOf("password" to inputPassword)
            }
        }
        request.setShouldCache(false)
        request.tag = TOKEN_REQUEST_TAG
        requestQueue.add(request)
    }

    private fun tanganiVerifikasiBerhasil() {
        etPasswordBuka.text?.clear()
        sembunyikanKeyboard()

        if (modePasswordSekarang == MODE_KELUAR_APLIKASI) {
            requestQueue.cancelAll(TOKEN_REQUEST_TAG)
            mainHandler.removeCallbacks(clearUnlockGraceRunnable)
            isProsesKeluarResmi = true
            isUjianAktif = false
            examPinningController.releaseForOfficialExit(this, activeDialogs)
            finishAffinity()
            return
        }

        tutupLayarBlokirKembaliKeUjian(repinIfNeeded = true)
    }

    private fun ambilTokenDariDatabase() {
        val url = "${getString(R.string.url_cek_token_server)}?action=get_token"
        val request = StringRequest(
            Request.Method.GET,
            url,
            { response ->
                val token = SupervisorTokenParser.parseFetchedToken(response)
                if (!token.isNullOrBlank() && isBlokirTerbuka()) {
                    etPasswordBuka.setText(token)
                    etPasswordBuka.setSelection(token.length)
                    showToast(R.string.msg_token_diambil)
                } else {
                    showToast(R.string.msg_token_gagal)
                }
            },
            {
                showToast(R.string.msg_token_gagal)
            }
        )
        request.setShouldCache(false)
        request.tag = TOKEN_REQUEST_TAG
        requestQueue.add(request)
    }

    private fun paksaKembaliKeExambrow() {
        if (!shouldEnforceAntiCheat()) return
        try {
            val intent = Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            }
            startActivity(intent)
        } catch (_: Exception) {
            // Best-effort bring-to-front
        }
    }

    private fun pemicuLayarDanKeyboard(editText: BackAwareEditText) {
        webView.isFocusable = false
        webView.isFocusableInTouchMode = false

        editText.isFocusable = true
        editText.isFocusableInTouchMode = true
        editText.requestFocus()

        layoutBlokir.viewTreeObserver.addOnGlobalLayoutListener(
            object : ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
                    scrollBlokir.smoothScrollTo(0, btnBukaBlokir.bottom)
                    layoutBlokir.viewTreeObserver.removeOnGlobalLayoutListener(this)
                }
            }
        )

        editText.postDelayed({
            if (isBlokirTerbuka()) {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
                scrollBlokir.smoothScrollTo(0, btnBukaBlokir.bottom)
            }
        }, 300L)
    }

    private fun sembunyikanKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(etPasswordBuka.windowToken, 0)
    }

    private fun kembalikanFokusKeWebView() {
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        webView.requestFocus()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (handleShortcutKeyEvent(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleShortcutKeyEvent(event: KeyEvent): Boolean {
        if (lockTaskShortcutDetector.onKeyEvent(event)) {
            togglePinningMode()
            return true
        }

        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && event.action == KeyEvent.ACTION_DOWN) {
            if (event.eventTime == lastVolumeDownEventTime) {
                return false
            }
            lastVolumeDownEventTime = event.eventTime

            if (isBlokirTerbuka()) {
                volumeDownTriplePressDetector.reset()
                if (volumeDownDoublePressDetector.onVolumeDownPressed(event.repeatCount)) {
                    ambilTokenDariDatabase()
                    return true
                }
            } else if (isUjianAktif && !examPinningController.isPinned) {
                volumeDownDoublePressDetector.reset()
                if (volumeDownTriplePressDetector.onVolumeDownPressed(event.repeatCount)) {
                    headerControlHelper.toggleHeaderVisibility(
                        headerContainer = headerContainer,
                        layoutWebView = layoutWebView,
                        isPinned = false,
                        statusBarTopInsetPx = currentStatusBarInsetTop
                    )
                    return true
                }
            }
        }

        return false
    }

    private fun togglePinningMode() {
        val targetPinned = !examPinningController.isPinned
        if (targetPinned) {
            mulaiJedaAmanTransisi(UNLOCK_GRACE_PERIOD_MS)
        }
        val newMode = examPinningController.toggleMode(this, activeDialogs)
        volumeDownDoublePressDetector.reset()
        volumeDownTriplePressDetector.reset()

        if (newMode == ExamPinningController.Mode.PINNED) {
            headerControlHelper.restoreHeaderForPinnedMode(headerContainer, layoutWebView)
            ViewCompat.requestApplyInsets(rootContainer)
            showToast(R.string.mode_pinned_aktif)
            checkEnvironmentSecurityNow()
        } else {
            headerControlHelper.applyHeaderLayout(
                headerContainer = headerContainer,
                layoutWebView = layoutWebView,
                isPinned = false,
                statusBarTopInsetPx = currentStatusBarInsetTop
            )
            ViewCompat.requestApplyInsets(rootContainer)
            showToast(R.string.mode_unpinned_aktif)
        }
    }

    private fun checkEnvironmentSecurityNow() {
        if (!isUjianAktif || !examPinningController.isAntiCheatActive || isProsesKeluarResmi) return

        if (isInMultiWindowMode || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode)) {
            runOnUiThread {
                if (!isBlokirTerbuka()) {
                    tampilkanLayarBlokir(
                        titleResId = R.string.title_aksi_diblokir,
                        messageResId = R.string.msg_multi_window_terdeteksi,
                        mode = MODE_BUKA_BLOKIR
                    )
                }
            }
            return
        }

        checkExternalDisplaySecurity()
    }

    private fun checkExternalDisplaySecurity() {
        if (!isUjianAktif || !examPinningController.isAntiCheatActive || isProsesKeluarResmi) return
        val suspicious = ExamSecurityHelper.findSuspiciousExternalDisplay(displayManager)
        if (suspicious != null) {
            runOnUiThread {
                if (!isBlokirTerbuka()) {
                    tampilkanLayarBlokir(
                        titleResId = R.string.title_aksi_diblokir,
                        messageResId = R.string.msg_layar_eksternal_terdeteksi,
                        mode = MODE_BUKA_BLOKIR
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        registerTelemetryObservers()
        registerDisplayListener()
    }

    override fun onResume() {
        super.onResume()
        updateClockDisplay()
        refreshBatteryDisplay()
        refreshNetworkDisplay()

        refreshActivationUiState()
        syncDeviceStatusWithServer(showUserFeedback = false)

        if (examPinningController.isPinned) {
            examPinningController.ensurePinnedIfRequired(this, activeDialogs)
            headerControlHelper.restoreHeaderForPinnedMode(headerContainer, layoutWebView)
        }

        checkEnvironmentSecurityNow()
    }

    override fun onPause() {
        super.onPause()
        if (shouldEnforceAntiCheat()) {
            if (!isBlokirTerbuka()) {
                tampilkanLayarBlokir(
                    titleResId = R.string.title_aksi_diblokir,
                    messageResId = R.string.msg_aksi_diblokir,
                    mode = MODE_BUKA_BLOKIR
                )
            }
            paksaKembaliKeExambrow()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (shouldEnforceAntiCheat()) {
            if (!isBlokirTerbuka()) {
                tampilkanLayarBlokir(
                    titleResId = R.string.title_aksi_diblokir,
                    messageResId = R.string.msg_aksi_diblokir,
                    mode = MODE_BUKA_BLOKIR
                )
            }
            paksaKembaliKeExambrow()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (examPinningController.isPinned) {
                examPinningController.enableImmersiveMode(window)
            }
            return
        }

        if (shouldEnforceAntiCheat() && !isBlokirTerbuka()) {
            tampilkanLayarBlokir(
                titleResId = R.string.title_aksi_diblokir,
                messageResId = R.string.msg_deteksi_curang,
                mode = MODE_BUKA_BLOKIR
            )
        }
    }

    override fun onStop() {
        super.onStop()
        unregisterTelemetryObservers()
        unregisterDisplayListener()
    }

    override fun onDestroy() {
        requestQueue.cancelAll(TOKEN_REQUEST_TAG)
        requestQueue.cancelAll(ACTIVATION_REQUEST_TAG)
        mainHandler.removeCallbacksAndMessages(null)
        activeDialogs.toList().forEach { dialog ->
            try {
                if (dialog.isShowing) dialog.dismiss()
            } catch (_: Exception) {
                // Ignore window teardown errors
            }
        }
        activeDialogs.clear()
        unregisterTelemetryObservers()
        unregisterDisplayListener()
        super.onDestroy()
    }

    private fun registerTelemetryObservers() {
        if (!isTelemetryRegistered) {
            val timeFilter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(
                this,
                timeReceiver,
                timeFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            val batterySticky = ContextCompat.registerReceiver(
                this,
                batteryReceiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            updateBatteryDisplay(batterySticky)
            isTelemetryRegistered = true
        }

        if (!isNetworkCallbackRegistered) {
            try {
                connectivityManager?.registerDefaultNetworkCallback(networkCallback)
                isNetworkCallbackRegistered = true
            } catch (_: Exception) {
                isNetworkCallbackRegistered = false
            }
        }

        updateClockDisplay()
        refreshNetworkDisplay()

        if (!isSpeedTickerActive) {
            isSpeedTickerActive = true
            lastTrafficSampleBytes = readTotalTrafficBytes()
            lastTrafficSampleAtMs = SystemClock.elapsedRealtime()
            mainHandler.removeCallbacks(networkSpeedRunnable)
            mainHandler.postDelayed(networkSpeedRunnable, NETWORK_SPEED_INTERVAL_MS)
        }
    }

    private fun unregisterTelemetryObservers() {
        if (isSpeedTickerActive) {
            isSpeedTickerActive = false
            mainHandler.removeCallbacks(networkSpeedRunnable)
            lastTrafficSampleBytes = -1L
            lastTrafficSampleAtMs = -1L
        }

        if (isTelemetryRegistered) {
            try {
                unregisterReceiver(timeReceiver)
            } catch (_: IllegalArgumentException) {
            }
            try {
                unregisterReceiver(batteryReceiver)
            } catch (_: IllegalArgumentException) {
            }
            isTelemetryRegistered = false
        }

        if (isNetworkCallbackRegistered) {
            try {
                connectivityManager?.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {
            }
            isNetworkCallbackRegistered = false
        }
    }

    private fun registerDisplayListener() {
        if (!isDisplayListenerRegistered) {
            displayManager?.registerDisplayListener(displayListener, mainHandler)
            isDisplayListenerRegistered = true
        }
    }

    private fun unregisterDisplayListener() {
        if (isDisplayListenerRegistered) {
            displayManager?.unregisterDisplayListener(displayListener)
            isDisplayListenerRegistered = false
        }
    }

    private fun updateClockDisplay() {
        tvClock.text = DeviceTelemetryHelper.formatClock()
    }

    private fun refreshBatteryDisplay() {
        val stickyIntent = ContextCompat.registerReceiver(
            this,
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        updateBatteryDisplay(stickyIntent)
    }

    private fun updateBatteryDisplay(batteryIntent: Intent?) {
        val state = DeviceTelemetryHelper.computeBatteryState(batteryIntent)
        tvBattery.text = state.displayText
        val colorRes = when {
            state.isLow -> R.color.cbt_red
            state.isCharging -> R.color.cbt_teal
            else -> R.color.cbt_text_primary
        }
        tvBattery.setTextColor(ContextCompat.getColor(this, colorRes))
    }

    private fun refreshNetworkDisplay() {
        val cm = connectivityManager
        val capabilities = cm?.getNetworkCapabilities(cm.activeNetwork)
        applyNetworkState(DeviceTelemetryHelper.computeNetworkState(capabilities))
    }

    private fun applyNetworkState(state: DeviceTelemetryHelper.NetworkState) {
        isCurrentNetworkConnected = state.isConnected
        tvNetworkStatus.text = state.label
        val colorRes = if (state.isConnected) R.color.cbt_green else R.color.cbt_red
        tvNetworkStatus.setTextColor(ContextCompat.getColor(this, colorRes))

        if (!state.isConnected) {
            tvNetworkSpeed.visibility = View.GONE
        } else {
            if (tvNetworkSpeed.visibility != View.VISIBLE) {
                tvNetworkSpeed.text = "0 B/s"
                tvNetworkSpeed.visibility = View.VISIBLE
            }
        }
    }

    private fun readTotalTrafficBytes(): Long {
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        return if (rx >= 0L && tx >= 0L) rx + tx else -1L
    }

    private fun updateNetworkSpeedDisplay() {
        if (!isCurrentNetworkConnected) {
            tvNetworkSpeed.visibility = View.GONE
            return
        }

        val nowMs = SystemClock.elapsedRealtime()
        val currentBytes = readTotalTrafficBytes()
        val speedText = if (currentBytes >= 0L && lastTrafficSampleBytes >= 0L && lastTrafficSampleAtMs > 0L) {
            val bytesPerSec = DeviceTelemetryHelper.computeTrafficSpeedBytesPerSec(
                previousTotalBytes = lastTrafficSampleBytes,
                currentTotalBytes = currentBytes,
                elapsedMs = nowMs - lastTrafficSampleAtMs
            )
            DeviceTelemetryHelper.formatNetworkSpeed(bytesPerSec)
        } else {
            val cm = connectivityManager
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            DeviceTelemetryHelper.formatLinkSpeedFallback(caps?.linkDownstreamBandwidthKbps ?: 0)
        }

        lastTrafficSampleBytes = currentBytes
        lastTrafficSampleAtMs = nowMs

        tvNetworkSpeed.text = speedText
        tvNetworkSpeed.visibility = View.VISIBLE
    }

    private fun resolveFallbackStatusBarHeight(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else 0
    }

    private fun showToast(resId: Int) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val MODE_BUKA_BLOKIR = "BUKA_BLOKIR"
        private const val MODE_KELUAR_APLIKASI = "KELUAR_APLIKASI"
        private const val TOKEN_REQUEST_TAG = "CBT_SUPERVISOR_TOKEN_REQ"
        private const val ACTIVATION_REQUEST_TAG = "CBT_DEVICE_ACTIVATION_REQ"
        private const val UNLOCK_GRACE_PERIOD_MS = 1000L
        private const val VERIFIED_POPUP_DURATION_MS = 3000L
        private const val NETWORK_SPEED_INTERVAL_MS = 1000L

        val ANTI_CACHE_HEADERS: Map<String, String> = mapOf(
            "Cache-Control" to "no-cache, no-store, must-revalidate",
            "Pragma" to "no-cache"
        )
    }
}
