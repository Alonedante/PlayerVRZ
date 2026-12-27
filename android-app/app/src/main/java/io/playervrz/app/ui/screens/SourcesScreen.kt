package io.playervrz.app.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.playervrz.app.data.NetworkServerType
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.data.SavedSource
import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.StereoType
import io.playervrz.app.ui.theme.VrzDanger
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzPlaylistTint
import io.playervrz.app.ui.theme.VrzServerTint
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzSurface2
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim
import java.util.UUID

@Composable
fun SourcesScreen(
    settings: PlayerVrzSettings,
    onPlayVr: (String, String, ScreenType, StereoType) -> Unit,
    onPlay2d: (String, String) -> Unit,
    onOpenWeb: (String?) -> Unit,
    onSaveSources: (List<SavedSource>) -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary

    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var selectedScreen by remember { mutableStateOf(settings.defaultScreenType) }
    var selectedStereo by remember { mutableStateOf(settings.defaultStereoType) }
    var serverType by remember { mutableStateOf(NetworkServerType.SMB) }
    var statusMsg by remember { mutableStateOf("") }
    var partyCode by remember { mutableStateOf("VRZ-${(1000..9999).random()}") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Fontes e Rede", color = VrzText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("SMB2/3 · SFTP · WebDAV · Jellyfin · Plex · DLNA · HLS · RTSP", color = VrzTextDim, fontSize = 12.sp)
            }
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Abrir stream ou servidor", color = VrzText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = title, onValueChange = { title = it }, label = { Text("Nome") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = VrzOutline, focusedTextColor = VrzText, unfocusedTextColor = VrzText)
                    )
                    OutlinedTextField(
                        value = url, onValueChange = { url = it; statusMsg = "" }, label = { Text("URL (https://, .m3u8, rtsp://, smb://...)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = VrzOutline, focusedTextColor = VrzText, unfocusedTextColor = VrzText)
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ScreenType.entries) { mode ->
                            FilterChip(
                                selected = selectedScreen == mode, onClick = { selectedScreen = mode },
                                label = { Text(mode.shortLabel, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = VrzSurface2, labelColor = VrzText
                                )
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StereoType.entries) { st ->
                            FilterChip(
                                selected = selectedStereo == st, onClick = { selectedStereo = st },
                                label = { Text(st.shortLabel, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary, selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                                    containerColor = VrzSurface2, labelColor = VrzText
                                )
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            enabled = url.isNotBlank(),
                            onClick = { onPlayVr(url.trim(), title.ifBlank { "Stream" }, selectedScreen, selectedStereo) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Abrir VR")
                        }
                        OutlinedButton(
                            enabled = url.startsWith("http://") || url.startsWith("https://"),
                            onClick = {
                                statusMsg = enqueueOfflineDownload(context, url.trim(), title.ifBlank { "video_playervrz.mp4" })
                            },
                            border = BorderStroke(1.dp, VrzOutline)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Baixar", tint = accent, modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            enabled = url.isNotBlank(),
                            onClick = {
                                val next = listOf(SavedSource(UUID.randomUUID().toString(), title.ifBlank { "Stream" }, url.trim(), "Stream", selectedScreen, selectedStereo)) + settings.sources
                                onSaveSources(next)
                                title = ""; url = ""; statusMsg = "Salvo na biblioteca de rede."
                            },
                            border = BorderStroke(1.dp, VrzOutline)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Salvar", tint = VrzText, modifier = Modifier.size(18.dp))
                        }
                    }

                    if (statusMsg.isNotBlank()) {
                        Text(statusMsg, color = accent, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(16.dp), color = VrzServerTint, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Adicionar servidor (NAS / Mídia)", color = VrzText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(NetworkServerType.entries) { type ->
                            FilterChip(
                                selected = serverType == type, onClick = { serverType = type },
                                label = { Text(type.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = VrzSurface, labelColor = VrzText
                                )
                            )
                        }
                    }
                    OutlinedButton(
                        enabled = url.isNotBlank(),
                        onClick = {
                            val next = listOf(
                                SavedSource(UUID.randomUUID().toString(), title.ifBlank { serverType.label }, url.trim(), serverType.label, selectedScreen, selectedStereo, isServer = true)
                            ) + settings.sources
                            onSaveSources(next)
                            title = ""; url = ""; statusMsg = "Servidor ${serverType.label} salvo."
                        },
                        border = BorderStroke(1.dp, VrzOutline)
                    ) { Text("Salvar servidor ${serverType.label}", color = VrzText) }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(shape = RoundedCornerShape(16.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Navegador Web + VR", color = VrzText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Com escudo anti-popup e vídeo em VR", color = VrzTextDim, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { onOpenWeb(null) }, border = BorderStroke(1.dp, VrzOutline)) {
                                Text("2D", color = VrzText, fontSize = 12.sp)
                            }
                            Button(
                                onClick = { context.startActivity(io.playervrz.app.web.VrBrowserActivity.createIntent(context, null)) },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary)
                            ) { Text("VR", fontSize = 12.sp) }
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(16.dp), color = VrzPlaylistTint, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.QueuePlayNext, contentDescription = null, tint = VrzText, modifier = Modifier.size(16.dp))
                            Text("Assistir junto", color = VrzText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text("Sala: $partyCode", color = VrzTextDim, fontSize = 12.sp)
                        OutlinedButton(onClick = { partyCode = "VRZ-${(1000..9999).random()}" }, border = BorderStroke(1.dp, VrzOutline)) {
                            Text("Nova sala", color = VrzText, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            Text("Salvos e servidores (${settings.sources.size})", color = VrzText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }

        items(settings.sources, key = { it.id }) { src ->
            Surface(shape = RoundedCornerShape(14.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(src.title, color = VrzText, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${src.typeLabel} · ${src.screenType.shortLabel}/${src.stereoType.shortLabel} · ${src.url}", color = VrzTextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row {
                        IconButton(onClick = { onPlay2d(src.url, src.title) }) { Icon(Icons.Rounded.PlayArrow, contentDescription = "2D", tint = VrzTextDim) }
                        IconButton(onClick = { onPlayVr(src.url, src.title, src.screenType, src.stereoType) }) { Icon(Icons.Rounded.ViewInAr, contentDescription = "VR", tint = accent) }
                        IconButton(onClick = { onSaveSources(settings.sources.filterNot { it.id == src.id }) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Excluir", tint = VrzDanger) }
                    }
                }
            }
        }
    }
}

private fun enqueueOfflineDownload(context: Context, url: String, fileName: String): String {
    return runCatching {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle(safeName)
            .setDescription("PlayerVRZ · Download offline")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "PlayerVRZ/$safeName")
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(req)
        "Download offline iniciado (sem limite premium)."
    }.getOrElse { "Não foi possível iniciar o download: ${it.message}" }
}
