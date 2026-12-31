package com.asiaflix.prime

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PORTAL_URL = "https://asiaflixprime.pages.dev/"
    }

    private lateinit var rootContainer: FrameLayout
    private lateinit var webView: WebView
    private var customFullscreenView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. Native Hardware Screenshot & Screen Recording Blackout across entire app
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        window.statusBarColor = Color.parseColor("#07070C")
        window.navigationBarColor = Color.parseColor("#07070C")

        // 2. Disable Chrome USB WebView Inspect / DevTools ripping
        WebView.setWebContentsDebuggingEnabled(false)

        // 3. Hard-block Emulators (BlueStacks/LDPlayer/Nox/QEMU) & Virtual Space Cloners (VMOS/Parallel Space)
        if (isVirtualOrEmulatorDevice()) {
            showVirtualEnvironmentBlockedScreen()
            return
        }

        rootContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#07070C"))
        }
        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#07070C"))
        }
        rootContainer.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(rootContainer)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportMultipleWindows(false)
            userAgentString = "$userAgentString AsiaFlixNativeAPK/2.8"
        }

        webView.addJavascriptInterface(AsiaFlixBridge(), "AsiaFlixNative")

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customFullscreenView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customFullscreenView = view
                customViewCallback = callback
                rootContainer.addView(
                    view,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                webView.visibility = View.GONE
                setImmersiveSystemBars(true)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }

            override fun onHideCustomView() {
                customFullscreenView?.let { rootContainer.removeView(it) }
                customFullscreenView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                webView.visibility = View.VISIBLE
                setImmersiveSystemBars(false)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("https://asiaflixprime.pages.dev")) {
                    return false
                }
                if (url.startsWith("intent://") ||
                    url.startsWith("tg://") ||
                    url.contains("t.me/") ||
                    url.contains("play.google.com/store") ||
                    url.contains("market://")
                ) {
                    openUrlExternally(url)
                    return true
                }
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val deviceId = getHardwareId()
                val js = """
                    window.__ASIAFLIX_NATIVE_APK__ = true;
                    window.__ASIAFLIX_VIRTUAL_ENV__ = false;
                    window.__ASIAFLIX_DEVICE_ID__ = "$deviceId";
                """.trimIndent()
                webView.evaluateJavascript(js, null)
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customFullscreenView != null) {
                    webView.webChromeClient?.onHideCustomView()
                } else if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    finish()
                }
            }
        })

        webView.loadUrl(PORTAL_URL)
    }

    private fun showVirtualEnvironmentBlockedScreen() {
        val box = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#07070C"))
            setPadding(64, 64, 64, 64)
        }
        val msg = TextView(this).apply {
            text = "Security Shield Active\n\nAsiaFlix Prime cannot run inside Android Emulators, Virtual Machines, or App Cloners (VMOS / Parallel Space).\n\nPlease install directly on a real Android phone."
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = Gravity.CENTER
        }
        box.addView(msg, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(box)
    }

    private fun setImmersiveSystemBars(immersive: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (immersive) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    @SuppressLint("HardwareIds")
    private fun getHardwareId(): String {
        return try {
            Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "android-device"
        } catch (_: Exception) {
            "android-device"
        }
    }

    private fun isVirtualOrEmulatorDevice(): Boolean {
        val fp = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val brand = Build.BRAND.lowercase()
        val product = Build.PRODUCT.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()

        val isEmulator = fp.contains("generic") || fp.contains("vbox") || fp.contains("test-keys") ||
            model.contains("emulator") || model.contains("android sdk built for x86") ||
            model.contains("bluestacks") || model.contains("ldplayer") || model.contains("nox") ||
            manufacturer.contains("genymotion") ||
            hardware.contains("goldfish") || hardware.contains("ranchu") ||
            product.contains("sdk_gphone") || product.contains("vbox86p") ||
            (brand.startsWith("generic") && Build.DEVICE.lowercase().startsWith("generic"))

        val filesPath = applicationContext.filesDir.absolutePath.lowercase()
        val pkg = packageName.lowercase()
        val isClonedVirtualSpace = filesPath.contains("virtual") || filesPath.contains("parallel") ||
            filesPath.contains("dualspace") || filesPath.contains("vmos") ||
            filesPath.contains("999") || filesPath.split(pkg).size > 2

        return isEmulator || isClonedVirtualSpace
    }

    private fun openUrlExternally(url: String) {
        try {
            val intent = if (url.startsWith("intent://")) {
                Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            if (url.startsWith("intent://")) {
                try {
                    val parsed = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                    val fallback = parsed.getStringExtra("browser_fallback_url")
                    if (!fallback.isNullOrBlank()) {
                        val fbIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallback))
                        fbIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(fbIntent)
                    }
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }

    inner class AsiaFlixBridge {
        @JavascriptInterface
        fun isVirtualEnvironment(): Boolean = isVirtualOrEmulatorDevice()

        @JavascriptInterface
        fun getHardwareDeviceId(): String = getHardwareId()

        @JavascriptInterface
        fun openExternalApp(url: String) {
            runOnUiThread { openUrlExternally(url) }
        }

        // 2-arg overload (matches existing DramaDetailModal.tsx calls)
        @JavascriptInterface
        fun openPackageOrStore(packageName: String, storeUrl: String) {
            runOnUiThread {
                try {
                    val launch = packageManager.getLaunchIntentForPackage(packageName)
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(launch)
                        return@runOnUiThread
                    }
                } catch (_: Exception) {}
                openUrlExternally(storeUrl)
            }
        }

        // 3-arg overload (direct deep link inside FileNext/TeraBox app -> Play Store fallback)
        @JavascriptInterface
        fun openPackageOrStore(packageName: String, targetUrl: String, storeUrl: String) {
            runOnUiThread {
                try {
                    val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                        setPackage(packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(appIntent)
                } catch (_: ActivityNotFoundException) {
                    openUrlExternally(storeUrl)
                } catch (_: Exception) {
                    openUrlExternally(storeUrl)
                }
            }
        }

        @JavascriptInterface
        fun enterLandscape() {
            runOnUiThread {
                setImmersiveSystemBars(true)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }

        @JavascriptInterface
        fun exitLandscape() {
            runOnUiThread {
                setImmersiveSystemBars(false)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }

        @JavascriptInterface
        fun setVideoPlaying(playing: Boolean) {
            runOnUiThread {
                if (playing) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }

        @JavascriptInterface
        fun triggerHaptic() {
            runOnUiThread {
                try {
                    @Suppress("DEPRECATION")
                    val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return@runOnUiThread
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        v.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        v.vibrate(18)
                    }
                } catch (_: Exception) {}
            }
        }

        @JavascriptInterface
        fun openNotificationSettings() {
            runOnUiThread {
                try {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                } catch (_: Exception) {}
            }
        }
    }
}
