package io.playervrz.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Upgraded OLED palette derived from the real reference color tokens
val VrzBg = Color(0xFF0F1218)
val VrzSurface = Color(0xFF1B1E26)
val VrzSurface2 = Color(0xFF252A36)
val VrzSurface3 = Color(0xFF303746)
val VrzOutline = Color(0xFF2A303B)
val VrzAccent = Color(0xFF6C8CFF)
val VrzAccent2 = Color(0xFFB388FF)
val VrzAccentContainer = Color(0xFF24345F)
val VrzOnAccent = Color(0xFF08122A)
val VrzOnPrivateAccent = Color(0xFF1A0F33)
val VrzText = Color(0xFFECEFF4)
val VrzTextDim = Color(0xFF9AA3B2)
val VrzGreen = Color(0xFF73EB8C)
val VrzDanger = Color(0xFFFF8A9B)

// Library category tinted surfaces (from real library_* tokens)
val VrzFolderTint = Color(0xFF2E2819)
val VrzPlaylistTint = Color(0xFF2C2441)
val VrzServerTint = Color(0xFF202B47)
val VrzStorageTint = Color(0xFF173029)
val VrzQueueTint = Color(0xFF192132)

private val NormalScheme = darkColorScheme(
    primary = VrzAccent,
    onPrimary = VrzOnAccent,
    primaryContainer = VrzAccentContainer,
    secondary = VrzAccent2,
    onSecondary = VrzOnPrivateAccent,
    background = VrzBg,
    onBackground = VrzText,
    surface = VrzSurface,
    onSurface = VrzText,
    surfaceVariant = VrzSurface2,
    onSurfaceVariant = VrzTextDim,
    outline = VrzOutline,
    error = VrzDanger
)

private val PrivateScheme = NormalScheme.copy(
    primary = VrzAccent2,
    onPrimary = VrzOnPrivateAccent,
    primaryContainer = VrzPlaylistTint
)

@Composable
fun PlayerVrzTheme(privateSession: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (privateSession) PrivateScheme else NormalScheme,
        content = content
    )
}
