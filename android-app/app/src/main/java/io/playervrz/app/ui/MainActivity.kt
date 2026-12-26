package io.playervrz.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import io.playervrz.app.PlayerVrzApp
import io.playervrz.app.data.LocalVideoItem
import io.playervrz.app.data.MediaScanner
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.player.RegularPlayerActivity
import io.playervrz.app.security.AppLockHelper
import io.playervrz.app.ui.screens.HeadsetScreen
import io.playervrz.app.ui.screens.LibraryScreen
import io.playervrz.app.ui.screens.SettingsScreen
import io.playervrz.app.ui.screens.SourcesScreen
import io.playervrz.app.ui.theme.PlayerVrzTheme
import io.playervrz.app.ui.theme.VrzBg
import io.playervrz.app.ui.theme.VrzDanger
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzSurface2
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim
import io.playervrz.app.vr.VrPlayerActivity
import io.playervrz.app.web.WebPlayerActivity
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialTab = when (intent?.getStringExtra("start_tab")) {
            "sources" -> 1
            "headset" -> 2
            "settings" -> 3
            else -> 0
        }
        val app = application as PlayerVrzApp

        setContent {
            val settings by app.store.settingsFlow.collectAsState(initial = PlayerVrzSettings())
            var unlocked by remember { mutableStateOf(app.isUnlocked) }

            PlayerVrzTheme(privateSession = settings.privateSession) {
                if (settings.appLockEnabled && !unlocked) {
                    AppLockGate(
                        settings = settings,
                        activity = this,
                        onUnlock = {
                            app.isUnlocked = true
                            unlocked = true
                        }
                    )
                } else {
                    PlayerVrzShell(
                        initialTab = initialTab,
                        settings = settings,
                        app = app,
                        onLockNow = {
                            app.isUnlocked = false
                            unlocked = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerVrzShell(
    initialTab: Int,
    settings: PlayerVrzSettings,
    app: PlayerVrzApp,
    onLockNow: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary
    var tab by remember { mutableIntStateOf(initialTab) }
    var videos by remember { mutableStateOf<List<LocalVideoItem>>(emptyList()) }

    var hasPerm by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            } else {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        hasPerm = res.values.any { it }
    }
    val docLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val title = uri.lastPathSegment?.substringAfterLast('/') ?: "Vídeo Local"
            context.startActivity(VrPlayerActivity.createIntent(context, uri.toString(), title, vrSplit = true))
        }
    }

    LaunchedEffect(hasPerm) {
        if (hasPerm) videos = MediaScanner.loadDeviceVideos(context)
    }

    Scaffold(
        containerColor = VrzBg,
        bottomBar = {
            NavigationBar(containerColor = VrzSurface, tonalElevation = 0.dp) {
                listOf(
                    Triple("Início", Icons.Rounded.Home, 0),
                    Triple("Fontes", Icons.Rounded.Link, 1),
                    Triple("Óculos", Icons.Rounded.ViewInAr, 2),
                    Triple("Ajustes", Icons.Rounded.Settings, 3)
                ).forEach { (label, icon, idx) ->
                    NavigationBarItem(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = accent,
                            selectedTextColor = accent,
                            indicatorColor = VrzSurface2,
                            unselectedIconColor = VrzTextDim,
                            unselectedTextColor = VrzTextDim
                        )
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                0 -> LibraryScreen(
                    settings = settings,
                    videos = videos,
                    hasPermission = hasPerm,
                    onRequestPermission = {
                        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
                        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                        permLauncher.launch(perms)
                    },
                    onPickFile = { docLauncher.launch(arrayOf("video/*")) },
                    onOpenSources = { tab = 1 },
                    onOpenBrowser = { context.startActivity(WebPlayerActivity.createIntent(context)) },
                    onPlayVr = { uri, title, pos, screen, stereo, split ->
                        context.startActivity(VrPlayerActivity.createIntent(context, uri, title, pos, screen, stereo, split))
                    },
                    onPlay2d = { uri, title, pos ->
                        context.startActivity(RegularPlayerActivity.createIntent(context, uri, title, pos))
                    }
                )
                1 -> SourcesScreen(
                    settings = settings,
                    onPlayVr = { url, title, screen, stereo ->
                        context.startActivity(VrPlayerActivity.createIntent(context, url, title, 0L, screen, stereo, true))
                    },
                    onPlay2d = { url, title ->
                        context.startActivity(RegularPlayerActivity.createIntent(context, url, title))
                    },
                    onOpenWeb = { url -> context.startActivity(WebPlayerActivity.createIntent(context, url)) },
                    onSaveSources = { list -> scope.launch { app.store.saveSources(list) } }
                )
                2 -> HeadsetScreen(
                    settings = settings,
                    onApplyPreset = { p -> scope.launch { app.store.applyHeadsetPreset(p) } },
                    onSaveLens = { s -> scope.launch { app.store.saveLensSettings(s) } }
                )
                3 -> SettingsScreen(
                    settings = settings,
                    onSaveSettings = { s -> scope.launch { app.store.saveAllSettings(s) } },
                    onClearHistory = { scope.launch { app.store.clearHistory() } },
                    onLockNow = onLockNow
                )
            }
        }
    }
}

@Composable
private fun AppLockGate(settings: PlayerVrzSettings, activity: FragmentActivity, onUnlock: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val canBio = remember { AppLockHelper.canUseBiometric(activity) && settings.biometricEnabled }

    LaunchedEffect(Unit) {
        if (canBio) AppLockHelper.showBiometricPrompt(activity, onUnlock) { }
    }

    Column(
        Modifier.fillMaxSize().background(VrzBg).padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(shape = CircleShape, color = VrzSurface2, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp)) }
        }
        Spacer(Modifier.height(16.dp))
        Text("PlayerVRZ bloqueado", color = VrzText, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Text("Use sua biometria ou PIN de 4 dígitos", color = VrzTextDim, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) { i ->
                Box(Modifier.size(14.dp).background(if (i < pin.length) accent else VrzOutline, CircleShape))
            }
        }
        if (err.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(err, color = VrzDanger, fontSize = 13.sp)
        }
        Spacer(Modifier.height(24.dp))
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("C", "0", "OK")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                row.forEach { key ->
                    Surface(
                        onClick = {
                            err = ""
                            when (key) {
                                "C" -> pin = ""
                                "OK" -> if (settings.pinHash.isBlank() || AppLockHelper.verifyPin(pin, settings.pinSalt, settings.pinHash)) onUnlock() else { err = "PIN incorreto"; pin = "" }
                                else -> if (pin.length < 4) {
                                    pin += key
                                    if (pin.length == 4 && settings.pinHash.isNotBlank()) {
                                        if (AppLockHelper.verifyPin(pin, settings.pinSalt, settings.pinHash)) onUnlock() else { err = "PIN incorreto"; pin = "" }
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = VrzSurface,
                        border = BorderStroke(1.dp, VrzOutline),
                        modifier = Modifier.size(width = 76.dp, height = 56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(key, color = if (key == "OK") accent else VrzText, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        if (canBio) {
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = { AppLockHelper.showBiometricPrompt(activity, onUnlock) { err = it } }) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = accent)
                Spacer(Modifier.width(6.dp))
                Text("Usar biometria", color = accent)
            }
        }
    }
}
