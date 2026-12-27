package io.playervrz.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import io.playervrz.app.data.AdBlockLevel
import io.playervrz.app.data.AspectMode
import io.playervrz.app.data.AudioDownmix
import io.playervrz.app.data.ControllerProfile
import io.playervrz.app.data.MouseMode
import io.playervrz.app.data.OpenVideosIn
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.StereoType
import io.playervrz.app.data.SubtitleColor
import io.playervrz.app.data.TapAction
import io.playervrz.app.data.TrackingPreset
import io.playervrz.app.security.AppLockHelper
import io.playervrz.app.ui.theme.VrzDanger
import io.playervrz.app.ui.theme.VrzGreen
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzSurface2
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim

@Composable
fun SettingsScreen(
    settings: PlayerVrzSettings,
    onSaveSettings: (PlayerVrzSettings) -> Unit,
    onClearHistory: () -> Unit,
    onLockNow: () -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    var search by remember { mutableStateOf("") }
    var pinInput by remember { mutableStateOf("") }

    fun matches(vararg words: String): Boolean {
        if (search.isBlank()) return true
        return words.any { it.contains(search, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Ajustes", color = VrzText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Todos os parâmetros desbloqueados · sem anúncios · sem licenças", color = VrzTextDim, fontSize = 12.sp)
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Buscar ajuste (ex.: legenda, giroscópio, PIN)...", color = VrzTextDim) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = VrzTextDim) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent, unfocusedBorderColor = VrzOutline,
                    focusedContainerColor = VrzSurface, unfocusedContainerColor = VrzSurface,
                    focusedTextColor = VrzText, unfocusedTextColor = VrzText
                )
            )
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = VrzGreen)
                    Column {
                        Text("Edição limpa e completa", color = VrzText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("AdMob, Firebase, Analytics, Billing e verificações de licença removidos. App Lock e Downloads totalmente liberados.", color = VrzTextDim, fontSize = 12.sp)
                    }
                }
            }
        }

        if (matches("reprodução", "vr", "tela", "sbs", "tb", "anaglyph", "olhos", "velocidade", "skip", "abrir")) {
            item {
                SettingsCard("Reprodução e Formato VR") {
                    Text("Abrir vídeos em", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(OpenVideosIn.entries, settings.openVideosIn, { it.label }) { onSaveSettings(settings.copy(openVideosIn = it)) }
                    Text("Formato de tela padrão", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(ScreenType.entries, settings.defaultScreenType, { it.shortLabel }) { onSaveSettings(settings.copy(defaultScreenType = it)) }
                    Text("Estéreo padrão", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(StereoType.entries, settings.defaultStereoType, { it.shortLabel }) { onSaveSettings(settings.copy(defaultStereoType = it)) }
                    Text("Proporção", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(AspectMode.entries, settings.defaultAspect, { it.label }) { onSaveSettings(settings.copy(defaultAspect = it)) }
                    SetToggle("Retomar de onde parou", settings.resumePlayback) { onSaveSettings(settings.copy(resumePlayback = it)) }
                    SetToggle("Lembrar formato VR por vídeo", settings.rememberMediaVrFormat) { onSaveSettings(settings.copy(rememberMediaVrFormat = it)) }
                    SetToggle("Inverter olhos (Eye swap)", settings.eyeSwap) { onSaveSettings(settings.copy(eyeSwap = it)) }
                    SetToggle("Modo 3D Anáglifo (vermelho/ciano)", settings.anaglyphEnabled) { onSaveSettings(settings.copy(anaglyphEnabled = it)) }
                    SetSlider("Salto rápido (seek)", "${settings.timeSkipSec} s", settings.timeSkipSec.toFloat(), 5f..100f) { onSaveSettings(settings.copy(timeSkipSec = it.toInt())) }
                    SetSlider("Ocultar controles", "${settings.controlsAutoHideSec} s", settings.controlsAutoHideSec.toFloat(), 2f..15f) { onSaveSettings(settings.copy(controlsAutoHideSec = it.toInt())) }
                }
            }
        }

        if (matches("rastreamento", "giroscópio", "drift", "suavização", "predição", "fps", "timewarp", "inverter", "câmera", "camera", "vertical")) {
            item {
                SettingsCard("Rastreamento e Estabilidade") {
                    SetToggle("Rastreamento por giroscópio", settings.gyroscopeEnabled) { onSaveSettings(settings.copy(gyroscopeEnabled = it)) }
                    SetToggle("Inverter câmera vertical (cima/baixo)", settings.invertVerticalLook) { onSaveSettings(settings.copy(invertVerticalLook = it)) }
                    SetToggle("Corrigir drift parado", settings.idleDriftCorrection) { onSaveSettings(settings.copy(idleDriftCorrection = it)) }
                    SetToggle("Reprojeção assíncrona / Timewarp", settings.asyncReprojection) { onSaveSettings(settings.copy(asyncReprojection = it)) }
                    ChipStrip(TrackingPreset.entries, settings.trackingPreset, { it.label }) { p ->
                        onSaveSettings(settings.copy(trackingPreset = p, posePredictionMs = p.predictionMs, trackingSmoothing = p.smoothing))
                    }
                    SetSlider("Predição de pose", "${settings.posePredictionMs} ms", settings.posePredictionMs.toFloat(), 0f..60f) { onSaveSettings(settings.copy(posePredictionMs = it.toInt(), trackingPreset = TrackingPreset.CUSTOM)) }
                    SetSlider("Suavização de tracking", "${settings.trackingSmoothing}%", settings.trackingSmoothing.toFloat(), 0f..100f) { onSaveSettings(settings.copy(trackingSmoothing = it.toInt(), trackingPreset = TrackingPreset.CUSTOM)) }
                    SetSlider("Limite de quadros VR", "${settings.vrFrameLimitFps} fps", settings.vrFrameLimitFps.toFloat(), 24f..240f) { onSaveSettings(settings.copy(vrFrameLimitFps = it.toInt())) }
                    Text("Recentralizar automático", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(listOf(0, 5, 10, 20, 30), settings.autoRecenterSec, { if (it == 0) "Off" else "${it}s" }) { onSaveSettings(settings.copy(autoRecenterSec = it)) }
                }
            }
        }

        if (matches("áudio", "audio", "ganho", "atraso", "legenda", "subtitle", "downmix", "surround")) {
            item {
                SettingsCard("Áudio e Estilo de Legendas") {
                    SetToggle("Iniciar mudo", settings.startMuted) { onSaveSettings(settings.copy(startMuted = it)) }
                    SetToggle("Surround em fones", settings.headphoneSurround) { onSaveSettings(settings.copy(headphoneSurround = it)) }
                    ChipStrip(AudioDownmix.entries, settings.audioDownmix, { it.label }) { onSaveSettings(settings.copy(audioDownmix = it)) }
                    SetSlider("Ganho de áudio", "${settings.audioGainDb} dB", settings.audioGainDb.toFloat(), -12f..12f) { onSaveSettings(settings.copy(audioGainDb = it.toInt())) }
                    SetSlider("Atraso de áudio", "${settings.audioDelayMs} ms", settings.audioDelayMs.toFloat(), -2000f..2000f) { onSaveSettings(settings.copy(audioDelayMs = it.toInt())) }
                    HorizontalDivider(color = VrzOutline)

                    // Live Subtitle preview
                    Box(
                        Modifier.fillMaxWidth().background(Color.Black, RoundedCornerShape(10.dp)).padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Prévia da legenda VR",
                            color = Color(settings.subtitleColor.colorLong),
                            fontSize = (14f * (settings.subtitleSizePercent / 100f)).coerceIn(11f, 24f).sp,
                            fontWeight = if (settings.subtitleBold) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = settings.subtitleBgOpacity / 100f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    ChipStrip(SubtitleColor.entries, settings.subtitleColor, { it.label }) { onSaveSettings(settings.copy(subtitleColor = it)) }
                    SetToggle("Legenda em negrito", settings.subtitleBold) { onSaveSettings(settings.copy(subtitleBold = it)) }
                    SetSlider("Tamanho da legenda", "${settings.subtitleSizePercent}%", settings.subtitleSizePercent.toFloat(), 50f..300f) { onSaveSettings(settings.copy(subtitleSizePercent = it.toInt())) }
                    SetSlider("Fundo da legenda", "${settings.subtitleBgOpacity}%", settings.subtitleBgOpacity.toFloat(), 0f..100f) { onSaveSettings(settings.copy(subtitleBgOpacity = it.toInt())) }
                    SetSlider("Contorno da legenda", "${settings.subtitleOutlinePercent}%", settings.subtitleOutlinePercent.toFloat(), 0f..300f) { onSaveSettings(settings.copy(subtitleOutlinePercent = it.toInt())) }
                    SetSlider("Altura da legenda", "${settings.subtitleHeightPercent}%", settings.subtitleHeightPercent.toFloat(), 0f..40f) { onSaveSettings(settings.copy(subtitleHeightPercent = it.toInt())) }
                }
            }
        }

        if (matches("controle", "mouse", "gaze", "mira", "toque", "gamepad")) {
            item {
                SettingsCard("Controles, Controle Remoto e Mouse") {
                    SetToggle("Clique por olhar (Gaze fuse)", settings.useFuseGaze) { onSaveSettings(settings.copy(useFuseGaze = it)) }
                    SetToggle("Mostrar mira central", settings.showCrosshair) { onSaveSettings(settings.copy(showCrosshair = it)) }
                    SetSlider("Tempo do olhar", "${settings.fuseTimeoutMs} ms", settings.fuseTimeoutMs.toFloat(), 500f..3000f) { onSaveSettings(settings.copy(fuseTimeoutMs = it.toInt())) }
                    Text("Ação do toque duplo", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(TapAction.entries, settings.doubleTapAction, { it.label }) { onSaveSettings(settings.copy(doubleTapAction = it)) }
                    Text("Perfil do controle", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(ControllerProfile.entries, settings.controllerProfile, { it.label }) { onSaveSettings(settings.copy(controllerProfile = it)) }
                    Text("Modo do mouse", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(MouseMode.entries, settings.mouseMode, { it.label }) { onSaveSettings(settings.copy(mouseMode = it)) }
                    if (settings.mouseMode != MouseMode.OFF) {
                        SetSlider("Velocidade do mouse", "${settings.mouseSpeedPercent}%", settings.mouseSpeedPercent.toFloat(), 10f..300f) { onSaveSettings(settings.copy(mouseSpeedPercent = it.toInt())) }
                    }
                }
            }
        }

        if (matches("privacidade", "pin", "biometria", "bloqueio", "sessão", "navegador", "browser", "adblock", "popup", "anúncio", "download", "histórico")) {
            item {
                SettingsCard("Navegador, Bloqueador e Privacidade") {
                    Text("Nível do escudo anti-anúncios", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(AdBlockLevel.entries, settings.adBlockLevel, { it.label }) { onSaveSettings(settings.copy(adBlockLevel = it)) }
                    Text(settings.adBlockLevel.summary, color = VrzTextDim, fontSize = 11.sp)
                    SetToggle("Perguntar antes de abrir nova página / popup", settings.browserConfirmNewPage) { onSaveSettings(settings.copy(browserConfirmNewPage = it)) }
                    SetToggle("Avisar quando redirecionamento for bloqueado", settings.browserRedirectNotice) { onSaveSettings(settings.copy(browserRedirectNotice = it)) }
                    SetToggle("Detectar vídeos sem dar play", settings.browserFindWithoutPlay) { onSaveSettings(settings.copy(browserFindWithoutPlay = it)) }
                    SetToggle("Modo computador (Desktop) por padrão", settings.browserDesktopDefault) { onSaveSettings(settings.copy(browserDesktopDefault = it)) }
                    SetToggle("Escurecer páginas automaticamente", settings.browserDarkenPages) { onSaveSettings(settings.copy(browserDarkenPages = it)) }
                    SetToggle("Limpar dados do navegador ao sair", settings.browserClearOnExit) { onSaveSettings(settings.copy(browserClearOnExit = it)) }
                    SetSlider("Zoom de texto do navegador", "${settings.browserTextZoom}%", settings.browserTextZoom.toFloat(), 50f..250f) { onSaveSettings(settings.copy(browserTextZoom = it.toInt())) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { context.startActivity(Intent(context, io.playervrz.app.web.BrowserDataActivity::class.java)) },
                            border = BorderStroke(1.dp, VrzOutline)
                        ) { Text("Dados de sites", color = VrzText, fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { context.startActivity(io.playervrz.app.web.VrBrowserActivity.createIntent(context, null)) },
                            border = BorderStroke(1.dp, accent)
                        ) { Text("Abrir Navegador VR", color = accent, fontSize = 12.sp) }
                    }
                    HorizontalDivider(color = VrzOutline)
                    SetToggle("Sessão privada (tema violeta, sem histórico)", settings.privateSession) { onSaveSettings(settings.copy(privateSession = it)) }
                    Text("Limite de downloads offline", color = VrzTextDim, fontSize = 12.sp)
                    ChipStrip(listOf(0, 5, 10, 25, 50, 100), settings.downloadQuotaGb, { if (it == 0) "Ilimitado" else "${it} GB" }) { onSaveSettings(settings.copy(downloadQuotaGb = it)) }
                    HorizontalDivider(color = VrzOutline)
                    SetToggle("Bloquear app com Biometria / PIN", settings.appLockEnabled) { onSaveSettings(settings.copy(appLockEnabled = it)) }
                    if (settings.appLockEnabled) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                            label = { Text("Novo PIN de 4 dígitos") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = VrzOutline, focusedTextColor = VrzText, unfocusedTextColor = VrzText)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = pinInput.length == 4,
                                onClick = {
                                    val salt = AppLockHelper.generateSalt()
                                    val hash = AppLockHelper.hashPin(pinInput, salt)
                                    onSaveSettings(settings.copy(appLockEnabled = true, biometricEnabled = true, pinHash = hash, pinSalt = salt))
                                    pinInput = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary)
                            ) { Text("Salvar PIN") }
                            OutlinedButton(onClick = onLockNow, border = BorderStroke(1.dp, VrzOutline)) {
                                Text("Bloquear agora", color = VrzText)
                            }
                        }
                    }
                    TextButton(onClick = onClearHistory) {
                        Text("Limpar histórico e formatos lembrados", color = VrzDanger)
                    }
                }
            }
        }

        item {
            Text("PlayerVRZ 1.0.0 · Base Android Nativa Limpa (API 26–35)", color = VrzTextDim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = VrzText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun <T> ChipStrip(items: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(items) { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onSelect(item) },
                label = { Text(label(item), fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = VrzSurface2,
                    labelColor = VrzText
                )
            )
        }
    }
}

@Composable
private fun SetToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = VrzText, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = VrzTextDim,
                uncheckedTrackColor = VrzSurface2
            )
        )
    }
}

@Composable
private fun SetSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = VrzText, fontSize = 13.sp)
            Text(valueText, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = VrzOutline
            )
        )
    }
}
