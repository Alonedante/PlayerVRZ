package io.playervrz.app.web

import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.playervrz.app.data.BrowserStore
import io.playervrz.app.ui.theme.PlayerVrzTheme
import io.playervrz.app.ui.theme.VrzBg
import io.playervrz.app.ui.theme.VrzDanger
import io.playervrz.app.ui.theme.VrzOutline
import io.playervrz.app.ui.theme.VrzSurface
import io.playervrz.app.ui.theme.VrzText
import io.playervrz.app.ui.theme.VrzTextDim

/**
 * Per-site browser data & AdBlock exception manager (mirrors reference BrowserDataActivity).
 */
class BrowserDataActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = BrowserStore(this)

        setContent {
            val hosts = androidx.compose.runtime.remember {
                mutableStateListOf<String>().apply { addAll(store.getVisitedHosts().sorted()) }
            }
            val paused = androidx.compose.runtime.remember {
                mutableStateListOf<String>().apply { addAll(store.getAdBlockPausedHosts().sorted()) }
            }

            PlayerVrzTheme {
                Column(Modifier.fillMaxSize().background(VrzBg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { finish() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = VrzText)
                        }
                        Text("Dados de Sites e Exceções", color = VrzText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }

                    Text(
                        "Gerencie sites visitados e exceções do bloqueador. Favoritos são mantidos ao limpar cookies e cache.",
                        color = VrzTextDim,
                        fontSize = 12.sp
                    )

                    Button(
                        onClick = {
                            CookieManager.getInstance().removeAllCookies(null)
                            CookieManager.getInstance().flush()
                            WebStorage.getInstance().deleteAllData()
                            store.clearAllSiteRecords()
                            hosts.clear()
                            paused.clear()
                            Toast.makeText(this@BrowserDataActivity, "Todos os dados de sites foram limpos", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VrzDanger),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Limpar todos os dados de sites")
                    }

                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hosts.isEmpty() && paused.isEmpty()) {
                            item {
                                Text("Nenhum site registrado ainda.", color = VrzTextDim, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                            }
                        }
                        items(hosts) { host ->
                            val isPaused = paused.contains(host)
                            Surface(shape = RoundedCornerShape(12.dp), color = VrzSurface, border = BorderStroke(1.dp, VrzOutline), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(host, color = VrzText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text(if (isPaused) "Bloqueio pausado neste site" else "Protegido pelo escudo", color = VrzTextDim, fontSize = 11.sp)
                                    }
                                    Row {
                                        if (isPaused) {
                                            IconButton(onClick = {
                                                store.setHostAdBlockPaused(host, false)
                                                paused.remove(host)
                                            }) {
                                                Icon(Icons.Rounded.Shield, contentDescription = "Reativar escudo", tint = VrzText)
                                            }
                                        }
                                        IconButton(onClick = {
                                            store.removeSiteDataRecord(host)
                                            hosts.remove(host)
                                            paused.remove(host)
                                        }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover", tint = VrzDanger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
