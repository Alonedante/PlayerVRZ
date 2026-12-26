package io.playervrz.app.web

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import io.playervrz.app.PlayerVrzApp
import io.playervrz.app.ui.theme.PlayerVrzTheme
import io.playervrz.app.ui.theme.VrzBg
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WebPlayerActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var clearOnExit = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val extraUrl = intent.getStringExtra(EXTRA_URL)
        setContent {
            PlayerVrzTheme {
                val titleState = remember { mutableStateOf("Navegador de Vídeo") }
                Column(Modifier.fillMaxSize().background(VrzBg)) {
                    Row(
                        Modifier.fillMaxWidth().background(VrzSurface).padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = VrzText)
                            }
                            Text(titleState.value, color = VrzText, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row {
                            IconButton(onClick = { webView?.reload() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Recarregar", tint = VrzText)
                            }
                            IconButton(onClick = { wipeData() }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Limpar dados", tint = VrzText)
                            }
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                webChromeClient = object : WebChromeClient() {
                                    override fun onReceivedTitle(view: WebView?, title: String?) {
                                        if (!title.isNullOrBlank()) titleState.value = title
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView?, req: WebResourceRequest?): Boolean {
                                        val s = req?.url?.scheme?.lowercase() ?: return true
                                        return s != "http" && s != "https"
                                    }
                                }
                                webView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        lifecycleScope.launch {
            val s = (application as PlayerVrzApp).store.settingsFlow.first()
            clearOnExit = s.browserClearOnExit
            val startUrl = extraUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?: s.browserHomepage.ifBlank { "https://duckduckgo.com" }
            webView?.settings?.textZoom = s.browserTextZoom.coerceIn(50, 250)
            webView?.loadUrl(startUrl)
        }
    }

    private fun wipeData() {
        webView?.clearCache(true)
        webView?.clearHistory()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        if (clearOnExit) wipeData()
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URL = "extra_url"
        fun createIntent(context: Context, url: String? = null): Intent =
            Intent(context, WebPlayerActivity::class.java).apply {
                url?.let { putExtra(EXTRA_URL, it) }
            }
    }
}
