package io.playervrz.app.vr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import io.playervrz.app.PlayerVrzApp
import io.playervrz.app.data.AspectMode
import io.playervrz.app.data.BackgroundPreset
import io.playervrz.app.data.LastPlayedMedia
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.StereoType
import io.playervrz.app.data.TapAction
import io.playervrz.app.data.VrEnvironment
import io.playervrz.app.data.formatDurationMs
import io.playervrz.app.player.RegularPlayerActivity
import io.playervrz.app.player.StreamDataSourceFactory
import io.playervrz.app.ui.theme.PlayerVrzTheme
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzSurface2
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim
import io.playervrz.app.web.AdBlockEngine
import io.playervrz.app.web.VrBrowserActivity
import io.playervrz.app.web.WebPlayerActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Full Stereoscopic VR Video Player with:
 * - Two-pass FBO Cardboard K1/K2/K3 distortion + chromatic aberration + Anaglyph
 * - 8 procedural 3D architectural rooms with Film Light ambient glow
 * - Instant toggle between VR Lenses (SBS) and full-screen 3D Magic Window
 * - Full in-VR control drawer for shape, stereo, room, zoom, distance, curve, speed, audio & format memory
 */
class VrPlayerActivity : ComponentActivity(), SensorEventListener {

    private var player: ExoPlayer? = null
    private var renderer: VrShaderRenderer? = null
    private var glSurfaceView: GLSurfaceView? = null
    private var pendingVideoSurface: Surface? = null
    private var sensorManager: SensorManager? = null
    private var rotationSensor: Sensor? = null

    private var mediaUri = ""
    private var mediaTitle = "Vídeo VR"
    private var startPositionMs = 0L
    private var streamReferer: String? = null
    private var streamUserAgent: String? = null
    private var streamHeaders: Map<String, String> = emptyMap()
    private var sourcePageUrl: String? = null
    private var initialForceHls = false
    private var retriedWithoutReferer = false
    private var retriedForceHls = false
    private var didAutoDetectVrFormat = false

    private val currentSettings = mutableStateOf(PlayerVrzSettings())
    private val screenTypeState = mutableStateOf(ScreenType.FLAT)
    private val stereoTypeState = mutableStateOf(StereoType.MONO)
    private val aspectState = mutableStateOf(AspectMode.SOURCE)
    private val eyeSwapState = mutableStateOf(false)
    private val splitStereoState = mutableStateOf(true)
    private val anaglyphState = mutableStateOf(false)
    private val envState = mutableStateOf(VrEnvironment.NONE)
    private val bgPresetState = mutableStateOf(BackgroundPreset.BLACK)
    private val videoAspectState = mutableFloatStateOf(16f / 9f)
    private val isPlayingState = mutableStateOf(false)
    private val isBufferingState = mutableStateOf(true)
    private val playerErrorState = mutableStateOf<String?>(null)
    private val isMutedState = mutableStateOf(false)
    private val speedState = mutableFloatStateOf(1.0f)
    private val hudVisibleState = mutableStateOf(true)
    private val hudPinnedState = mutableStateOf(false)
    private val tuningOpenState = mutableStateOf(false)
    private val zoomState = mutableStateOf(100)
    private val distanceCmState = mutableStateOf(495)
    private val curveState = mutableStateOf(25)

    // 3D Curved Floating VR Control Deck state (rendered inside OpenGL stereo pass!)
    private val HUD_DIST = 4.3f
    private val HUD_WIDTH = 4.2f
    private val HUD_CENTER_Y = -1.85f
    private val HUD_CURVE_DEG = 22f
    private val hudBitmapA: Bitmap = Bitmap.createBitmap(VrFloatingHud.TEX_W, VrFloatingHud.TEX_H, Bitmap.Config.ARGB_8888)
    private val hudBitmapB: Bitmap = Bitmap.createBitmap(VrFloatingHud.TEX_W, VrFloatingHud.TEX_H, Bitmap.Config.ARGB_8888)
    private var useHudBufferA = true
    private val hudHandler = Handler(Looper.getMainLooper())
    private val lookVec = FloatArray(3)
    private var running = false
    private var hoveredHit: VrFloatingHud.HitResult? = null
    private var hoveredKey = ""
    private var gazeStableSinceMs = 0L
    private var gazeClickedThisHold = false
    private var lastHudSignature = ""
    private var hudRevealUntilMs = 0L

    // One-time reference prompts ("Sem headset?" & "Explore com gestos imersivos")
    private val showHeadsetPromptState = mutableStateOf(false)
    private val showGesturesTipState = mutableStateOf(false)
    private val dontShowHeadsetAgainState = mutableStateOf(false)
    private val dontShowGesturesAgainState = mutableStateOf(false)

    // Fixed upper-view 3D "Centralizar" button (always reachable, even if turned backwards!)
    private val topBarBitmapA: Bitmap = Bitmap.createBitmap(VrTopRecenterButton.TEX_W, VrTopRecenterButton.TEX_H, Bitmap.Config.ARGB_8888)
    private val topBarBitmapB: Bitmap = Bitmap.createBitmap(VrTopRecenterButton.TEX_W, VrTopRecenterButton.TEX_H, Bitmap.Config.ARGB_8888)
    private var useTopBarBufferA = true
    private var topBarHovered = false
    private var topBarGazeSinceMs = 0L
    private var topBarCooldownUntilMs = 0L
    private var topBarJustCenteredUntilMs = 0L
    private var lastTopBarSignature = ""

    private val update3dHudLoop = object : Runnable {
        override fun run() {
            if (!running) return
            if (splitStereoState.value) {
                step3dFloatingHud()
            }
            hudHandler.postDelayed(this, 60L)
        }
    }

