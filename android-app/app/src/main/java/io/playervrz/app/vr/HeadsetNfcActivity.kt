package io.playervrz.app.vr

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import io.playervrz.app.ui.MainActivity

class HeadsetNfcActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra("start_tab", "headset")
            }
        )
        finish()
    }
}
