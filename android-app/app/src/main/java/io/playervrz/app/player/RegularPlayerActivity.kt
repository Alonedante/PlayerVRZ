package io.playervrz.app.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import io.playervrz.app.PlayerVrzApp
import io.playervrz.app.data.LastPlayedMedia
import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.StereoType
import io.playervrz.app.ui.theme.PlayerVrzTheme
import io.playervrz.app.ui.theme.VrzAccent
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzTextDim
import io.playervrz.app.vr.VrPlayerActivity
import io.playervrz.app.web.WebPlayerActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RegularPlayerActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer
    private var mediaUri = ""
    private var mediaTitle = "PlayerVRZ 2D"
    private var streamReferer: String? = null
    private var streamUserAgent: String? = null
    private var streamHeaders: Map<String, String> = emptyMap()
    private var sourcePageUrl: String? = null
    private var initialForceHls = false
    private var retriedWithoutReferer = false
    private var retriedForceHls = false
    private var errorText by mutableStateOf<String?>(null)
    private var inPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        mediaUri = intent.getStringExtra(EXTRA_URI).orEmpty()
        mediaTitle = intent.getStringExtra(EXTRA_TITLE) ?: "Vídeo 2D"
        val startPos = intent.getLongExtra(EXTRA_POS_MS, 0L)
        streamReferer = intent.getStringExtra(EXTRA_REFERER)
        streamUserAgent = intent.getStringExtra(EXTRA_USER_AGENT)
        sourcePageUrl = intent.getStringExtra(EXTRA_SOURCE_PAGE)
        @Suppress("UNCHECKED_CAST", "DEPRECATION")
        val rawHeaders = intent.getSerializableExtra(EXTRA_HEADERS) as? HashMap<String, String>
        streamHeaders = rawHeaders ?: emptyMap()
        initialForceHls = intent.getBooleanExtra(EXTRA_FORCE_HLS, false)
        retriedForceHls = initialForceHls

        player = ExoPlayer.Builder(this).build().apply {
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) errorText = null
                }

                override fun onPlayerError(error: PlaybackException) {
                    val isHttp = mediaUri.startsWith("http://") || mediaUri.startsWith("https://")
                    if (isHttp && !retriedWithoutReferer) {
                        retriedWithoutReferer = true
                        loadSource(stripOriginReferer = true, forceHls = initialForceHls, seekMs = currentPosition.coerceAtLeast(0L))
                        return
                    }
                    if (isHttp && !retriedForceHls) {
                        retriedForceHls = true
                        loadSource(stripOriginReferer = false, forceHls = true, seekMs = currentPosition.coerceAtLeast(0L))
                        return
                    }
                    errorText = "Este site usa player protegido/incorporado (${error.cause?.localizedMessage ?: error.localizedMessage ?: "Source error"}). Abra no navegador para assistir."
                }
            })
        }
        if (mediaUri.isNotBlank()) {
            loadSource(stripOriginReferer = false, forceHls = initialForceHls, seekMs = startPos)
        }

        lifecycleScope.launch {
            val s = (application as PlayerVrzApp).store.settingsFlow.first()
            player.setPlaybackSpeed(s.defaultSpeed)
            if (s.startMuted) player.volume = 0f
        }

        setContent {
            PlayerVrzTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                this.player = this@RegularPlayerActivity.player
                                useController = true
                                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (!inPip) {
                        Row(
                            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.56f))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                                }
                                Text(mediaTitle, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row {
                                IconButton(onClick = { enterPip() }) {
                                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White)
                                }
                                IconButton(onClick = {
                                    val pos = player.currentPosition.coerceAtLeast(0L)
                                    startActivity(
                                        VrPlayerActivity.createIntent(
                                            this@RegularPlayerActivity,
                                            mediaUri,
                                            mediaTitle,
                                            pos,
                                            referer = streamReferer,
                                            userAgent = streamUserAgent,
                                            headers = streamHeaders,
                                            sourcePageUrl = sourcePageUrl,
                                            forceHls = initialForceHls
                                        )
                                    )
                                    finish()
                                }) {
                                    Icon(Icons.Rounded.ViewInAr, contentDescription = "Abrir em VR", tint = VrzAccent)
                                }
                            }
                        }
                    }

                    errorText?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = VrzSurface.copy(alpha = 0.96f),
                            border = BorderStroke(1.dp, VrzOutline),
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
                        ) {
                            Column(
                                Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Não foi possível reproduzir este link", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(msg, color = VrzTextDim, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = {
                                        retriedWithoutReferer = false
                                        retriedForceHls = initialForceHls
                                        errorText = null
                                        loadSource(stripOriginReferer = false, forceHls = initialForceHls, seekMs = 0L)
                                    }) { Text("Tentar novamente", fontSize = 12.sp) }
                                    OutlinedButton(onClick = {
                                        val fallback = sourcePageUrl?.takeIf { it.startsWith("http") } ?: mediaUri
                                        startActivity(WebPlayerActivity.createIntent(this@RegularPlayerActivity, fallback))
                                        finish()
                                    }) { Text("Abrir no navegador", fontSize = 12.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun loadSource(stripOriginReferer: Boolean, forceHls: Boolean, seekMs: Long) {
        val source = StreamDataSourceFactory.buildMediaSource(
            context = this,
            mediaUri = mediaUri,
            referer = streamReferer,
            userAgent = streamUserAgent,
            extraHeaders = streamHeaders,
            stripOriginReferer = stripOriginReferer,
            forceHls = forceHls
        )
        player.setMediaSource(source)
        player.prepare()
        if (seekMs > 0L) player.seekTo(seekMs)
        player.playWhenReady = true
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        inPip = isInPictureInPictureMode
    }

    override fun onPause() {
        super.onPause()
        if (!inPip) saveProgress()
    }

    override fun onDestroy() {
        super.onDestroy()
        saveProgress()
        player.release()
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
        }
    }

    private fun saveProgress() {
        if (mediaUri.isBlank()) return
        val pos = player.currentPosition.coerceAtLeast(0L)
        lifecycleScope.launch {
            (application as PlayerVrzApp).store.saveLastPlayed(
                LastPlayedMedia(mediaUri, mediaTitle, pos, ScreenType.FLAT, StereoType.MONO)
            )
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
        const val EXTRA_REFERER = "extra_referer"
        const val EXTRA_USER_AGENT = "extra_user_agent"
        const val EXTRA_HEADERS = "extra_headers"
        const val EXTRA_SOURCE_PAGE = "extra_source_page"
        const val EXTRA_FORCE_HLS = "extra_force_hls"

        fun createIntent(
            context: Context,
            uri: String,
            title: String,
            posMs: Long = 0L,
            referer: String? = null,
            userAgent: String? = null,
            headers: Map<String, String> = emptyMap(),
            sourcePageUrl: String? = null,
            forceHls: Boolean = false
        ): Intent = Intent(context, RegularPlayerActivity::class.java).apply {
            putExtra(EXTRA_URI, uri)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_POS_MS, posMs)
            referer?.let { putExtra(EXTRA_REFERER, it) }
            userAgent?.let { putExtra(EXTRA_USER_AGENT, it) }
            if (headers.isNotEmpty()) putExtra(EXTRA_HEADERS, HashMap(headers))
            sourcePageUrl?.let { putExtra(EXTRA_SOURCE_PAGE, it) }
            putExtra(EXTRA_FORCE_HLS, forceHls)
        }
    }
}
