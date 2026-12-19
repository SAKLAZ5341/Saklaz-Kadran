package com.saklaz.kadran.saat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AppScaffold { SaatEkrani() } } }
    }
}

@Composable
private fun SaatEkrani() {
    val ctx = LocalContext.current
    val kurucu = remember { Kurucu(ctx) }
    val scope = rememberCoroutineScope()
    var durum by remember { mutableStateOf<Kurucu.Durum?>(null) }
    var mesaj by remember { mutableStateOf<String?>(null) }
    var yenile by remember { mutableStateOf(0) }

    LaunchedEffect(yenile) { durum = kurucu.durum() }

    val izinIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        scope.launch {
            mesaj = if (verildi) kurucu.aktifYap().mesaj else "İzin verilmedi. Kadrana uzun basıp Saklaz Kadran'ı seçebilirsin."
            yenile++
        }
    }

    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(scrollState = listState) { padding ->
        TransformingLazyColumn(state = listState, contentPadding = padding) {
            item { ListHeader { Text("Saklaz Kadran") } }
            item {
                val d = durum
                val metin = when {
                    d == null -> "Saat okunuyor…"
                    d.kurulu == null -> "Henüz kadran yok. Telefonda tasarlayıp Saate gönder'e bas."
                    d.aktif -> "Kadranın saatte ve şu an ekranda."
                    else -> "Kadranın saatte ama ekranda değil."
                }
                Text(metin, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            }
            val son = Gecmis.oku(ctx)
            if (son != null) {
                item {
                    Text("Son gelen: ${son.first}\n${son.second}", style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))
                }
            }
            if (durum?.kurulu != null && durum?.aktif == false) {
                item {
                    FilledTonalButton(modifier = Modifier.fillMaxWidth(), onClick = {
                        if (kurucu.izinVar()) scope.launch { mesaj = kurucu.aktifYap().mesaj; yenile++ }
                        else izinIste.launch(Kurucu.IZIN_AKTIF)
                    }) { Text("Ekrana getir") }
                }
            }
            item {
                FilledTonalButton(modifier = Modifier.fillMaxWidth(), onClick = { yenile++ }) { Text("Yenile") }
            }
            mesaj?.let { m ->
                item { Text(m, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(8.dp)) }
            }
        }
    }
}
