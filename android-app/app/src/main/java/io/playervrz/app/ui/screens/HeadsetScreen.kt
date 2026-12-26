package io.playervrz.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.playervrz.app.data.BackgroundPreset
import io.playervrz.app.data.FilmLight
import io.playervrz.app.data.HeadsetProfile
import io.playervrz.app.data.LensVerticalAlign
import io.playervrz.app.data.PictureQuality
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.data.VrEnvironment
import io.playervrz.app.ui.theme.VrzAccent
import io.playervrz.app.ui.theme.VrzAccent2
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzSurface2
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim

@Composable
fun HeadsetScreen(
    settings: PlayerVrzSettings,
    onApplyPreset: (HeadsetProfile) -> Unit,
    onSaveLens: (PlayerVrzSettings) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var draft by remember(settings) { mutableStateOf(settings) }
    var savedMsg by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Óculos e Óptica", color = VrzText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Parâmetros reais Cardboard · K1/K2/K3 · Aberração cromática · Tela VR", color = VrzTextDim, fontSize = 12.sp)
            }
        }

        // Live optical diagram canvas (matches LensDiagramPreference)
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth().height(160.dp)) {
                Canvas(Modifier.fillMaxSize().padding(14.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f + ((draft.lensVerticalDistanceMm - 35) * -1.4f)
                    val eyeGap = ((draft.lensSpacingMm - 40) / 40f) * 46f + 48f
                    val shiftPx = (draft.eyeShiftPercent / 10f) * 18f
                    val wFrac = (draft.eyeWindowPercent / 100f) * (draft.eyeScalePercent / 100f)
                    val boxW = size.width * 0.34f * wFrac
                    val boxH = size.height * 0.68f * wFrac
                    val kNorm = ((draft.lensK1Milli.coerceAtLeast(0)) / 900f) * 46f + ((draft.lensK2Milli.coerceAtLeast(0)) / 900f) * 20f
                    val radius = if (draft.lensDistortionEnabled) kNorm.coerceIn(10f, 56f) else 8f

                    drawLine(Color(0xFF334155), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2f)

                    val lx = cx - eyeGap + shiftPx
                    val rx = cx + eyeGap - shiftPx

                    if (draft.chromaticAberration != 0) {
                        val caShift = (draft.chromaticAberration / 60f) * 5f
                        drawRoundRect(Color(0x55FF5555), Offset(lx - boxW / 2f - caShift, cy - boxH / 2f), Size(boxW, boxH), CornerRadius(radius, radius), style = Stroke(2f))
                        drawRoundRect(Color(0x5555AAFF), Offset(lx - boxW / 2f + caShift, cy - boxH / 2f), Size(boxW, boxH), CornerRadius(radius, radius), style = Stroke(2f))
                        drawRoundRect(Color(0x55FF5555), Offset(rx - boxW / 2f - caShift, cy - boxH / 2f), Size(boxW, boxH), CornerRadius(radius, radius), style = Stroke(2f))
                        drawRoundRect(Color(0x5555AAFF), Offset(rx - boxW / 2f + caShift, cy - boxH / 2f), Size(boxW, boxH), CornerRadius(radius, radius), style = Stroke(2f))
                    }

                    drawRoundRect(VrzAccent, Offset(lx - boxW / 2f, cy - boxH / 2f), Size(boxW, boxH), CornerRadius(radius, radius), style = Stroke(3f))
                    drawRoundRect(VrzAccent2, Offset(rx - boxW / 2f, cy - boxH / 2f), Size(boxW, boxH), CornerRadius(radius, radius), style = Stroke(3f))
                    drawCircle(VrzAccent, 5f, Offset(lx, cy))
                    drawCircle(VrzAccent2, 5f, Offset(rx, cy))
                }
            }
        }

        // Preset cards
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HeadsetProfile.presets) { preset ->
                    FilterChip(
                        selected = draft.headsetProfileId == preset.id,
                        onClick = { onApplyPreset(preset); savedMsg = "Perfil ${preset.name} aplicado." },
                        label = { Text(preset.name, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = VrzSurface, labelColor = VrzText
                        )
                    )
                }
            }
        }

        // Optical adjustments
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lentes e Geometria Manual", color = VrzText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    OptToggle("Distorção de lente (Barrel)", draft.lensDistortionEnabled) { draft = draft.copy(lensDistortionEnabled = it) }
                    OptToggle("Borda suave (vinheta)", draft.lensSoftEdge) { draft = draft.copy(lensSoftEdge = it) }
                    OptSlider("Aberração cromática", "${draft.chromaticAberration}", draft.chromaticAberration.toFloat(), -60f..60f) { draft = draft.copy(chromaticAberration = it.toInt()) }
                    OptSlider("Espaçamento entre lentes (IPD)", "${draft.lensSpacingMm} mm", draft.lensSpacingMm.toFloat(), 40f..80f) { draft = draft.copy(lensSpacingMm = it.toInt(), headsetProfileId = "custom") }
                    OptSlider("Distância tela → lente", "${draft.lensScreenDistanceMm} mm", draft.lensScreenDistanceMm.toFloat(), 20f..80f) { draft = draft.copy(lensScreenDistanceMm = it.toInt(), headsetProfileId = "custom") }
                    OptSlider("Distância vertical", "${draft.lensVerticalDistanceMm} mm", draft.lensVerticalDistanceMm.toFloat(), 20f..70f) { draft = draft.copy(lensVerticalDistanceMm = it.toInt(), headsetProfileId = "custom") }
                    Text("Alinhamento vertical", color = VrzTextDim, fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LensVerticalAlign.entries) { align ->
                            FilterChip(
                                selected = draft.lensVerticalAlign == align, onClick = { draft = draft.copy(lensVerticalAlign = align) },
                                label = { Text(align.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, containerColor = VrzSurface2, labelColor = VrzText)
                            )
                        }
                    }

                    HorizontalDivider(color = VrzOutline, modifier = Modifier.padding(vertical = 4.dp))
                    OptSlider("Janela por olho", "${draft.eyeWindowPercent}%", draft.eyeWindowPercent.toFloat(), 80f..100f) { draft = draft.copy(eyeWindowPercent = it.toInt()) }
                    OptSlider("Escala por olho", "${draft.eyeScalePercent}%", draft.eyeScalePercent.toFloat(), 70f..100f) { draft = draft.copy(eyeScalePercent = it.toInt()) }
                    OptSlider("Deslocamento do olho", "${draft.eyeShiftPercent}%", draft.eyeShiftPercent.toFloat(), -10f..10f) { draft = draft.copy(eyeShiftPercent = it.toInt()) }

                    HorizontalDivider(color = VrzOutline, modifier = Modifier.padding(vertical = 4.dp))
                    OptToggle("FOV separado por lado", draft.lensFovPerSide) { draft = draft.copy(lensFovPerSide = it) }
                    if (!draft.lensFovPerSide) {
                        OptSlider("Campo de visão (FOV)", "${draft.lensFovDeg}°", draft.lensFovDeg.toFloat(), 30f..110f) { draft = draft.copy(lensFovDeg = it.toInt()) }
                    } else {
                        OptSlider("FOV Externo", "${draft.lensFovOuter}°", draft.lensFovOuter.toFloat(), 30f..110f) { draft = draft.copy(lensFovOuter = it.toInt()) }
                        OptSlider("FOV Interno", "${draft.lensFovInner}°", draft.lensFovInner.toFloat(), 30f..110f) { draft = draft.copy(lensFovInner = it.toInt()) }
                        OptSlider("FOV Topo", "${draft.lensFovTop}°", draft.lensFovTop.toFloat(), 30f..110f) { draft = draft.copy(lensFovTop = it.toInt()) }
                        OptSlider("FOV Base", "${draft.lensFovBottom}°", draft.lensFovBottom.toFloat(), 30f..110f) { draft = draft.copy(lensFovBottom = it.toInt()) }
                    }

                    HorizontalDivider(color = VrzOutline, modifier = Modifier.padding(vertical = 4.dp))
                    OptSlider("Coeficiente K1 (×1000)", "${draft.lensK1Milli}", draft.lensK1Milli.toFloat(), -900f..900f) { draft = draft.copy(lensK1Milli = it.toInt(), headsetProfileId = "custom") }
                    OptSlider("Coeficiente K2 (×1000)", "${draft.lensK2Milli}", draft.lensK2Milli.toFloat(), -900f..900f) { draft = draft.copy(lensK2Milli = it.toInt(), headsetProfileId = "custom") }
                    OptSlider("Coeficiente K3 (×1000)", "${draft.lensK3Milli}", draft.lensK3Milli.toFloat(), -300f..300f) { draft = draft.copy(lensK3Milli = it.toInt(), headsetProfileId = "custom") }
                }
            }
        }

        // Virtual Screen & Environment (prefs_vr_display.xml)
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tela Virtual e Ambiente VR", color = VrzText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    OptSlider("Zoom da tela", "${draft.screenZoomPercent}%", draft.screenZoomPercent.toFloat(), 50f..250f) { draft = draft.copy(screenZoomPercent = it.toInt()) }
                    OptSlider("Distância da tela", "${draft.screenDistanceCm} cm", draft.screenDistanceCm.toFloat(), 250f..800f) { draft = draft.copy(screenDistanceCm = it.toInt()) }
                    OptSlider("Curvatura da tela", "${draft.screenCurvature}", draft.screenCurvature.toFloat(), -120f..120f) { draft = draft.copy(screenCurvature = it.toInt()) }
                    OptSlider("Ângulo Pano Personalizado", "${draft.customPanoDeg}°", draft.customPanoDeg.toFloat(), 60f..360f) { draft = draft.copy(customPanoDeg = it.toInt()) }
                    OptSlider("Brilho do ambiente", "${draft.envBrightness}%", draft.envBrightness.toFloat(), 0f..200f) { draft = draft.copy(envBrightness = it.toInt()) }
                    OptToggle("Escurecer sala ao reproduzir", draft.roomDim) { draft = draft.copy(roomDim = it) }
                    OptToggle("Redução térmica automática", draft.vrThermalStepDown) { draft = draft.copy(vrThermalStepDown = it) }

                    Text("Qualidade de imagem VR", color = VrzTextDim, fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PictureQuality.entries) { q ->
                            FilterChip(
                                selected = draft.pictureQuality == q, onClick = { draft = draft.copy(pictureQuality = q) },
                                label = { Text(q.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, containerColor = VrzSurface2, labelColor = VrzText)
                            )
                        }
                    }

                    Text("Ambiente virtual", color = VrzTextDim, fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VrEnvironment.entries) { env ->
                            FilterChip(
                                selected = draft.environment == env, onClick = { draft = draft.copy(environment = env) },
                                label = { Text(env.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, containerColor = VrzSurface2, labelColor = VrzText)
                            )
                        }
                    }

                    Text("Luz do filme", color = VrzTextDim, fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FilmLight.entries) { fl ->
                            FilterChip(
                                selected = draft.filmLight == fl, onClick = { draft = draft.copy(filmLight = fl) },
                                label = { Text(fl.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, containerColor = VrzSurface2, labelColor = VrzText)
                            )
                        }
                    }

                    Text("Cor de fundo VR", color = VrzTextDim, fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BackgroundPreset.entries) { bg ->
                            FilterChip(
                                selected = draft.backgroundPreset == bg, onClick = { draft = draft.copy(backgroundPreset = bg) },
                                label = { Text(bg.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, containerColor = VrzSurface2, labelColor = VrzText)
                            )
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = { onSaveLens(draft); savedMsg = "Calibração óptica salva no aparelho." },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Salvar calibração VR")
            }
            if (savedMsg.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(savedMsg, color = accent, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun OptSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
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

@Composable
private fun OptToggle(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = VrzText, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = VrzTextDim,
                uncheckedTrackColor = VrzSurface2
            )
        )
    }
}
