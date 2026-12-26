package io.playervrz.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import io.playervrz.app.PlayerVrzApp
import io.playervrz.app.data.OpenVideosIn
import io.playervrz.app.player.RegularPlayerActivity
import io.playervrz.app.vr.VrPlayerActivity
import io.playervrz.app.web.WebPlayerActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ExternalOpenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val incoming = intent ?: run { finish(); return }
        val app = application as PlayerVrzApp

        lifecycleScope.launch {
            val s = app.store.settingsFlow.first()
            val openIn = s.openVideosIn

            if (incoming.action == Intent.ACTION_VIEW && incoming.data != null) {
                val uri = incoming.data!!
                val title = uri.lastPathSegment?.substringAfterLast('/') ?: "Mídia Externa"
                openMedia(uri.toString(), title, openIn)
            } else if (incoming.action == Intent.ACTION_SEND) {
                val streamUri = IntentCompat.getParcelableExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)
                val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
                when {
                    streamUri != null -> openMedia(
                        streamUri.toString(),
                        streamUri.lastPathSegment?.substringAfterLast('/') ?: "Vídeo Compartilhado",
                        openIn
                    )
                    sharedText.startsWith("http://") || sharedText.startsWith("https://") -> {
                        val direct = listOf(".mp4", ".mkv", ".webm", ".mov", ".m3u8", ".mpd", ".ts")
                            .any { sharedText.contains(it, ignoreCase = true) }
                        if (direct) openMedia(sharedText, "Stream Compartilhado", openIn)
                        else startActivity(WebPlayerActivity.createIntent(this@ExternalOpenActivity, sharedText))
                    }
                }
            }
            finish()
        }
    }

    private fun openMedia(uri: String, title: String, openIn: OpenVideosIn) {
        when (openIn) {
            OpenVideosIn.FLAT -> startActivity(RegularPlayerActivity.createIntent(this, uri, title))
            OpenVideosIn.GLASSES -> startActivity(VrPlayerActivity.createIntent(this, uri, title, vrSplit = true))
            OpenVideosIn.VR, OpenVideosIn.ASK -> startActivity(VrPlayerActivity.createIntent(this, uri, title, vrSplit = true))
        }
    }
}
