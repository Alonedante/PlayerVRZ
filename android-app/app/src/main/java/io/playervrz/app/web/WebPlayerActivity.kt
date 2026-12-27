package io.playervrz.app.web

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.MotionEvent
import android.view.Surface
import android.view.View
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
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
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
import io.playervrz.app.data.AdBlockLevel
import io.playervrz.app.data.BlockedRequest
import io.playervrz.app.data.BrowserBookmark
import io.playervrz.app.data.BrowserStore
import io.playervrz.app.data.DetectedStream
import io.playervrz.app.data.HeadsetProfile
import io.playervrz.app.data.PendingNavigation
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.player.RegularPlayerActivity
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
import io.playervrz.app.vr.VrPlayerActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.UUID

/**
 * Full Multi-Tab In-App Browser modeled closely after the reference InAppBrowserActivity:
 * - Address/Search bar + SSL icon + loading progress bar
 * - 5-level AdBlock Shield (Off / Light / Balanced / Strict / Aggressive) + per-site toggle + blocked log
 * - Invisible overlay / clickjacking killer & popup/redirect guard (ALWAYS asks before opening new pages!)
 * - Multi-tab manager, Bookmarks, Find in Page, Desktop Site, Smart Darken Pages, Text Zoom
 * - Detected HTML5/HLS/DASH/MP4 video bar -> Play in VR / 2D / Download / Copy
 * - One-tap "Ver página em VR" launching VrBrowserActivity on the current page!
 */
class WebPlayerActivity : ComponentActivity(), SensorEventListener {

    private class BrowserTabHolder(
        val id: String = UUID.randomUUID().toString(),
        var webView: WebView? = null
    ) {
        val url = mutableStateOf("https://duckduckgo.com")
        val title = mutableStateOf("Nova aba")
        val progress = mutableIntStateOf(0)
        val canGoBack = mutableStateOf(false)
        val canGoForward = mutableStateOf(false)
        val blockedRequests = mutableStateListOf<BlockedRequest>()
        val detectedStreams = mutableStateListOf<DetectedStream>()
        val temporarilyAllowedHosts = mutableSetOf<String>()
        var lastUserTapMs = 0L
        var redirectToastShown = false
        @Volatile var userAgent: String = StreamDataSourceFactory.DEFAULT_MOBILE_UA
    }

    private lateinit var browserStore: BrowserStore
    private val settingsState = mutableStateOf(PlayerVrzSettings())
    private val tabs = mutableStateListOf<BrowserTabHolder>()
    private val activeTabIndex = mutableIntStateOf(0)

    private val urlBarText = mutableStateOf("")
    private val urlBarFocused = mutableStateOf(false)
    private val desktopModeState = mutableStateOf(false)
    private val darkenModeState = mutableStateOf(false)
    private val textZoomState = mutableIntStateOf(100)
    private val bookmarksState = mutableStateListOf<BrowserBookmark>()

    private val pendingNavState = mutableStateOf<PendingNavigation?>(null)
    private val pendingDownloadState = mutableStateOf<Pair<String, String>?>(null)

    private val showShieldSheet = mutableStateOf(false)
    private val showTabsSheet = mutableStateOf(false)
    private val showStreamsSheet = mutableStateOf(false)
    private val selectedStreamForChoice = mutableStateOf<DetectedStream?>(null)
    private val mediaBannerDismissed = mutableStateOf(false)
    private val showBookmarksSheet = mutableStateOf(false)
    private val showMenu = mutableStateOf(false)
    private val showFindBar = mutableStateOf(false)
    private val findQuery = mutableStateOf("")
    private val findMatchInfo = mutableStateOf("")
    private val customFullscreenView = mutableStateOf<View?>(null)
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private val siteXrActiveState = mutableStateOf(false)
    private val siteVrLensOverlayState = mutableStateOf(false)
    private val siteVrLensBridgePct = mutableStateOf(SiteVrLensConfig.DEFAULT_BRIDGE_PERCENT)
    private val showSiteLensCalibration = mutableStateOf(false)
    private var siteLensMaskView: SiteVrLensMaskView? = null

    private var webContainer: FrameLayout? = null
    private var clearOnExit = false

