package io.playervrz.app.web

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Surface
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import io.playervrz.app.PlayerVrzApp
import io.playervrz.app.data.BrowserStore
import io.playervrz.app.data.PendingNavigation
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.ui.theme.PlayerVrzTheme
import io.playervrz.app.ui.theme.VrzDanger
import io.playervrz.app.ui.theme.VrzGreen
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzSurface2
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim
import io.playervrz.app.vr.VrPlayerActivity
import io.playervrz.app.vr.VrRenderConfig
import io.playervrz.app.vr.VrRoomGeometry
import io.playervrz.app.vr.VrShaderRenderer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.net.URLEncoder

/**
 * REAL Stereoscopic VR Web Browser ("Ver página em VR"):
 * - Renders a live Android WebView directly onto a curved 3D OpenGL ES screen inside a procedural cinema room
 * - Full two-pass Cardboard K1/K2/K3 optical lens distortion + chromatic aberration + head tracking
 * - Gaze raycast onto curved screen -> real pixel click injection + animated Gaze Fuse Dwell Click!
 * - Full AdBlockEngine protection (kills invisible overlays, blocks ad popups & asks before opening new pages!)
 * - In-VR floating toolbar: Back, Forward, Reload, Scroll Up/Down, Address Keyboard, Desktop/Mobile,
 *   Detected Video -> Open in VR Player, Lenses SBS vs 3D Fullscreen toggle, Continue in 2D!
 */
class VrBrowserActivity : ComponentActivity(), SensorEventListener {

    private val WEB_W = 1280
    private val WEB_H = 720
    private val PANEL_DIST = 4.5f
    private val PANEL_WIDTH = 6.4f
    private val PANEL_CURVE = 28f
    private val PANEL_CENTER_Y = 0.08f

    private lateinit var browserStore: BrowserStore
    private var renderer: VrShaderRenderer? = null
    private var glSurfaceView: GLSurfaceView? = null
    private var webSurface: Surface? = null
    private var webView: WebView? = null
    private var sensorManager: SensorManager? = null
    private var rotationSensor: Sensor? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var running = false

    private val settingsState = mutableStateOf(PlayerVrzSettings())
    private val splitStereoState = mutableStateOf(true)
    private val desktopModeState = mutableStateOf(true)
    private val urlState = mutableStateOf("https://duckduckgo.com")
    private val titleState = mutableStateOf("Navegador VR")
    private val blockedCountState = mutableIntStateOf(0)
    private val detectedVideoUrlState = mutableStateOf<String?>(null)
    private val showAddressDialog = mutableStateOf(false)
    private val addressInput = mutableStateOf("")
    private val pendingNavState = mutableStateOf<PendingNavigation?>(null)
    private val hudVisible = mutableStateOf(true)

    private val rotMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val lookVec = FloatArray(3)

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downTouchX = 0f
    private var downTouchY = 0f

    // Gaze fuse tracking
    private var lastGazeU = -1f
    private var lastGazeV = -1f
    private var gazeStableSinceMs = 0L
    private var gazeClickedThisHold = false

