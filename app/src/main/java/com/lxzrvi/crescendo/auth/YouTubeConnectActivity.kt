package com.lxzrvi.crescendo.auth

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.lxzrvi.crescendo.data.YouTubeMusic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * "Connect YouTube Music": a plain Google sign-in page inside a WebView.
 *
 * When the user lands on music.youtube.com signed in, we read the session cookies
 * (SAPISID etc.) plus VISITOR_DATA / DATASYNC_ID from the page config and hand them to
 * [YouTubeMusic]. Nothing leaves the device – this is exactly what other free, open-source
 * YouTube Music clients do. No API key, no cost.
 */
class YouTubeConnectActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private var finishing = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val progress = ProgressBar(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { gravity = android.view.Gravity.CENTER }
        }
        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_DEFAULT
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                    progress.visibility = android.view.View.VISIBLE
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    // Keep everything inside this WebView (no external browser / intents).
                    val scheme = request.url.scheme
                    return !(scheme == "https" || scheme == "http")
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    progress.visibility = android.view.View.GONE
                    val uri = url?.toUri() ?: return
                    if (uri.scheme == "https" && uri.host == "music.youtube.com") tryCapture()
                }
            }
        }
        root.addView(webView)
        root.addView(progress)
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else {
                    setResult(RESULT_CANCELED)
                    finish()
                }
            }
        })

        webView.loadUrl(LOGIN_URL)
    }

    private fun tryCapture() {
        if (finishing) return
        val cookie = CookieManager.getInstance().getCookie("https://music.youtube.com") ?: return
        if (!cookie.contains("SAPISID=")) return // not signed in yet
        finishing = true
        lifecycleScope.launch {
            val visitor = withTimeoutOrNull(3_000) { readConfig("VISITOR_DATA") }
            val dataSync = withTimeoutOrNull(3_000) { readConfig("DATASYNC_ID") }
            val account = YouTubeMusic.connect(cookie, visitor, dataSync)
            if (account == null && !YouTubeMusic.isConnected) {
                finishing = false
                Toast.makeText(this@YouTubeConnectActivity, "Sign-in not complete yet", Toast.LENGTH_SHORT).show()
                return@launch
            }
            Toast.makeText(
                this@YouTubeConnectActivity,
                "Connected${account?.name?.let { " as $it" } ?: ""}",
                Toast.LENGTH_SHORT,
            ).show()
            setResult(RESULT_OK)
            finish()
        }
    }

    private suspend fun readConfig(key: String): String? {
        val result = CompletableDeferred<String?>()
        webView.evaluateJavascript(
            "window.location.origin === 'https://music.youtube.com' && window.yt && window.yt.config_ ? window.yt.config_.$key : null",
        ) { value ->
            result.complete(
                runCatching { (Json.parseToJsonElement(value) as? JsonPrimitive)?.contentOrNull }
                    .getOrNull()
                    ?.takeIf { it != "null" && it.isNotBlank() },
            )
        }
        return result.await()
    }

    override fun onDestroy() {
        webView.stopLoading()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val LOGIN_URL =
            "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"
    }
}
