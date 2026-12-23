package com.asiaflix.prime

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var splashOverlay: LinearLayout
    private lateinit var offlineOverlay: LinearLayout

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var lastBackPressedAt: Long = 0L
    private var initialLoadDone = false

    companion object {
        const val PKG_TERABOX = "com.dubox.drive"
        const val PKG_FILENEXT = "in.filenext.app"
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

        // 1. Hardware Anti-Screen-Recording & Anti-Screenshot Lock (FLAG_SECURE)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        supportActionBar?.hide()
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.mainWebView)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)
        splashOverlay = findViewById(R.id.splashOverlay)
        offlineOverlay = findViewById(R.id.offlineOverlay)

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
                splashOverlay.visibility = View.VISIBLE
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
        webView.setBackgroundColor(Color.parseColor("#07070C"))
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

        // Block raw video/audio stream downloads completely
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
            }

            override fun onHideCustomView() {
                exitFullscreenCustomView()
            }
        }

        webView.webViewClient = object : WebViewClient() {
            private fun injectNativeFlags(view: WebView?) {
                view?.evaluateJavascript(
                    "window.__ASIAFLIX_NATIVE_APK__ = true; window.__ASIAFLIX_APK_VERSION__ = '${BuildConfig.APK_BASE_VERSION}'; document.documentElement.classList.add('installed-app-mode');",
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
                splashOverlay.visibility = View.GONE
                offlineOverlay.visibility = View.GONE
                injectNativeFlags(view)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val urlStr = uri.toString()
                val host = uri.host?.lowercase().orEmpty()

                if (host == "accounts.google.com" || urlStr.contains("/auth/v1/authorize")) {
                    openChromeCustomTab(urlStr)
                    return true
                }
                if (host == "asiaflixprime.pages.dev" || host.endsWith(".asiaflixprime.pages.dev")) {
                    return false
                }
                if (urlStr.startsWith("http://") || urlStr.startsWith("https://")) {
                    routeExternalHostSafely(urlStr)
                    return true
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

    /**
     * Force-opens TeraBox & FileNext links STRICTLY inside their official installed apps.
     * If the official app is not installed, sends the user straight to Google Play Store
     * so links NEVER open in third-party downloader websites.
     */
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
                // Fallback: open normally if app handles custom scheme/deep link differently
                openExternalUrl(url)
                true
            }
        } catch (_: Exception) {
            openPlayStoreForPackage(pkg, label)
            false
        }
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
        if (allowedExternalHosts.any { host == it || host.endsWith(".$it") } || url.startsWith("https://")) {
            openExternalUrl(url)
        }
    }

    private fun openChromeCustomTab(url: String) {
        try {
            val darkParams = androidx.browser.customtabs.CustomTabColorSchemeParams.Builder()
                .setToolbarColor(Color.parseColor("#07070C"))
                .setNavigationBarColor(Color.parseColor("#07070C"))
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
        }
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }

    inner class AsiaFlixJsBridge {
        @JavascriptInterface
        fun isNativeApk(): Boolean = true

        @JavascriptInterface
        fun getApkVersion(): String = BuildConfig.APK_BASE_VERSION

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
