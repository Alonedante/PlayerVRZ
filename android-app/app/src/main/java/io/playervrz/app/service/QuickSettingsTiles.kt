package io.playervrz.app.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import io.playervrz.app.PlayerVrzApp
import io.playervrz.app.ui.MainActivity

class ContinueWatchingTileService : TileService() {
    override fun onClick() {
        super.onClick()
        launchFromTile(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra("resume_last", true)
            }
        )
    }
}

class LockNowTileService : TileService() {
    override fun onClick() {
        super.onClick()
        (application as? PlayerVrzApp)?.isUnlocked = false
        launchFromTile(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        )
    }
}

private fun TileService.launchFromTile(intent: Intent) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val pending = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        startActivityAndCollapse(pending)
    } else {
        @Suppress("DEPRECATION")
        startActivityAndCollapse(intent)
    }
}
