package com.saklaz.kadran.telefon

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saklaz.kadran.core.Design
import com.saklaz.kadran.core.Presets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeEkrani(vm: KadranViewModel, durum: EkranDurumu) {
    var yeniDialog by remember { mutableStateOf(false) }
    var silinecek by remember { mutableStateOf<Design?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Saklaz Kadran") }) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { yeniDialog = true }) { Text("+ Yeni kadran") } },
    ) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Saat", style = MaterialTheme.typography.titleMedium)
                        Text(
                            durum.saatBilgisi ?: "Bir kadranı açıp düzenle, sonra \"Saate gönder\"e dokun. Saatin telefona bağlı olması yeterli.",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp),
                        )
                        OutlinedButton(onClick = { vm.saatDurumuSor() }) { Text("Saati kontrol et") }
                    }
                }
            }
            items(durum.tasarimlar, key = { it.id }) { d ->
                TasarimKarti(vm, d, onAc = { vm.ac(d) }, onKopyala = { vm.kopyala(d) }, onSil = { silinecek = d })
            }
        }
    }

    if (yeniDialog) {
        AlertDialog(
            onDismissRequest = { yeniDialog = false },
            title = { Text("Nereden başlayalım?") },
            text = {
                Column {
                    for (p in Presets.all("yeni")) {
                        Text(p.name, style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable { yeniDialog = false; vm.yeni(p) }.padding(vertical = 12.dp))
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { yeniDialog = false }) { Text("Vazgeç") } },
        )
    }

    silinecek?.let { d ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text("\"${d.name}\" silinsin mi?") },
            text = { Text("Bu tasarım telefondan silinir. Saatte kurulu olan kadran yerinde kalır.") },
            confirmButton = { TextButton(onClick = { vm.sil(d); silinecek = null }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun TasarimKarti(vm: KadranViewModel, d: Design, onAc: () -> Unit, onKopyala: () -> Unit, onSil: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable(onClick = onAc)) {
        Column(Modifier.padding(10.dp)) {
            KadranResmi(d, vm.depo, Modifier.fillMaxWidth().aspectRatio(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Box {
                    TextButton(onClick = { menu = true }) { Text("⋮") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Kopyasını oluştur") }, onClick = { menu = false; onKopyala() })
                        DropdownMenuItem(text = { Text("Sil") }, onClick = { menu = false; onSil() })
                    }
                }
            }
        }
    }
}