    private val rotMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var gestureDetector: GestureDetector? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        mediaUri = intent.getStringExtra(EXTRA_URI).orEmpty()
        mediaTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Vídeo VR" }
        startPositionMs = intent.getLongExtra(EXTRA_POS_MS, 0L)
        streamReferer = intent.getStringExtra(EXTRA_REFERER)
        streamUserAgent = intent.getStringExtra(EXTRA_USER_AGENT)
        sourcePageUrl = intent.getStringExtra(EXTRA_SOURCE_PAGE)
        @Suppress("UNCHECKED_CAST", "DEPRECATION")
        val rawHeaders = intent.getSerializableExtra(EXTRA_HEADERS) as? HashMap<String, String>
        streamHeaders = rawHeaders ?: emptyMap()
        initialForceHls = intent.getBooleanExtra(EXTRA_FORCE_HLS, false)
        retriedForceHls = initialForceHls
        val extraScreen = intent.getStringExtra(EXTRA_SCREEN)
        val extraStereo = intent.getStringExtra(EXTRA_STEREO)
        splitStereoState.value = intent.getBooleanExtra(EXTRA_SPLIT, true)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        val app = application as PlayerVrzApp
        val vrRenderer = VrShaderRenderer { surfaceTexture ->
            val videoSurface = Surface(surfaceTexture)
            runOnUiThread {
                pendingVideoSurface?.release()
                pendingVideoSurface = videoSurface
                player?.setVideoSurface(videoSurface)
            }
        }
        renderer = vrRenderer

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (splitStereoState.value) {
                    if (topBarHovered) {
                        triggerRecenterWithFeedback(SystemClock.uptimeMillis())
                        return true
                    }
                    val activeHit = hoveredHit
                    if (activeHit != null) {
                        executeHudAction(activeHit)
                    } else {
                        hudPinnedState.value = !hudPinnedState.value
                        step3dFloatingHud(forceRedraw = true)
                    }
                } else {
                    hudVisibleState.value = !hudVisibleState.value
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                runAction(currentSettings.value.doubleTapAction)
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                runAction(currentSettings.value.longPressAction)
            }
        })

        lifecycleScope.launch {
            val s = app.store.settingsFlow.first()
            currentSettings.value = s
            envState.value = s.environment
            bgPresetState.value = s.backgroundPreset
            zoomState.value = s.screenZoomPercent
            distanceCmState.value = s.screenDistanceCm
            curveState.value = s.screenCurvature
            anaglyphState.value = s.anaglyphEnabled
            aspectState.value = s.defaultAspect
            speedState.value = s.defaultSpeed
            isMutedState.value = s.startMuted

            val remembered = if (s.rememberMediaVrFormat) app.store.lookupMediaFormat(s.formatMemoryJson, mediaUri) else null
            val detected = detectFormatFromTitle(mediaTitle, sourcePageUrl, mediaUri)
            val isVrPlatform = AdBlockEngine.isDedicatedVrSite(sourcePageUrl) || AdBlockEngine.isDedicatedVrSite(mediaUri)
            val useRemembered = remembered != null && !(isVrPlatform && remembered.screenType == ScreenType.FLAT && remembered.stereoType == StereoType.MONO)
            screenTypeState.value = ScreenType.entries.firstOrNull { it.key == extraScreen }
                ?: (if (useRemembered) remembered?.screenType else null) ?: detected?.first ?: ScreenType.FLAT
            stereoTypeState.value = StereoType.entries.firstOrNull { it.key == extraStereo }
                ?: (if (useRemembered) remembered?.stereoType else null) ?: detected?.second ?: StereoType.MONO
            eyeSwapState.value = (if (useRemembered) remembered?.eyeSwap else null) ?: s.eyeSwap
            if (isVrPlatform) {
                bgPresetState.value = BackgroundPreset.BLACK
            }
            if (detected != null) didAutoDetectVrFormat = true

            val onboardingPrefs = getSharedPreferences("playervrz_vr_onboarding", Context.MODE_PRIVATE)
            val skipHeadsetPrompt = onboardingPrefs.getBoolean("skip_headset_prompt", false)
            if (splitStereoState.value && !skipHeadsetPrompt) {
                showHeadsetPromptState.value = true
            }
            hudRevealUntilMs = SystemClock.uptimeMillis() + 4000L

            syncRendererConfig()
            initPlayer(s)
        }

        setContent {
            val s = currentSettings.value
            val screen = screenTypeState.value
            val stereo = stereoTypeState.value
            val env = envState.value
            val bgPreset = bgPresetState.value
            val split = splitStereoState.value
            val anaglyph = anaglyphState.value
            val hudVisible = hudVisibleState.value
            val tuningOpen = tuningOpenState.value
            val playing = isPlayingState.value
            val muted = isMutedState.value
            val speed = speedState.floatValue
            val zoom = zoomState.value
            val dist = distanceCmState.value
            val curve = curveState.value

            var posMs by remember { mutableLongStateOf(0L) }
            var durMs by remember { mutableLongStateOf(1L) }

            LaunchedEffect(Unit) {
                while (true) {
                    player?.let { p ->
                        posMs = p.currentPosition.coerceAtLeast(0L)
                        durMs = p.duration.takeIf { it > 0 } ?: 1L
                    }
                    delay(350)
                }
            }

            LaunchedEffect(hudVisible, playing, tuningOpen) {
                if (hudVisible && playing && !tuningOpen) {
                    delay((s.controlsAutoHideSec.coerceIn(2, 15)) * 1000L)
                    hudVisibleState.value = false
                }
            }

            PlayerVrzTheme(privateSession = s.privateSession) {
                val accent = MaterialTheme.colorScheme.primary
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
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

                    // Pure OLED VR Goggles mode (split == true):
                    // 100% of video, floating dock, gaze reticle, buffering & errors live INSIDE the 3D OpenGL lens pass!
                    // ZERO flat 2D Compose overlays or center divider line -> ZERO double vision!

                    if (showHeadsetPromptState.value) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.88f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = VrzSurface,
                                border = BorderStroke(1.dp, VrzOutline),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Column(
                                    Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Sem headset?", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Escolha tela única em 2D para assistir direto ou continuar em modo VR com as duas lentes.",
                                        color = VrzTextDim,
                                        fontSize = 12.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(onClick = {
                                            if (dontShowHeadsetAgainState.value) {
                                                getSharedPreferences("playervrz_vr_onboarding", Context.MODE_PRIVATE)
                                                    .edit().putBoolean("skip_headset_prompt", true).apply()
                                            }
                                            showHeadsetPromptState.value = false
                                            splitStereoState.value = false
                                            syncRendererConfig()
                                            val skipTip = getSharedPreferences("playervrz_vr_onboarding", Context.MODE_PRIVATE)
                                                .getBoolean("skip_gestures_tip", false)
                                            if (!skipTip) showGesturesTipState.value = true
                                        }) { Text("Assistir em 2D") }
                                        Button(onClick = {
                                            if (dontShowHeadsetAgainState.value) {
                                                getSharedPreferences("playervrz_vr_onboarding", Context.MODE_PRIVATE)
                                                    .edit().putBoolean("skip_headset_prompt", true).apply()
                                            }
                                            showHeadsetPromptState.value = false
                                            splitStereoState.value = true
                                            hudRevealUntilMs = SystemClock.uptimeMillis() + 4500L
                                            syncRendererConfig()
                                            step3dFloatingHud(forceRedraw = true)
                                        }) { Text("Continuar em VR") }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = dontShowHeadsetAgainState.value,
                                            onCheckedChange = { dontShowHeadsetAgainState.value = it }
                                        )
                                        Text("Não perguntar novamente", color = VrzTextDim, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    if (showGesturesTipState.value) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.86f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = VrzSurface,
                                border = BorderStroke(1.dp, VrzOutline),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Column(
                                    Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Explore com gestos imersivos", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Text("Arraste para olhar ao redor · Toque para mostrar controles · Toque duplo para play/pause · Segure para menu.", color = VrzTextDim, fontSize = 12.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = dontShowGesturesAgainState.value,
                                            onCheckedChange = { dontShowGesturesAgainState.value = it }
                                        )
                                        Text("Não mostrar novamente", color = VrzTextDim, fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            if (dontShowGesturesAgainState.value) {
                                                getSharedPreferences("playervrz_vr_onboarding", Context.MODE_PRIVATE)
                                                    .edit().putBoolean("skip_gestures_tip", true).apply()
                                            }
                                            showGesturesTipState.value = false
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Entendi") }
                                }
                            }
                        }
                    }

                    if (!split) {
                        // Buffering spinner (Magic Window 3D mode only)
                        if (isBufferingState.value && playerErrorState.value == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier
                                        .background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                        Text("Carregando...", color = Color.White, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // Error overlay (Magic Window 3D mode only)
                        playerErrorState.value?.let { errMsg ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = VrzSurface.copy(alpha = 0.96f),
                                    border = BorderStroke(1.dp, VrzOutline),
                                    modifier = Modifier.padding(horizontal = 28.dp)
                                ) {
                                    Column(
                                        Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Não foi possível abrir no player direto", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                        Text(errMsg, color = VrzTextDim, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(onClick = {
                                                retriedWithoutReferer = false
                                                retriedForceHls = initialForceHls
                                                playerErrorState.value = null
                                                reloadMedia(stripOriginReferer = false, forceHls = initialForceHls)
                                            }) { Text("Tentar", fontSize = 12.sp) }
                                            OutlinedButton(onClick = {
                                                val fallbackUrl = sourcePageUrl?.takeIf { it.startsWith("http") } ?: mediaUri
                                                startActivity(VrBrowserActivity.createIntent(this@VrPlayerActivity, fallbackUrl))
                                                finish()
                                            }) { Text("Player Web VR", fontSize = 12.sp) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2D Magic Window HUD (only when VR SBS lenses are OFF)
                    AnimatedVisibility(
                        visible = !split && hudVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val seekBy: (Long) -> Unit = { deltaMs ->
                            player?.let { p ->
                                val maxDur = p.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                                p.seekTo((p.currentPosition + deltaMs).coerceIn(0L, maxDur))
                            }
                        }
                        val cycleSpeed: () -> Unit = {
                            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                            val next = speeds[(speeds.indexOfFirst { it >= speed }.coerceAtLeast(0) + 1) % speeds.size]
                            speedState.floatValue = next
                            player?.setPlaybackSpeed(next)
                        }
                        val togglePlay: () -> Unit = {
                            player?.let { if (it.isPlaying) it.pause() else it.play() }
                        }
                        val toggleMute: () -> Unit = {
                            val next = !muted
                            isMutedState.value = next
                            player?.volume = if (next) 0f else 1f
                        }

                        run {
                            // Full-screen 3D Magic Window HUD (fixed bottom dock)
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.28f))
                                    .clickable(
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }
                                    ) { hudVisibleState.value = false }
                            ) {
                                // Top Bar
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.TopCenter)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        IconButton(onClick = { saveAndFinish() }) {
                                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                                        }
                                        Column {
                                            Text(mediaTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${screen.shortLabel} · ${stereo.shortLabel} · ${env.label}", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                splitStereoState.value = true
                                                hudRevealUntilMs = SystemClock.uptimeMillis() + 4500L
                                                syncRendererConfig()
                                                step3dFloatingHud(forceRedraw = true)
                                            },
                                            label = { Text("Óculos VR", fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = accent,
                                                labelColor = MaterialTheme.colorScheme.onPrimary
                                            )
                                        )
                                        IconButton(onClick = { tuningOpenState.value = !tuningOpenState.value }) {
                                            Icon(Icons.Rounded.Tune, contentDescription = "Ajustes VR", tint = if (tuningOpen) accent else Color.White)
                                        }
                                        IconButton(onClick = {
                                            startActivity(VrBrowserActivity.createIntent(this@VrPlayerActivity, sourcePageUrl))
                                        }) {
                                            Icon(Icons.Rounded.Public, contentDescription = "Navegador VR", tint = Color.White)
                                        }
                                        IconButton(onClick = {
                                            startActivity(
                                                RegularPlayerActivity.createIntent(
                                                    this@VrPlayerActivity,
                                                    mediaUri,
                                                    mediaTitle,
                                                    player?.currentPosition?.coerceAtLeast(0L) ?: 0L,
                                                    referer = streamReferer,
                                                    userAgent = streamUserAgent,
                                                    headers = streamHeaders,
                                                    sourcePageUrl = sourcePageUrl,
                                                    forceHls = initialForceHls
                                                )
                                            )
                                            finish()
                                        }) {
                                            Icon(Icons.Rounded.ViewInAr, contentDescription = "Modo 2D", tint = Color.White)
                                        }
                                    }
                                }

                                // Fixed Floating Bottom Deck
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = VrzSurface.copy(alpha = 0.90f),
                                    border = BorderStroke(1.dp, VrzOutline),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
                                ) {
                                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (tuningOpen) {
                                            VrQuickTuningPanel(
                                                zoom = zoom,
                                                distCm = dist,
                                                curve = curve,
                                                anaglyph = anaglyph,
                                                accent = accent,
                                                onZoom = { zoomState.value = it; syncRendererConfig() },
                                                onDist = { distanceCmState.value = it; syncRendererConfig() },
                                                onCurve = { curveState.value = it; syncRendererConfig() },
                                                onToggleAnaglyph = { anaglyphState.value = !anaglyphState.value; syncRendererConfig() },
                                                onSaveMemory = {
                                                    lifecycleScope.launch {
                                                        app.store.rememberMediaFormat(mediaUri, screen, stereo, eyeSwapState.value)
                                                    }
                                                    Toast.makeText(this@VrPlayerActivity, "Formato memorizado para este vídeo", Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                            Text(formatDurationMs(posMs), color = VrzText, fontSize = 11.sp)
                                            Slider(
                                                value = (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f),
                                                onValueChange = { frac -> player?.seekTo((frac * durMs).toLong()) },
                                                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                                            )
                                            Text(formatDurationMs(durMs), color = VrzTextDim, fontSize = 11.sp)
                                        }

                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                SeekPill("-30s") { seekBy(-30_000L) }
                                                SeekPill("-10s") { seekBy(-10_000L) }
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = accent,
                                                    modifier = Modifier.clickable { togglePlay() }
                                                ) {
                                                    Icon(
                                                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = "Play/Pause",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp).size(26.dp)
                                                    )
                                                }
                                                SeekPill("+10s") { seekBy(10_000L) }
                                                SeekPill("+30s") { seekBy(30_000L) }
                                                IconButton(onClick = toggleMute) {
                                                    Icon(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, contentDescription = "Áudio", tint = Color.White)
                                                }
                                                IconButton(onClick = { vrRenderer.recenter() }) {
                                                    Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Recentralizar", tint = Color.White)
                                                }
                                                IconButton(onClick = { eyeSwapState.value = !eyeSwapState.value; syncRendererConfig() }) {
                                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Inverter olhos", tint = if (eyeSwapState.value) accent else Color.White)
                                                }
                                                QuickCycleChip(if (s.invertVerticalLook) "Inv↕" else "Câm↕") {
                                                    val next = !s.invertVerticalLook
                                                    currentSettings.value = s.copy(invertVerticalLook = next)
                                                    lifecycleScope.launch { app.store.saveInvertVerticalLook(next) }
                                                    syncRendererConfig()
                                                }
                                            }

                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                item { QuickCycleChip("${speed}x") { cycleSpeed() } }
                                                items(ScreenType.entries) { mode ->
                                                    FilterChip(
                                                        selected = screen == mode,
                                                        onClick = { screenTypeState.value = mode; syncRendererConfig() },
                                                        label = { Text(mode.shortLabel, fontSize = 11.sp) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = accent,
                                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                            containerColor = VrzSurface2,
                                                            labelColor = VrzText
                                                        )
                                                    )
                                                }
                                                items(StereoType.entries) { st ->
                                                    FilterChip(
                                                        selected = stereo == st,
                                                        onClick = { stereoTypeState.value = st; syncRendererConfig() },
                                                        label = { Text(st.shortLabel, fontSize = 11.sp) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                                                            containerColor = VrzSurface2,
                                                            labelColor = VrzText
                                                        )
                                                    )
                                                }
                                                items(BackgroundPreset.entries) { preset ->
                                                    FilterChip(
                                                        selected = bgPreset == preset,
                                                        onClick = { bgPresetState.value = preset; syncRendererConfig() },
                                                        label = { Text(preset.label, fontSize = 11.sp) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = accent.copy(alpha = 0.30f),
                                                            selectedLabelColor = Color.White,
                                                            containerColor = VrzSurface2,
                                                            labelColor = VrzTextDim
                                                        )
                                                    )
                                                }
                                                items(VrEnvironment.entries) { room ->
                                                    FilterChip(
                                                        selected = env == room,
                                                        onClick = { envState.value = room; syncRendererConfig() },
                                                        label = { Text(room.label, fontSize = 11.sp) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = accent.copy(alpha = 0.25f),
                                                            selectedLabelColor = accent,
                                                            containerColor = VrzSurface2,
                                                            labelColor = VrzTextDim
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun initPlayer(s: PlayerVrzSettings) {
        if (mediaUri.isBlank()) {
            playerErrorState.value = "Link de vídeo vazio."
            isBufferingState.value = false
            return
        }
        val exo = ExoPlayer.Builder(this).build().apply {
            volume = if (s.startMuted) 0f else 1f
            setPlaybackSpeed(s.defaultSpeed)
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    isPlayingState.value = isPlaying
                    if (isPlaying) {
                        isBufferingState.value = false
                        playerErrorState.value = null
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBufferingState.value = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) {
                        playerErrorState.value = null
                    }
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        var ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                        if (!didAutoDetectVrFormat &&
                            screenTypeState.value == ScreenType.FLAT &&
                            stereoTypeState.value == StereoType.MONO &&
                            ratio in 1.92f..2.08f &&
                            videoSize.height >= 720
                        ) {
                            val combined = "$mediaTitle ${sourcePageUrl.orEmpty()} $mediaUri".lowercase()
                            if (AdBlockEngine.isDedicatedVrSite(sourcePageUrl) ||
                                combined.contains("vr180") || combined.contains("180") ||
                                combined.contains("sbs") || combined.contains("astalavr")
                            ) {
                                screenTypeState.value = ScreenType.DOME_180
                                stereoTypeState.value = StereoType.SBS
                                didAutoDetectVrFormat = true
                            }
                        }
                        if (stereoTypeState.value == StereoType.SBS && ratio > 2.4f) ratio *= 0.5f
                        videoAspectState.floatValue = ratio.coerceIn(0.6f, 2.8f)
                        syncRendererConfig()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    val isHttp = mediaUri.startsWith("http://") || mediaUri.startsWith("https://")
                    if (isHttp && !retriedWithoutReferer) {
                        retriedWithoutReferer = true
                        isBufferingState.value = true
                        reloadMedia(stripOriginReferer = true, forceHls = initialForceHls)
                        return
                    }
                    if (isHttp && !retriedForceHls) {
                        retriedForceHls = true
                        isBufferingState.value = true
                        reloadMedia(stripOriginReferer = false, forceHls = true)
                        return
                    }
                    isBufferingState.value = false
                    playerErrorState.value = when (error.errorCode) {
                        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                            "O site bloqueou o acesso direto (${error.cause?.message ?: "HTTP 403"}). Toque em Player Web VR para assistir direto no player do site."
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                            "Servidor de vídeo sem resposta. Tente novamente ou abra no Player Web VR."
                        PlaybackException.ERROR_CODE_DECODING_FAILED,
                        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
                            "Este site usa player protegido/incorporado. Toque em Player Web VR para assistir ao vivo."
                        else ->
                            error.cause?.localizedMessage ?: error.localizedMessage ?: "Erro ao carregar vídeo de terceiro."
                    }
                }
            })
            pendingVideoSurface?.let { setVideoSurface(it) }
            playWhenReady = true
        }
        player = exo
        reloadMedia(stripOriginReferer = false, forceHls = initialForceHls)
    }

    private fun reloadMedia(stripOriginReferer: Boolean, forceHls: Boolean) {
        val exo = player ?: return
        isBufferingState.value = true
        playerErrorState.value = null
        val source = StreamDataSourceFactory.buildMediaSource(
            context = this,
            mediaUri = mediaUri,
            referer = streamReferer,
            userAgent = streamUserAgent,
            extraHeaders = streamHeaders,
            stripOriginReferer = stripOriginReferer,
            forceHls = forceHls
        )
        exo.setMediaSource(source)
        exo.prepare()
        if (startPositionMs > 0L && currentSettings.value.resumePlayback) {
            exo.seekTo(startPositionMs)
        }
        exo.playWhenReady = true
    }

    private fun syncRendererConfig() {
        val base = currentSettings.value.copy(
            environment = envState.value,
            backgroundPreset = bgPresetState.value,
            screenZoomPercent = zoomState.value,
            screenDistanceCm = distanceCmState.value,
            screenCurvature = curveState.value,
            anaglyphEnabled = anaglyphState.value
        )
        val prev = renderer?.config
        renderer?.config = VrRenderConfig(
            settings = base,
            screenType = screenTypeState.value,
            stereoType = stereoTypeState.value,
            projection = base.defaultProjection,
            aspectMode = aspectState.value,
            eyeSwap = eyeSwapState.value,
            splitStereo = splitStereoState.value,
            anaglyph = anaglyphState.value,
            videoAspect = videoAspectState.floatValue,
            browserMode = false,
            gazeProgress = prev?.gazeProgress ?: 0f,
            showGazeOnHit = prev?.showGazeOnHit ?: false,
            forceShowReticle = prev?.forceShowReticle ?: false,
            physicalXdpi = resources.displayMetrics.xdpi,
            hudEnabled = splitStereoState.value,
            hudDistanceM = HUD_DIST,
            hudWidthM = HUD_WIDTH,
            hudCenterY = HUD_CENTER_Y,
            hudCurveDeg = HUD_CURVE_DEG,
            hudAlphaTarget = prev?.hudAlphaTarget ?: 0f,
            topRecenterEnabled = splitStereoState.value,
            topRecenterAlphaTarget = prev?.topRecenterAlphaTarget ?: 0.65f
        )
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

    private fun step3dFloatingHud(forceRedraw: Boolean = false) {
        val r = renderer ?: return
        val now = SystemClock.uptimeMillis()
        val lookPitch = r.getLookPitchDeg()
        val lookYaw = r.getLookYawDeg()
        val justCentered = now < topBarJustCenteredUntilMs
        val onTopBar = now >= topBarCooldownUntilMs && VrTopRecenterButton.isPitchHit(lookPitch)
        val wantTopAlpha = when {
            onTopBar || justCentered -> 1f
            lookPitch > 12f || kotlin.math.abs(lookYaw) > 32f -> 0.96f
            hudPinnedState.value || !isPlayingState.value -> 0.72f
            else -> 0.0f
        }
        if (onTopBar) {
            if (!topBarHovered) {
                topBarHovered = true
                topBarGazeSinceMs = now
            }
            val tbProg = ((now - topBarGazeSinceMs) / VrTopRecenterButton.FUSE_MS).coerceIn(0f, 1f)
            renderTopBarIfNeeded(hovered = true, progress = tbProg, now = now)
            val curTop = r.config
            if (curTop.topRecenterAlphaTarget != wantTopAlpha ||
                kotlin.math.abs(curTop.gazeProgress - tbProg) > 0.02f ||
                !curTop.showGazeOnHit ||
                !curTop.forceShowReticle
            ) {
                r.config = curTop.copy(
                    topRecenterEnabled = true,
                    topRecenterAlphaTarget = wantTopAlpha,
                    gazeProgress = tbProg,
                    showGazeOnHit = true,
                    forceShowReticle = true
                )
            }
            if (tbProg >= 1f) {
                triggerRecenterWithFeedback(now)
            }
            return
        } else {
            if (topBarHovered) {
                topBarHovered = false
                topBarGazeSinceMs = 0L
            }
            renderTopBarIfNeeded(hovered = false, progress = 0f, now = now)
        }

        r.getLookDirection(lookVec)
        val hitUv = VrRoomGeometry.raycastCurvedPanel(
            dx = lookVec[0],
            dy = lookVec[1],
            dz = lookVec[2],
            distanceM = HUD_DIST,
            widthM = HUD_WIDTH,
            aspect = VrFloatingHud.TEX_W.toFloat() / VrFloatingHud.TEX_H.toFloat(),
            curvatureDeg = HUD_CURVE_DEG,
            centerY = HUD_CENTER_Y
        )
        val hit = hitUv?.let { VrFloatingHud.hitTest(it.first, it.second) }
        val wantVisible = hudPinnedState.value ||
            !isPlayingState.value ||
            isBufferingState.value ||
            playerErrorState.value != null ||
            now < hudRevealUntilMs ||
            lookVec[1] < -0.14f ||
            hit != null

        var fuseProgress = 0f
        if (hit != null && wantVisible) {
            if (hit.key != hoveredKey) {
                hoveredKey = hit.key
                gazeStableSinceMs = now
                gazeClickedThisHold = false
            } else if (!gazeClickedThisHold && hit.key != "SEEK" && currentSettings.value.useFuseGaze) {
                val timeout = currentSettings.value.fuseTimeoutMs.coerceIn(850, 2200).toFloat()
                fuseProgress = ((now - gazeStableSinceMs) / timeout).coerceIn(0f, 1f)
                if (fuseProgress >= 1f) {
                    gazeClickedThisHold = true
                    executeHudAction(hit)
                }
            }
        } else {
            hoveredKey = ""
            gazeStableSinceMs = 0L
            gazeClickedThisHold = false
        }
        hoveredHit = hit

        val p = player
        val posMs = p?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val durMs = p?.duration?.takeIf { it > 0 } ?: 1L
        val sig = "${posMs / 500}|${durMs / 500}|${isPlayingState.value}|${isMutedState.value}|${speedState.floatValue}|" +
            "${bgPresetState.value.name}|${envState.value.name}|${screenTypeState.value.name}|${stereoTypeState.value.name}|" +
            "${currentSettings.value.invertVerticalLook}|${hudPinnedState.value}|$hoveredKey|${isBufferingState.value}|${playerErrorState.value.orEmpty()}"
        if (forceRedraw || (wantVisible && sig != lastHudSignature) || lastHudSignature.isEmpty()) {
            lastHudSignature = sig
            val targetBmp = if (useHudBufferA) hudBitmapA else hudBitmapB
            VrFloatingHud.draw(
                targetBmp,
                VrFloatingHud.State(
                    title = mediaTitle,
                    positionMs = posMs,
                    durationMs = durMs,
                    isPlaying = isPlayingState.value,
                    isMuted = isMutedState.value,
                    speed = speedState.floatValue,
                    bgLabel = bgPresetState.value.label,
                    roomLabel = if (envState.value == VrEnvironment.NONE) "OLED" else envState.value.label,
                    screenLabel = screenTypeState.value.shortLabel,
                    stereoLabel = stereoTypeState.value.shortLabel,
                    invertVerticalLook = currentSettings.value.invertVerticalLook,
                    menuPinned = hudPinnedState.value,
                    hoveredKey = hoveredKey,
                    hoveredTooltip = hit?.tooltip.orEmpty(),
                    buffering = isBufferingState.value,
                    errorMessage = playerErrorState.value
                )
            )
            r.submitHudBitmap(targetBmp)
            useHudBufferA = !useHudBufferA
        }

        val cur = r.config
        val targetAlpha = if (wantVisible) 1f else 0f
        val showReticle = wantVisible || lookVec[1] < -0.10f || kotlin.math.abs(lookVec[0]) > 0.45f
        if (cur.hudAlphaTarget != targetAlpha ||
            kotlin.math.abs(cur.topRecenterAlphaTarget - wantTopAlpha) > 0.04f ||
            kotlin.math.abs(cur.gazeProgress - fuseProgress) > 0.02f ||
            cur.showGazeOnHit != (hit != null) ||
            cur.forceShowReticle != showReticle ||
            !cur.hudEnabled
        ) {
            r.config = cur.copy(
                hudEnabled = true,
                hudAlphaTarget = targetAlpha,
                topRecenterEnabled = true,
                topRecenterAlphaTarget = wantTopAlpha,
                gazeProgress = fuseProgress,
                showGazeOnHit = hit != null,
                forceShowReticle = showReticle
            )
        }
    }

    private fun executeHudAction(hit: VrFloatingHud.HitResult) {
        val p = player
        hit.seekFraction?.let { frac ->
            val maxDur = p?.duration?.takeIf { it > 0 } ?: return
            p.seekTo((frac * maxDur).toLong().coerceIn(0L, maxDur))
            step3dFloatingHud(forceRedraw = true)
            return
        }
        when (hit.action) {
            VrFloatingHud.Action.SEEK_BACK_30 -> p?.seekTo((p.currentPosition - 30_000L).coerceAtLeast(0L))
            VrFloatingHud.Action.SEEK_BACK_10 -> p?.seekTo((p.currentPosition - 10_000L).coerceAtLeast(0L))
            VrFloatingHud.Action.PLAY_PAUSE -> p?.let { if (it.isPlaying) it.pause() else it.play() }
            VrFloatingHud.Action.SEEK_FWD_10 -> p?.let {
                val maxDur = it.duration.takeIf { d -> d > 0 } ?: Long.MAX_VALUE
                it.seekTo((it.currentPosition + 10_000L).coerceAtMost(maxDur))
            }
            VrFloatingHud.Action.SEEK_FWD_30 -> p?.let {
                val maxDur = it.duration.takeIf { d -> d > 0 } ?: Long.MAX_VALUE
                it.seekTo((it.currentPosition + 30_000L).coerceAtMost(maxDur))
            }
            VrFloatingHud.Action.SPEED -> {
                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                val next = speeds[(speeds.indexOfFirst { it >= speedState.floatValue }.coerceAtLeast(0) + 1) % speeds.size]
                speedState.floatValue = next
                p?.setPlaybackSpeed(next)
            }
            VrFloatingHud.Action.MUTE -> {
                val next = !isMutedState.value
                isMutedState.value = next
                p?.volume = if (next) 0f else 1f
            }
            VrFloatingHud.Action.BG_COLOR -> {
                val all = BackgroundPreset.entries
                bgPresetState.value = all[(all.indexOf(bgPresetState.value) + 1) % all.size]
                syncRendererConfig()
            }
            VrFloatingHud.Action.ROOM -> {
                val all = VrEnvironment.entries
                envState.value = all[(all.indexOf(envState.value) + 1) % all.size]
                syncRendererConfig()
            }
            VrFloatingHud.Action.SCREEN_MODE -> {
                val modes = listOf(ScreenType.FLAT, ScreenType.DOME_180, ScreenType.DOME_220, ScreenType.SPHERE_360)
                screenTypeState.value = modes[(modes.indexOf(screenTypeState.value).coerceAtLeast(0) + 1) % modes.size]
                syncRendererConfig()
            }
            VrFloatingHud.Action.STEREO_MODE -> {
                val modes = StereoType.entries
                stereoTypeState.value = modes[(modes.indexOf(stereoTypeState.value) + 1) % modes.size]
                syncRendererConfig()
            }
            VrFloatingHud.Action.INVERT_PITCH -> {
                val next = !currentSettings.value.invertVerticalLook
                currentSettings.value = currentSettings.value.copy(invertVerticalLook = next)
                val app = application as PlayerVrzApp
                lifecycleScope.launch { app.store.saveInvertVerticalLook(next) }
                syncRendererConfig()
            }
            VrFloatingHud.Action.RECENTER -> renderer?.recenter()
            VrFloatingHud.Action.PIN_MENU -> hudPinnedState.value = !hudPinnedState.value
            VrFloatingHud.Action.EXIT -> saveAndFinish()
            null -> Unit
        }
        step3dFloatingHud(forceRedraw = true)
    }

    private fun detectFormatFromTitle(title: String, pageUrl: String? = null, uri: String? = null): Pair<ScreenType, StereoType>? {
        val t = "$title ${pageUrl.orEmpty()} ${uri.orEmpty()}".lowercase()
        val isDedicatedVr = AdBlockEngine.isDedicatedVrSite(pageUrl) || AdBlockEngine.isDedicatedVrSite(uri)
        val stereo = when {
            t.contains("hsbs") || t.contains("sbs") || t.contains("lr_") || t.contains("_lr") || t.contains("3d-sbs") || isDedicatedVr -> StereoType.SBS
            t.contains("htb") || t.contains("tab") || t.contains("_tb") || t.contains("ou_") || t.contains("over-under") -> StereoType.TB
            else -> null
        }
        val screen = when {
            t.contains("eac") -> ScreenType.EAC_360
            t.contains("360") -> ScreenType.SPHERE_360
            t.contains("220") -> ScreenType.DOME_220
            t.contains("270") -> ScreenType.DOME_270
            t.contains("vr180") || t.contains("180_") || t.contains("_180") || t.contains("180.") || t.contains("fisheye") || isDedicatedVr -> ScreenType.DOME_180
            else -> null
        }
        if (screen == null && stereo == null) return null
        return (screen ?: ScreenType.FLAT) to (stereo ?: StereoType.MONO)
    }

    private fun handleGlTouch(ev: MotionEvent): Boolean {
        gestureDetector?.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = ev.x
                lastTouchY = ev.y
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - lastTouchX
                val dy = ev.y - lastTouchY
                lastTouchX = ev.x
                lastTouchY = ev.y
                renderer?.addTouchDrag(dx * 0.16f, dy * 0.12f)
            }
        }
        return true
    }

    private fun runAction(action: TapAction) {
        when (action) {
            TapAction.RECENTER -> {
                renderer?.recenter()
                Toast.makeText(this, "Visão centralizada", Toast.LENGTH_SHORT).show()
            }
            TapAction.PLAY_PAUSE -> player?.let { if (it.isPlaying) it.pause() else it.play() }
            TapAction.MENU -> hudVisibleState.value = !hudVisibleState.value
            TapAction.NONE -> Unit
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                player?.let { if (it.isPlaying) it.pause() else it.play() }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                player?.let { it.seekTo((it.currentPosition - 10_000L).coerceAtLeast(0L)) }
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                player?.let {
                    val maxDur = it.duration.takeIf { d -> d > 0 } ?: Long.MAX_VALUE
                    it.seekTo((it.currentPosition + 10_000L).coerceAtMost(maxDur))
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                player?.let {
                    val maxDur = it.duration.takeIf { d -> d > 0 } ?: Long.MAX_VALUE
                    it.seekTo((it.currentPosition + 30_000L).coerceAtMost(maxDur))
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                player?.let { it.seekTo((it.currentPosition - 30_000L).coerceAtLeast(0L)) }
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor == null) return
        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
        val rotation = display?.rotation ?: Surface.ROTATION_90
        when (rotation) {
            Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(rotMatrix, SensorManager.AXIS_Z, SensorManager.AXIS_MINUS_X, remappedMatrix)
            Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(rotMatrix, SensorManager.AXIS_MINUS_Z, SensorManager.AXIS_X, remappedMatrix)
            else -> System.arraycopy(rotMatrix, 0, remappedMatrix, 0, 9)
        }
        SensorManager.getOrientation(remappedMatrix, orientationAngles)
        val yaw = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
        val pitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
        val roll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
        renderer?.setHeadAngles(yaw, pitch, roll)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        running = true
        hudRevealUntilMs = SystemClock.uptimeMillis() + 3500L
        renderer?.resetInitialPose()
        renderTopBarIfNeeded(force = true, hovered = false, progress = 0f, now = SystemClock.uptimeMillis())
        glSurfaceView?.onResume()
        rotationSensor?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        hudHandler.post(update3dHudLoop)
    }

    override fun onPause() {
        running = false
        hudHandler.removeCallbacks(update3dHudLoop)
        rotationSensor?.let { sensorManager?.unregisterListener(this, it) }
        glSurfaceView?.onPause()
        player?.pause()
        super.onPause()
    }

    private fun saveAndFinish() {
        val pos = player?.currentPosition ?: 0L
        val app = application as PlayerVrzApp
        lifecycleScope.launch {
            if (mediaUri.isNotBlank()) {
                app.store.saveLastPlayed(LastPlayedMedia(mediaUri, mediaTitle, pos, screenTypeState.value, stereoTypeState.value))
            }
            finish()
        }
    }

    override fun onDestroy() {
        running = false
        hudHandler.removeCallbacks(update3dHudLoop)
        player?.release()
        player = null
        pendingVideoSurface?.release()
        pendingVideoSurface = null
        if (!hudBitmapA.isRecycled) hudBitmapA.recycle()
        if (!hudBitmapB.isRecycled) hudBitmapB.recycle()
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
        private const val EXTRA_URI = "vr_uri"
        private const val EXTRA_TITLE = "vr_title"
        private const val EXTRA_POS_MS = "vr_pos_ms"
        private const val EXTRA_SCREEN = "vr_screen"
        private const val EXTRA_STEREO = "vr_stereo"
        private const val EXTRA_SPLIT = "vr_split"
        private const val EXTRA_REFERER = "vr_referer"
        private const val EXTRA_USER_AGENT = "vr_user_agent"
        private const val EXTRA_HEADERS = "vr_headers"
        private const val EXTRA_SOURCE_PAGE = "vr_source_page"
        const val EXTRA_FORCE_HLS = "vr_force_hls"

        fun createIntent(
            context: Context,
            uri: String,
            title: String,
            positionMs: Long = 0L,
            screenType: ScreenType? = null,
            stereoType: StereoType? = null,
            vrSplit: Boolean = true,
            referer: String? = null,
            userAgent: String? = null,
            headers: Map<String, String> = emptyMap(),
            sourcePageUrl: String? = null,
            forceHls: Boolean = false
        ): Intent = Intent(context, VrPlayerActivity::class.java).apply {
            putExtra(EXTRA_URI, uri)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_POS_MS, positionMs)
            screenType?.let { putExtra(EXTRA_SCREEN, it.key) }
            stereoType?.let { putExtra(EXTRA_STEREO, it.key) }
            putExtra(EXTRA_SPLIT, vrSplit)
            referer?.let { putExtra(EXTRA_REFERER, it) }
            userAgent?.let { putExtra(EXTRA_USER_AGENT, it) }
            if (headers.isNotEmpty()) putExtra(EXTRA_HEADERS, HashMap(headers))
            sourcePageUrl?.let { putExtra(EXTRA_SOURCE_PAGE, it) }
            putExtra(EXTRA_FORCE_HLS, forceHls)
        }
    }
}