    // Lazy sensor head-tracking for site-native VR players (AstalaVR, Eporner VR, WebXR, 360°)
    private var sensorManager: SensorManager? = null
    private var rotationSensor: Sensor? = null
    private val sensorHandler = Handler(Looper.getMainLooper())
    private val rotMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    @Volatile private var siteXrConsumerActive = false
    @Volatile private var siteXrSessionActive = false
    @Volatile private var xrYawDeg = 0f
    @Volatile private var xrPitchDeg = 0f
    @Volatile private var xrRollDeg = 0f
    @Volatile private var xrYawOffset = 0f
    @Volatile private var xrPitchOffset = 0f
    @Volatile private var hasXrBasePose = false
    private var sensorLoopRunning = false
    private val xrPoseLoop = object : Runnable {
        override fun run() {
            if (!sensorLoopRunning || !(siteXrConsumerActive || siteXrSessionActive)) return
            WebXrCompatBridge.pushHeadPose(
                currentTab()?.webView,
                yawDeg = xrYawDeg - xrYawOffset,
                pitchDeg = xrPitchDeg - xrPitchOffset,
                rollDeg = xrRollDeg
            )
            sensorHandler.postDelayed(this, 32L)
        }
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        browserStore = BrowserStore(this)
        bookmarksState.addAll(browserStore.loadBookmarks())
        siteVrLensBridgePct.value = SiteVrLensConfig.loadBridgePercent(this)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (showSiteLensCalibration.value) {
                    showSiteLensCalibration.value = false
                    return
                }
                if (siteXrActiveState.value) {
                    exitSiteVrSessionUi(endXr = true)
                    return
                }
                if (customFullscreenView.value != null) {
                    hideCustomView()
                    return
                }
                val tab = currentTab()
                if (tab?.webView?.canGoBack() == true) {
                    tab.webView?.goBack()
                } else {
                    finish()
                }
            }
        })

        val extraUrl = intent.getStringExtra(EXTRA_URL)
        val app = application as PlayerVrzApp

        lifecycleScope.launch {
            val s = app.store.settingsFlow.first()
            settingsState.value = s
            clearOnExit = s.browserClearOnExit
            desktopModeState.value = s.browserDesktopDefault
            darkenModeState.value = s.browserDarkenPages
            textZoomState.value = s.browserTextZoom.coerceIn(50, 250)

            val initialUrl = extraUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?: s.browserHomepage.ifBlank { "https://duckduckgo.com" }
            if (tabs.isEmpty()) {
                createAndActivateTab(initialUrl)
            }
        }

        setContent {
            val s = settingsState.value
            val tab = currentTab()
            val accent = MaterialTheme.colorScheme.primary
            val focusManager = LocalFocusManager.current

            val activeUrl = tab?.url?.value.orEmpty()
            val activeHost = AdBlockEngine.extractHost(activeUrl)
            val sitePaused = browserStore.isHostAdBlockPaused(activeHost)
            val blockedCount = tab?.blockedRequests?.size ?: 0
            val streamCount = tab?.detectedStreams?.size ?: 0
            val isHttps = activeUrl.startsWith("https://")
            val isBookmarked = bookmarksState.any { it.url == activeUrl }

            PlayerVrzTheme(privateSession = s.privateSession) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    Column(Modifier.fillMaxSize()) {
                        // Clean OLED Top Bar matching reference browser (← → [🔒 host] ↻ ⋮)
                        Surface(color = Color(0xFF06070A), modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (tab?.canGoBack?.value == true) {
                                                tab.webView?.goBack()
                                            } else {
                                                finish()
                                            }
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }

                                    IconButton(
                                        enabled = tab?.canGoForward?.value == true,
                                        onClick = { tab?.webView?.goForward() },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = "Avançar",
                                            tint = if (tab?.canGoForward?.value == true) Color.White else VrzTextDim.copy(alpha = 0.35f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    // Address / Search Field
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color(0xFF12161F),
                                        border = BorderStroke(1.dp, if (urlBarFocused.value) accent else Color(0xFF1E2432)),
                                        modifier = Modifier.weight(1f).height(36.dp).padding(horizontal = 4.dp)
                                    ) {
                                        Row(
                                            Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                if (isHttps) Icons.Rounded.Lock else Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = if (isHttps) VrzGreen else VrzDanger,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            BasicTextField(
                                                value = if (urlBarFocused.value) urlBarText.value else (activeHost.ifBlank { activeUrl }),
                                                onValueChange = {
                                                    urlBarFocused.value = true
                                                    urlBarText.value = it
                                                },
                                                singleLine = true,
                                                cursorBrush = SolidColor(accent),
                                                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                                keyboardActions = KeyboardActions(onGo = {
                                                    navigateInput(urlBarText.value)
                                                    urlBarFocused.value = false
                                                    focusManager.clearFocus()
                                                }),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        urlBarText.value = activeUrl
                                                        urlBarFocused.value = true
                                                    }
                                            )
                                            if (urlBarFocused.value) {
                                                IconButton(
                                                    onClick = { urlBarText.value = "" },
                                                    modifier = Modifier.size(22.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Close, contentDescription = "Limpar", tint = VrzTextDim, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = { tab?.webView?.reload() },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Recarregar", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }

                                    Box {
                                        IconButton(onClick = { showMenu.value = true }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                        DropdownMenu(expanded = showMenu.value, onDismissRequest = { showMenu.value = false }) {
                                            DropdownMenuItem(
                                                text = { Text("Ver página em VR") },
                                                leadingIcon = { Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = accent) },
                                                onClick = { showMenu.value = false; openCurrentInVrBrowser() }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (blockedCount > 0) "Escudo Anti-Anúncios ($blockedCount)" else "Escudo Anti-Anúncios") },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.Shield,
                                                        contentDescription = null,
                                                        tint = if (sitePaused || s.adBlockLevel == AdBlockLevel.OFF) VrzTextDim else VrzGreen
                                                    )
                                                },
                                                onClick = { showMenu.value = false; showShieldSheet.value = true }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Início") },
                                                leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                                                onClick = {
                                                    showMenu.value = false
                                                    navigateInput(s.browserHomepage.ifBlank { "https://duckduckgo.com" })
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (isBookmarked) "Remover favorito" else "Favoritar página") },
                                                leadingIcon = { Icon(if (isBookmarked) Icons.Rounded.BookmarkRemove else Icons.Rounded.BookmarkAdd, contentDescription = null) },
                                                onClick = {
                                                    showMenu.value = false
                                                    if (isBookmarked) {
                                                        browserStore.removeBookmark(activeUrl)
                                                        Toast.makeText(this@WebPlayerActivity, "Favorito removido", Toast.LENGTH_SHORT).show()
                                                    } else if (browserStore.addBookmark(tab?.title?.value.orEmpty(), activeUrl, s.privateSession)) {
                                                        Toast.makeText(this@WebPlayerActivity, "Favorito salvo", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(this@WebPlayerActivity, "Não salvo em sessão privada", Toast.LENGTH_SHORT).show()
                                                    }
                                                    bookmarksState.clear(); bookmarksState.addAll(browserStore.loadBookmarks())
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Favoritos") },
                                                leadingIcon = { Icon(Icons.Rounded.Bookmarks, contentDescription = null) },
                                                onClick = { showMenu.value = false; showBookmarksSheet.value = true }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Buscar na página") },
                                                leadingIcon = { Icon(Icons.Rounded.FindInPage, contentDescription = null) },
                                                onClick = { showMenu.value = false; showFindBar.value = true }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (desktopModeState.value) "Modo mobile" else "Site para computador") },
                                                leadingIcon = { Icon(Icons.Rounded.DesktopWindows, contentDescription = null) },
                                                onClick = {
                                                    showMenu.value = false
                                                    desktopModeState.value = !desktopModeState.value
                                                    applySettingsToAllTabs()
                                                    tab?.webView?.reload()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (darkenModeState.value) "Desativar tema escuro" else "Escurecer páginas") },
                                                leadingIcon = { Icon(Icons.Rounded.Security, contentDescription = null) },
                                                onClick = {
                                                    showMenu.value = false
                                                    darkenModeState.value = !darkenModeState.value
                                                    tab?.webView?.reload()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Dados de sites e exceções") },
                                                leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null) },
                                                onClick = {
                                                    showMenu.value = false
                                                    startActivity(Intent(this@WebPlayerActivity, BrowserDataActivity::class.java))
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Limpar cookies e cache") },
                                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                                onClick = { showMenu.value = false; wipeAllWebData() }
                                            )
                                        }
                                    }
                                }

                                // Sleek horizontal pill tab strip (matches reference browser)
                                LazyRow(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    itemsIndexed(tabs) { idx, holder ->
                                        val isActive = idx == activeTabIndex.intValue
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isActive) Color(0xFF1A2540) else Color(0xFF0E121B),
                                            border = BorderStroke(1.dp, if (isActive) Color(0xFF42599A) else Color(0xFF1C2230)),
                                            modifier = Modifier.clickable {
                                                activeTabIndex.intValue = idx
                                                attachActiveWebView()
                                            }
                                        ) {
                                            Row(
                                                Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    holder.title.value.ifBlank { "Nova aba" },
                                                    color = if (isActive) Color.White else VrzTextDim,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.width(120.dp)
                                                )
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "Fechar aba",
                                                    tint = if (isActive) Color.White.copy(alpha = 0.8f) else VrzTextDim.copy(alpha = 0.6f),
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clickable { closeTab(idx) }
                                                )
                                            }
                                        }
                                    }
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(0xFF0E121B),
                                            border = BorderStroke(1.dp, Color(0xFF1C2230)),
                                            modifier = Modifier.clickable {
                                                createAndActivateTab(s.browserHomepage.ifBlank { "https://duckduckgo.com" })
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.Add,
                                                contentDescription = "Nova aba",
                                                tint = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp).size(15.dp)
                                            )
                                        }
                                    }
                                }

                                val progress = tab?.progress?.intValue ?: 0
                                if (progress in 1..99) {
                                    LinearProgressIndicator(
                                        progress = { progress / 100f },
                                        color = accent,
                                        trackColor = Color.Transparent,
                                        modifier = Modifier.fillMaxWidth().height(2.dp)
                                    )
                                }
                            }
                        }

                        // Find in page bar
                        AnimatedVisibility(visible = showFindBar.value) {
                            Surface(color = VrzSurface2, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = findQuery.value,
                                        onValueChange = {
                                            findQuery.value = it
                                            tab?.webView?.findAllAsync(it)
                                        },
                                        placeholder = { Text("Buscar na página", fontSize = 12.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(findMatchInfo.value, color = VrzTextDim, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp))
                                    IconButton(onClick = { tab?.webView?.findNext(false) }) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Anterior", tint = VrzText) }
                                    IconButton(onClick = { tab?.webView?.findNext(true) }) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Próximo", tint = VrzText) }
                                    IconButton(onClick = {
                                        showFindBar.value = false
                                        tab?.webView?.clearMatches()
                                        findQuery.value = ""
                                    }) { Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = VrzText) }
                                }
                            }
                        }

                        // Floating Detected Media Banner (matches reference "Reproduzir mídia detectada")
                        AnimatedVisibility(visible = streamCount > 0 && !mediaBannerDismissed.value) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .background(Color.Black)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF1E2952),
                                    border = BorderStroke(1.dp, Color(0xFF394D8F)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showStreamsSheet.value = true }
                                ) {
                                    Row(
                                        Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (streamCount > 1) "Reproduzir mídia detectada ($streamCount)" else "Reproduzir mídia detectada",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                val first = tab?.detectedStreams?.firstOrNull()
                                                if (first != null) {
                                                    pendingDownloadState.value = first.url to "${first.label}.${first.kind.lowercase()}"
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = "Baixar", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(17.dp))
                                        }
                                        IconButton(
                                            onClick = { mediaBannerDismissed.value = true },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Fechar aviso", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(17.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // WebView Container (full remaining OLED height — no bulky bottom toolbar!)
                        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
                            AndroidView(
                                factory = { ctx ->
                                    FrameLayout(ctx).also {
                                        webContainer = it
                                        attachActiveWebView()
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Custom Fullscreen Video View (for sites using HTML5 fullscreen)
                    customFullscreenView.value?.let { fsView ->
                        AndroidView(factory = { fsView }, modifier = Modifier.fillMaxSize().background(Color.Black))
                    }

                    // Pure OLED black rounded lens contour + wide center nose-bridge divider
                    // (removes harsh flat seam during site-native VR / WebXR / VR-site fullscreen)
                    val isImmersiveSiteVr = siteXrActiveState.value || customFullscreenView.value != null
                    val lensMaskOn = siteVrLensOverlayState.value
                    val isVrSiteNow = AdBlockEngine.isDedicatedVrSite(activeUrl) || siteXrConsumerActive || siteXrActiveState.value
                    if (isImmersiveSiteVr && lensMaskOn) {
                        AndroidView(
                            factory = { ctx ->
                                SiteVrLensMaskView(ctx).apply {
                                    updateConfig(currentSiteVrLensConfig())
                                    siteLensMaskView = this
                                }
                            },
                            update = { mask ->
                                mask.updateConfig(currentSiteVrLensConfig())
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (isImmersiveSiteVr && (isVrSiteNow || lensMaskOn)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.56f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clickable {
                                    if (siteXrActiveState.value) {
                                        exitSiteVrSessionUi(endXr = true)
                                    } else {
                                        hideCustomView()
                                    }
                                }
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Sair do VR", tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("Sair", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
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
                                color = if (lensMaskOn) accent.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.56f),
                                border = BorderStroke(1.dp, if (lensMaskOn) accent else Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier.clickable {
                                    siteVrLensOverlayState.value = !lensMaskOn
                                    if (!siteVrLensOverlayState.value) showSiteLensCalibration.value = false
                                    hideSystemBars()
                                }
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = "Lentes VR", tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text(if (lensMaskOn) "Lentes ON" else "Lentes VR", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }

                            if (lensMaskOn) {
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

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Black.copy(alpha = 0.56f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier.clickable { openCurrentInVrBrowser() }
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.ViewInAr, contentDescription = "Abrir em modo óptico 3D", tint = accent, modifier = Modifier.size(14.dp))
                                    Text("3D", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        if (showSiteLensCalibration.value) {
                            SiteVrLensCalibrationPanel(
                                settings = settingsState.value,
                                bridgePercent = siteVrLensBridgePct.value,
                                sbsMode = true,
                                showSbsToggle = false,
                                onSelectPreset = { preset -> applyHeadsetPresetLive(preset) },
                                onUpdateSettings = { updated -> updateSiteLensSettingsLive(updated) },
                                onBridgeChange = { pct ->
                                    siteVrLensBridgePct.value = pct
                                    SiteVrLensConfig.saveBridgePercent(this@WebPlayerActivity, pct)
                                    siteLensMaskView?.updateConfig(currentSiteVrLensConfig())
                                },
                                onSbsModeChange = {},
                                onReset = { resetSiteLensDefaults() },
                                onClose = { showSiteLensCalibration.value = false },
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }

                    // Popup / New Page / Redirect Confirmation Dialog (ALWAYS asks!)
                    pendingNavState.value?.let { req ->
                        AlertDialog(
                            onDismissRequest = { pendingNavState.value = null },
                            containerColor = VrzSurface,
                            titleContentColor = VrzText,
                            textContentColor = VrzTextDim,
                            title = {
                                Text(if (req.likelyAd) "Anúncio / popup bloqueado" else "Abrir nova página?")
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(req.reason, color = VrzTextDim, fontSize = 13.sp)
                                    Text(req.url.take(180), color = if (req.likelyAd) VrzDanger else accent, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        pendingNavState.value = null
                                        createAndActivateTab(req.url)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (req.likelyAd) VrzDanger else accent)
                                ) { Text("Nova aba") }
                            },
                            dismissButton = {
                                Row {
                                    TextButton(onClick = {
                                        val target = req.url
                                        pendingNavState.value = null
                                        currentTab()?.temporarilyAllowedHosts?.add(AdBlockEngine.extractHost(target))
                                        currentTab()?.webView?.loadUrl(target)
                                    }) { Text("Abrir aqui", color = VrzText) }
                                    TextButton(onClick = { pendingNavState.value = null }) { Text("Bloquear", color = VrzTextDim) }
                                }
                            }
                        )
                    }

                    // Download Confirmation Dialog
                    pendingDownloadState.value?.let { (dlUrl, dlName) ->
                        AlertDialog(
                            onDismissRequest = { pendingDownloadState.value = null },
                            containerColor = VrzSurface,
                            title = { Text("Baixar arquivo?", color = VrzText) },
                            text = { Text("$dlName\n$dlUrl", color = VrzTextDim, fontSize = 12.sp, maxLines = 4, overflow = TextOverflow.Ellipsis) },
                            confirmButton = {
                                Button(onClick = {
                                    pendingDownloadState.value = null
                                    enqueueDownload(dlUrl, dlName)
                                }) { Text("Baixar") }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingDownloadState.value = null }) { Text("Cancelar", color = VrzTextDim) }
                            }
                        )
                    }

                    // AdBlock Shield Sheet
                    if (showShieldSheet.value) {
                        ModalBottomSheet(onDismissRequest = { showShieldSheet.value = false }, containerColor = VrzSurface) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Escudo Anti-Anúncios e Popups", color = VrzText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Bloqueia anúncios, banners fixos, overlays invisíveis, popunders e redirecionamentos automáticos.", color = VrzTextDim, fontSize = 12.sp)

                                if (activeHost.isNotBlank()) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(Modifier.weight(1f)) {
                                            Text("Ativo em $activeHost", color = VrzText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                            Text(if (sitePaused) "Pausado somente neste site" else "Proteção ativa neste site", color = VrzTextDim, fontSize = 12.sp)
                                        }
                                        Switch(checked = !sitePaused, onCheckedChange = { on ->
                                            browserStore.setHostAdBlockPaused(activeHost, !on)
                                            tab?.webView?.reload()
                                        })
                                    }
                                }

                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AdBlockLevel.entries.forEach { lvl ->
                                        FilterChip(
                                            selected = s.adBlockLevel == lvl,
                                            onClick = {
                                                settingsState.value = s.copy(adBlockLevel = lvl)
                                                lifecycleScope.launch { app.store.saveAdBlockLevel(lvl) }
                                                tab?.webView?.reload()
                                            },
                                            label = { Text(lvl.label, fontSize = 10.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = accent,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                containerColor = VrzSurface2,
                                                labelColor = VrzText
                                            )
                                        )
                                    }
                                }
                                Text(s.adBlockLevel.summary, color = VrzTextDim, fontSize = 12.sp)

                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Zoom do texto: ${textZoomState.intValue}%", color = VrzText, fontSize = 13.sp)
                                    Slider(
                                        value = textZoomState.intValue.toFloat(),
                                        onValueChange = {
                                            textZoomState.intValue = it.toInt()
                                            tab?.webView?.settings?.textZoom = it.toInt()
                                        },
                                        valueRange = 50f..250f,
                                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                                        modifier = Modifier.width(160.dp)
                                    )
                                }

                                Text("Bloqueios nesta página ($blockedCount)", color = VrzText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                LazyColumn(Modifier.fillMaxWidth().height(160.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val list = tab?.blockedRequests ?: emptyList()
                                    if (list.isEmpty()) {
                                        item { Text("Nada bloqueado nesta página ainda.", color = VrzTextDim, fontSize = 12.sp) }
                                    } else {
                                        items(list.take(30)) { item ->
                                            Surface(shape = RoundedCornerShape(10.dp), color = VrzSurface2, modifier = Modifier.fillMaxWidth()) {
                                                Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                    Column(Modifier.weight(1f)) {
                                                        Text(item.host.ifBlank { item.url }, color = VrzText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(item.reason, color = VrzDanger, fontSize = 10.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }

                    // Multi-Tab Sheet
                    if (showTabsSheet.value) {
                        ModalBottomSheet(onDismissRequest = { showTabsSheet.value = false }, containerColor = VrzSurface) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Abas (${tabs.size})", color = VrzText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Button(onClick = {
                                        showTabsSheet.value = false
                                        createAndActivateTab(s.browserHomepage.ifBlank { "https://duckduckgo.com" })
                                    }) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Nova aba")
                                    }
                                }
                                LazyColumn(Modifier.fillMaxWidth().height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(tabs.size) { idx ->
                                        val holder = tabs[idx]
                                        val selected = idx == activeTabIndex.intValue
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) accent.copy(alpha = 0.16f) else VrzSurface2,
                                            border = BorderStroke(1.dp, if (selected) accent else VrzOutline),
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                activeTabIndex.intValue = idx
                                                attachActiveWebView()
                                                showTabsSheet.value = false
                                            }
                                        ) {
                                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(holder.title.value, color = VrzText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(holder.url.value, color = VrzTextDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                IconButton(onClick = { closeTab(idx) }) {
                                                    Icon(Icons.Rounded.Close, contentDescription = "Fechar aba", tint = VrzTextDim)
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }

                    // "Vídeos nesta página" OLED Sheet (matches reference browser)
                    if (showStreamsSheet.value) {
                        ModalBottomSheet(onDismissRequest = { showStreamsSheet.value = false }, containerColor = Color(0xFF10131B)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Vídeos nesta página", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { showStreamsSheet.value = false }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = VrzTextDim, modifier = Modifier.size(18.dp))
                                    }
                                }
                                LazyColumn(Modifier.fillMaxWidth().height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(tab?.detectedStreams ?: emptyList()) { stream ->
                                        val streamHost = AdBlockEngine.extractHost(stream.url)
                                        val displayFile = Uri.parse(stream.url).lastPathSegment?.takeIf { it.isNotBlank() } ?: stream.label
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(0xFF171B26),
                                            border = BorderStroke(1.dp, Color(0xFF252C3D)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    showStreamsSheet.value = false
                                                    selectedStreamForChoice.value = stream
                                                }
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        displayFile,
                                                        color = Color.White,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${stream.kind} · Pronto${if (streamHost.isNotBlank()) " · $streamHost" else ""}",
                                                        color = VrzTextDim,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                IconButton(onClick = {
                                                    pendingDownloadState.value = stream.url to "$displayFile.${stream.kind.lowercase()}"
                                                }) {
                                                    Icon(Icons.Rounded.Download, contentDescription = "Baixar", tint = Color.White.copy(alpha = 0.85f))
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }

                    // "Escolher reprodução" OLED Sheet (Assistir em VR vs Assistir em 2D)
                    selectedStreamForChoice.value?.let { stream ->
                        val displayFile = Uri.parse(stream.url).lastPathSegment?.takeIf { it.isNotBlank() } ?: stream.label
                        val forceHls = stream.kind == "HLS"
                        ModalBottomSheet(onDismissRequest = { selectedStreamForChoice.value = null }, containerColor = Color(0xFF10131B)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Escolher reprodução", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        Text("${stream.kind} · $displayFile", color = VrzTextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { selectedStreamForChoice.value = null }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = VrzTextDim, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color(0xFF192447),
                                        border = BorderStroke(1.dp, Color(0xFF42599A)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedStreamForChoice.value = null
                                                val pageUrl = tab?.url?.value
                                                val ua = tab?.userAgent
                                                startActivity(
                                                    VrPlayerActivity.createIntent(
                                                        this@WebPlayerActivity,
                                                        stream.url,
                                                        stream.label,
                                                        vrSplit = true,
                                                        referer = pageUrl,
                                                        userAgent = ua,
                                                        headers = stream.headers,
                                                        sourcePageUrl = pageUrl,
                                                        forceHls = forceHls
                                                    )
                                                )
                                            }
                                    ) {
                                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                            Text("Assistir em VR", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Text("Detectar automaticamente ao iniciar", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color(0xFF171B26),
                                        border = BorderStroke(1.dp, Color(0xFF283044)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedStreamForChoice.value = null
                                                val pageUrl = tab?.url?.value
                                                val ua = tab?.userAgent
                                                startActivity(
                                                    RegularPlayerActivity.createIntent(
                                                        this@WebPlayerActivity,
                                                        stream.url,
                                                        stream.label,
                                                        referer = pageUrl,
                                                        userAgent = ua,
                                                        headers = stream.headers,
                                                        sourcePageUrl = pageUrl,
                                                        forceHls = forceHls
                                                    )
                                                )
                                            }
                                    ) {
                                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                            Text("Assistir em 2D", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Text("Neste telefone", color = VrzTextDim, fontSize = 11.sp)
                                        }
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            selectedStreamForChoice.value = null
                                            pendingDownloadState.value = stream.url to "$displayFile.${stream.kind.lowercase()}"
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Baixar", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { copyText(stream.url) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Copiar link", fontSize = 12.sp)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }

                    // Bookmarks Sheet
                    if (showBookmarksSheet.value) {
                        ModalBottomSheet(onDismissRequest = { showBookmarksSheet.value = false }, containerColor = VrzSurface) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Favoritos", color = VrzText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                LazyColumn(Modifier.fillMaxWidth().height(240.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(bookmarksState) { bm ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp), color = VrzSurface2,
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                showBookmarksSheet.value = false
                                                navigateInput(bm.url)
                                            }
                                        ) {
                                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(bm.title, color = VrzText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                                    Text(bm.url, color = VrzTextDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                IconButton(onClick = {
                                                    browserStore.removeBookmark(bm.url)
                                                    bookmarksState.clear(); bookmarksState.addAll(browserStore.loadBookmarks())
                                                }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover", tint = VrzDanger) }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun currentTab(): BrowserTabHolder? =
        tabs.getOrNull(activeTabIndex.intValue.coerceIn(0, (tabs.size - 1).coerceAtLeast(0)))

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun createAndActivateTab(url: String) {
        val holder = BrowserTabHolder()
        val wv = WebView(this).apply {
            configureWebView(this, holder)
        }
        holder.webView = wv
        holder.url.value = url
        tabs.add(holder)
        activeTabIndex.intValue = tabs.lastIndex
        attachActiveWebView()
        wv.loadUrl(url)
    }

    private fun closeTab(index: Int) {
        if (tabs.size <= 1) {
            tabs.firstOrNull()?.webView?.loadUrl(settingsState.value.browserHomepage.ifBlank { "https://duckduckgo.com" })
            return
        }
        val removed = tabs.removeAt(index)
        removed.webView?.destroy()
        activeTabIndex.intValue = index.coerceAtMost(tabs.lastIndex)
        attachActiveWebView()
    }

    private fun attachActiveWebView() {
        val container = webContainer ?: return
        container.removeAllViews()
        currentTab()?.webView?.let { wv ->
            (wv.parent as? FrameLayout)?.removeView(wv)
            container.addView(wv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
    }

    private fun applySettingsToAllTabs() {
        tabs.forEach { holder ->
            holder.webView?.settings?.apply {
                textZoom = textZoomState.intValue.coerceIn(50, 250)
                userAgentString = if (desktopModeState.value) DESKTOP_UA else null
                holder.userAgent = userAgentString ?: StreamDataSourceFactory.DEFAULT_MOBILE_UA
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun configureWebView(wv: WebView, holder: BrowserTabHolder) {
        // Allow third-party iframe cookies so embedded video players (Blogger, anime hosts, etc.) authenticate;
        // AdBlockEngine still blocks all ad/tracker/popunder domains and pre-rolls.
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            allowFileAccess = false
            allowContentAccess = false
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            textZoom = textZoomState.intValue.coerceIn(50, 250)
            if (desktopModeState.value) userAgentString = DESKTOP_UA
            holder.userAgent = userAgentString ?: StreamDataSourceFactory.DEFAULT_MOBILE_UA
        }
        WebXrCompatBridge.installDocumentStartScript(wv, defaultStereoSplit = true)

        wv.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_DOWN || ev.action == MotionEvent.ACTION_UP) {
                holder.lastUserTapMs = System.currentTimeMillis()
            }
            false
        }

        wv.setFindListener { activeOrdinal, count, isDone ->
            if (isDone) findMatchInfo.value = if (count > 0) "${activeOrdinal + 1}/$count" else "0/0"
        }

        wv.addJavascriptInterface(object {
            @JavascriptInterface
            fun onPopupRequest(targetUrl: String) {
                runOnUiThread {
                    if (targetUrl.isBlank()) return@runOnUiThread
                    val ad = AdBlockEngine.isLikelyAdUrl(targetUrl, holder.url.value, settingsState.value.adBlockLevel)
                    if (ad) {
                        recordBlocked(holder, targetUrl, "Popup / janela de anúncio")
                        if (settingsState.value.browserRedirectNotice && !holder.redirectToastShown) {
                            holder.redirectToastShown = true
                            Toast.makeText(this@WebPlayerActivity, "Popup de anúncio bloqueado", Toast.LENGTH_SHORT).show()
                        }
                        return@runOnUiThread
                    }
                    pendingNavState.value = PendingNavigation(
                        url = targetUrl,
                        reason = "A página tentou abrir uma nova janela/aba.",
                        likelyAd = false,
                        fromPopup = true
                    )
                }
            }

            @JavascriptInterface
            fun onOverlayKilled(count: Int) {
                runOnUiThread {
                    repeat(count.coerceAtMost(3)) {
                        recordBlocked(holder, holder.url.value, "Overlay invisível / clique falso removido")
                    }
                }
            }

            @JavascriptInterface
            fun onVideoFound(streamUrl: String, label: String) {
                runOnUiThread { addDetectedStream(holder, streamUrl, label) }
            }

            @JavascriptInterface
            fun onSiteXrConsumerChanged(active: Boolean) {
                siteXrConsumerActive = active
                runOnUiThread { syncXrSensorState() }
            }

            @JavascriptInterface
            fun onSiteXrSessionState(active: Boolean, mode: String) {
                siteXrSessionActive = active
                runOnUiThread {
                    siteXrActiveState.value = active
                    if (active) {
                        hasXrBasePose = false
                        siteVrLensOverlayState.value = true
                        enterImmersiveVrWindow()
                        Toast.makeText(
                            this@WebPlayerActivity,
                            "Player VR do site ativo · Lentes ajustadas",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        showSiteLensCalibration.value = false
                        if (customFullscreenView.value == null) {
                            siteVrLensOverlayState.value = false
                            exitImmersiveVrWindow()
                        }
                    }
                    syncXrSensorState()
                }
            }
        }, "PlayerVrzBridge")

        wv.setDownloadListener { dlUrl, _, contentDisposition, mimeType, _ ->
            val name = Uri.parse(dlUrl).lastPathSegment?.takeIf { it.isNotBlank() }
                ?: contentDisposition?.substringAfter("filename=", "")?.trim('"')
                ?: if (mimeType.contains("video")) "video_playervrz.mp4" else "arquivo"
            pendingDownloadState.value = dlUrl to name
        }

        wv.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (url != null) {
                    holder.url.value = url
                    holder.blockedRequests.clear()
                    holder.detectedStreams.clear()
                    mediaBannerDismissed.value = false
                    holder.redirectToastShown = false
                    holder.canGoBack.value = view?.canGoBack() == true
                    holder.canGoForward.value = view?.canGoForward() == true
                    siteXrConsumerActive = false
                    siteXrSessionActive = false
                    hasXrBasePose = false
                    syncXrSensorState()
                    view?.evaluateJavascript(WebXrCompatBridge.buildInitScript(defaultStereoSplit = true), null)
                    browserStore.recordVisitedHost(AdBlockEngine.extractHost(url), settingsState.value.privateSession)
                }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                injectShield(view, url ?: holder.url.value)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                holder.progress.intValue = 100
                holder.canGoBack.value = view?.canGoBack() == true
                holder.canGoForward.value = view?.canGoForward() == true
                injectShield(view, url ?: holder.url.value)
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                val failedIdx = tabs.indexOf(holder)
                if (failedIdx >= 0) {
                    val lastUrl = holder.url.value.ifBlank { settingsState.value.browserHomepage.ifBlank { "https://duckduckgo.com" } }
                    val replacement = WebView(this@WebPlayerActivity).apply {
                        configureWebView(this, holder)
                    }
                    holder.webView = replacement
                    if (failedIdx == activeTabIndex.intValue) {
                        attachActiveWebView()
                    }
                    replacement.loadUrl(lastUrl)
                }
                return true
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                val pageUrl = holder.url.value
                val host = AdBlockEngine.extractHost(pageUrl)
                val sitePaused = browserStore.isHostAdBlockPaused(host)

                if (!sitePaused && !holder.temporarilyAllowedHosts.contains(AdBlockEngine.extractHost(reqUrl)) &&
                    AdBlockEngine.isLikelyAdUrl(reqUrl, pageUrl, settingsState.value.adBlockLevel)
                ) {
                    runOnUiThread { recordBlocked(holder, reqUrl, "Anúncio / rastreador bloqueado") }
                    return AdBlockEngine.emptyResponse()
                }

                if (settingsState.value.browserFindWithoutPlay && AdBlockEngine.isLikelyStreamUrl(reqUrl)) {
                    val captured = StreamDataSourceFactory.buildHeadersBundleMap(
                        referer = pageUrl,
                        userAgent = holder.userAgent,
                        capturedHeaders = request.requestHeaders ?: emptyMap()
                    )
                    runOnUiThread { addDetectedStream(holder, reqUrl, holder.title.value, captured) }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return true
                val scheme = uri.scheme?.lowercase().orEmpty()
                val targetUrl = uri.toString()

                if (scheme == "deovr" || scheme == "cardboard" || scheme == "vrplayer") {
                    Toast.makeText(this@WebPlayerActivity, "Use o player VR do próprio site (WebXR) ou Player do app", Toast.LENGTH_SHORT).show()
                    return true
                }
                if (scheme != "http" && scheme != "https") {
                    Toast.makeText(this@WebPlayerActivity, "Esquema externo bloqueado ($scheme)", Toast.LENGTH_SHORT).show()
                    return true
                }

                val pageUrl = holder.url.value
                val host = AdBlockEngine.extractHost(targetUrl)
                val sitePaused = browserStore.isHostAdBlockPaused(AdBlockEngine.extractHost(pageUrl))

                // Check if ad domain redirect
                if (!sitePaused && !holder.temporarilyAllowedHosts.contains(host) &&
                    AdBlockEngine.isLikelyAdUrl(targetUrl, pageUrl, settingsState.value.adBlockLevel)
                ) {
                    recordBlocked(holder, targetUrl, "Redirecionamento para anúncio")
                    if (settingsState.value.browserRedirectNotice && !holder.redirectToastShown) {
                        holder.redirectToastShown = true
                        Toast.makeText(this@WebPlayerActivity, "Redirecionamento de anúncio bloqueado", Toast.LENGTH_SHORT).show()
                    }
                    return true
                }

                // Scripted redirect guard (didn't tap recently and jumps to different site!)
                val tappedRecently = System.currentTimeMillis() - holder.lastUserTapMs < 1400L
                val isCrossSite = pageUrl.startsWith("http") && !AdBlockEngine.isSameSite(targetUrl, pageUrl)
                if (!sitePaused && settingsState.value.browserConfirmNewPage && !tappedRecently && isCrossSite && request.isForMainFrame) {
                    recordBlocked(holder, targetUrl, "Redirecionamento automático")
                    pendingNavState.value = PendingNavigation(
                        url = targetUrl,
                        reason = "A página tentou redirecionar você automaticamente para outro site.",
                        likelyAd = false,
                        fromPopup = false
                    )
                    return true
                }

                return false
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) holder.title.value = title
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                holder.progress.intValue = newProgress
            }

            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
                val hit = view?.hitTestResult
                val extraUrl = hit?.extra.orEmpty()
                if (extraUrl.startsWith("http://") || extraUrl.startsWith("https://")) {
                    val ad = AdBlockEngine.isLikelyAdUrl(extraUrl, holder.url.value, settingsState.value.adBlockLevel)
                    if (ad) {
                        recordBlocked(holder, extraUrl, "Nova janela de anúncio bloqueada")
                        Toast.makeText(this@WebPlayerActivity, "Popup de anúncio bloqueado", Toast.LENGTH_SHORT).show()
                        return false
                    }
                    pendingNavState.value = PendingNavigation(
                        url = extraUrl,
                        reason = if (isUserGesture) "Abrir este link em uma nova aba?" else "Uma janela popup tentou abrir automaticamente.",
                        likelyAd = false,
                        fromPopup = true
                    )
                    return false
                }
                // Capture anonymous JS window.open target via temporary WebView
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val tempWv = WebView(this@WebPlayerActivity).apply {
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(v: WebView?, r: WebResourceRequest?): Boolean {
                            val popupUrl = r?.url?.toString().orEmpty()
                            v?.destroy()
                            if (popupUrl.startsWith("http://") || popupUrl.startsWith("https://")) {
                                val ad = AdBlockEngine.isLikelyAdUrl(popupUrl, holder.url.value, settingsState.value.adBlockLevel)
                                if (ad) {
                                    recordBlocked(holder, popupUrl, "Popup invisível bloqueado")
                                } else {
                                    pendingNavState.value = PendingNavigation(
                                        url = popupUrl,
                                        reason = "A página tentou abrir outra janela.",
                                        likelyAd = false,
                                        fromPopup = true
                                    )
                                }
                            }
                            return true
                        }
                    }
                }
                transport.webView = tempWv
                resultMsg.sendToTarget()
                return true
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) { callback?.onCustomViewHidden(); return }
                customViewCallback = callback
                customFullscreenView.value = view
                val vrSite = AdBlockEngine.isDedicatedVrSite(holder.url.value) || siteXrSessionActive || siteXrConsumerActive
                if (vrSite) {
                    siteVrLensOverlayState.value = true
                }
                enterImmersiveVrWindow()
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
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        customFullscreenView.value = null
        if (!siteXrActiveState.value) {
            siteVrLensOverlayState.value = false
            showSiteLensCalibration.value = false
            exitImmersiveVrWindow()
        }
    }

    private fun exitSiteVrSessionUi(endXr: Boolean) {
        if (endXr) {
            WebXrCompatBridge.exitSiteVr(currentTab()?.webView)
        }
        siteXrSessionActive = false
        siteXrActiveState.value = false
        showSiteLensCalibration.value = false
        if (customFullscreenView.value == null) {
            siteVrLensOverlayState.value = false
            exitImmersiveVrWindow()
        }
        syncXrSensorState()
    }

    private fun currentSiteVrLensConfig(): SiteVrLensConfig = SiteVrLensConfig.fromSettings(
        settings = settingsState.value,
        physicalXdpi = resources.displayMetrics.xdpi,
        centerBridgePercent = siteVrLensBridgePct.value,
        sbsMode = true
    )

    private fun updateSiteLensSettingsLive(updated: PlayerVrzSettings) {
        settingsState.value = updated
        siteLensMaskView?.updateConfig(currentSiteVrLensConfig())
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
        siteLensMaskView?.updateConfig(currentSiteVrLensConfig())
        val app = application as PlayerVrzApp
        lifecycleScope.launch { app.store.applyHeadsetPreset(profile) }
    }

    private fun resetSiteLensDefaults() {
        siteVrLensBridgePct.value = SiteVrLensConfig.DEFAULT_BRIDGE_PERCENT
        SiteVrLensConfig.saveBridgePercent(this, SiteVrLensConfig.DEFAULT_BRIDGE_PERCENT)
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

    private fun enterImmersiveVrWindow() {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        hideSystemBars()
    }

    private fun exitImmersiveVrWindow() {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        WindowCompat.setDecorFitsSystemWindows(window, true)
        WindowInsetsControllerCompat(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun injectShield(view: WebView?, url: String?) {
        view?.evaluateJavascript(WebXrCompatBridge.buildInitScript(defaultStereoSplit = true), null)
        val host = AdBlockEngine.extractHost(url)
        val js = AdBlockEngine.buildInjectedScript(
            level = settingsState.value.adBlockLevel,
            sitePaused = browserStore.isHostAdBlockPaused(host),
            darkenPages = darkenModeState.value,
            findStreams = settingsState.value.browserFindWithoutPlay
        )
        view?.evaluateJavascript(js, null)
    }

    private fun recordBlocked(holder: BrowserTabHolder, url: String, reason: String) {
        if (holder.blockedRequests.size > 100) return
        holder.blockedRequests.add(0, BlockedRequest(url = url, host = AdBlockEngine.extractHost(url), reason = reason))
    }

    private fun parseStreamLabelHint(rawLabel: String): Pair<String, String?> {
        val trimmed = rawLabel.trim()
        return when {
            trimmed.endsWith(" [HLS]") -> trimmed.removeSuffix(" [HLS]").trim() to "HLS"
            trimmed.endsWith(" [DASH]") -> trimmed.removeSuffix(" [DASH]").trim() to "DASH"
            trimmed.endsWith(" [MP4]") -> trimmed.removeSuffix(" [MP4]").trim() to "MP4"
            else -> trimmed to null
        }
    }

    private fun addDetectedStream(
        holder: BrowserTabHolder,
        url: String,
        label: String,
        headers: Map<String, String> = emptyMap()
    ) {
        if (AdBlockEngine.isPreRollOrAdStream(url)) {
            recordBlocked(holder, url, "Vídeo de anúncio (pre-roll) ignorado")
            return
        }
        val (cleanLabel, hintedKind) = parseStreamLabelHint(label)
        val kind = hintedKind ?: AdBlockEngine.streamKind(url)
        val mergedHeaders = if (headers.isNotEmpty()) {
            headers
        } else {
            StreamDataSourceFactory.buildHeadersBundleMap(
                referer = holder.url.value,
                userAgent = holder.userAgent
            )
        }
        val existingIdx = holder.detectedStreams.indexOfFirst { it.url == url }
        if (existingIdx >= 0) {
            val prev = holder.detectedStreams[existingIdx]
            val upgradeKind = hintedKind != null && prev.kind != hintedKind && (hintedKind == "HLS" || hintedKind == "DASH")
            val betterHeaders = headers.isNotEmpty() && prev.headers.size < mergedHeaders.size
            if (upgradeKind || betterHeaders) {
                holder.detectedStreams[existingIdx] = prev.copy(
                    kind = if (upgradeKind) hintedKind!! else prev.kind,
                    headers = if (betterHeaders) mergedHeaders else prev.headers
                )
            }
            return
        }
        mediaBannerDismissed.value = false
        holder.detectedStreams.add(0, DetectedStream(url = url, label = cleanLabel.ifBlank { "Vídeo" }, kind = kind, headers = mergedHeaders))
    }

    private fun navigateInput(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return
        val target = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${URLEncoder.encode(trimmed, "UTF-8")}"
        }
        currentTab()?.webView?.loadUrl(target)
    }

    private fun openCurrentInVrBrowser() {
        val url = currentTab()?.url?.value.orEmpty().ifBlank { settingsState.value.browserHomepage }
        startActivity(VrBrowserActivity.createIntent(this, url))
    }

    private fun enqueueDownload(url: String, fileName: String) {
        runCatching {
            val safe = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(safe)
                .setDescription("PlayerVRZ · Download offline")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "PlayerVRZ/$safe")
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(req)
            Toast.makeText(this, "Download iniciado", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "Falha no download: ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun copyText(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("PlayerVRZ URL", text))
        Toast.makeText(this, "Link copiado", Toast.LENGTH_SHORT).show()
    }

    private fun wipeAllWebData() {
        tabs.forEach { it.webView?.clearCache(true); it.webView?.clearHistory() }
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        Toast.makeText(this, "Cookies e cache limpos", Toast.LENGTH_SHORT).show()
    }

    private fun syncXrSensorState() {
        val want = siteXrConsumerActive || siteXrSessionActive
        if (want && !sensorLoopRunning) {
            sensorLoopRunning = true
            rotationSensor?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
            sensorHandler.post(xrPoseLoop)
        } else if (!want && sensorLoopRunning) {
            sensorLoopRunning = false
            sensorHandler.removeCallbacks(xrPoseLoop)
            rotationSensor?.let { sensorManager?.unregisterListener(this, it) }
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor == null) return
        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
        val rot = display?.rotation ?: Surface.ROTATION_0
        when (rot) {
            Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(rotMatrix, SensorManager.AXIS_Z, SensorManager.AXIS_MINUS_X, remappedMatrix)
            Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(rotMatrix, SensorManager.AXIS_MINUS_Z, SensorManager.AXIS_X, remappedMatrix)
            else -> System.arraycopy(rotMatrix, 0, remappedMatrix, 0, 9)
        }
        SensorManager.getOrientation(remappedMatrix, orientationAngles)
        xrYawDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
        xrPitchDeg = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
        xrRollDeg = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
        if (!hasXrBasePose) {
            xrYawOffset = xrYawDeg
            xrPitchOffset = xrPitchDeg
            hasXrBasePose = true
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && (siteXrActiveState.value || customFullscreenView.value != null)) {
            hideSystemBars()
        }
    }

    override fun onResume() {
        super.onResume()
        if (siteXrActiveState.value || customFullscreenView.value != null) {
            hideSystemBars()
        }
        syncXrSensorState()
    }

    override fun onPause() {
        if (sensorLoopRunning) {
            sensorLoopRunning = false
            sensorHandler.removeCallbacks(xrPoseLoop)
            rotationSensor?.let { sensorManager?.unregisterListener(this, it) }
        }
        super.onPause()
    }

    override fun onDestroy() {
        sensorLoopRunning = false
        sensorHandler.removeCallbacks(xrPoseLoop)
        rotationSensor?.let { sensorManager?.unregisterListener(this, it) }
        if (clearOnExit) wipeAllWebData()
        tabs.forEach { it.webView?.destroy() }
        tabs.clear()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URL = "extra_url"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

        fun createIntent(context: Context, url: String? = null): Intent =
            Intent(context, WebPlayerActivity::class.java).apply {
                url?.let { putExtra(EXTRA_URL, it) }
            }
    }
}
