package io.playervrz.app.web

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.SurfaceTexture
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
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
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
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
import io.playervrz.app.data.HeadsetProfile
import io.playervrz.app.data.PendingNavigation
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.player.StreamDataSourceFactory
import io.playervrz.app.ui.theme.PlayerVrzTheme
import io.playervrz.app.ui.theme.VrzDanger
import io.playervrz.app.ui.theme.VrzGreen
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzSurface2
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim
import io.playervrz.app.vr.SiteVrLensCalibrationPanel
import io.playervrz.app.vr.SiteVrLensConfig
import io.playervrz.app.vr.SiteVrLensMaskView
import io.playervrz.app.vr.SiteVrLensRenderer
import io.playervrz.app.vr.VrBrowserHud
import io.playervrz.app.vr.VrFloatingKeyboard
import io.playervrz.app.vr.VrPlayerActivity
import io.playervrz.app.vr.VrRenderConfig
import io.playervrz.app.vr.VrRoomGeometry
import io.playervrz.app.vr.VrShaderRenderer
import io.playervrz.app.vr.VrTopRecenterButton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Flicker-Free Stereoscopic VR Web Browser:
 * - Captures live WebView into double-buffered ARGB_8888 Bitmap -> GL_TEXTURE_2D (ZERO SurfaceTexture tile drops or dark-grey flashing!)
 * - Proper 24-bit depth buffer + 3D curved cinema screen + Cardboard K1/K2/K3 distortion
 * - Full AdBlockEngine protection (early onPageCommitVisible injection, WebViewTransport popup trap,
 *   invisible clickjack overlay killer, redirect guard, pre-roll ad video filter!)
 */
class VrBrowserActivity : ComponentActivity(), SensorEventListener {

    private val WEB_W = 1280
    private val WEB_H = 720
    private val PANEL_DIST = 4.6f
    private val PANEL_WIDTH = 6.5f
    private val PANEL_CURVE = 24f
    private val PANEL_CENTER_Y = 0.08f

    private lateinit var browserStore: BrowserStore
    private var renderer: VrShaderRenderer? = null
    private var glSurfaceView: GLSurfaceView? = null
    private var webView: WebView? = null
    private var sensorManager: SensorManager? = null
    private var rotationSensor: Sensor? = null

    // Hardware VirtualDisplay + Presentation pipeline (renders live HTML5 <video> at 60 FPS in VR!)
    private var displayManager: DisplayManager? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var webSurface: Surface? = null
    private var webPresentation: WebVrPresentation? = null
    private var mainVrSurfaceTexture: SurfaceTexture? = null
    private var fallbackContainer: FrameLayout? = null
    @Volatile private var useOesVirtualDisplay = false

    // Double-buffered fallback bitmaps used ONLY if VirtualDisplay is unavailable
    private val frameA: Bitmap = Bitmap.createBitmap(WEB_W, WEB_H, Bitmap.Config.ARGB_8888)
    private val frameB: Bitmap = Bitmap.createBitmap(WEB_W, WEB_H, Bitmap.Config.ARGB_8888)
    private var canvasA: Canvas = Canvas(frameA)
    private var canvasB: Canvas = Canvas(frameB)
    private var useBufferA = true

    private val mainHandler = Handler(Looper.getMainLooper())
    private var running = false

    private val settingsState = mutableStateOf(PlayerVrzSettings())
    private val splitStereoState = mutableStateOf(true)
    private val desktopModeState = mutableStateOf(true)
    private val urlState = mutableStateOf("https://duckduckgo.com")
    private val titleState = mutableStateOf("Navegador VR")
    private val blockedCountState = mutableIntStateOf(0)
    private val detectedVideoUrlState = mutableStateOf<String?>(null)
    @Volatile private var detectedVideoForceHls = false
    @Volatile private var detectedVideoHeaders: Map<String, String> = emptyMap()
    @Volatile private var currentUserAgent: String = StreamDataSourceFactory.DEFAULT_MOBILE_UA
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

    private var lastGazeU = -1f
    private var lastGazeV = -1f
    private var gazeStableSinceMs = 0L
    private var gazeClickedThisHold = false

    // 3D Curved Floating HUD (shared 1024x460 texture for DOCK, KEYBOARD, POPUP_CONFIRM & VIDEO_CHOICE!)
    private enum class BrowserHudMode { DOCK, KEYBOARD, POPUP_CONFIRM, VIDEO_CHOICE }

    private val KB_DIST = 4.05f
    private val KB_WIDTH = 5.1f
    private val KB_CENTER_Y = -1.62f
    private val KB_CURVE_DEG = 24f
    private val DOCK_DIST = 4.30f
    private val DOCK_WIDTH = 5.45f
    private val DOCK_CENTER_Y = -2.18f
    private val DOCK_CURVE_DEG = 22f
    private val DIALOG_DIST = 3.95f
    private val DIALOG_WIDTH = 4.75f
    private val DIALOG_CENTER_Y = -0.04f
    private val DIALOG_CURVE_DEG = 16f
    private val KB_ASPECT = VrFloatingKeyboard.TEX_W.toFloat() / VrFloatingKeyboard.TEX_H.toFloat()
    private val kbBitmapA: Bitmap = Bitmap.createBitmap(VrFloatingKeyboard.TEX_W, VrFloatingKeyboard.TEX_H, Bitmap.Config.ARGB_8888)
    private val kbBitmapB: Bitmap = Bitmap.createBitmap(VrFloatingKeyboard.TEX_W, VrFloatingKeyboard.TEX_H, Bitmap.Config.ARGB_8888)
    private var useKbBufferA = true
    private var hudMode = BrowserHudMode.DOCK
    private var kbText = ""
    private var kbModeUrl = false
    private var kbShift = false
    private var kbSymbols = false
    private var kbHoveredHit: VrFloatingKeyboard.HitResult? = null
    private var kbHoveredId = ""
    private var kbGazeSinceMs = 0L
    private var kbClickedThisHold = false
    private var lastKbSignature = ""

    // 3D Dock & In-VR Dialog / Site-VR mode state
    private val siteVrAvailableState = mutableStateOf(false)
    private var siteVrLabel = "Modo VR do site"
    private var siteVrPromptedThisPage = false
    private var sitePlayerExpanded = false
    private var noticeText = ""
    private var noticeUntilMs = 0L
    private var dockHoveredHit: VrBrowserHud.DockHit? = null
    private var dockHoveredKey = ""
    private var dockHoveredTooltip = ""
    private var dockGazeSinceMs = 0L
    private var dockClickedThisHold = false
    private var dialogHoveredHit: VrBrowserHud.DialogHit? = null
    private var dialogHoveredKey = ""
    private var dialogGazeSinceMs = 0L
    private var dialogClickedThisHold = false

    // WebXR / WebVR / DeviceOrientation & Direct Site-VR Passthrough state
    @Volatile private var siteXrConsumerActive = false
    @Volatile private var siteXrSessionActive = false
    @Volatile private var lastXrYawDeg = 0f
    @Volatile private var lastXrPitchDeg = 0f
    @Volatile private var lastXrRollDeg = 0f
    @Volatile private var passthroughYawOffset = 0f
    @Volatile private var passthroughPitchOffset = 0f
    private val siteVrPassthroughState = mutableStateOf(false)
    private val siteVrLensEnabledState = mutableStateOf(false)
    private val siteVrLensBridgePct = mutableStateOf(SiteVrLensConfig.DEFAULT_BRIDGE_PERCENT)
    private val siteVrLensSbsMode = mutableStateOf(true)
    private val showSiteLensCalibration = mutableStateOf(false)
    private var enteredPassthroughFromXr = false
    private var passthroughContainer: FrameLayout? = null
    private var siteLensGlView: GLSurfaceView? = null
    private var siteLensRenderer: SiteVrLensRenderer? = null
    private var siteLensMaskView: SiteVrLensMaskView? = null
    private var siteLensSurfaceTexture: SurfaceTexture? = null
    private var siteLensVirtualDisplay: VirtualDisplay? = null
    private var siteLensSurface: Surface? = null
    private var siteLensPresentation: WebVrPresentation? = null
    private var siteLensW = 1920
    private var siteLensH = 1080
    private val useGlSiteLensState = mutableStateOf(false)
    private var siteLensDownTimeMs = 0L
    private var lastSiteLensU = 0.5f
    private var lastSiteLensV = 0.5f
    private var customVideoView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var lensesAutoEnabledByFullscreen = false

    // Fixed upper-view 3D "Centralizar" button (always reachable, even if turned backwards!)
    private val topBarBitmapA: Bitmap = Bitmap.createBitmap(VrTopRecenterButton.TEX_W, VrTopRecenterButton.TEX_H, Bitmap.Config.ARGB_8888)
    private val topBarBitmapB: Bitmap = Bitmap.createBitmap(VrTopRecenterButton.TEX_W, VrTopRecenterButton.TEX_H, Bitmap.Config.ARGB_8888)
    private var useTopBarBufferA = true
    private var topBarHovered = false
    private var topBarGazeSinceMs = 0L
    private var topBarCooldownUntilMs = 0L
    private var topBarJustCenteredUntilMs = 0L
    private var lastTopBarSignature = ""

