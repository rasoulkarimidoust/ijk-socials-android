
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
        private const val HOME_URL = "https://socials.ijk.ir/"
    }

    private lateinit var webView: WebView
    private lateinit var rootLayout: FrameLayout
    private lateinit var blackOverlay: View

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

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

                // فایل تنظیمات جداگانه و بدون ذخیره‌سازی محتوای آن خوانده می‌شود.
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

                // لینک‌های HTTP و HTTPS داخل برنامه باز می‌شوند.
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

        readConfig(Uri.parse(savedUri))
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

            readConfig(uri)

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "دسترسی دائمی به فایل برقرار نشد. دوباره فایل را انتخاب کن.",
                Toast.LENGTH_LONG
            ).show()

            chooseConfigFile()
        }
    }

    private fun readConfig(uri: Uri) {
        Thread {
            try {
                // فایل در هر اجرا مستقیماً از حافظه خوانده می‌شود.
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
                        handler.removeCallbacks(hideOverlayRunnable)
                        blackOverlay.visibility = View.VISIBLE
                        webView.loadUrl(url)
                    }
                }

            } catch (e: Exception) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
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
        if (customView != null) {
            customView = null
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            setContentView(rootLayout)
            setFullscreen()
        } else {
            handler.removeCallbacks(hideOverlayRunnable)
            blackOverlay.visibility = View.VISIBLE
            webView.loadUrl(HOME_URL)
        }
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
