package io.playervrz.app

import android.app.Application
import io.playervrz.app.data.PlayerVrzStore

class PlayerVrzApp : Application() {
    lateinit var store: PlayerVrzStore
        private set

    var isUnlocked: Boolean = false

    override fun onCreate() {
        super.onCreate()
        store = PlayerVrzStore(this)
    }
}