    private val drawFrameLoop = object : Runnable {
        override fun run() {
            if (!running) return
            if (!siteVrPassthroughState.value) {
                if (!useOesVirtualDisplay) {
                    captureWebViewBitmap()
                }
                updateGazeFuse()
            }
            if (siteVrPassthroughState.value || siteXrConsumerActive || siteXrSessionActive) {
                if (siteVrPassthroughState.value) {
                    WebXrCompatBridge.pushHeadPose(
                        webView,
                        yawDeg = lastXrYawDeg - passthroughYawOffset,
                        pitchDeg = lastXrPitchDeg - passthroughPitchOffset,
                        rollDeg = lastXrRollDeg
                    )
                } else {
                    val r = renderer
                    if (r != null) {
                        WebXrCompatBridge.pushHeadPose(
                            webView,
                            yawDeg = r.getLookYawDeg(),
                            pitchDeg = r.getLookPitchDeg(),
                            rollDeg = lastXrRollDeg
                        )
                    }
                }
            }
            mainHandler.postDelayed(this, if (useOesVirtualDisplay || siteVrPassthroughState.value) 32L else 40L)
        }
    }

    private class WebVrPresentation(
        outerContext: Context,
        display: Display,
        private val targetWebView: WebView,
        private val w: Int,
        private val h: Int
    ) : Presentation(outerContext, display) {
        var rootContainer: FrameLayout? = null

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            window?.addFlags(
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            )
            val root = FrameLayout(context).apply {
                setBackgroundColor(AndroidColor.rgb(15, 18, 24))
            }
            rootContainer = root
            (targetWebView.parent as? FrameLayout)?.removeView(targetWebView)
            targetWebView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            root.addView(targetWebView, FrameLayout.LayoutParams(w, h))
            setContentView(root, FrameLayout.LayoutParams(w, h))
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        browserStore = BrowserStore(this)
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        siteVrLensBridgePct.value = SiteVrLensConfig.loadBridgePercent(this)
        siteVrLensSbsMode.value = SiteVrLensConfig.loadSbsMode(this)

        val initialUrl = intent.getStringExtra(EXTRA_URL)?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        val wv = WebView(this).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            layoutParams = FrameLayout.LayoutParams(WEB_W, WEB_H)
            measure(
                View.MeasureSpec.makeMeasureSpec(WEB_W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(WEB_H, View.MeasureSpec.EXACTLY)
            )
            layout(0, 0, WEB_W, WEB_H)
            setBackgroundColor(AndroidColor.rgb(15, 18, 24))
            configureWebView(this)
        }
        webView = wv

        val vrRenderer = VrShaderRenderer { surfaceTexture ->
            runOnUiThread {
                mainVrSurfaceTexture = surfaceTexture
                if (!isFinishing && !isDestroyed && !siteVrPassthroughState.value) {
                    attachWebViewToVirtualDisplay(surfaceTexture)
                }
            }
        }
        renderer = vrRenderer

        val lensRenderer = SiteVrLensRenderer { surfaceTexture ->
            runOnUiThread {
                siteLensSurfaceTexture = surfaceTexture
                if (!isFinishing && !isDestroyed && siteVrPassthroughState.value && siteVrLensEnabledState.value) {
                    attachWebViewToSiteLensDisplay(surfaceTexture)
                }
            }
        }.also {
            it.config = currentSiteVrLensConfig()
        }
        siteLensRenderer = lensRenderer

        val app = application as PlayerVrzApp
        lifecycleScope.launch {
            val s = app.store.settingsFlow.first()
            settingsState.value = s
            val start = initialUrl ?: s.browserHomepage.ifBlank { "https://duckduckgo.com" }
            urlState.value = start
            addressInput.value = start
            syncRenderer()
            renderActiveHud(force = true)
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
                    // Offscreen fallback container (only receives WebView if VirtualDisplay is unavailable)
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                translationX = -8000f
                                fallbackContainer = this
                            }
                        },
                        modifier = Modifier.size(width = 1280.dp, height = 720.dp)
                    )

                    // Primary OpenGL ES VR Surface with 24-bit depth buffer
                    AndroidView(
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                setEGLConfigChooser(8, 8, 8, 8, 24, 0)
                                setRenderer(vrRenderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                setOnTouchListener { _, ev -> handleGlTouch(ev) }
                                glSurfaceView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Direct fullscreen Site-VR Passthrough container (used by AstalaVR, DeoVR, WebXR & site-owned VR players!)
                    val passthroughActive = siteVrPassthroughState.value
                    val lensActive = siteVrLensEnabledState.value
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                setBackgroundColor(AndroidColor.BLACK)
                                visibility = View.GONE
                                passthroughContainer = this
                            }
                        },
                        update = { container ->
                            container.visibility = if (passthroughActive) View.VISIBLE else View.GONE
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Hardware GPU barrel-distorted optical lens layer for Site-VR Passthrough
                    val glLensReady = useGlSiteLensState.value
                    AndroidView(
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                                setRenderer(lensRenderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                setOnTouchListener { _, ev -> handleSiteLensTouch(ev) }
                                visibility = View.GONE
                                siteLensGlView = this
                            }
                        },
                        update = { view ->
                            view.visibility = when {
                                passthroughActive && lensActive && glLensReady -> View.VISIBLE
                                passthroughActive && lensActive -> View.INVISIBLE
                                else -> View.GONE
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Non-interactive OLED black rounded lens contour + center nose-bridge mask fallback
                    AndroidView(
                        factory = { ctx ->
                            SiteVrLensMaskView(ctx).apply {
                                updateConfig(currentSiteVrLensConfig())
                                visibility = View.GONE
                                siteLensMaskView = this
                            }
                        },
                        update = { mask ->
                            mask.updateConfig(currentSiteVrLensConfig())
                            mask.visibility = if (passthroughActive && lensActive && !glLensReady) View.VISIBLE else View.GONE
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (passthroughActive) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.56f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clickable { exitSiteVrPassthrough(endSiteXr = true) }
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Voltar ao PlayerVRZ", tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("PlayerVRZ", color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (lensActive) accent.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.56f),
                                border = BorderStroke(1.dp, if (lensActive) accent else Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier.clickable { setSiteVrLensEnabled(!lensActive) }
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = "Lentes VR", tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text(if (lensActive) "Lentes ON" else "Lentes VR", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }

                            if (lensActive) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (showSiteLensCalibration.value) accent.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.56f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                    modifier = Modifier.clickable { showSiteLensCalibration.value = !showSiteLensCalibration.value }
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Tune, contentDescription = "Ajustar lentes", tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text("Ajustar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }

                        if (showSiteLensCalibration.value) {
                            SiteVrLensCalibrationPanel(
                                settings = settingsState.value,
                                bridgePercent = siteVrLensBridgePct.value,
                                sbsMode = siteVrLensSbsMode.value,
                                showSbsToggle = true,
                                onSelectPreset = { preset -> applyHeadsetPresetLive(preset) },
                                onUpdateSettings = { updated -> updateSiteLensSettingsLive(updated) },
                                onBridgeChange = { pct ->
                                    siteVrLensBridgePct.value = pct
                                    SiteVrLensConfig.saveBridgePercent(this@VrBrowserActivity, pct)
                                    syncSiteVrLensConfig()
                                },
                                onSbsModeChange = { sbs ->
                                    siteVrLensSbsMode.value = sbs
                                    SiteVrLensConfig.saveSbsMode(this@VrBrowserActivity, sbs)
                                    syncSiteVrLensConfig()
                                    WebXrCompatBridge.pushStereoSplit(webView, sbs)
                                },
                                onReset = { resetSiteLensDefaults() },
                                onClose = { showSiteLensCalibration.value = false },
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }

                    // Pure OLED VR Goggles mode (split == true && !passthroughActive):
                    // 100% of notifications, popup confirmations, site-VR prompts, scrolling/nav controls,
                    // keyboard, and top "Centralizar" button render INSIDE the 3D OpenGL stereo pass!
                    // Flat 2D Compose overlays are shown ONLY in non-stereo Magic Window mode (!split && !passthroughActive).

                    if (!split && !passthroughActive) {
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(titleState.value, color = VrzText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(150.dp))
                                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = if (blocked > 0) VrzGreen else accent, modifier = Modifier.size(14.dp))
                                        Text("$blocked", color = VrzGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        if (videoUrl != null) {
                                            FilterChip(
                                                selected = true,
                                                onClick = { launchDetectedVideoInVr(videoUrl) },
                                                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                                label = { Text("Vídeo em VR", fontSize = 10.sp) },
                                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary)
                                            )
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        FilterChip(
                                            selected = split,
                                            onClick = { splitStereoState.value = true; renderActiveHud(force = true); syncRenderer() },
                                            label = { Text("Lentes SBS", fontSize = 10.sp) },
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
                                        IconButton(onClick = {
                                            addressInput.value = urlState.value
                                            showAddressDialog.value = true
                                        }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Rounded.Keyboard, contentDescription = "Endereço", tint = accent, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            val next = !settingsState.value.invertVerticalLook
                                            settingsState.value = settingsState.value.copy(invertVerticalLook = next)
                                            lifecycleScope.launch { app.store.saveInvertVerticalLook(next) }
                                            syncRenderer()
                                        }, modifier = Modifier.size(34.dp)) {
                                            Icon(
                                                Icons.Rounded.SwapVert,
                                                contentDescription = "Inverter câmera vertical",
                                                tint = if (settingsState.value.invertVerticalLook) accent else VrzText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = {
                                            desktopModeState.value = !desktopModeState.value
                                            wv.settings.userAgentString = if (desktopModeState.value) DESKTOP_UA else null
                                            currentUserAgent = wv.settings.userAgentString ?: StreamDataSourceFactory.DEFAULT_MOBILE_UA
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

                        if (videoUrl != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = accent.copy(alpha = 0.94f),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 12.dp)
                                    .clickable { launchDetectedVideoInVr(videoUrl) }
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                    Text("Vídeo detectado · Toque para assistir em VR", color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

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
    }

    private fun captureWebViewBitmap() {
        val wv = webView ?: return
        val bmp = if (useBufferA) frameA else frameB
        val cvs = if (useBufferA) canvasA else canvasB
        runCatching {
            cvs.drawColor(AndroidColor.rgb(15, 18, 24))
            cvs.save()
            cvs.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(cvs)
            cvs.restore()
            renderer?.submitBrowserFrame(bmp)
            useBufferA = !useBufferA
        }
    }

    private fun triggerRecenterWithFeedback(now: Long) {
        renderer?.recenter()
        topBarHovered = false
        topBarGazeSinceMs = 0L
        topBarCooldownUntilMs = now + VrTopRecenterButton.COOLDOWN_MS
        topBarJustCenteredUntilMs = now + 950L
        renderTopBarIfNeeded(force = true, hovered = false, progress = 0f, now = now)
    }

    private fun renderTopBarIfNeeded(force: Boolean = false, hovered: Boolean, progress: Float, now: Long) {
        val r = renderer ?: return
        val lookYaw = r.getLookYawDeg()
        val justCentered = now < topBarJustCenteredUntilMs
        val yawBucket = when {
            lookYaw > 42f -> 1
            lookYaw < -42f -> -1
            else -> 0
        }
        val progStep = (progress * 12f).toInt()
        val sig = "$hovered|$progStep|$yawBucket|$justCentered"
        if (!force && sig == lastTopBarSignature) return
        lastTopBarSignature = sig
        val target = if (useTopBarBufferA) topBarBitmapA else topBarBitmapB
        VrTopRecenterButton.draw(
            bitmap = target,
            hovered = hovered,
            progress = progress,
            lookYawDeg = lookYaw,
            justCentered = justCentered
        )
        r.submitTopBarBitmap(target)
        useTopBarBufferA = !useTopBarBufferA
    }

    private fun updateGazeFuse() {
        val r = renderer ?: return
        r.getLookDirection(lookVec)
        val s = settingsState.value
        val now = SystemClock.uptimeMillis()

        // Priority 0: Fixed upper-view 3D "Centralizar" button (always reachable, even if turned backwards!)
        if (splitStereoState.value) {
            val lookPitch = r.getLookPitchDeg()
            val lookYaw = r.getLookYawDeg()
            val justCentered = now < topBarJustCenteredUntilMs
            val onTopBar = now >= topBarCooldownUntilMs && VrTopRecenterButton.isPitchHit(lookPitch)
            val wantTopAlpha = when {
                onTopBar || justCentered -> 1f
                lookPitch > 12f || kotlin.math.abs(lookYaw) > 32f -> 0.98f
                else -> 0.72f
            }
            if (onTopBar) {
                if (!topBarHovered) {
                    topBarHovered = true
                    topBarGazeSinceMs = now
                }
                val progress = ((now - topBarGazeSinceMs) / VrTopRecenterButton.FUSE_MS).coerceIn(0f, 1f)
                renderTopBarIfNeeded(hovered = true, progress = progress, now = now)
                updateGazeUi(progress, true, forceReticle = true, topAlpha = wantTopAlpha)
                if (progress >= 1f) {
                    triggerRecenterWithFeedback(now)
                }
                return
            } else {
                if (topBarHovered) {
                    topBarHovered = false
                    topBarGazeSinceMs = 0L
                }
                renderTopBarIfNeeded(hovered = false, progress = 0f, now = now)
                val cur = renderer?.config
                if (cur != null && kotlin.math.abs(cur.topRecenterAlphaTarget - wantTopAlpha) > 0.04f) {
                    renderer?.config = cur.copy(topRecenterAlphaTarget = wantTopAlpha)
                }
            }
        }

        // Priority 1: Active 3D HUD panel (Keyboard / Popup Confirm / Video & Site-VR Choice / Bottom Browser Dock)
        if (splitStereoState.value) {
            val (hDist, hWidth, hCenterY, hCurve) = currentHudGeometry()
            val hudUv = VrRoomGeometry.raycastCurvedPanel(
                dx = lookVec[0], dy = lookVec[1], dz = lookVec[2],
                distanceM = hDist, widthM = hWidth, aspect = KB_ASPECT,
                curvatureDeg = hCurve, centerY = hCenterY
            )
            when (hudMode) {
                BrowserHudMode.KEYBOARD -> {
                    val kbHit = hudUv?.let { VrFloatingKeyboard.hitTest(it.first, it.second, kbSymbols, kbShift) }
                    if (kbHit != null) {
                        resetWebHover()
                        var fuseProgress = 0f
                        if (kbHit.id != kbHoveredId) {
                            kbHoveredId = kbHit.id
                            kbGazeSinceMs = now
                            kbClickedThisHold = false
                            renderActiveHud(force = true)
                        } else if (!kbClickedThisHold && s.useFuseGaze) {
                            val timeout = s.fuseTimeoutMs.coerceIn(750, 1400).toFloat().coerceAtMost(1000f)
                            fuseProgress = ((now - kbGazeSinceMs) / timeout).coerceIn(0f, 1f)
                            if (fuseProgress >= 1f) {
                                kbClickedThisHold = true
                                executeKeyboardAction(kbHit.action)
                            }
                        }
                        kbHoveredHit = kbHit
                        updateGazeUi(fuseProgress, true, forceReticle = true)
                        return
                    } else if (kbHoveredId.isNotEmpty() || kbHoveredHit != null) {
                        kbHoveredId = ""
                        kbHoveredHit = null
                        kbGazeSinceMs = 0L
                        kbClickedThisHold = false
                        renderActiveHud(force = true)
                    }
                }
                BrowserHudMode.POPUP_CONFIRM, BrowserHudMode.VIDEO_CHOICE -> {
                    val hasCancel = hudMode == BrowserHudMode.VIDEO_CHOICE
                    val dHit = hudUv?.let { VrBrowserHud.hitTestDialog(it.first, it.second, hasCancel) }
                    if (dHit != null) {
                        resetWebHover()
                        var fuseProgress = 0f
                        if (dHit.key != dialogHoveredKey) {
                            dialogHoveredKey = dHit.key
                            dialogGazeSinceMs = now
                            dialogClickedThisHold = false
                            renderActiveHud(force = true)
                        } else if (!dialogClickedThisHold) {
                            fuseProgress = ((now - dialogGazeSinceMs) / 900f).coerceIn(0f, 1f)
                            if (fuseProgress >= 1f) {
                                dialogClickedThisHold = true
                                executeDialogAction(dHit.action)
                            }
                        }
                        dialogHoveredHit = dHit
                        updateGazeUi(fuseProgress, true, forceReticle = true)
                        return
                    } else {
                        if (dialogHoveredKey.isNotEmpty() || dialogHoveredHit != null) {
                            dialogHoveredKey = ""
                            dialogHoveredHit = null
                            dialogGazeSinceMs = 0L
                            dialogClickedThisHold = false
                            renderActiveHud(force = true)
                        }
                        updateGazeUi(0f, false, forceReticle = true)
                        return
                    }
                }
                BrowserHudMode.DOCK -> {
                    val bannerInteractive = sitePlayerExpanded || siteVrAvailableState.value || detectedVideoUrlState.value != null
                    val dHit = hudUv?.let { VrBrowserHud.hitTestDock(it.first, it.second, bannerInteractive) }
                    if (dHit != null) {
                        resetWebHover()
                        var fuseProgress = 0f
                        if (dHit.key != dockHoveredKey) {
                            dockHoveredKey = dHit.key
                            dockHoveredTooltip = dHit.tooltip
                            dockGazeSinceMs = now
                            dockClickedThisHold = false
                            renderActiveHud(force = true)
                        } else if (!dockClickedThisHold && s.useFuseGaze) {
                            fuseProgress = ((now - dockGazeSinceMs) / 850f).coerceIn(0f, 1f)
                            if (fuseProgress >= 1f) {
                                dockClickedThisHold = true
                                executeDockAction(dHit.action)
                            }
                        }
                        dockHoveredHit = dHit
                        updateGazeUi(fuseProgress, true, forceReticle = true)
                        return
                    } else if (dockHoveredKey.isNotEmpty() || dockHoveredHit != null) {
                        dockHoveredKey = ""
                        dockHoveredTooltip = ""
                        dockHoveredHit = null
                        dockGazeSinceMs = 0L
                        dockClickedThisHold = false
                        renderActiveHud(force = true)
                    }
                    // Refresh transient notice expiration cleanly
                    if (noticeText.isNotEmpty() && now >= noticeUntilMs) {
                        noticeText = ""
                        renderActiveHud(force = true)
                    }
                }
            }
        }

        val hit = VrRoomGeometry.raycastCurvedPanel(
            dx = lookVec[0], dy = lookVec[1], dz = lookVec[2],
            distanceM = PANEL_DIST, widthM = PANEL_WIDTH, aspect = WEB_W.toFloat() / WEB_H.toFloat(),
            curvatureDeg = PANEL_CURVE, centerY = PANEL_CENTER_Y
        )

        if (hit == null) {
            lastGazeU = -1f
            gazeStableSinceMs = 0L
            gazeClickedThisHold = false
            updateGazeUi(0f, false, forceReticle = splitStereoState.value)
            return
        }

        val (u, v) = hit
        if (!s.useFuseGaze) {
            updateGazeUi(0f, true, forceReticle = splitStereoState.value)
            return
        }

        val moved = kotlin.math.abs(u - lastGazeU) > 0.025f || kotlin.math.abs(v - lastGazeV) > 0.035f
        if (moved || lastGazeU < 0f) {
            lastGazeU = u
            lastGazeV = v
            gazeStableSinceMs = now
            gazeClickedThisHold = false
            updateGazeUi(0f, true, forceReticle = splitStereoState.value)
        } else if (!gazeClickedThisHold) {
            val timeout = s.fuseTimeoutMs.coerceIn(700, 3000).toFloat()
            val progress = ((now - gazeStableSinceMs) / timeout).coerceIn(0f, 1f)
            updateGazeUi(progress, true, forceReticle = splitStereoState.value)
            if (progress >= 1f) {
                gazeClickedThisHold = true
                dispatchClickAtUv(u, v)
            }
        }
    }

    private fun resetWebHover() {
        lastGazeU = -1f
        gazeStableSinceMs = 0L
        gazeClickedThisHold = false
    }

    private fun currentHudGeometry(): FloatArray = when (hudMode) {
        BrowserHudMode.KEYBOARD -> floatArrayOf(KB_DIST, KB_WIDTH, KB_CENTER_Y, KB_CURVE_DEG)
        BrowserHudMode.POPUP_CONFIRM, BrowserHudMode.VIDEO_CHOICE -> floatArrayOf(DIALOG_DIST, DIALOG_WIDTH, DIALOG_CENTER_Y, DIALOG_CURVE_DEG)
        BrowserHudMode.DOCK -> floatArrayOf(DOCK_DIST, DOCK_WIDTH, DOCK_CENTER_Y, DOCK_CURVE_DEG)
    }

    private fun showNotice(msg: String) {
        if (splitStereoState.value) {
            noticeText = msg
            noticeUntilMs = SystemClock.uptimeMillis() + 2600L
            renderActiveHud(force = true)
        } else {
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestPopupConfirmation(targetUrl: String, reason: String) {
        if (AdBlockEngine.isLikelyAdUrl(targetUrl, urlState.value, settingsState.value.adBlockLevel)) {
            blockedCountState.intValue += 1
            showNotice("Anúncio bloqueado")
            return
        }
        pendingNavState.value = PendingNavigation(targetUrl, reason, false, true)
        if (splitStereoState.value) {
            hudMode = BrowserHudMode.POPUP_CONFIRM
            dialogHoveredKey = ""
            dialogHoveredHit = null
            dialogGazeSinceMs = 0L
            dialogClickedThisHold = false
            renderActiveHud(force = true)
            syncRenderer()
        }
    }

    private fun openVideoChoiceDialog() {
        hudMode = BrowserHudMode.VIDEO_CHOICE
        dialogHoveredKey = ""
        dialogHoveredHit = null
        dialogGazeSinceMs = 0L
        dialogClickedThisHold = false
        renderActiveHud(force = true)
        syncRenderer()
    }

    private fun currentSiteVrLensConfig(): SiteVrLensConfig = SiteVrLensConfig.fromSettings(
        settings = settingsState.value,
        physicalXdpi = resources.displayMetrics.xdpi,
        centerBridgePercent = siteVrLensBridgePct.value,
        sbsMode = siteVrLensSbsMode.value
    )

    private fun syncSiteVrLensConfig() {
        val cfg = currentSiteVrLensConfig()
        siteLensRenderer?.config = cfg
        siteLensMaskView?.updateConfig(cfg)
    }

    private fun updateSiteLensSettingsLive(updated: PlayerVrzSettings) {
        settingsState.value = updated
        syncSiteVrLensConfig()
        val app = application as PlayerVrzApp
        lifecycleScope.launch { app.store.saveLensSettings(updated) }
    }

    private fun applyHeadsetPresetLive(profile: HeadsetProfile) {
        val next = settingsState.value.copy(
            headsetProfileId = profile.id,
            lensSpacingMm = profile.lensSpacingMm,
            lensScreenDistanceMm = profile.screenDistanceMm,
            lensVerticalDistanceMm = profile.verticalDistanceMm,
            lensVerticalAlign = profile.verticalAlign,
            lensFovDeg = profile.fovDeg,
            lensK1Milli = profile.k1Milli,
            lensK2Milli = profile.k2Milli,
            lensK3Milli = profile.k3Milli
        )
        settingsState.value = next
        syncSiteVrLensConfig()
        val app = application as PlayerVrzApp
        lifecycleScope.launch { app.store.applyHeadsetPreset(profile) }
    }

    private fun resetSiteLensDefaults() {
        siteVrLensBridgePct.value = SiteVrLensConfig.DEFAULT_BRIDGE_PERCENT
        siteVrLensSbsMode.value = true
        SiteVrLensConfig.saveBridgePercent(this, SiteVrLensConfig.DEFAULT_BRIDGE_PERCENT)
        SiteVrLensConfig.saveSbsMode(this, true)
        val next = settingsState.value.copy(
            lensDistortionEnabled = true,
            lensSpacingMm = 64,
            eyeScalePercent = 100,
            eyeWindowPercent = 100,
            eyeShiftPercent = 0,
            lensK1Milli = 340,
            lensK2Milli = 550,
            lensK3Milli = 0,
            lensSoftEdge = false
        )
        updateSiteLensSettingsLive(next)
    }

    private fun enterSiteVrPassthrough(notice: String? = null, fromXrSession: Boolean = false, enableLenses: Boolean = fromXrSession) {
        val wv = webView ?: return
        val host = passthroughContainer ?: return
        hideSystemBars()
        if (siteVrPassthroughState.value) {
            if (enableLenses && !siteVrLensEnabledState.value) {
                setSiteVrLensEnabled(true)
            }
            return
        }
        passthroughYawOffset = lastXrYawDeg
        passthroughPitchOffset = lastXrPitchDeg
        enteredPassthroughFromXr = fromXrSession
        siteVrPassthroughState.value = true
        glSurfaceView?.onPause()
        releaseVirtualDisplay()
        host.visibility = View.VISIBLE
        if (enableLenses) {
            setSiteVrLensEnabled(true)
        } else {
            siteVrLensEnabledState.value = false
            useGlSiteLensState.value = false
            (wv.parent as? FrameLayout)?.removeView(wv)
            wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            host.addView(
                wv,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            wv.requestFocus()
            WebXrCompatBridge.pushStereoSplit(wv, true)
        }
        if (!notice.isNullOrBlank()) {
            Toast.makeText(this, notice, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setSiteVrLensEnabled(enabled: Boolean) {
        val wv = webView ?: return
        val host = passthroughContainer ?: return
        siteVrLensEnabledState.value = enabled
        hideSystemBars()
        syncSiteVrLensConfig()

        if (!siteVrPassthroughState.value) return

        if (enabled) {
            WebXrCompatBridge.pushStereoSplit(wv, siteVrLensSbsMode.value)
            val dm = resources.displayMetrics
            val rawW = maxOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1280)
            val rawH = minOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(720)
            siteLensW = rawW.coerceAtMost(1920)
            siteLensH = ((siteLensW.toFloat() * rawH.toFloat()) / rawW.toFloat()).toInt().coerceIn(540, 1200)

            val st = siteLensSurfaceTexture
            if (st != null) {
                attachWebViewToSiteLensDisplay(st)
            } else {
                // Mount fallback WebView + optical OLED mask immediately until GL SurfaceTexture is ready
                useGlSiteLensState.value = false
                (wv.parent as? FrameLayout)?.removeView(wv)
                wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                host.addView(
                    wv,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                siteLensMaskView?.updateConfig(currentSiteVrLensConfig())
                siteLensMaskView?.visibility = View.VISIBLE
            }
            siteLensGlView?.visibility = if (useGlSiteLensState.value) View.VISIBLE else View.INVISIBLE
            siteLensGlView?.onResume()
        } else {
            showSiteLensCalibration.value = false
            useGlSiteLensState.value = false
            siteLensGlView?.onPause()
            siteLensGlView?.visibility = View.GONE
            siteLensMaskView?.visibility = View.GONE
            releaseSiteLensDisplay()
            (wv.parent as? FrameLayout)?.removeView(wv)
            wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            host.addView(
                wv,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            wv.requestFocus()
        }
    }

    private fun attachWebViewToSiteLensDisplay(surfaceTexture: SurfaceTexture) {
        val wv = webView ?: return
        val host = passthroughContainer ?: return
        releaseSiteLensDisplay()
        val ok = runCatching {
            surfaceTexture.setDefaultBufferSize(siteLensW, siteLensH)
            val surf = Surface(surfaceTexture)
            val vd = displayManager?.createVirtualDisplay(
                "PlayerVRZ-SiteLens",
                siteLensW,
                siteLensH,
                240,
                surf,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
            ) ?: error("VirtualDisplay unavailable")
            siteLensSurface = surf
            siteLensVirtualDisplay = vd
            val pres = WebVrPresentation(this, vd.display, wv, siteLensW, siteLensH)
            pres.show()
            siteLensPresentation = pres
        }.isSuccess

        if (ok) {
            useGlSiteLensState.value = true
            siteLensMaskView?.visibility = View.GONE
            siteLensGlView?.visibility = View.VISIBLE
            syncSiteVrLensConfig()
        } else {
            useGlSiteLensState.value = false
            (wv.parent as? FrameLayout)?.removeView(wv)
            wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            host.addView(
                wv,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            siteLensGlView?.visibility = View.GONE
            siteLensMaskView?.updateConfig(currentSiteVrLensConfig())
            siteLensMaskView?.visibility = View.VISIBLE
        }
    }

    private fun releaseSiteLensDisplay() {
        runCatching { siteLensPresentation?.dismiss() }
        siteLensPresentation = null
        runCatching { siteLensVirtualDisplay?.release() }
        siteLensVirtualDisplay = null
        runCatching { siteLensSurface?.release() }
        siteLensSurface = null
    }

    private fun handleSiteLensTouch(ev: MotionEvent): Boolean {
        val wv = webView ?: return false
        val glv = siteLensGlView ?: return false
        val viewW = glv.width
        val viewH = glv.height
        val mapped = currentSiteVrLensConfig().mapScreenTapToWebUv(ev.x, ev.y, viewW, viewH)

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (mapped == null) return false
                siteLensDownTimeMs = ev.eventTime
                lastSiteLensU = mapped.first
                lastSiteLensV = mapped.second
            }
            MotionEvent.ACTION_MOVE -> {
                if (mapped != null) {
                    lastSiteLensU = mapped.first
                    lastSiteLensV = mapped.second
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (mapped != null) {
                    lastSiteLensU = mapped.first
                    lastSiteLensV = mapped.second
                }
            }
        }
        val px = (lastSiteLensU * siteLensW).coerceIn(0f, (siteLensW - 1).toFloat())
        val py = (lastSiteLensV * siteLensH).coerceIn(0f, (siteLensH - 1).toFloat())
        val forward = MotionEvent.obtain(siteLensDownTimeMs, ev.eventTime, ev.actionMasked, px, py, 0).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }
        wv.dispatchTouchEvent(forward)
        forward.recycle()
        return true
    }

    private fun exitSiteVrPassthrough(endSiteXr: Boolean = true) {
        if (!siteVrPassthroughState.value) return
        val wv = webView
        if (endSiteXr) {
            WebXrCompatBridge.exitSiteVr(wv)
        }
        hideCustomView()
        showSiteLensCalibration.value = false
        siteVrLensEnabledState.value = false
        useGlSiteLensState.value = false
        siteLensGlView?.onPause()
        siteLensGlView?.visibility = View.GONE
        siteLensMaskView?.visibility = View.GONE
        releaseSiteLensDisplay()
        siteVrPassthroughState.value = false
        enteredPassthroughFromXr = false
        passthroughContainer?.visibility = View.GONE
        if (wv != null) {
            (wv.parent as? FrameLayout)?.removeView(wv)
            val mainSt = mainVrSurfaceTexture
            if (mainSt != null) {
                attachWebViewToVirtualDisplay(mainSt)
            } else {
                fallbackContainer?.addView(wv, FrameLayout.LayoutParams(WEB_W, WEB_H))
            }
            WebXrCompatBridge.pushStereoSplit(wv, !splitStereoState.value)
        }
        glSurfaceView?.onResume()
        renderer?.resetInitialPose()
        syncRenderer()
        renderActiveHud(force = true)
    }

    private fun activateSiteVrMode() {
        val wv = webView ?: return
        // Give the site's own VR player direct full-screen priority with PlayerVRZ optical lenses!
        enterSiteVrPassthrough("VR nativo do site ativo", fromXrSession = false, enableLenses = true)
        wv.postDelayed({
            wv.evaluateJavascript("(function(){ return window.__vrzActivateSiteVr ? window.__vrzActivateSiteVr() : 'NONE'; })()") { res ->
                if (res == null || res.contains("NONE")) {
                    expandSiteVideo(true)
                }
            }
        }, 120L)
    }

    private fun expandSiteVideo(expand: Boolean) {
        val wv = webView ?: return
        val flag = if (expand) "true" else "false"
        wv.evaluateJavascript("(function(){ return window.__vrzExpandSiteVideo ? window.__vrzExpandSiteVideo($flag) : 'ERR'; })()") { res ->
            if (expand && res != null && res.contains("EXPANDED")) {
                sitePlayerExpanded = true
                showNotice("Player do site expandido")
            } else if (!expand) {
                sitePlayerExpanded = false
                showNotice("Página restaurada")
            } else {
                showNotice("Dê play no vídeo do site primeiro")
            }
            renderActiveHud(force = true)
        }
    }

    private fun executeDockAction(action: VrBrowserHud.DockAction) {
        val wv = webView
        val app = application as PlayerVrzApp
        when (action) {
            VrBrowserHud.DockAction.TOP_BANNER -> {
                if (sitePlayerExpanded) {
                    expandSiteVideo(false)
                } else {
                    openVideoChoiceDialog()
                }
            }
            VrBrowserHud.DockAction.BACK -> if (wv?.canGoBack() == true) { wv.goBack(); showNotice("Voltando...") }
            VrBrowserHud.DockAction.FORWARD -> if (wv?.canGoForward() == true) { wv.goForward(); showNotice("Avançando...") }
            VrBrowserHud.DockAction.RELOAD -> { wv?.reload(); showNotice("Recarregando...") }
            VrBrowserHud.DockAction.SCROLL_UP -> { wv?.scrollBy(0, -440) }
            VrBrowserHud.DockAction.SCROLL_DOWN -> { wv?.scrollBy(0, 440) }
            VrBrowserHud.DockAction.KEYBOARD -> {
                openVrKeyboard(initialText = urlState.value, urlMode = true)
                return
            }
            VrBrowserHud.DockAction.INVERT_PITCH -> {
                val next = !settingsState.value.invertVerticalLook
                settingsState.value = settingsState.value.copy(invertVerticalLook = next)
                lifecycleScope.launch { app.store.saveInvertVerticalLook(next) }
                showNotice(if (next) "Câmera vertical: Invertida" else "Câmera vertical: Normal")
                syncRenderer()
            }
            VrBrowserHud.DockAction.DESKTOP -> {
                desktopModeState.value = !desktopModeState.value
                wv?.settings?.userAgentString = if (desktopModeState.value) DESKTOP_UA else null
                currentUserAgent = wv?.settings?.userAgentString ?: StreamDataSourceFactory.DEFAULT_MOBILE_UA
                wv?.reload()
                showNotice(if (desktopModeState.value) "Modo PC ativado" else "Modo Mobile ativado")
            }
            VrBrowserHud.DockAction.RECENTER -> triggerRecenterWithFeedback(SystemClock.uptimeMillis())
            VrBrowserHud.DockAction.VIDEO_CHOICE -> {
                if (detectedVideoUrlState.value != null || siteVrAvailableState.value) {
                    openVideoChoiceDialog()
                } else {
                    expandSiteVideo(true)
                }
                return
            }
            VrBrowserHud.DockAction.OPEN_2D -> {
                startActivity(WebPlayerActivity.createIntent(this, urlState.value))
                finish()
                return
            }
            VrBrowserHud.DockAction.EXIT -> {
                finish()
                return
            }
        }
        renderActiveHud(force = true)
    }

    private fun executeDialogAction(action: VrBrowserHud.DialogAction) {
        when (hudMode) {
            BrowserHudMode.POPUP_CONFIRM -> {
                val req = pendingNavState.value
                pendingNavState.value = null
                hudMode = BrowserHudMode.DOCK
                dialogHoveredKey = ""
                dialogHoveredHit = null
                if (action == VrBrowserHud.DialogAction.PRIMARY && req != null) {
                    webView?.loadUrl(req.url)
                    showNotice("Abrindo página...")
                } else {
                    blockedCountState.intValue += 1
                    showNotice("Nova página bloqueada")
                }
            }
            BrowserHudMode.VIDEO_CHOICE -> {
                val videoUrl = detectedVideoUrlState.value
                val hasSiteVr = siteVrAvailableState.value
                hudMode = BrowserHudMode.DOCK
                dialogHoveredKey = ""
                dialogHoveredHit = null
                when (action) {
                    VrBrowserHud.DialogAction.CANCEL -> Unit
                    VrBrowserHud.DialogAction.PRIMARY -> {
                        if (hasSiteVr) {
                            activateSiteVrMode()
                        } else if (videoUrl != null) {
                            launchDetectedVideoInVr(videoUrl)
                            return
                        } else {
                            expandSiteVideo(true)
                        }
                    }
                    VrBrowserHud.DialogAction.SECONDARY -> {
                        if (hasSiteVr) {
                            if (videoUrl != null) {
                                launchDetectedVideoInVr(videoUrl)
                                return
                            } else {
                                showNotice("Dê play no vídeo primeiro")
                            }
                        } else {
                            expandSiteVideo(true)
                        }
                    }
                }
            }
            else -> Unit
        }
        renderActiveHud(force = true)
        syncRenderer()
    }

    private fun updateGazeUi(progress: Float, onHit: Boolean, forceReticle: Boolean = false, topAlpha: Float? = null) {
        val cur = renderer?.config ?: return
        val nextTopAlpha = topAlpha ?: cur.topRecenterAlphaTarget
        if (kotlin.math.abs(cur.gazeProgress - progress) > 0.02f ||
            cur.showGazeOnHit != onHit ||
            cur.forceShowReticle != forceReticle ||
            kotlin.math.abs(cur.topRecenterAlphaTarget - nextTopAlpha) > 0.04f
        ) {
            renderer?.config = cur.copy(
                gazeProgress = progress,
                showGazeOnHit = onHit,
                forceShowReticle = forceReticle,
                topRecenterAlphaTarget = nextTopAlpha
            )
        }
    }

    private fun dispatchClickAtUv(u: Float, v: Float) {
        val wv = webView ?: return
        val px = (u * WEB_W).coerceIn(0f, (WEB_W - 1).toFloat())
        val py = (v * WEB_H).coerceIn(0f, (WEB_H - 1).toFloat())
        val downTime = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, px, py, 0).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }
        wv.dispatchTouchEvent(down)
        down.recycle()
        mainHandler.postDelayed({
            val upTime = SystemClock.uptimeMillis()
            val up = MotionEvent.obtain(downTime, upTime, MotionEvent.ACTION_UP, px, py, 0).apply {
                source = InputDevice.SOURCE_TOUCHSCREEN
            }
            wv.dispatchTouchEvent(up)
            up.recycle()
        }, 45L)
        if (siteXrSessionActive) {
            WebXrCompatBridge.triggerSelect(wv)
        }
        // Gentle play nudge if the user tapped a <video>/play button that stayed paused inside the VirtualDisplay
        val jsX = u.coerceIn(0f, 1f)
        val jsY = v.coerceIn(0f, 1f)
        mainHandler.postDelayed({
            wv.evaluateJavascript(
                """(function(){try{
                  var cx = Math.round((window.innerWidth||1280)*$jsX);
                  var cy = Math.round((window.innerHeight||720)*$jsY);
                  var el = document.elementFromPoint(cx, cy);
                  if (!el) return;
                  var cls = ((el.className||'')+' '+(el.getAttribute&&el.getAttribute('aria-label')||'')+' '+(el.id||'')).toLowerCase();
                  var isPlayBtn = /big-play|play-btn|play-button|vjs-play|start-play/.test(cls) || el.tagName === 'VIDEO';
                  var box = el.closest ? el.closest('.video-js,[class*="player"],[id*="player"]') : null;
                  if (isPlayBtn || (box && el.tagName !== 'INPUT' && el.tagName !== 'SELECT')) {
                    var vid = (el.tagName === 'VIDEO') ? el : (box ? box.querySelector('video') : null);
                    if (vid && vid.paused && vid.readyState >= 0) {
                      vid.play().catch(function(){});
                    }
                  }
                }catch(e){}})();""",
                null
            )
        }, 120L)
    }

    private fun openVrKeyboard(initialText: String, urlMode: Boolean) {
        hudMode = BrowserHudMode.KEYBOARD
        kbModeUrl = urlMode
        kbText = initialText
        kbHoveredId = ""
        kbHoveredHit = null
        kbGazeSinceMs = 0L
        kbClickedThisHold = false
        renderActiveHud(force = true)
        syncRenderer()
    }

    private fun closeVrKeyboard() {
        hudMode = BrowserHudMode.DOCK
        kbHoveredId = ""
        kbHoveredHit = null
        kbGazeSinceMs = 0L
        kbClickedThisHold = false
        renderActiveHud(force = true)
        syncRenderer()
    }

    private fun renderKeyboardIfNeeded(force: Boolean = false) {
        renderActiveHud(force)
    }

    private fun renderActiveHud(force: Boolean = false) {
        val target = if (useKbBufferA) kbBitmapA else kbBitmapB
        when (hudMode) {
            BrowserHudMode.KEYBOARD -> {
                val sig = "KB|$kbText|$kbModeUrl|$kbShift|$kbSymbols|$kbHoveredId"
                if (!force && sig == lastKbSignature) return
                lastKbSignature = sig
                VrFloatingKeyboard.draw(
                    target,
                    VrFloatingKeyboard.State(
                        text = kbText,
                        urlMode = kbModeUrl,
                        shift = kbShift,
                        symbols = kbSymbols,
                        hoveredId = kbHoveredId
                    )
                )
            }
            BrowserHudMode.POPUP_CONFIRM -> {
                val req = pendingNavState.value
                val host = req?.url?.let { AdBlockEngine.extractHost(it) }.orEmpty().ifBlank { "site externo" }
                val sig = "POP|$host|$dialogHoveredKey"
                if (!force && sig == lastKbSignature) return
                lastKbSignature = sig
                VrBrowserHud.drawDialog(
                    target,
                    VrBrowserHud.DialogState(
                        title = "Abrir nova página?",
                        body = "O site tentou abrir: $host\nDeseja permitir ou bloquear esta janela?",
                        primaryLabel = "Abrir",
                        secondaryLabel = "Bloquear",
                        cancelLabel = null,
                        primaryDanger = false,
                        hoveredKey = dialogHoveredKey
                    )
                )
            }
            BrowserHudMode.VIDEO_CHOICE -> {
                val hasSiteVr = siteVrAvailableState.value
                val sig = "VC|$hasSiteVr|$siteVrLabel|$dialogHoveredKey"
                if (!force && sig == lastKbSignature) return
                lastKbSignature = sig
                VrBrowserHud.drawDialog(
                    target,
                    if (hasSiteVr) {
                        VrBrowserHud.DialogState(
                            title = "Modo VR do site disponível",
                            body = "Quer ativar o player VR do próprio site ou abrir no Player VR do app?",
                            primaryLabel = "Usar VR do site",
                            secondaryLabel = "Player do app",
                            cancelLabel = "Cancelar",
                            hoveredKey = dialogHoveredKey
                        )
                    } else {
                        VrBrowserHud.DialogState(
                            title = "Como assistir este vídeo?",
                            body = "Use o Player VR 3D do app ou expanda o player direto do site.",
                            primaryLabel = "Player VR",
                            secondaryLabel = "Player do site",
                            cancelLabel = "Cancelar",
                            hoveredKey = dialogHoveredKey
                        )
                    }
                )
            }
            BrowserHudMode.DOCK -> {
                val now = SystemClock.uptimeMillis()
                val activeNotice = if (now < noticeUntilMs) noticeText else ""
                val sig = "DK|${blockedCountState.intValue}|${detectedVideoUrlState.value != null}|${siteVrAvailableState.value}|$sitePlayerExpanded|${settingsState.value.invertVerticalLook}|${desktopModeState.value}|$activeNotice|$dockHoveredKey"
                if (!force && sig == lastKbSignature) return
                lastKbSignature = sig
                VrBrowserHud.drawDock(
                    target,
                    VrBrowserHud.DockState(
                        blockedCount = blockedCountState.intValue,
                        videoDetected = detectedVideoUrlState.value != null,
                        siteVrAvailable = siteVrAvailableState.value,
                        sitePlayerExpanded = sitePlayerExpanded,
                        invertVerticalLook = settingsState.value.invertVerticalLook,
                        desktopMode = desktopModeState.value,
                        noticeText = activeNotice,
                        hoveredKey = dockHoveredKey,
                        hoveredTooltip = dockHoveredTooltip
                    )
                )
            }
        }
        renderer?.submitHudBitmap(target)
        useKbBufferA = !useKbBufferA
    }

    private fun executeKeyboardAction(action: VrFloatingKeyboard.KeyAction) {
        when (action) {
            is VrFloatingKeyboard.KeyAction.Text -> {
                kbText += action.value
                if (kbShift && !kbSymbols && action.value.length == 1) kbShift = false
                if (!kbModeUrl) pushTextToActiveWebInput(kbText, submit = false)
            }
            VrFloatingKeyboard.KeyAction.Space -> {
                kbText += " "
                if (!kbModeUrl) pushTextToActiveWebInput(kbText, submit = false)
            }
            VrFloatingKeyboard.KeyAction.Backspace -> {
                if (kbText.isNotEmpty()) {
                    kbText = kbText.dropLast(1)
                    if (!kbModeUrl) pushTextToActiveWebInput(kbText, submit = false)
                }
            }
            VrFloatingKeyboard.KeyAction.Clear -> {
                kbText = ""
                if (!kbModeUrl) pushTextToActiveWebInput("", submit = false)
            }
            VrFloatingKeyboard.KeyAction.Shift -> {
                kbShift = !kbShift
            }
            VrFloatingKeyboard.KeyAction.ToggleSymbols -> {
                kbSymbols = !kbSymbols
            }
            VrFloatingKeyboard.KeyAction.ToggleMode -> {
                kbModeUrl = !kbModeUrl
                kbText = if (kbModeUrl) urlState.value else ""
            }
            VrFloatingKeyboard.KeyAction.Close -> {
                closeVrKeyboard()
                return
            }
            VrFloatingKeyboard.KeyAction.Enter -> {
                val query = kbText
                if (kbModeUrl) {
                    closeVrKeyboard()
                    navigate(query)
                } else {
                    pushTextToActiveWebInput(query, submit = true)
                    closeVrKeyboard()
                }
                return
            }
        }
        renderKeyboardIfNeeded(force = true)
    }

    private fun pushTextToActiveWebInput(text: String, submit: Boolean) {
        val wv = webView ?: return
        val quoted = JSONObject.quote(text)
        val submitFlag = if (submit) "true" else "false"
        val js = """
            (function() {
              try {
                var el = window.__vrzActiveInput || document.activeElement;
                if (!el || el === document.body) {
                  el = document.querySelector('input[type="search"], input[name="q"], input[name="search_query"], textarea[name="q"], input[type="text"]');
                }
                if (!el) return;
                el.focus();
                var val = $quoted;
                if (el.isContentEditable || el.getAttribute('contenteditable') === 'true') {
                  el.innerText = val;
                } else {
                  var proto = (el.tagName === 'TEXTAREA') ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                  var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                  if (setter && setter.set) {
                    setter.set.call(el, val);
                  } else {
                    el.value = val;
                  }
                }
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                if ($submitFlag) {
                  var opts = { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true };
                  el.dispatchEvent(new KeyboardEvent('keydown', opts));
                  el.dispatchEvent(new KeyboardEvent('keypress', opts));
                  el.dispatchEvent(new KeyboardEvent('keyup', opts));
                  var form = el.form || (el.closest ? el.closest('form') : null);
                  if (form) {
                    if (form.requestSubmit) {
                      form.requestSubmit();
                    } else {
                      form.submit();
                    }
                  } else {
                    var btn = document.querySelector('button[type="submit"], button[aria-label*="Search" i], button[aria-label*="Pesquisar" i], input[type="submit"]');
                    if (btn && btn.click) btn.click();
                  }
                }
              } catch(e) {}
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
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
                    if (topBarHovered) {
                        triggerRecenterWithFeedback(SystemClock.uptimeMillis())
                        return true
                    }
                    if (splitStereoState.value) {
                        when (hudMode) {
                            BrowserHudMode.KEYBOARD -> kbHoveredHit?.let { executeKeyboardAction(it.action); return true }
                            BrowserHudMode.POPUP_CONFIRM, BrowserHudMode.VIDEO_CHOICE -> {
                                dialogHoveredHit?.let { executeDialogAction(it.action); return true }
                                return true
                            }
                            BrowserHudMode.DOCK -> dockHoveredHit?.let { executeDockAction(it.action); return true }
                        }
                    }
                    renderer?.getLookDirection(lookVec)
                    val hit = VrRoomGeometry.raycastCurvedPanel(
                        lookVec[0], lookVec[1], lookVec[2],
                        PANEL_DIST, PANEL_WIDTH, WEB_W.toFloat() / WEB_H.toFloat(), PANEL_CURVE, PANEL_CENTER_Y
                    )
                    if (hit != null && (splitStereoState.value || !hudVisible.value)) {
                        dispatchClickAtUv(hit.first, hit.second)
                    } else if (!splitStereoState.value) {
                        hudVisible.value = !hudVisible.value
                    }
                }
            }
        }
        return true
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(wv: WebView) {
        // Allow third-party iframe cookies so embedded video players (Blogger, anime hosts, etc.) authenticate properly.
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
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
            currentUserAgent = userAgentString ?: StreamDataSourceFactory.DEFAULT_MOBILE_UA
        }
        WebXrCompatBridge.installDocumentStartScript(wv, defaultStereoSplit = !splitStereoState.value)

        wv.addJavascriptInterface(object {
            @JavascriptInterface
            fun onPopupRequest(targetUrl: String) {
                runOnUiThread {
                    if (targetUrl.isBlank()) return@runOnUiThread
                    requestPopupConfirmation(targetUrl, "A página tentou abrir outra janela.")
                }
            }

            @JavascriptInterface
            fun onOverlayKilled(count: Int) {
                runOnUiThread { blockedCountState.intValue += count }
            }

            @JavascriptInterface
            fun onInputFocus(currentValue: String) {
                runOnUiThread {
                    if (splitStereoState.value && hudMode != BrowserHudMode.POPUP_CONFIRM && hudMode != BrowserHudMode.VIDEO_CHOICE) {
                        openVrKeyboard(initialText = currentValue, urlMode = false)
                    }
                }
            }

            @JavascriptInterface
            fun onSiteVrDetected(label: String) {
                runOnUiThread {
                    siteVrAvailableState.value = true
                    siteVrLabel = label.ifBlank { "Modo VR do site" }
                    if (splitStereoState.value && !siteVrPromptedThisPage && hudMode == BrowserHudMode.DOCK) {
                        siteVrPromptedThisPage = true
                        openVideoChoiceDialog()
                    } else {
                        renderActiveHud(force = true)
                    }
                }
            }

            @JavascriptInterface
            fun onSiteXrConsumerChanged(active: Boolean) {
                siteXrConsumerActive = active
            }

            @JavascriptInterface
            fun onSiteXrSessionState(active: Boolean, mode: String) {
                siteXrSessionActive = active
                runOnUiThread {
                    if (active) {
                        enterSiteVrPassthrough("Modo WebXR com lentes ativo", fromXrSession = true, enableLenses = true)
                    } else if (enteredPassthroughFromXr) {
                        exitSiteVrPassthrough(endSiteXr = false)
                    } else {
                        if (siteVrLensEnabledState.value) {
                            setSiteVrLensEnabled(false)
                        }
                        showNotice("Modo WebXR do site encerrado")
                        renderActiveHud(force = true)
                    }
                }
            }

            @JavascriptInterface
            fun onVideoFound(streamUrl: String, label: String) {
                runOnUiThread {
                    if (!AdBlockEngine.isPreRollOrAdStream(streamUrl) &&
                        !AdBlockEngine.isLikelyAdUrl(streamUrl, urlState.value, settingsState.value.adBlockLevel)
                    ) {
                        val (cleanLabel, hintedKind) = parseStreamLabelHint(label)
                        val isHls = hintedKind == "HLS" || AdBlockEngine.streamKind(streamUrl) == "HLS"
                        if (detectedVideoHeaders.isEmpty()) {
                            detectedVideoHeaders = StreamDataSourceFactory.buildHeadersBundleMap(
                                referer = urlState.value,
                                userAgent = currentUserAgent
                            )
                        }
                        detectedVideoForceHls = detectedVideoForceHls && detectedVideoUrlState.value == streamUrl || isHls
                        detectedVideoUrlState.value = streamUrl
                        if (cleanLabel.isNotBlank()) titleState.value = cleanLabel
                        renderActiveHud(force = true)
                    } else {
                        blockedCountState.intValue += 1
                    }
                }
            }
        }, "PlayerVrzBridge")

        wv.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (url != null) {
                    urlState.value = url
                    blockedCountState.intValue = 0
                    detectedVideoUrlState.value = null
                    detectedVideoForceHls = false
                    detectedVideoHeaders = emptyMap()
                    siteVrAvailableState.value = false
                    siteVrPromptedThisPage = false
                    sitePlayerExpanded = false
                    siteXrConsumerActive = false
                    siteXrSessionActive = false
                    if (hudMode == BrowserHudMode.VIDEO_CHOICE) {
                        hudMode = BrowserHudMode.DOCK
                    }
                    view?.evaluateJavascript(WebXrCompatBridge.buildInitScript(siteVrPassthroughState.value || !splitStereoState.value), null)
                    browserStore.recordVisitedHost(AdBlockEngine.extractHost(url), settingsState.value.privateSession)
                    if (AdBlockEngine.isDedicatedVrSite(url)) {
                        siteVrAvailableState.value = true
                        enterSiteVrPassthrough("VR nativo do site ativo", fromXrSession = false)
                    } else {
                        renderActiveHud(force = true)
                    }
                }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                injectShield(view, url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                injectShield(view, url)
            }

            private fun injectShield(view: WebView?, url: String?) {
                view?.evaluateJavascript(WebXrCompatBridge.buildInitScript(!splitStereoState.value), null)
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
                    val captured = StreamDataSourceFactory.buildHeadersBundleMap(
                        referer = urlState.value,
                        userAgent = currentUserAgent,
                        capturedHeaders = request.requestHeaders ?: emptyMap()
                    )
                    detectedVideoHeaders = captured
                    if (AdBlockEngine.streamKind(reqUrl) == "HLS") {
                        detectedVideoForceHls = true
                    }
                    runOnUiThread { detectedVideoUrlState.value = reqUrl }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return true
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (scheme == "deovr" || scheme == "cardboard" || scheme == "vrplayer") {
                    showNotice("Use o player VR do próprio site (WebXR) ou Player do app")
                    return true
                }
                if (scheme != "http" && scheme != "https") return true
                val targetUrl = uri.toString()
                val pageHost = AdBlockEngine.extractHost(urlState.value)
                if (!browserStore.isHostAdBlockPaused(pageHost) &&
                    AdBlockEngine.isLikelyAdUrl(targetUrl, urlState.value, settingsState.value.adBlockLevel)
                ) {
                    blockedCountState.intValue += 1
                    showNotice("Redirecionamento de anúncio bloqueado")
                    return true
                }
                return false
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                val lastUrl = urlState.value.ifBlank { settingsState.value.browserHomepage.ifBlank { "https://duckduckgo.com" } }
                val parent = view?.parent as? FrameLayout
                parent?.removeView(view)
                view?.destroy()
                val replacement = WebView(this@VrBrowserActivity).apply {
                    setLayerType(if (useOesVirtualDisplay) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_SOFTWARE, null)
                    layoutParams = FrameLayout.LayoutParams(WEB_W, WEB_H)
                    measure(
                        View.MeasureSpec.makeMeasureSpec(WEB_W, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(WEB_H, View.MeasureSpec.EXACTLY)
                    )
                    layout(0, 0, WEB_W, WEB_H)
                    setBackgroundColor(AndroidColor.rgb(15, 18, 24))
                    configureWebView(this)
                }
                webView = replacement
                if (useOesVirtualDisplay) {
                    val vdDisplay = virtualDisplay?.display
                    if (vdDisplay != null) {
                        runCatching { webPresentation?.dismiss() }
                        webPresentation = WebVrPresentation(this@VrBrowserActivity, vdDisplay, replacement, WEB_W, WEB_H).also {
                            it.show()
                        }
                    } else {
                        parent?.addView(replacement, FrameLayout.LayoutParams(WEB_W, WEB_H))
                    }
                } else {
                    (fallbackContainer ?: parent)?.addView(replacement, FrameLayout.LayoutParams(WEB_W, WEB_H))
                }
                replacement.loadUrl(lastUrl)
                return true
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) titleState.value = title
            }

            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
                val extra = view?.hitTestResult?.extra.orEmpty()
                if (extra.startsWith("http")) {
                    requestPopupConfirmation(extra, "Abrir popup / nova página?")
                    return false
                }
                // Trap anonymous JS popunders cleanly
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val trap = WebView(this@VrBrowserActivity).apply {
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(v: WebView?, r: WebResourceRequest?): Boolean {
                            val popupUrl = r?.url?.toString().orEmpty()
                            v?.destroy()
                            if (popupUrl.startsWith("http")) {
                                requestPopupConfirmation(popupUrl, "A página tentou abrir outra janela.")
                            }
                            return true
                        }
                    }
                }
                transport.webView = trap
                resultMsg.sendToTarget()
                return true
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) { callback?.onCustomViewHidden(); return }
                if (customVideoView != null) {
                    hideCustomView()
                }
                hideSystemBars()
                customVideoView = view
                customViewCallback = callback
                val autoMaskForVrSite = siteVrPassthroughState.value &&
                    !siteVrLensEnabledState.value &&
                    (AdBlockEngine.isDedicatedVrSite(urlState.value) || siteXrConsumerActive || siteXrSessionActive)
                if (autoMaskForVrSite) {
                    lensesAutoEnabledByFullscreen = true
                    useGlSiteLensState.value = false
                    siteVrLensEnabledState.value = true
                    syncSiteVrLensConfig()
                }
                val targetParent = when {
                    siteVrPassthroughState.value && siteVrLensEnabledState.value && useGlSiteLensState.value -> siteLensPresentation?.rootContainer ?: passthroughContainer
                    siteVrPassthroughState.value -> passthroughContainer
                    else -> webPresentation?.rootContainer ?: fallbackContainer
                }
                targetParent?.addView(
                    view,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }

            override fun onHideCustomView() {
                hideCustomView()
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val allowed = request.resources.filter { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }.toTypedArray()
                if (allowed.isNotEmpty()) {
                    request.grant(allowed)
                } else {
                    request.deny()
                }
            }
        }
    }

    private fun hideCustomView() {
        val v = customVideoView
        if (v != null) {
            (v.parent as? FrameLayout)?.removeView(v)
        }
        customVideoView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        if (lensesAutoEnabledByFullscreen && !siteXrSessionActive) {
            lensesAutoEnabledByFullscreen = false
            siteVrLensEnabledState.value = false
            showSiteLensCalibration.value = false
            siteLensMaskView?.visibility = View.GONE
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

    private fun attachWebViewToVirtualDisplay(surfaceTexture: SurfaceTexture) {
        val wv = webView ?: return
        releaseVirtualDisplay()
        val ok = runCatching {
            surfaceTexture.setDefaultBufferSize(WEB_W, WEB_H)
            val surf = Surface(surfaceTexture)
            val vd = displayManager?.createVirtualDisplay(
                "PlayerVRZ-Web",
                WEB_W,
                WEB_H,
                240,
                surf,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
            ) ?: error("VirtualDisplay unavailable")
            webSurface = surf
            virtualDisplay = vd
            val pres = WebVrPresentation(this, vd.display, wv, WEB_W, WEB_H)
            pres.show()
            webPresentation = pres
        }.isSuccess

        if (ok) {
            useOesVirtualDisplay = true
        } else {
            useOesVirtualDisplay = false
            (wv.parent as? FrameLayout)?.removeView(wv)
            wv.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            fallbackContainer?.addView(wv, FrameLayout.LayoutParams(WEB_W, WEB_H))
        }
        syncRenderer()
    }

    private fun releaseVirtualDisplay() {
        runCatching { webPresentation?.dismiss() }
        webPresentation = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { webSurface?.release() }
        webSurface = null
    }

    private fun syncRenderer() {
        val prev = renderer?.config
        val (hDist, hWidth, hCenterY, hCurve) = currentHudGeometry()
        val hudActive = splitStereoState.value
        renderer?.config = VrRenderConfig(
            settings = settingsState.value,
            splitStereo = splitStereoState.value,
            videoAspect = WEB_W.toFloat() / WEB_H.toFloat(),
            browserMode = true,
            useOesForBrowser = useOesVirtualDisplay,
            browserCenterY = PANEL_CENTER_Y,
            browserWidthM = PANEL_WIDTH,
            browserDistanceM = PANEL_DIST,
            browserCurveDeg = PANEL_CURVE,
            gazeProgress = prev?.gazeProgress ?: 0f,
            showGazeOnHit = prev?.showGazeOnHit ?: false,
            forceShowReticle = hudActive,
            physicalXdpi = resources.displayMetrics.xdpi,
            hudEnabled = hudActive,
            hudDistanceM = hDist,
            hudWidthM = hWidth,
            hudCenterY = hCenterY,
            hudCurveDeg = hCurve,
            hudAspect = KB_ASPECT,
            hudAlphaTarget = if (hudActive) 1f else 0f,
            topRecenterEnabled = splitStereoState.value,
            topRecenterAlphaTarget = prev?.topRecenterAlphaTarget ?: 0.78f
        )
        WebXrCompatBridge.pushStereoSplit(webView, !splitStereoState.value)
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
        val yawDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
        val rollDeg = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
        lastXrYawDeg = yawDeg
        lastXrPitchDeg = pitchDeg
        lastXrRollDeg = rollDeg
        renderer?.setHeadAngles(yawDeg, pitchDeg, rollDeg)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun parseStreamLabelHint(rawLabel: String): Pair<String, String?> {
        val trimmed = rawLabel.trim()
        return when {
            trimmed.endsWith(" [HLS]") -> trimmed.removeSuffix(" [HLS]").trim() to "HLS"
            trimmed.endsWith(" [DASH]") -> trimmed.removeSuffix(" [DASH]").trim() to "DASH"
            trimmed.endsWith(" [MP4]") -> trimmed.removeSuffix(" [MP4]").trim() to "MP4"
            else -> trimmed to null
        }
    }

    private fun launchDetectedVideoInVr(videoUrl: String) {
        val pageUrl = urlState.value
        webView?.onPause()
        startActivity(
            VrPlayerActivity.createIntent(
                context = this,
                uri = videoUrl,
                title = titleState.value,
                vrSplit = splitStereoState.value,
                referer = pageUrl,
                userAgent = currentUserAgent,
                headers = detectedVideoHeaders,
                sourcePageUrl = pageUrl,
                forceHls = detectedVideoForceHls
            )
        )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        running = true
        if (!siteVrPassthroughState.value) {
            renderer?.resetInitialPose()
            renderTopBarIfNeeded(force = true, hovered = false, progress = 0f, now = SystemClock.uptimeMillis())
            syncRenderer()
            renderActiveHud(force = true)
            glSurfaceView?.onResume()
        } else if (siteVrLensEnabledState.value && useGlSiteLensState.value) {
            siteLensGlView?.onResume()
        }
        webView?.onResume()
        rotationSensor?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        mainHandler.post(drawFrameLoop)
    }

    override fun onPause() {
        running = false
        mainHandler.removeCallbacks(drawFrameLoop)
        rotationSensor?.let { sensorManager?.unregisterListener(this, it) }
        glSurfaceView?.onPause()
        siteLensGlView?.onPause()
        webView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        running = false
        mainHandler.removeCallbacks(drawFrameLoop)
        releaseSiteLensDisplay()
        releaseVirtualDisplay()
        webView?.destroy()
        webView = null
        if (!frameA.isRecycled) frameA.recycle()
        if (!frameB.isRecycled) frameB.recycle()
        if (!kbBitmapA.isRecycled) kbBitmapA.recycle()
        if (!kbBitmapB.isRecycled) kbBitmapB.recycle()
        if (!topBarBitmapA.isRecycled) topBarBitmapA.recycle()
        if (!topBarBitmapB.isRecycled) topBarBitmapB.recycle()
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