    private val drawFrameLoop = object : Runnable {
        override fun run() {
            if (!running) return
            drawWebViewToSurface()
            updateGazeFuse()
            mainHandler.postDelayed(this, 33L) // ~30 FPS crisp UI capture
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        browserStore = BrowserStore(this)

        val initialUrl = intent.getStringExtra(EXTRA_URL)?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        val vrRenderer = VrShaderRenderer { surfaceTexture ->
            surfaceTexture.setDefaultBufferSize(WEB_W, WEB_H)
            val surf = Surface(surfaceTexture)
            runOnUiThread {
                webSurface?.release()
                webSurface = surf
            }
        }
        renderer = vrRenderer

        // Offscreen-sized live WebView attached cleanly so animations, video, & JS run natively
        val wv = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(WEB_W, WEB_H)
            layout(0, 0, WEB_W, WEB_H)
            setBackgroundColor(AndroidColor.BLACK)
            configureWebView(this)
        }
        webView = wv

        val app = application as PlayerVrzApp
        lifecycleScope.launch {
            val s = app.store.settingsFlow.first()
            settingsState.value = s
            val start = initialUrl ?: s.browserHomepage.ifBlank { "https://duckduckgo.com" }
            urlState.value = start
            addressInput.value = start
            syncRenderer()
            wv.loadUrl(start)
        }

        setContent {
            val s = settingsState.value
            val split = splitStereoState.value
            val blocked = blockedCountState.intValue
            val videoUrl = detectedVideoUrlState.value

            PlayerVrzTheme(privateSession = s.privateSession) {
                val accent = MaterialTheme.colorScheme.primary
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    // Hidden host keeping WebView attached & ticking on Android compositor
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                alpha = 0.01f
                                addView(wv, FrameLayout.LayoutParams(WEB_W, WEB_H))
                            }
                        },
                        modifier = Modifier.size(1.dp)
                    )

