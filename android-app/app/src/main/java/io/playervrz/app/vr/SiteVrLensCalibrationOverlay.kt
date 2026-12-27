package io.playervrz.app.vr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.playervrz.app.data.HeadsetProfile
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzSurface2
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim
import kotlin.math.roundToInt

/**
 * Shared live optical calibration panel so any user can adapt the VR lens contour,
 * center nose-bridge divider, IPD spacing, barrel curvature, and soft borders
 * immediately while watching a site-native VR player.
 */
@Composable
fun SiteVrLensCalibrationPanel(
    settings: PlayerVrzSettings,
    bridgePercent: Float,
    sbsMode: Boolean,
    showSbsToggle: Boolean = true,
    onSelectPreset: (HeadsetProfile) -> Unit,
    onUpdateSettings: (PlayerVrzSettings) -> Unit,
    onBridgeChange: (Float) -> Unit,
    onSbsModeChange: (Boolean) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VrzSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, VrzOutline),
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Ajuste das Lentes VR",
                    color = VrzText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onReset) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = VrzTextDim, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Padrão", color = VrzTextDim, fontSize = 12.sp)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = VrzText, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Headset presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HeadsetProfile.presets.forEach { preset ->
                    FilterChip(
                        selected = settings.headsetProfileId == preset.id,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.name, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = VrzSurface2,
                            labelColor = VrzText
                        )
                    )
                }
            }

            CalibrationSlider(
                label = "Divisória central",
                valueText = "${String.format("%.1f", bridgePercent)}%",
                value = bridgePercent,
                range = 0f..12f,
                accent = accent,
                onChange = onBridgeChange
            )

            CalibrationSlider(
                label = "Espaço entre olhos (IPD)",
                valueText = "${settings.lensSpacingMm} mm",
                value = settings.lensSpacingMm.toFloat(),
                range = 50f..74f,
                accent = accent,
                onChange = { onUpdateSettings(settings.copy(lensSpacingMm = it.roundToInt())) }
            )

            CalibrationSlider(
                label = "Tamanho da lente",
                valueText = "${settings.eyeScalePercent}%",
                value = settings.eyeScalePercent.toFloat(),
                range = 75f..100f,
                accent = accent,
                onChange = { onUpdateSettings(settings.copy(eyeScalePercent = it.roundToInt())) }
            )

            CalibrationSlider(
                label = "Abertura / contorno",
                valueText = "${settings.eyeWindowPercent}%",
                value = settings.eyeWindowPercent.toFloat(),
                range = 80f..100f,
                accent = accent,
                onChange = { onUpdateSettings(settings.copy(eyeWindowPercent = it.roundToInt())) }
            )

            CalibrationSlider(
                label = "Curvatura da lente (K1)",
                valueText = "${settings.lensK1Milli}",
                value = settings.lensK1Milli.toFloat(),
                range = 0f..550f,
                accent = accent,
                onChange = { onUpdateSettings(settings.copy(lensK1Milli = it.roundToInt())) }
            )

            CalibrationSlider(
                label = "Ajuste lateral (Shift)",
                valueText = "${settings.eyeShiftPercent}%",
                value = settings.eyeShiftPercent.toFloat(),
                range = -6f..6f,
                accent = accent,
                onChange = { onUpdateSettings(settings.copy(eyeShiftPercent = it.roundToInt())) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Borda suave (degradê)", color = VrzText, fontSize = 12.sp)
                Switch(
                    checked = settings.lensSoftEdge,
                    onCheckedChange = { onUpdateSettings(settings.copy(lensSoftEdge = it)) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Distorção óptica (K1/K2)", color = VrzText, fontSize = 12.sp)
                Switch(
                    checked = settings.lensDistortionEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(lensDistortionEnabled = it)) }
                )
            }

            if (showSbsToggle) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Entrada do site:", color = VrzTextDim, fontSize = 12.sp)
                    FilterChip(
                        selected = sbsMode,
                        onClick = { onSbsModeChange(true) },
                        label = { Text("Lado a lado (SBS)", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = VrzSurface2,
                            labelColor = VrzText
                        )
                    )
                    FilterChip(
                        selected = !sbsMode,
                        onClick = { onSbsModeChange(false) },
                        label = { Text("Tela única", fontSize = 11.sp) },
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
    }
}

@Composable
private fun CalibrationSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = VrzText, fontSize = 12.sp)
            Text(valueText, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.height(28.dp)
        )
    }
}
