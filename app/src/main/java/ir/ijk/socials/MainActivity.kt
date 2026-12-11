package ir.ijk.socials

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val PICK_CONFIG_FILE = 1001
        private const val PREFS_NAME = "ijk_settings"
        private const val CONFIG_URI_KEY = "config_file_uri"
    }

    private lateinit var webView: WebView
    private lateinit var rootLayout: FrameLayout
    private lateinit var blackOverlay: View

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    // آخرین آدرس معتبر خوانده‌شده از فایل (برای fallback در صورت خطا در بک‌زدن)
    private var configUrl: String? = null

    private val handler = Handler(Looper.getMainLooper())

    private val hideOverlayRunnable = Runnable {
        if (::blackOverlay.isInitialized) {
            blackOverlay.visibility = View.GONE
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setFullscreen()

        rootLayout = FrameLayout(this)

        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadsImagesAutomatically = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                javaScriptCanOpenWindowsAutomatically = true
                setSupportMultipleWindows(false)
                cacheMode = WebSettings.LOAD_DEFAULT
            }

            setBackgroundColor(android.graphics.Color.BLACK)
        }

        blackOverlay = View(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            visibility = View.VISIBLE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        rootLayout.addView(webView)
        rootLayout.addView(blackOverlay)

        setContentView(rootLayout)

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(
                view: WebView?,
                url: String?,
                favicon: android.graphics.Bitmap?
            ) {
                handler.removeCallbacks(hideOverlayRunnable)
                blackOverlay.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                handler.removeCallbacks(hideOverlayRunnable)
                handler.postDelayed(hideOverlayRunnable, 1000)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: android.webkit.WebResourceRequest?
            ): Boolean {
                val url = request?.url ?: return false
                return url.scheme != "https" && url.scheme != "http"
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(
                view: View?,
                callback: CustomViewCallback?
            ) {
                if (view == null) return
                customView = view
                customViewCallback = callback
                setContentView(view)
                setFullscreen()
            }

            override fun onHideCustomView() {
                customView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                setContentView(rootLayout)
                setFullscreen()
            }
        }

        // در هر اجرای برنامه، فایل تنظیمات دوباره خوانده می‌شود.
        loadConfigFile()
    }

    private fun setFullscreen() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
    }

    private fun loadConfigFile() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val savedUri = prefs.getString(CONFIG_URI_KEY, null)

        if (savedUri.isNullOrBlank()) {
            chooseConfigFile()
            return
        }

        readConfig(Uri.parse(savedUri), isBackPress = false)
    }

    private fun chooseConfigFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }

        try {
            startActivityForResult(intent, PICK_CONFIG_FILE)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "امکان باز کردن انتخاب‌گر فایل وجود ندارد.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode != PICK_CONFIG_FILE) return

        if (resultCode != RESULT_OK || data?.data == null) {
            Toast.makeText(
                this,
                "فایل تنظیمات انتخاب نشد.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val uri = data.data!!

        try {
            val readPermission =
                data.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION

            contentResolver.takePersistableUriPermission(
                uri,
                readPermission
            )

            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(CONFIG_URI_KEY, uri.toString())
                .apply()

            readConfig(uri, isBackPress = false)

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "دسترسی دائمی به فایل برقرار نشد. دوباره فایل را انتخاب کن.",
                Toast.LENGTH_LONG
            ).show()

            chooseConfigFile()
        }
    }

    /**
     * فایل تنظیمات را مستقیماً از حافظه می‌خواند (بدون کش) و آدرس داخل آن را لود می‌کند.
     *
     * @param isBackPress اگر true باشد (بک‌زدن)، در صورت خطا پنجره انتخاب فایل باز نمی‌شود
     *                    و به آخرین آدرس معتبر خوانده‌شده برمی‌گردد.
     */
    private fun readConfig(uri: Uri, isBackPress: Boolean) {
        Thread {
            try {
                // فایل در هر اجرا مستقیماً از حافظه خوانده می‌شود (بدون کش).
                val configText = contentResolver
                    .openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: throw Exception("فایل قابل خواندن نیست")

                val url = configText.trim()
                val parsedUrl = Uri.parse(url)

                if (
                    (parsedUrl.scheme != "https" && parsedUrl.scheme != "http") ||
                    parsedUrl.host.isNullOrBlank()
                ) {
                    throw Exception("آدرس داخل فایل معتبر نیست")
                }

                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        configUrl = url
                        handler.removeCallbacks(hideOverlayRunnable)
                        blackOverlay.visibility = View.VISIBLE
                        webView.loadUrl(url)
                    }
                }

            } catch (e: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread

                    if (isBackPress) {
                        // در بک‌زدن، اگر فایل خراب/غیرقابل‌خواندن بود،
                        // به آخرین آدرس معتبر خوانده‌شده برگرد.
                        val fallback = configUrl
                        if (!fallback.isNullOrBlank()) {
                            handler.removeCallbacks(hideOverlayRunnable)
                            blackOverlay.visibility = View.VISIBLE
                            webView.loadUrl(fallback)
                        } else {
                            blackOverlay.visibility = View.GONE
                            Toast.makeText(
                                this,
                                "خطا در خواندن config.txt",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } else {
                        Toast.makeText(
                            this,
                            "خطا در خواندن config.txt؛ لطفاً فایل را دوباره انتخاب کن.",
                            Toast.LENGTH_LONG
                        ).show()
                        chooseConfigFile()
                    }
                }
            }
        }.start()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        // اگر ویدیوی تمام‌صفحه در حال پخش است، ابتدا از آن خارج شو.
        if (customView != null) {
            customView = null
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            setContentView(rootLayout)
            setFullscreen()
            return
        }

        handler.removeCallbacks(hideOverlayRunnable)

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val savedUri = prefs.getString(CONFIG_URI_KEY, null)

        if (savedUri.isNullOrBlank()) {
            // اگر هنوز فایلی انتخاب نشده، انتخاب‌گر را باز کن.
            chooseConfigFile()
            return
        }

        // هر بار فایل دوباره خوانده می‌شود تا تغییرات نرم‌افزار دیگر اعمال شود (بدون کش).
        blackOverlay.visibility = View.VISIBLE
        readConfig(Uri.parse(savedUri), isBackPress = true)
    }

    override fun onDestroy() {
        handler.removeCallbacks(hideOverlayRunnable)

        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }

        super.onDestroy()
    }
}
