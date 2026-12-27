package io.playervrz.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.playervrz.app.data.LocalVideoItem
import io.playervrz.app.data.OpenVideosIn
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.StereoType
import io.playervrz.app.data.formatBytes
import io.playervrz.app.data.formatDurationMs
import io.playervrz.app.ui.theme.VrzFolderTint
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzServerTint
import io.playervrz.app.ui.theme.VrzStorageTint
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim

@Composable
fun LibraryScreen(
    settings: PlayerVrzSettings,
    videos: List<LocalVideoItem>,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPickFile: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenBrowser: () -> Unit,
    onPlayVr: (String, String, Long, ScreenType?, StereoType?, Boolean) -> Unit,
    onPlay2d: (String, String, Long) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var query by remember { mutableStateOf("") }
    var askItem by remember { mutableStateOf<LocalVideoItem?>(null) }

    val filtered = remember(videos, query) {
        if (query.isBlank()) videos else videos.filter {
            it.title.contains(query, ignoreCase = true) || it.folderName.contains(query, ignoreCase = true)
        }
    }

    val openVideo = { item: LocalVideoItem ->
        when (settings.openVideosIn) {
            OpenVideosIn.ASK -> askItem = item
            OpenVideosIn.FLAT -> onPlay2d(item.uri, item.title, 0L)
            OpenVideosIn.GLASSES -> onPlayVr(item.uri, item.title, 0L, null, null, true)
            OpenVideosIn.VR -> onPlayVr(item.uri, item.title, 0L, null, null, false)
        }
    }

    askItem?.let { item ->
        AlertDialog(
            onDismissRequest = { askItem = null },
            containerColor = VrzSurface,
            title = { Text("Como abrir este vídeo?", color = VrzText) },
            text = { Text(item.title, color = VrzTextDim, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                Button(
                    onClick = { askItem = null; onPlayVr(item.uri, item.title, 0L, null, null, true) },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary)
                ) { Text("Óculos VR") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { askItem = null; onPlayVr(item.uri, item.title, 0L, null, null, false) }) {
                        Text("360° Tela cheia", color = accent)
                    }
                    TextButton(onClick = { askItem = null; onPlay2d(item.uri, item.title, 0L) }) {
                        Text("2D", color = VrzText)
                    }
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("PlayerVRZ", color = VrzText, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (settings.privateSession) "Sessão privada ativa · histórico pausado"
                    else "Sem anúncios · sem travas · ${settings.defaultScreenType.shortLabel} / ${settings.defaultStereoType.shortLabel}",
                    color = if (settings.privateSession) accent else VrzTextDim,
                    fontSize = 13.sp
                )
            }
        }

        settings.lastPlayed?.let { last ->
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = VrzSurface,
                    border = BorderStroke(1.dp, VrzOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Continuar assistindo", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text(last.title, color = VrzText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${last.screenType.shortLabel} · ${last.stereoType.shortLabel} · ${formatDurationMs(last.positionMs)}", color = VrzTextDim, fontSize = 12.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onPlayVr(last.uri, last.title, last.positionMs, last.screenType, last.stereoType, true) },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retomar VR")
                            }
                            OutlinedButton(
                                onClick = { onPlay2d(last.uri, last.title, last.positionMs) },
                                border = BorderStroke(1.dp, VrzOutline)
                            ) { Text("2D", color = VrzText) }
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SourceShortcutCard("Arquivo", Icons.Rounded.FolderOpen, VrzFolderTint, Modifier.weight(1f), onPickFile)
                SourceShortcutCard("Rede", Icons.Rounded.Link, VrzServerTint, Modifier.weight(1f), onOpenSources)
                SourceShortcutCard("Web / VR", Icons.Rounded.Language, VrzStorageTint, Modifier.weight(1f), onOpenBrowser)
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Buscar vídeos e pastas...", color = VrzTextDim) },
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
            Text("Biblioteca local (${filtered.size})", color = VrzText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }

        if (!hasPermission) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = accent)
                        Spacer(Modifier.height(8.dp))
                        Text("Permitir leitura de vídeos", color = VrzText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Conceda acesso de mídia para listar seus arquivos automaticamente ou use 'Arquivo'.", color = VrzTextDim, fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onRequestPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary)
                        ) { Text("Conceder acesso") }
                    }
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                Text("Nenhum vídeo listado. Use o atalho 'Arquivo' para abrir qualquer vídeo do aparelho.", color = VrzTextDim, fontSize = 13.sp)
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VrzSurface,
                    border = BorderStroke(1.dp, VrzOutline),
                    modifier = Modifier.fillMaxWidth().clickable { openVideo(item) }
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, color = VrzText, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            Text("${item.folderName} · ${formatDurationMs(item.durationMs)} · ${formatBytes(item.sizeBytes)}", color = VrzTextDim, fontSize = 12.sp)
                        }
                        Row {
                            IconButton(onClick = { onPlay2d(item.uri, item.title, 0L) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Abrir 2D", tint = VrzTextDim)
                            }
                            IconButton(onClick = { onPlayVr(item.uri, item.title, 0L, null, null, true) }) {
                                Icon(Icons.Rounded.ViewInAr, contentDescription = "Abrir VR", tint = accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceShortcutCard(label: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(14.dp), color = tint, border = BorderStroke(1.dp, VrzOutline), modifier = modifier) {
        Column(Modifier.padding(vertical = 14.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = VrzText, modifier = Modifier.size(22.dp))
            Text(label, color = VrzText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}