                    // Primary VR OpenGL ES Surface
                    AndroidView(
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                setRenderer(vrRenderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                setOnTouchListener { _, ev -> handleGlTouch(ev) }
                                glSurfaceView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (split) {
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .width(1.dp)
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.22f))
                        )
                    }

                    // Toggleable compact VR Browser Floating Control Bar
                    AnimatedVisibility(
                        visible = hudVisible.value,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp, start = 12.dp, end = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = VrzSurface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, VrzOutline)
                        ) {
                            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(titleState.value, color = VrzText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(150.dp))
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = if (blocked > 0) VrzGreen else accent, modifier = Modifier.size(14.dp))
                                    Text("$blocked", color = VrzGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    if (videoUrl != null) {
                                        FilterChip(
                                            selected = true,
                                            onClick = {
                                                startActivity(VrPlayerActivity.createIntent(this@VrBrowserActivity, videoUrl, titleState.value, vrSplit = split))
                                            },
                                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                            label = { Text("Vídeo em VR", fontSize = 10.sp) },
                                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary)
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    FilterChip(
                                        selected = split,
                                        onClick = { splitStereoState.value = !split; syncRenderer() },
                                        label = { Text(if (split) "Lentes SBS" else "Tela 3D", fontSize = 10.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            containerColor = VrzSurface2,
                                            labelColor = VrzText
                                        )
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(onClick = { if (wv.canGoBack()) wv.goBack() }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = VrzText, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { if (wv.canGoForward()) wv.goForward() }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Avançar", tint = VrzText, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { wv.reload() }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Recarregar", tint = VrzText, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { wv.scrollBy(0, -320) }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Rolar acima", tint = VrzText, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { wv.scrollBy(0, 320) }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Rolar abaixo", tint = VrzText, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { addressInput.value = urlState.value; showAddressDialog.value = true }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.Keyboard, contentDescription = "Endereço", tint = accent, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = {
                                        desktopModeState.value = !desktopModeState.value
                                        wv.settings.userAgentString = if (desktopModeState.value) DESKTOP_UA else null
                                        wv.reload()
                                    }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.DesktopWindows, contentDescription = "Desktop", tint = if (desktopModeState.value) accent else VrzTextDim, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { vrRenderer.recenter() }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Centralizar", tint = VrzText, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = {
                                        startActivity(WebPlayerActivity.createIntent(this@VrBrowserActivity, urlState.value))
                                        finish()
                                    }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Continuar em 2D", tint = VrzText, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { finish() }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Sair", tint = VrzDanger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Show compact floating button when toolbar hidden
                    if (!hudVisible.value) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VrzSurface.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, VrzOutline),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .clickable { hudVisible.value = true }
                        ) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                Text("Menu VR", color = VrzText, fontSize = 11.sp)
                            }
                        }
                    }

                    // VR Address / Search Dialog
                    if (showAddressDialog.value) {
                        AlertDialog(
                            onDismissRequest = { showAddressDialog.value = false },
                            containerColor = VrzSurface,
                            title = { Text("Endereço ou busca (VR)", color = VrzText) },
                            text = {
                                OutlinedTextField(
                                    value = addressInput.value,
                                    onValueChange = { addressInput.value = it },
                                    singleLine = true,
                                    placeholder = { Text("https:// ou termo de busca") },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(onGo = {
                                        navigate(addressInput.value)
                                        showAddressDialog.value = false
                                    }),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            confirmButton = {
                                Button(onClick = {
                                    navigate(addressInput.value)
                                    showAddressDialog.value = false
                                }) { Text("Ir") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showAddressDialog.value = false }) { Text("Cancelar", color = VrzTextDim) }
                            }
                        )
                    }

                    // Popup / Redirect Confirmation inside VR Browser!
                    pendingNavState.value?.let { req ->
                        AlertDialog(
                            onDismissRequest = { pendingNavState.value = null },
                            containerColor = VrzSurface,
                            title = { Text(if (req.likelyAd) "Anúncio / popup bloqueado" else "Abrir nova página?", color = VrzText) },
                            text = { Text("${req.reason}\n${req.url.take(150)}", color = VrzTextDim, fontSize = 12.sp) },
                            confirmButton = {
                                Button(onClick = {
                                    val u = req.url
                                    pendingNavState.value = null
                                    webView?.loadUrl(u)
                                }) { Text("Abrir") }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingNavState.value = null }) { Text("Bloquear", color = VrzTextDim) }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun drawWebViewToSurface() {
        val wv = webView ?: return
        val surf = webSurface ?: return
        if (!surf.isValid) return
        try {
            val canvas = surf.lockHardwareCanvas()
            try {
                canvas.drawColor(AndroidColor.rgb(15, 18, 24))
                canvas.save()
                canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
                wv.draw(canvas)
                canvas.restore()
            } finally {
                surf.unlockCanvasAndPost(canvas)
            }
        } catch (_: Throwable) {
            // Safe software canvas fallback on exotic GPU drivers
            runCatching {
                val canvas = surf.lockCanvas(null)
                try {
                    canvas.drawColor(AndroidColor.rgb(15, 18, 24))
                    canvas.save()
                    canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
                    wv.draw(canvas)
                    canvas.restore()
                } finally {
                    surf.unlockCanvasAndPost(canvas)
                }
            }
        }
    }

    private fun updateGazeFuse() {
        val r = renderer ?: return
        r.getLookDirection(lookVec)
        val hit = VrRoomGeometry.raycastCurvedPanel(
            dx = lookVec[0], dy = lookVec[1], dz = lookVec[2],
            distanceM = PANEL_DIST, widthM = PANEL_WIDTH, aspect = WEB_W.toFloat() / WEB_H.toFloat(),
            curvatureDeg = PANEL_CURVE, centerY = PANEL_CENTER_Y
        )

        val s = settingsState.value
        if (hit == null) {
            lastGazeU = -1f
            gazeStableSinceMs = 0L
            gazeClickedThisHold = false
            updateGazeUi(0f, false)
            return
        }

        val (u, v) = hit
        if (!s.useFuseGaze) {
            updateGazeUi(0f, true)
            return
        }

        val moved = kotlin.math.abs(u - lastGazeU) > 0.025f || kotlin.math.abs(v - lastGazeV) > 0.035f
        val now = SystemClock.uptimeMillis()
        if (moved || lastGazeU < 0f) {
            lastGazeU = u
            lastGazeV = v
            gazeStableSinceMs = now
            gazeClickedThisHold = false
            updateGazeUi(0f, true)
        } else if (!gazeClickedThisHold) {
            val timeout = s.fuseTimeoutMs.coerceIn(700, 3000).toFloat()
            val progress = ((now - gazeStableSinceMs) / timeout).coerceIn(0f, 1f)
            updateGazeUi(progress, true)
            if (progress >= 1f) {
                gazeClickedThisHold = true
                dispatchClickAtUv(u, v)
            }
        }
    }

    private fun updateGazeUi(progress: Float, onHit: Boolean) {
        val cur = renderer?.config ?: return
        if (kotlin.math.abs(cur.gazeProgress - progress) > 0.02f || cur.showGazeOnHit != onHit) {
            renderer?.config = cur.copy(gazeProgress = progress, showGazeOnHit = onHit)
        }
    }

    private fun dispatchClickAtUv(u: Float, v: Float) {
        val wv = webView ?: return
        val px = (u * WEB_W).coerceIn(0f, (WEB_W - 1).toFloat())
        val py = (v * WEB_H).coerceIn(0f, (WEB_H - 1).toFloat())
        val now = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, px, py, 0)
        val up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, px, py, 0)
        wv.dispatchTouchEvent(down)
        wv.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
    }

    private fun handleGlTouch(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downTouchX = ev.x; downTouchY = ev.y
                lastTouchX = ev.x; lastTouchY = ev.y
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - lastTouchX
                val dy = ev.y - lastTouchY
                lastTouchX = ev.x; lastTouchY = ev.y
                renderer?.addTouchDrag(dx * 0.14f, dy * 0.10f)
            }
            MotionEvent.ACTION_UP -> {
                val moved = kotlin.math.hypot((ev.x - downTouchX).toDouble(), (ev.y - downTouchY).toDouble())
                if (moved < 18.0) {
                    // Tap clicks where the user is looking on the virtual screen, or toggles toolbar!
                    renderer?.getLookDirection(lookVec)
                    val hit = VrRoomGeometry.raycastCurvedPanel(
                        lookVec[0], lookVec[1], lookVec[2],
                        PANEL_DIST, PANEL_WIDTH, WEB_W.toFloat() / WEB_H.toFloat(), PANEL_CURVE, PANEL_CENTER_Y
                    )
                    if (hit != null && !hudVisible.value) {
                        dispatchClickAtUv(hit.first, hit.second)
                    } else {
                        hudVisible.value = !hudVisible.value
                    }
                }
            }
        }
        return true
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(wv: WebView) {
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, false)
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = false
            useWideViewPort = true
            loadWithOverviewMode = true
            userAgentString = if (desktopModeState.value) DESKTOP_UA else null
        }

        wv.addJavascriptInterface(object {
            @JavascriptInterface
            fun onPopupRequest(targetUrl: String) {
                runOnUiThread {
                    if (targetUrl.isBlank()) return@runOnUiThread
                    val ad = AdBlockEngine.isLikelyAdUrl(targetUrl, urlState.value, settingsState.value.adBlockLevel)
                    if (ad) {
                        blockedCountState.intValue += 1
                    } else {
                        pendingNavState.value = PendingNavigation(targetUrl, "A página tentou abrir outra janela.", false, true)
                    }
                }
            }

            @JavascriptInterface
            fun onOverlayKilled(count: Int) {
                runOnUiThread { blockedCountState.intValue += count }
            }

            @JavascriptInterface
            fun onVideoFound(streamUrl: String, label: String) {
                runOnUiThread {
                    detectedVideoUrlState.value = streamUrl
                    if (label.isNotBlank()) titleState.value = label
                }
            }
        }, "PlayerVrzBridge")

        wv.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (url != null) {
                    urlState.value = url
                    blockedCountState.intValue = 0
                    detectedVideoUrlState.value = null
                    browserStore.recordVisitedHost(AdBlockEngine.extractHost(url), settingsState.value.privateSession)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val host = AdBlockEngine.extractHost(url)
                val js = AdBlockEngine.buildInjectedScript(
                    level = settingsState.value.adBlockLevel,
                    sitePaused = browserStore.isHostAdBlockPaused(host),
                    darkenPages = settingsState.value.browserDarkenPages,
                    findStreams = true
                )
                view?.evaluateJavascript(js, null)
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                val host = AdBlockEngine.extractHost(urlState.value)
                if (!browserStore.isHostAdBlockPaused(host) && AdBlockEngine.isLikelyAdUrl(reqUrl, urlState.value, settingsState.value.adBlockLevel)) {
                    runOnUiThread { blockedCountState.intValue += 1 }
                    return AdBlockEngine.emptyResponse()
                }
                if (AdBlockEngine.isLikelyStreamUrl(reqUrl)) {
                    runOnUiThread { detectedVideoUrlState.value = reqUrl }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return true
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (scheme != "http" && scheme != "https") return true
                val targetUrl = uri.toString()
                if (AdBlockEngine.isLikelyAdUrl(targetUrl, urlState.value, settingsState.value.adBlockLevel)) {
                    blockedCountState.intValue += 1
                    Toast.makeText(this@VrBrowserActivity, "Redirecionamento de anúncio bloqueado", Toast.LENGTH_SHORT).show()
                    return true
                }
                return false
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) titleState.value = title
            }

            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
                val extra = view?.hitTestResult?.extra.orEmpty()
                if (extra.startsWith("http")) {
                    if (AdBlockEngine.isLikelyAdUrl(extra, urlState.value, settingsState.value.adBlockLevel)) {
                        blockedCountState.intValue += 1
                    } else {
                        pendingNavState.value = PendingNavigation(extra, "Abrir popup / nova página?", false, true)
                    }
                }
                return false
            }
        }
    }

    private fun navigate(raw: String) {
        val t = raw.trim()
        if (t.isBlank()) return
        val dest = when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            t.contains(".") && !t.contains(" ") -> "https://$t"
            else -> "https://duckduckgo.com/?q=${URLEncoder.encode(t, "UTF-8")}"
        }
        webView?.loadUrl(dest)
    }

    private fun syncRenderer() {
        renderer?.config = VrRenderConfig(
            settings = settingsState.value,
            splitStereo = splitStereoState.value,
            videoAspect = WEB_W.toFloat() / WEB_H.toFloat(),
            browserMode = true,
            browserCenterY = PANEL_CENTER_Y,
            browserWidthM = PANEL_WIDTH,
            browserDistanceM = PANEL_DIST,
            browserCurveDeg = PANEL_CURVE
        )
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor == null) return
        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
        val rot = display?.rotation ?: Surface.ROTATION_90
        when (rot) {
            Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(rotMatrix, SensorManager.AXIS_Z, SensorManager.AXIS_MINUS_X, remappedMatrix)
            Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(rotMatrix, SensorManager.AXIS_MINUS_Z, SensorManager.AXIS_X, remappedMatrix)
            else -> System.arraycopy(rotMatrix, 0, remappedMatrix, 0, 9)
        }
        SensorManager.getOrientation(remappedMatrix, orientationAngles)
        renderer?.setHeadAngles(
            Math.toDegrees(orientationAngles[0].toDouble()).toFloat(),
            Math.toDegrees(orientationAngles[1].toDouble()).toFloat(),
            Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onResume() {
        super.onResume()
        running = true
        glSurfaceView?.onResume()
        rotationSensor?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        mainHandler.post(drawFrameLoop)
    }

    override fun onPause() {
        running = false
        mainHandler.removeCallbacks(drawFrameLoop)
        rotationSensor?.let { sensorManager?.unregisterListener(this, it) }
        glSurfaceView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        running = false
        mainHandler.removeCallbacks(drawFrameLoop)
        webSurface?.release()
        webSurface = null
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    companion object {
        const val EXTRA_URL = "vr_web_url"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

        fun createIntent(context: Context, url: String? = null): Intent =
            Intent(context, VrBrowserActivity::class.java).apply {
                url?.let { putExtra(EXTRA_URL, it) }
            }
    }
}
