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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import io.playervrz.app.PlayerVrzApp
import io.playervrz.app.data.LastPlayedMedia
import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.StereoType
import io.playervrz.app.ui.theme.PlayerVrzTheme
import io.playervrz.app.ui.theme.VrzAccent
import io.playervrz.app.vr.VrPlayerActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RegularPlayerActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer
    private var mediaUri = ""
    private var mediaTitle = "PlayerVRZ 2D"
    private var inPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        mediaUri = intent.getStringExtra(EXTRA_URI).orEmpty()
        mediaTitle = intent.getStringExtra(EXTRA_TITLE) ?: "Vídeo 2D"
        val startPos = intent.getLongExtra(EXTRA_POS_MS, 0L)

        player = ExoPlayer.Builder(this).build().apply {
            if (mediaUri.isNotBlank()) {
                setMediaItem(MediaItem.fromUri(Uri.parse(mediaUri)))
                prepare()
                if (startPos > 0L) seekTo(startPos)
                playWhenReady = true
            }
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
                                    startActivity(VrPlayerActivity.createIntent(this@RegularPlayerActivity, mediaUri, mediaTitle, pos))
                                    finish()
                                }) {
                                    Icon(Icons.Rounded.ViewInAr, contentDescription = "Abrir em VR", tint = VrzAccent)
                                }
                            }
                        }
                    }
                }
            }
        }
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

        fun createIntent(context: Context, uri: String, title: String, posMs: Long = 0L): Intent =
            Intent(context, RegularPlayerActivity::class.java).apply {
                putExtra(EXTRA_URI, uri)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_POS_MS, posMs)
            }
    }
}
