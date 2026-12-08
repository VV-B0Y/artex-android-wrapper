package com.rm12.artex

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var splashLayout: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var retryButton: Button
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val artexUrl = "http://127.0.0.1:8787"

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        filePathCallback?.onReceiveValue(uris)
        filePathCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0B0F17"))
        }

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0F17"))
            visibility = View.GONE
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_DEFAULT
            }
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cm.setAcceptThirdPartyCookies(this, true)

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    CookieManager.getInstance().flush()
                    splashLayout.visibility = View.GONE
                    webView.visibility = View.VISIBLE
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        showError("ARTEX backend offline (${error?.description ?: "connection failed"})")
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    this@MainActivity.filePathCallback?.onReceiveValue(null)
                    this@MainActivity.filePathCallback = filePathCallback
                    return try {
                        val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        }
                        fileChooserLauncher.launch(intent)
                        true
                    } catch (_: Exception) {
                        this@MainActivity.filePathCallback = null
                        false
                    }
                }
            }
        }

        splashLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
            setBackgroundColor(Color.parseColor("#0B0F17"))
        }

        val title = TextView(this).apply {
            text = "ARTEX"
            textSize = 32f
            setTextColor(Color.parseColor("#F8FAFC"))
            gravity = Gravity.CENTER
        }

        val spinner = ProgressBar(this).apply {
            isIndeterminate = true
            setPadding(0, 36, 0, 24)
        }

        statusText = TextView(this).apply {
            text = "Connecting to ARTEX backend..."
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
        }

        retryButton = Button(this).apply {
            text = "Start / Retry ARTEX"
            visibility = View.GONE
            setOnClickListener { ensureBackendAndLoad() }
        }

        splashLayout.addView(title)
        splashLayout.addView(spinner)
        splashLayout.addView(statusText)
        splashLayout.addView(retryButton)

        root.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        root.addView(
            splashLayout,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.visibility == View.VISIBLE && webView.canGoBack()) {
                    webView.goBack()
                } else {
                    moveTaskToBack(true)
                }
            }
        })

        ensureBackendAndLoad()
    }

    private fun isBackendUp(): Boolean {
        return try {
            val conn = URL(artexUrl).openConnection() as HttpURLConnection
            conn.connectTimeout = 1000
            conn.readTimeout = 1000
            conn.requestMethod = "GET"
            val code = conn.responseCode
            conn.disconnect()
            code in 200..499
        } catch (_: Exception) {
            false
        }
    }

    private fun showError(msg: String) {
        runOnUiThread {
            webView.visibility = View.GONE
            splashLayout.visibility = View.VISIBLE
            statusText.text = msg
            retryButton.visibility = View.VISIBLE
        }
    }

    private fun ensureBackendAndLoad() {
        runOnUiThread {
            retryButton.visibility = View.GONE
            splashLayout.visibility = View.VISIBLE
            statusText.text = "Checking ARTEX backend..."
        }

        thread {
            if (!isBackendUp()) {
                runOnUiThread { statusText.text = "Starting ARTEX & Postgres via root..." }
                try {
                    val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "/data/adb/ksu/bin/artex-start"))
                    proc.waitFor()
                } catch (_: Exception) {
                }

                var ready = false
                for (i in 0 until 15) {
                    if (isBackendUp()) {
                        ready = true
                        break
                    }
                    Thread.sleep(500)
                }
                if (!ready) {
                    showError("Could not start ARTEX.\nMake sure root is active, then tap Retry.")
                    return@thread
                }
            }
            runOnUiThread {
                statusText.text = "Loading ARTEX..."
                webView.loadUrl(artexUrl)
            }
        }
    }
}
