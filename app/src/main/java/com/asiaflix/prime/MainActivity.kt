package com.asiaflix.prime

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Base64
import java.security.MessageDigest
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.lang.reflect.Proxy
import java.util.concurrent.Executor

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var splashOverlay: FrameLayout
    private lateinit var offlineOverlay: LinearLayout
    private lateinit var quotaPrefs: SharedPreferences
    private lateinit var profilePrefs: SharedPreferences

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var lastBackPressedAt: Long = 0L
    private var initialLoadDone = false
    private var splashDismissed = false
    private var cachedHardwareDeviceId: String = ""

    // --- Smart Capture Quota State (10 screenshots max + 10 min recording max) ---
    private var isVideoPlaying = false
    private var isScreenRecordingNow = false
    private var isBugReportWindowActive = false
    private val quotaHandler = Handler(Looper.getMainLooper())
    private var screenCaptureCallbackApi34: Any? = null
    private var screenRecordingConsumerApi35: Any? = null

    private val recordingTickRunnable = object : Runnable {
        override fun run() {
            val shouldTick =
                (isScreenRecordingNow || isBugReportWindowActive) && !isFinishing
            if (!shouldTick) return

            val used = getRecordingSecondsUsed()
            if (used >= MAX_RECORDING_SECONDS) {
                isBugReportWindowActive = false
                applySecurityPolicy()
                Toast.makeText(
                    this@MainActivity,
                    "10-min screen recording limit poori ho gayi hai",
                    Toast.LENGTH_LONG
                ).show()
                notifyWebQuotaChanged()
                return
            }

            val next = used + 1
            quotaPrefs.edit().putInt(KEY_RECORDING_SEC, next).apply()

            if (next == MAX_RECORDING_SECONDS - 60) {
                Toast.makeText(
                    this@MainActivity,
                    "Screen recording ka sirf 1 minute bacha hai",
                    Toast.LENGTH_SHORT
                ).show()
            }

            if (next >= MAX_RECORDING_SECONDS) {
                isBugReportWindowActive = false
                applySecurityPolicy()
                Toast.makeText(
                    this@MainActivity,
                    "10-min screen recording limit poori ho gayi — ab screen protected hai",
                    Toast.LENGTH_LONG
                ).show()
                notifyWebQuotaChanged()
                return
            }

            notifyWebQuotaChanged()
            quotaHandler.postDelayed(this, 1000L)
        }
    }

    companion object {
        const val PKG_TERABOX = "com.dubox.drive"
        const val PKG_FILENEXT = "in.filenext.app"

        const val PREFS_QUOTA = "asiaflix_capture_quota"
        const val PREFS_PROFILE = "asiaflix_persistent_profile"
        const val KEY_PROFILE_JSON = "vip_profile_json"
        const val KEY_AUTH_JSON = "supabase_auth_backup"
        const val KEY_SCREENSHOTS = "screenshots_used"
        const val KEY_RECORDING_SEC = "recording_seconds_used"
        const val MAX_SCREENSHOTS = 10
        const val MAX_RECORDING_SECONDS = 600 // 10 minutes
    }

    private val teraBoxHosts = listOf(
        "terabox.com", "1024terabox.com", "teraboxapp.com", "teraboxlink.com",
        "terasharelink.com", "4funbox.com", "mirrobox.com", "momerybox.com",
        "nephobox.com", "tibibox.com"
    )

    private val fileNextHosts = listOf(
        "filenext.in", "filenext.com", "filenext.net", "openfile.one"
    )

    private val allowedExternalHosts = teraBoxHosts + fileNextHosts + listOf(
        "pixeldrain.com", "play.google.com", "t.me", "telegram.me",
        "github.com", "instagram.com", "facebook.com", "youtube.com", "youtu.be"
    )

    private val blockedMediaFileRegex = Regex(
        "\\.(mp4|m4v|m3u8|m3u|ts|m4s|mpd|webm|mkv|mov|mp3|m4a|aac|wav|ogg|flac)(\\?|$|#)",
        RegexOption.IGNORE_CASE
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        supportActionBar?.hide()
        quotaPrefs = getSharedPreferences(PREFS_QUOTA, Context.MODE_PRIVATE)
        profilePrefs = getSharedPreferences(PREFS_PROFILE, Context.MODE_PRIVATE)
        cachedHardwareDeviceId = computeHardwareDeviceId()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.mainWebView)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)
        splashOverlay = findViewById(R.id.splashOverlay)
        offlineOverlay = findViewById(R.id.offlineOverlay)

        // Apply initial FLAG_SECURE state based on quota & Android version
        applySecurityPolicy()

        // Disable USB WebView DevTools inspection in production builds
        WebView.setWebContentsDebuggingEnabled(false)

        configureWebView()

        findViewById<Button>(R.id.btnGoOfflineDownloads).setOnClickListener {
            offlineOverlay.visibility = View.GONE
            webView.settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
            webView.loadUrl("${BuildConfig.SITE_URL}/?offline_vault=1")
        }

        findViewById<Button>(R.id.btnRetryOffline).setOnClickListener {
            if (isNetworkAvailable()) {
                offlineOverlay.visibility = View.GONE
                splashOverlay.alpha = 1f
                splashOverlay.visibility = View.VISIBLE
                splashDismissed = false
                webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
                loadHomeOrDeepLink(intent)
            } else {
                Toast.makeText(this, "Still offline — check internet or open Offline Downloads", Toast.LENGTH_SHORT).show()
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customView != null) {
                    exitFullscreenCustomView()
                    return
                }
                if (webView.canGoBack()) {
                    webView.goBack()
                    return
                }
                val now = System.currentTimeMillis()
                if (now - lastBackPressedAt < 2000L) {
                    finish()
                } else {
                    lastBackPressedAt = now
                    Toast.makeText(this@MainActivity, "Press back again to exit AsiaFlix Prime", Toast.LENGTH_SHORT).show()
                }
            }
        })

        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        registerCaptureCallbacks()
        if (isBugReportWindowActive || isScreenRecordingNow) {
            startRecordingTickIfNeeded()
        }
    }

    override fun onPause() {
        try {
            CookieManager.getInstance().flush()
        } catch (_: Throwable) {}
        super.onPause()
    }

    override fun onStop() {
        try {
            CookieManager.getInstance().flush()
        } catch (_: Throwable) {}
        unregisterCaptureCallbacks()
        quotaHandler.removeCallbacks(recordingTickRunnable)
        super.onStop()
    }

    /**
     * Generates a stable SHA-256 hardware device ID from Settings.Secure.ANDROID_ID.
     * Requires ZERO extra permissions and survives Clear App Data, account switches, and APK reinstalls.
     */
    @SuppressLint("HardwareIds")
    private fun computeHardwareDeviceId(): String {
        val raw = try {
            Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)?.trim().orEmpty()
        } catch (_: Throwable) {
            ""
        }
        val seed = if (raw.length >= 8 && raw != "9774d56d682e549c") {
            "afp_android_v1:$raw"
        } else {
            val saved = quotaPrefs.getString("fallback_hw_id", null)
            if (!saved.isNullOrBlank()) return saved
            val fallback = "afp_hw_" + java.util.UUID.randomUUID().toString().replace("-", "").take(24)
            quotaPrefs.edit().putString("fallback_hw_id", fallback).apply()
            return fallback
        }
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
            "afp_hw_$hex"
        } catch (_: Throwable) {
            "afp_hw_${raw.take(24)}"
        }
    }

    private fun getScreenshotsUsed(): Int =
        quotaPrefs.getInt(KEY_SCREENSHOTS, 0).coerceIn(0, MAX_SCREENSHOTS)

    private fun getRecordingSecondsUsed(): Int =
        quotaPrefs.getInt(KEY_RECORDING_SEC, 0).coerceIn(0, MAX_RECORDING_SECONDS)

    /**
     * Decides whether FLAG_SECURE (black screen on screenshot/recording) should be ON or OFF:
     * - Once 10 screenshots OR 10 min (600s) recording quota is exhausted -> FLAG_SECURE ON.
     * - Android 15+ (API 35+): OS reports both screenshots & recording, so quota works automatically everywhere.
     * - Android 6-14 (API 23-34): Non-player UI screens stay open for bug screenshots until quota hits 10;
     *   video playback keeps FLAG_SECURE ON unless user opens a temporary 10-min Bug Report Recording window.
     */
    private fun applySecurityPolicy() {
        val shotsUsed = getScreenshotsUsed()
        val recUsed = getRecordingSecondsUsed()
        val quotaExhausted = shotsUsed >= MAX_SCREENSHOTS || recUsed >= MAX_RECORDING_SECONDS

        val shouldBlockCapture = when {
            quotaExhausted -> true
            isBugReportWindowActive -> false
            Build.VERSION.SDK_INT >= 35 -> false
            isVideoPlaying -> true
            else -> false
        }

        if (shouldBlockCapture) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun handleScreenshotCaptured() {
        val current = getScreenshotsUsed()
        if (current >= MAX_SCREENSHOTS) {
            applySecurityPolicy()
            return
        }
        val next = current + 1
        quotaPrefs.edit().putInt(KEY_SCREENSHOTS, next).apply()
        val left = (MAX_SCREENSHOTS - next).coerceAtLeast(0)
        if (left > 0) {
            Toast.makeText(
                this,
                "Screenshot saved ($next/$MAX_SCREENSHOTS) — $left baar aur le sakte hain",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            applySecurityPolicy()
            Toast.makeText(
                this,
                "Screenshot limit ($MAX_SCREENSHOTS/$MAX_SCREENSHOTS) poori ho gayi — ab screen protected hai",
                Toast.LENGTH_LONG
            ).show()
        }
        notifyWebQuotaChanged()
    }

    private fun handleScreenRecordingStateChanged(active: Boolean) {
        isScreenRecordingNow = active
        if (active) {
            if (getRecordingSecondsUsed() >= MAX_RECORDING_SECONDS) {
                applySecurityPolicy()
                Toast.makeText(
                    this,
                    "10-min screen recording limit poori ho chuki hai",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                val minsLeft = ((MAX_RECORDING_SECONDS - getRecordingSecondsUsed()) + 59) / 60
                Toast.makeText(
                    this,
                    "Screen recording active — ~$minsLeft min remaining (issue report ke liye)",
                    Toast.LENGTH_SHORT
                ).show()
                startRecordingTickIfNeeded()
            }
        } else {
            if (!isBugReportWindowActive) {
                quotaHandler.removeCallbacks(recordingTickRunnable)
            }
        }
        notifyWebQuotaChanged()
    }

    private fun startRecordingTickIfNeeded() {
        quotaHandler.removeCallbacks(recordingTickRunnable)
        if (getRecordingSecondsUsed() < MAX_RECORDING_SECONDS) {
            quotaHandler.postDelayed(recordingTickRunnable, 1000L)
        } else {
            applySecurityPolicy()
        }
    }

    private fun notifyWebQuotaChanged() {
        if (!initialLoadDone) return
        val json = buildQuotaJson()
        webView.evaluateJavascript(
            "window.__ASIAFLIX_CAPTURE_QUOTA__ = $json; window.dispatchEvent(new CustomEvent('asiaflix:capture-quota', { detail: $json }));",
            null
        )
    }

    private fun buildQuotaJson(): String {
        val shotsUsed = getScreenshotsUsed()
        val recUsed = getRecordingSecondsUsed()
        val shotsLeft = (MAX_SCREENSHOTS - shotsUsed).coerceAtLeast(0)
        val recLeft = (MAX_RECORDING_SECONDS - recUsed).coerceAtLeast(0)
        return "{\"deviceId\":\"$cachedHardwareDeviceId\",\"screenshotsUsed\":$shotsUsed,\"screenshotsLimit\":$MAX_SCREENSHOTS,\"screenshotsRemaining\":$shotsLeft,\"recordingSecondsUsed\":$recUsed,\"recordingSecondsLimit\":$MAX_RECORDING_SECONDS,\"recordingSecondsRemaining\":$recLeft,\"bugReportModeActive\":$isBugReportWindowActive}"
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private inner class CaptureCallbackApi34 : Activity.ScreenCaptureCallback {
        override fun onScreenCaptured() {
            handleScreenshotCaptured()
        }
    }

    private fun registerCaptureCallbacks() {
        // Android 14+ (API 34+): OS screenshot detection callback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && screenCaptureCallbackApi34 == null) {
            try {
                val cb = CaptureCallbackApi34()
                registerScreenCaptureCallback(mainExecutor, cb)
                screenCaptureCallbackApi34 = cb
            } catch (_: Throwable) {}
        }

        // Android 15+ (API 35+): OS screen recording detection callback via safe reflection
        if (Build.VERSION.SDK_INT >= 35 && screenRecordingConsumerApi35 == null) {
            try {
                val consumerCls = Class.forName("java.util.function.Consumer")
                val proxy = Proxy.newProxyInstance(
                    consumerCls.classLoader,
                    arrayOf(consumerCls)
                ) { proxyObj, method, args ->
                    when (method.name) {
                        "accept" -> {
                            val state = (args?.getOrNull(0) as? Number)?.toInt() ?: 0
                            runOnUiThread { handleScreenRecordingStateChanged(state == 1) }
                            null
                        }
                        "hashCode" -> System.identityHashCode(proxyObj)
                        "equals" -> proxyObj === args?.getOrNull(0)
                        "toString" -> "AsiaFlixScreenRecordingConsumer"
                        else -> null
                    }
                }
                val addMethod = windowManager.javaClass.getMethod(
                    "addScreenRecordingCallback",
                    Executor::class.java,
                    consumerCls
                )
                screenRecordingConsumerApi35 = proxy
                val initialState = addMethod.invoke(windowManager, mainExecutor, proxy)
                if (initialState is Int && initialState == 1) {
                    runOnUiThread { handleScreenRecordingStateChanged(true) }
                }
            } catch (_: Throwable) {
                screenRecordingConsumerApi35 = null
            }
        }
    }

    private fun unregisterCaptureCallbacks() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cb = screenCaptureCallbackApi34 as? Activity.ScreenCaptureCallback
            if (cb != null) {
                try {
                    unregisterScreenCaptureCallback(cb)
                } catch (_: Throwable) {}
                screenCaptureCallbackApi34 = null
            }
        }
        if (Build.VERSION.SDK_INT >= 35) {
            val proxy = screenRecordingConsumerApi35
            if (proxy != null) {
                try {
                    val consumerCls = Class.forName("java.util.function.Consumer")
                    val removeMethod = windowManager.javaClass.getMethod(
                        "removeScreenRecordingCallback",
                        consumerCls
                    )
                    removeMethod.invoke(windowManager, proxy)
                } catch (_: Throwable) {}
                screenRecordingConsumerApi35 = null
            }
        }
    }

    private fun fadeOutSplashSmoothly() {
        if (splashDismissed) return
        splashDismissed = true
        splashOverlay.animate()
            .alpha(0f)
            .setDuration(260L)
            .withEndAction {
                splashOverlay.visibility = View.GONE
                splashOverlay.alpha = 1f
            }
            .start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(launchIntent: Intent?) {
        val dataUri = launchIntent?.data
        if (dataUri != null && dataUri.scheme == "asiaflixprime" && dataUri.host == "auth-callback") {
            val fragment = dataUri.fragment ?: ""
            val query = dataUri.query ?: ""
            val target = buildString {
                append(BuildConfig.SITE_URL)
                append("/")
                if (query.isNotEmpty()) append("?").append(query)
                if (fragment.isNotEmpty()) append("#").append(fragment)
            }
            webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
            webView.loadUrl(target)
            return
        }
        loadHomeOrDeepLink(launchIntent)
    }

    private fun loadHomeOrDeepLink(launchIntent: Intent?) {
        val online = isNetworkAvailable()
        webView.settings.cacheMode = if (online) {
            WebSettings.LOAD_DEFAULT
        } else {
            WebSettings.LOAD_CACHE_ELSE_NETWORK
        }

        val targetUrl = launchIntent?.data?.toString()
            ?.takeIf { it.startsWith("https://asiaflixprime.pages.dev") }
            ?: BuildConfig.SITE_URL

        val headers = mapOf(
            "Referer" to "android-app://${packageName}/",
            "X-Requested-With" to packageName
        )
        webView.loadUrl(targetUrl, headers)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        webView.setBackgroundColor(Color.parseColor("#040409"))
        webView.isLongClickable = false
        webView.setOnLongClickListener { true }
        webView.isHapticFeedbackEnabled = false

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.setSupportMultipleWindows(false)
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.userAgentString = "${settings.userAgentString} AsiaFlixNativeAPK/${BuildConfig.APK_BASE_VERSION}"

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.addJavascriptInterface(AsiaFlixJsBridge(), "AsiaFlixNative")

        webView.setDownloadListener { url, _, _, _, _ ->
            val lower = url.lowercase()
            if (blockedMediaFileRegex.containsMatchIn(lower) || lower.contains("/api/okru-proxy") || lower.contains("/api/pd-stream")) {
                Toast.makeText(this, "Protected stream — use In-App Offline Vault", Toast.LENGTH_SHORT).show()
                return@setDownloadListener
            }
            routeExternalHostSafely(url)
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) return
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                fullscreenContainer.addView(
                    view,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                fullscreenContainer.visibility = View.VISIBLE
                webView.visibility = View.GONE
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                setImmersiveMode(true)
                isVideoPlaying = true
                applySecurityPolicy()
            }

            override fun onHideCustomView() {
                exitFullscreenCustomView()
            }
        }

        webView.webViewClient = object : WebViewClient() {
            private fun injectNativeFlags(view: WebView?) {
                val quotaJson = buildQuotaJson()
                val savedProfileB64 = try {
                    val raw = profilePrefs.getString(KEY_PROFILE_JSON, null)
                    if (!raw.isNullOrBlank()) Base64.encodeToString(raw.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) else ""
                } catch (_: Throwable) { "" }
                val restoreJs = if (savedProfileB64.isNotEmpty()) {
                    "try{if(!localStorage.getItem('asiaflix_vip_profile')){var d=decodeURIComponent(escape(atob('$savedProfileB64')));localStorage.setItem('asiaflix_vip_profile',d);window.__ASIAFLIX_NATIVE_PROFILE__=d;}}catch(e){}"
                } else {
                    ""
                }
                view?.evaluateJavascript(
                    "window.__ASIAFLIX_NATIVE_APK__ = true; window.__ASIAFLIX_APK_VERSION__ = '${BuildConfig.APK_BASE_VERSION}'; window.__ASIAFLIX_DEVICE_ID__ = '$cachedHardwareDeviceId'; window.__ASIAFLIX_CAPTURE_QUOTA__ = $quotaJson; document.documentElement.classList.add('installed-app-mode'); $restoreJs",
                    null
                )
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                injectNativeFlags(view)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                initialLoadDone = true
                offlineOverlay.visibility = View.GONE
                injectNativeFlags(view)
                try { CookieManager.getInstance().flush() } catch (_: Throwable) {}
                // Smooth fade out instead of abrupt snap so logo never jumps weirdly
                fadeOutSplashSmoothly()
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val urlStr = uri.toString()
                val host = uri.host?.lowercase().orEmpty()
                val isMainFrame = request.isForMainFrame
                val hasUserGesture = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) request.hasGesture() else true

                if (host == "accounts.google.com" || urlStr.contains("/auth/v1/authorize")) {
                    openChromeCustomTab(urlStr)
                    return true
                }
                if (host == "asiaflixprime.pages.dev" || host.endsWith(".asiaflixprime.pages.dev")) {
                    return false
                }
                // Block all non-main-frame or automatic background ad/popunder redirects (e.g. fake VPN sites)
                if (!isMainFrame || !hasUserGesture) {
                    return true
                }
                // Only allow explicitly whitelisted external hosts on genuine user tap
                if (urlStr.startsWith("https://") && isWhitelistedExternalHost(host)) {
                    routeExternalHostSafely(urlStr)
                }
                return true
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true && !isNetworkAvailable() && !initialLoadDone) {
                    splashOverlay.visibility = View.GONE
                    offlineOverlay.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun isPackageInstalled(pkg: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(pkg, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun openPlayStoreForPackage(pkg: String, label: String) {
        Toast.makeText(this, "Pehle official $label app Play Store se install karein", Toast.LENGTH_LONG).show()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        } catch (_: Exception) {
            openExternalUrl("https://play.google.com/store/apps/details?id=$pkg")
        }
    }

    private fun openInStrictOfficialApp(url: String, pkg: String, label: String): Boolean {
        if (!isPackageInstalled(pkg)) {
            openPlayStoreForPackage(pkg, label)
            return false
        }
        return try {
            val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (targeted.resolveActivity(packageManager) != null) {
                startActivity(targeted)
                true
            } else {
                openExternalUrl(url)
                true
            }
        } catch (_: Exception) {
            openPlayStoreForPackage(pkg, label)
            false
        }
    }

    private fun isWhitelistedExternalHost(host: String): Boolean {
        val clean = host.trim().lowercase()
        if (clean.isEmpty()) return false
        return allowedExternalHosts.any { clean == it || clean.endsWith(".$it") }
    }

    private fun routeExternalHostSafely(url: String) {
        val host = try { Uri.parse(url).host?.lowercase().orEmpty() } catch (_: Exception) { "" }
        if (teraBoxHosts.any { host == it || host.endsWith(".$it") }) {
            openInStrictOfficialApp(url, PKG_TERABOX, "TeraBox")
            return
        }
        if (fileNextHosts.any { host == it || host.endsWith(".$it") }) {
            openInStrictOfficialApp(url, PKG_FILENEXT, "FileNext")
            return
        }
        if (host == "play.google.com") {
            val pkgParam = try { Uri.parse(url).getQueryParameter("id") } catch (_: Exception) { null }
            if (!pkgParam.isNullOrBlank()) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkgParam")))
                    return
                } catch (_: Exception) {}
            }
            openExternalUrl(url)
            return
        }
        if (isWhitelistedExternalHost(host)) {
            openExternalUrl(url)
        }
    }

    private fun openChromeCustomTab(url: String) {
        try {
            val darkParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(Color.parseColor("#040409"))
                .setNavigationBarColor(Color.parseColor("#040409"))
                .build()
            val customTabs = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(darkParams)
                .setShowTitle(true)
                .build()
            customTabs.launchUrl(this, Uri.parse(url))
        } catch (_: Exception) {
            openExternalUrl(url)
        }
    }

    private fun exitFullscreenCustomView() {
        val view = customView ?: return
        fullscreenContainer.removeView(view)
        fullscreenContainer.visibility = View.GONE
        customView = null
        try {
            customViewCallback?.onCustomViewHidden()
        } catch (_: Exception) {}
        customViewCallback = null
        webView.visibility = View.VISIBLE
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        setImmersiveMode(false)
        isVideoPlaying = false
        applySecurityPolicy()
    }

    private fun setImmersiveMode(enable: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, !enable)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (enable) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun openExternalUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (_: Exception) {}
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        @Suppress("DEPRECATION")
        return cm.activeNetworkInfo?.isConnected == true
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
        webView.resumeTimers()
        if (initialLoadDone) {
            webView.evaluateJavascript(
                "window.dispatchEvent(new CustomEvent('asiaflix:native-resume'));",
                null
            )
            notifyWebQuotaChanged()
        }
    }

    override fun onDestroy() {
        quotaHandler.removeCallbacks(recordingTickRunnable)
        webView.destroy()
        super.onDestroy()
    }

    inner class AsiaFlixJsBridge {
        @JavascriptInterface
        fun isNativeApk(): Boolean = true

        @JavascriptInterface
        fun getApkVersion(): String = BuildConfig.APK_BASE_VERSION

        @JavascriptInterface
        fun getHardwareDeviceId(): String = cachedHardwareDeviceId

        @JavascriptInterface
        fun savePersistentProfile(profileJson: String) {
            if (profileJson.isNotBlank() && profileJson.length < 65536) {
                profilePrefs.edit().putString(KEY_PROFILE_JSON, profileJson).commit()
                try { CookieManager.getInstance().flush() } catch (_: Throwable) {}
            }
        }

        @JavascriptInterface
        fun getPersistentProfile(): String {
            return profilePrefs.getString(KEY_PROFILE_JSON, "") ?: ""
        }

        @JavascriptInterface
        fun clearPersistentProfile() {
            profilePrefs.edit().remove(KEY_PROFILE_JSON).remove(KEY_AUTH_JSON).commit()
            try { CookieManager.getInstance().flush() } catch (_: Throwable) {}
        }

        @JavascriptInterface
        fun flushSessionStorage() {
            try { CookieManager.getInstance().flush() } catch (_: Throwable) {}
        }

        @JavascriptInterface
        fun getCaptureQuotaJson(): String = buildQuotaJson()

        @JavascriptInterface
        fun syncCaptureQuotaFromCloud(cloudShotsUsed: Int, cloudRecordingSecUsed: Int) {
            val mergedShots = maxOf(getScreenshotsUsed(), cloudShotsUsed.coerceIn(0, MAX_SCREENSHOTS))
            val mergedRec = maxOf(getRecordingSecondsUsed(), cloudRecordingSecUsed.coerceIn(0, MAX_RECORDING_SECONDS))
            quotaPrefs.edit()
                .putInt(KEY_SCREENSHOTS, mergedShots)
                .putInt(KEY_RECORDING_SEC, mergedRec)
                .apply()
            runOnUiThread {
                if (mergedShots >= MAX_SCREENSHOTS || mergedRec >= MAX_RECORDING_SECONDS) {
                    isBugReportWindowActive = false
                }
                applySecurityPolicy()
                notifyWebQuotaChanged()
            }
        }

        @JavascriptInterface
        fun setVideoPlaying(playing: Boolean) {
            runOnUiThread {
                isVideoPlaying = playing
                applySecurityPolicy()
            }
        }

        @JavascriptInterface
        fun startBugReportMode(): Boolean {
            val left = MAX_RECORDING_SECONDS - getRecordingSecondsUsed()
            if (left <= 0) {
                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "10-min recording quota poori ho chuki hai",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                return false
            }
            runOnUiThread {
                isBugReportWindowActive = true
                applySecurityPolicy()
                startRecordingTickIfNeeded()
                val mins = (left + 59) / 60
                Toast.makeText(
                    this@MainActivity,
                    "Bug Report recording ON (~$mins min left) — record karke band karein",
                    Toast.LENGTH_LONG
                ).show()
                notifyWebQuotaChanged()
            }
            return true
        }

        @JavascriptInterface
        fun stopBugReportMode() {
            runOnUiThread {
                isBugReportWindowActive = false
                if (!isScreenRecordingNow) {
                    quotaHandler.removeCallbacks(recordingTickRunnable)
                }
                applySecurityPolicy()
                notifyWebQuotaChanged()
            }
        }

        @JavascriptInterface
        fun isTeraBoxInstalled(): Boolean = isPackageInstalled(PKG_TERABOX)

        @JavascriptInterface
        fun isFileNextInstalled(): Boolean = isPackageInstalled(PKG_FILENEXT)

        @JavascriptInterface
        fun openInTeraBoxApp(url: String) {
            runOnUiThread { openInStrictOfficialApp(url, PKG_TERABOX, "TeraBox") }
        }

        @JavascriptInterface
        fun openInFileNextApp(url: String) {
            runOnUiThread { openInStrictOfficialApp(url, PKG_FILENEXT, "FileNext") }
        }

        @JavascriptInterface
        fun openPlayStoreApp(pkg: String) {
            val label = if (pkg == PKG_FILENEXT) "FileNext" else "TeraBox"
            runOnUiThread { openPlayStoreForPackage(pkg, label) }
        }

        @JavascriptInterface
        fun openGoogleAuth(url: String) {
            if (url.startsWith("https://")) {
                runOnUiThread { openChromeCustomTab(url) }
            }
        }

        @JavascriptInterface
        fun enterLandscape() {
            runOnUiThread {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                setImmersiveMode(true)
            }
        }

        @JavascriptInterface
        fun exitLandscape() {
            runOnUiThread {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                setImmersiveMode(false)
            }
        }

        @JavascriptInterface
        fun openExternalDownload(url: String) {
            runOnUiThread { routeExternalHostSafely(url) }
        }

        @JavascriptInterface
        fun openExternalApp(url: String) {
            runOnUiThread { routeExternalHostSafely(url) }
        }
    }
}
