package io.playervrz.app.vr

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.playervrz.app.PlayerVrzApp
import io.playervrz.app.data.LastPlayedMedia
import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.StereoType
import io.playervrz.app.data.TapAction
import io.playervrz.app.data.formatDurationMs
import io.playervrz.app.ui.theme.PlayerVrzTheme
import io.playervrz.app.ui.theme.VrzAccent
import io.playervrz.app.ui.theme.VrzAccent2
import io.playervrz.app.ui.theme.VrzSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class VrPlayerActivity : ComponentActivity(), SensorEventListener {

    private lateinit var player: ExoPlayer
    private lateinit var renderer: VrShaderRenderer
    private var glView: GLSurfaceView? = null
    private var videoSurface: Surface? = null
    private lateinit var sensorManager: SensorManager
    private var rotationSensor: Sensor? = null
    private var gyroEnabled = true
    private val rotMatrix = FloatArray(9)
    private val remapped = FloatArray(9)
    private val euler = FloatArray(3)

    private var mediaUri = ""
    private var mediaTitle = "PlayerVRZ"
    private val screenTypeState = mutableStateOf(ScreenType.DOME_180)
    private val stereoTypeState = mutableStateOf(StereoType.SBS)
    private val eyeSwapState = mutableStateOf(false)
    private val anaglyphState = mutableStateOf(false)
    private val vrSplitState = mutableStateOf(true)
    private val showCrosshairState = mutableStateOf(true)
    private val isPlayingState = mutableStateOf(true)
    private val posState = mutableLongStateOf(0L)
    private val durState = mutableLongStateOf(0L)
    private val speedState = mutableFloatStateOf(1.0f)
    private val skipSecState = mutableIntStateOf(10)
    private val autoHideSecState = mutableIntStateOf(4)
    private val doubleTapActionState = mutableStateOf(TapAction.PLAY_PAUSE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        mediaUri = intent.getStringExtra(EXTRA_URI).orEmpty()
        mediaTitle = intent.getStringExtra(EXTRA_TITLE) ?: "Vídeo VR"
        val startPos = intent.getLongExtra(EXTRA_POS_MS, 0L)
        val extraScreen = intent.getStringExtra(EXTRA_SCREEN)
        val extraStereo = intent.getStringExtra(EXTRA_STEREO)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        player = ExoPlayer.Builder(this).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { isPlayingState.value = isPlaying }
                override fun onPlaybackStateChanged(playbackState: Int) { durState.longValue = duration.coerceAtLeast(0L) }
            })
            if (mediaUri.isNotBlank()) {
                setMediaItem(MediaItem.fromUri(Uri.parse(mediaUri)))
                prepare()
                if (startPos > 0L) seekTo(startPos)
                playWhenReady = true
            }
        }

        renderer = VrShaderRenderer { st ->
            runOnUiThread {
                videoSurface?.release()
                val surface = Surface(st)
                videoSurface = surface
                player.setVideoSurface(surface)
            }
        }

        val app = application as PlayerVrzApp
        lifecycleScope.launch {
            val s = app.store.settingsFlow.first()
            renderer.applySettings(s)
            val mem = if (s.rememberMediaVrFormat && mediaUri.isNotBlank()) {
                app.store.lookupMediaFormat(s.formatMemoryJson, mediaUri)
            } else null

            screenTypeState.value = extraScreen?.let { key -> ScreenType.entries.firstOrNull { it.key == key } }
                ?: mem?.screenType ?: s.defaultScreenType
            stereoTypeState.value = extraStereo?.let { key -> StereoType.entries.firstOrNull { it.key == key } }
                ?: mem?.stereoType ?: s.defaultStereoType
            eyeSwapState.value = mem?.eyeSwap ?: s.eyeSwap
            anaglyphState.value = s.anaglyphEnabled
            vrSplitState.value = intent.getBooleanExtra(EXTRA_VR_SPLIT, true)
            showCrosshairState.value = s.showCrosshair
            skipSecState.intValue = s.timeSkipSec
            autoHideSecState.intValue = s.controlsAutoHideSec
            doubleTapActionState.value = s.doubleTapAction
            speedState.floatValue = s.defaultSpeed
            player.setPlaybackSpeed(s.defaultSpeed)
            if (s.startMuted) player.volume = 0f

            renderer.screenType = screenTypeState.value
            renderer.stereoType = stereoTypeState.value
            renderer.eyeSwap = eyeSwapState.value
            renderer.vrSplitEnabled = vrSplitState.value
            gyroEnabled = s.gyroscopeEnabled
            registerSensors()
        }

        setContent {
            PlayerVrzTheme {
                LaunchedEffect(isPlayingState.value) {
                    while (isPlayingState.value) {
                        posState.longValue = player.currentPosition.coerceAtLeast(0L)
                        durState.longValue = player.duration.coerceAtLeast(0L)
                        delay(500)
                    }
                }

                VrHudOverlay(
                    title = mediaTitle,
                    screenType = screenTypeState.value,
                    stereoType = stereoTypeState.value,
                    eyeSwap = eyeSwapState.value,
                    anaglyph = anaglyphState.value,
                    vrSplit = vrSplitState.value,
                    showCrosshair = showCrosshairState.value,
                    isPlaying = isPlayingState.value,
                    posMs = posState.longValue,
                    durMs = durState.longValue,
                    speed = speedState.floatValue,
                    skipSec = skipSecState.intValue,
                    autoHideSec = autoHideSecState.intValue,
                    onBack = { finish() },
                    onTogglePlay = { if (player.isPlaying) player.pause() else player.play() },
                    onSeekBy = { deltaMs ->
                        val next = (player.currentPosition + deltaMs).coerceIn(0L, player.duration.coerceAtLeast(0L))
                        player.seekTo(next)
                        posState.longValue = next
                    },
                    onSeekTo = { target ->
                        player.seekTo(target)
                        posState.longValue = target
                    },
                    onSelectScreen = { mode ->
                        screenTypeState.value = mode
                        renderer.screenType = mode
                    },
                    onSelectStereo = { st ->
                        stereoTypeState.value = st
                        renderer.stereoType = st
                    },
                    onToggleEyeSwap = {
                        val next = !eyeSwapState.value
                        eyeSwapState.value = next
                        renderer.eyeSwap = next
                    },
                    onToggleAnaglyph = {
                        val next = !anaglyphState.value
                        anaglyphState.value = next
                        renderer.anaglyphEnabled = next
                    },
                    onToggleSplit = {
                        val next = !vrSplitState.value
                        vrSplitState.value = next
                        renderer.vrSplitEnabled = next
                    },
                    onRecenter = { renderer.recenter() },
                    onCycleSpeed = {
                        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                        val idx = speeds.indexOfFirst { it == speedState.floatValue }.let { if (it < 0) 2 else it }
                        val next = speeds[(idx + 1) % speeds.size]
                        speedState.floatValue = next
                        player.setPlaybackSpeed(next)
                    },
                    onDoubleTap = {
                        when (doubleTapActionState.value) {
                            TapAction.RECENTER -> renderer.recenter()
                            TapAction.PLAY_PAUSE -> if (player.isPlaying) player.pause() else player.play()
                            else -> Unit
                        }
                    },
                    onDrag = { dx, dy -> renderer.addTouchDelta(dx * 0.14f, dy * 0.14f) },
                    glFactory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            setEGLContextClientVersion(2)
                            setRenderer(renderer)
                            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                            glView = this
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        registerSensors()
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
        glView?.onPause()
        persistState()
    }

    override fun onDestroy() {
        super.onDestroy()
        sensorManager.unregisterListener(this)
        persistState()
        player.release()
        renderer.release()
        videoSurface?.release()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ROTATION_VECTOR || !gyroEnabled) return
        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
        SensorManager.remapCoordinateSystem(rotMatrix, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, remapped)
        SensorManager.getOrientation(remapped, euler)
        renderer.updateSensorEuler(
            Math.toDegrees(euler[0].toDouble()).toFloat(),
            Math.toDegrees(euler[1].toDouble()).toFloat(),
            Math.toDegrees(euler[2].toDouble()).toFloat()
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun registerSensors() {
        sensorManager.unregisterListener(this)
        if (gyroEnabled && rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    private fun persistState() {
        if (mediaUri.isBlank()) return
        val app = application as PlayerVrzApp
        val pos = player.currentPosition.coerceAtLeast(0L)
        lifecycleScope.launch {
            app.store.saveLastPlayed(
                LastPlayedMedia(mediaUri, mediaTitle, pos, screenTypeState.value, stereoTypeState.value)
            )
            app.store.rememberMediaFormat(mediaUri, screenTypeState.value, stereoTypeState.value, eyeSwapState.value)
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    companion object {
        const val EXTRA_URI = "extra_uri"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_POS_MS = "extra_pos_ms"
        const val EXTRA_SCREEN = "extra_screen"
        const val EXTRA_STEREO = "extra_stereo"
        const val EXTRA_VR_SPLIT = "extra_vr_split"

        fun createIntent(
            context: Context,
            uri: String,
            title: String,
            posMs: Long = 0L,
            screen: ScreenType? = null,
            stereo: StereoType? = null,
            vrSplit: Boolean = true
        ): Intent = Intent(context, VrPlayerActivity::class.java).apply {
            putExtra(EXTRA_URI, uri)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_POS_MS, posMs)
            screen?.let { putExtra(EXTRA_SCREEN, it.key) }
            stereo?.let { putExtra(EXTRA_STEREO, it.key) }
            putExtra(EXTRA_VR_SPLIT, vrSplit)
        }
    }
}

@Composable
private fun VrHudOverlay(
    title: String,
    screenType: ScreenType,
    stereoType: StereoType,
    eyeSwap: Boolean,
    anaglyph: Boolean,
    vrSplit: Boolean,
    showCrosshair: Boolean,
    isPlaying: Boolean,
    posMs: Long,
    durMs: Long,
    speed: Float,
    skipSec: Int,
    autoHideSec: Int,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSelectScreen: (ScreenType) -> Unit,
    onSelectStereo: (StereoType) -> Unit,
    onToggleEyeSwap: () -> Unit,
    onToggleAnaglyph: () -> Unit,
    onToggleSplit: () -> Unit,
    onRecenter: () -> Unit,
    onCycleSpeed: () -> Unit,
    onDoubleTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    glFactory: (Context) -> GLSurfaceView
) {
    var visible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }

    LaunchedEffect(visible, isPlaying, locked, autoHideSec) {
        if (visible && isPlaying && !locked) {
            delay((autoHideSec.coerceIn(2, 15) * 1000L))
            visible = false
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = glFactory,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { visible = !visible },
                        onDoubleTap = { onDoubleTap() }
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        onDrag(drag.x, drag.y)
                    }
                }
        )

        if (vrSplit && !anaglyph) {
            Box(
                Modifier.align(Alignment.Center).width(1.dp).fillMaxSize()
                    .background(Color.White.copy(alpha = 0.25f))
            )
        }

        if (showCrosshair && !visible) {
            Box(
                Modifier.align(Alignment.Center).size(6.dp)
                    .background(Color.White.copy(alpha = 0.55f), CircleShape)
            )
        }

        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(0.75f), Color.Transparent, Color.Black.copy(0.84f))))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                        }
                        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleEyeSwap) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Inverter olhos", tint = if (eyeSwap) VrzAccent2 else Color.White)
                        }
                        IconButton(onClick = onRecenter) {
                            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Recentralizar", tint = VrzAccent)
                        }
                        IconButton(onClick = onToggleSplit) {
                            Icon(Icons.Rounded.ViewInAr, contentDescription = "Dividir VR", tint = if (vrSplit && !anaglyph) VrzAccent else Color.White.copy(0.7f))
                        }
                        IconButton(onClick = { locked = !locked }) {
                            Icon(if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = "Travar HUD", tint = if (locked) VrzAccent else Color.White)
                        }
                    }
                }

                if (!locked) {
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ScreenType.entries.forEach { mode ->
                                FilterChip(
                                    selected = screenType == mode,
                                    onClick = { onSelectScreen(mode) },
                                    label = { Text(mode.shortLabel, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VrzAccent, selectedLabelColor = Color(0xFF08122A),
                                        containerColor = VrzSurface.copy(alpha = 0.88f), labelColor = Color.White
                                    )
                                )
                            }
                            StereoType.entries.forEach { st ->
                                FilterChip(
                                    selected = stereoType == st,
                                    onClick = { onSelectStereo(st) },
                                    label = { Text(st.shortLabel, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VrzAccent2, selectedLabelColor = Color(0xFF1A0F33),
                                        containerColor = VrzSurface.copy(alpha = 0.88f), labelColor = Color.White
                                    )
                                )
                            }
                            FilterChip(
                                selected = anaglyph,
                                onClick = onToggleAnaglyph,
                                label = { Text("3D R/C", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF73EB8C), selectedLabelColor = Color.Black,
                                    containerColor = VrzSurface.copy(alpha = 0.88f), labelColor = Color.White
                                )
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(formatDurationMs(posMs), color = Color.White, fontSize = 12.sp)
                            Slider(
                                value = if (durMs > 0L) posMs.toFloat() / durMs.toFloat() else 0f,
                                onValueChange = { onSeekTo((it * durMs).toLong()) },
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                colors = SliderDefaults.colors(thumbColor = VrzAccent, activeTrackColor = VrzAccent)
                            )
                            Text(formatDurationMs(durMs), color = Color.White.copy(0.75f), fontSize = 12.sp)
                        }

                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = onCycleSpeed) { Text("${speed}x", color = VrzAccent, fontWeight = FontWeight.SemiBold) }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                IconButton(onClick = { onSeekBy(-skipSec * 1000L) }) {
                                    Icon(Icons.Rounded.Replay10, contentDescription = "-${skipSec}s", tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                                Surface(onClick = onTogglePlay, shape = CircleShape, color = VrzAccent) {
                                    Icon(
                                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = Color(0xFF08122A),
                                        modifier = Modifier.padding(10.dp).size(28.dp)
                                    )
                                }
                                IconButton(onClick = { onSeekBy(skipSec * 1000L) }) {
                                    Icon(Icons.Rounded.Forward10, contentDescription = "+${skipSec}s", tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                            }
                            Spacer(Modifier.width(52.dp))
                        }
                    }
                }
            }
        }
    }
}