@Composable
private fun SeekPill(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = VrzSurface2,
        border = BorderStroke(1.dp, VrzOutline),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
    }
}

@Composable
private fun QuickCycleChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = VrzSurface2,
        border = BorderStroke(1.dp, VrzOutline),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(label, color = VrzText, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
    }
}

@Composable
private fun VrQuickTuningPanel(
    zoom: Int,
    distCm: Int,
    curve: Int,
    anaglyph: Boolean,
    accent: Color,
    onZoom: (Int) -> Unit,
    onDist: (Int) -> Unit,
    onCurve: (Int) -> Unit,
    onToggleAnaglyph: () -> Unit,
    onSaveMemory: () -> Unit
) {
    Surface(shape = RoundedCornerShape(12.dp), color = VrzSurface2, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CompactSlider("Zoom $zoom%", zoom.toFloat(), 50f..250f, accent, Modifier.weight(1f)) { onZoom(it.toInt()) }
                CompactSlider("Dist %.1fm".format(distCm / 100f), distCm.toFloat(), 250f..800f, accent, Modifier.weight(1f)) { onDist(it.toInt()) }
                CompactSlider("Curva ${curve}°", curve.toFloat(), -120f..120f, accent, Modifier.weight(1f)) { onCurve(it.toInt()) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickCycleChip(if (anaglyph) "Anaglifo: ON" else "Anaglifo: OFF", onToggleAnaglyph)
                QuickCycleChip("Memorizar formato", onSaveMemory)
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}

@Composable
private fun CompactSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, accent: Color, modifier: Modifier, onChange: (Float) -> Unit) {
    Column(modifier) {
        Text(label, color = VrzTextDim, fontSize = 10.sp)
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
    }
}
