package com.saklaz.kadran.telefon

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saklaz.kadran.core.Design
import com.saklaz.kadran.core.Element
import com.saklaz.kadran.core.SampleData
import com.saklaz.kadran.core.kindLabel
import kotlinx.coroutines.delay
import java.time.LocalDateTime

private enum class Sekme(val ad: String) { OGELER("Öğeler"), AYAR("Seçili öğe"), ARKA("Arka plan") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuzenleyiciEkrani(vm: KadranViewModel, durum: EkranDurumu, d: Design) {
    BackHandler { vm.kapat() }
    var sekme by remember { mutableStateOf(Sekme.OGELER) }
    var adDialog by remember { mutableStateOf(false) }
    var resimHedefi by remember { mutableStateOf<Element.Picture?>(null) }

    var simdi by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); simdi = LocalDateTime.now() } }

    val fotoSecici = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.arkaPlanFotografi(uri)
    }
    val logoSecici = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.logoSec(uri, resimHedefi)
        resimHedefi = null
    }
    val sadeceResim = PickVisualMediaRequest.Builder().setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly).build()

    val secili = d.elements.firstOrNull { it.id == durum.secili }
    LaunchedEffect(durum.secili) { if (durum.secili != null) sekme = Sekme.AYAR }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { adDialog = true }) },
                navigationIcon = { TextButton(onClick = { vm.kapat() }) { Text("‹ Geri") } },
                actions = {
                    TextButton(onClick = { vm.geriAl() }, enabled = durum.geriAlinabilir) { Text("Geri al") }
                    Button(onClick = { vm.saateGonder() }, modifier = Modifier.padding(end = 8.dp)) { Text("Saate gönder") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                DuzenlenebilirKadran(
                    d = d, depo = vm.depo, secili = durum.secili, aod = durum.aod,
                    ornek = SampleData(now = simdi),
                    modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(0.82f).aspectRatio(1f),
                    onSec = { vm.sec(it) },
                    onSurukleBasla = { vm.geriAlNoktasi() },
                    onOgeDegisti = { vm.ogeGuncelle(it, geriAlKaydi = false) },
                )
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = durum.aod, onClick = { vm.aodDegistir() },
                    label = { Text(if (durum.aod) "Sönük ekran görünümü" else "Normal görünüm") })
                Spacer(Modifier.weight(1f))
                Text("Örnek veriler", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (s in Sekme.entries) FilterChip(selected = sekme == s, onClick = { sekme = s }, label = { Text(s.ad) })
            }
            HorizontalDivider()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                when (sekme) {
                    Sekme.OGELER -> OgeListesi(vm, d, durum.secili, onLogoEkle = { resimHedefi = null; logoSecici.launch(sadeceResim) })
                    Sekme.AYAR -> if (secili == null) {
                        Text("Önizlemede bir öğeye dokun ya da Öğeler listesinden birini seç.", modifier = Modifier.padding(vertical = 16.dp))
                    } else {
                        OgeAyarlari(
                            e = secili,
                            onChange = { vm.ogeGuncelle(it) },
                            onSil = { vm.ogeSil(secili.id) },
                            onCogalt = { vm.ogeCogalt(secili.id) },
                            onResimDegistir = { resimHedefi = secili as? Element.Picture; logoSecici.launch(sadeceResim) },
                        )
                    }
                    Sekme.ARKA -> ArkaPlanAyarlari(d.background, { vm.arkaPlan(it) }, { fotoSecici.launch(sadeceResim) })
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    if (adDialog) {
        var ad by remember { mutableStateOf(d.name) }
        AlertDialog(
            onDismissRequest = { adDialog = false },
            title = { Text("Kadranın adı") },
            text = { OutlinedTextField(value = ad, onValueChange = { ad = it.take(40) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.adDegistir(ad.ifBlank { d.name }); adDialog = false }) { Text("Kaydet") } },
            dismissButton = { TextButton(onClick = { adDialog = false }) { Text("Vazgeç") } },
        )
    }

    if (durum.disaridanGonderSor) {
        AlertDialog(
            onDismissRequest = { vm.disaridanGonderVazgec() },
            title = { Text("Saklaz'dan gelen kadran") },
            text = { Text("Saklaz asistanı \"${d.name}\" kadranını saate göndermek istiyor. Önizlemeye bak, beğenirsen gönder.") },
            confirmButton = { TextButton(onClick = { vm.disaridanGonderOnayla() }) { Text("Saate gönder") } },
            dismissButton = { TextButton(onClick = { vm.disaridanGonderVazgec() }) { Text("Şimdi değil") } },
        )
    }

    GonderimPenceresi(durum.gonderim, onKapat = { vm.gonderimKapat() })
}

@Composable
private fun OgeListesi(vm: KadranViewModel, d: Design, secili: String?, onLogoEkle: () -> Unit) {
    val id = { vm.depo.yeniId() }
    Text("Ekle", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    val ekle: List<Pair<String, () -> Unit>> = listOf(
        "Dijital saat" to { vm.ogeEkle(Element.DigitalTime(id(), 75, 165, 300, 110)) },
        "Akrep-yelkovan" to { vm.ogeEkle(Element.AnalogHands(id(), 0, 0, 450, 450)) },
        "Kadran çizgileri" to { vm.ogeEkle(Element.Dial(id(), 0, 0, 450, 450)) },
        "Tarih" to { vm.ogeEkle(Element.DateText(id(), 100, 280, 250, 40)) },
        "Veri (pil, adım…)" to { vm.ogeEkle(Element.DataText(id(), 125, 320, 200, 36)) },
        "Gösterge halkası" to { vm.ogeEkle(Element.Gauge(id(), 20, 20, 410, 410)) },
        "Komplikasyon" to { vm.ogeEkle(Element.Complication(id(), 190, 300, 70, 70)) },
        "Yazı" to { vm.ogeEkle(Element.Label(id(), 125, 80, 200, 40)) },
        "Resim / logo" to onLogoEkle,
        "Şekil" to { vm.ogeEkle(Element.Shape(id(), 125, 125, 200, 200)) },
    )
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((ad, f) in ekle) AssistChip(onClick = f, label = { Text("+ $ad") })
    }
    Text("Katmanlar (üstteki önde görünür)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
    if (d.elements.isEmpty()) Text("Henüz öğe yok. Yukarıdan ekleyebilirsin.")
    for (e in d.elements.reversed()) {
        val sec = e.id == secili
        Row(
            Modifier.fillMaxWidth().padding(vertical = 2.dp)
                .background(if (sec) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, RoundedCornerShape(10.dp))
                .clickable { vm.sec(e.id) }.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(e.kindLabel, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (e.ambient) Text("Sönük ekranda da görünür", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { vm.ogeTasi(e.id, yukari = true) }, modifier = Modifier.size(44.dp)) { Text("▲") }
            TextButton(onClick = { vm.ogeTasi(e.id, yukari = false) }, modifier = Modifier.size(44.dp)) { Text("▼") }
            TextButton(onClick = { vm.ogeSil(e.id) }, modifier = Modifier.size(44.dp)) { Text("✕") }
        }
    }
}

@Composable
fun GonderimPenceresi(g: Gonderim, onKapat: () -> Unit) {
    when (g) {
        Gonderim.Yok -> Unit
        is Gonderim.Suruyor -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Saate gönderiliyor") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                    Spacer(Modifier.size(16.dp))
                    Text(g.adim)
                }
            },
            confirmButton = {},
        )
        is Gonderim.Bitti -> AlertDialog(
            onDismissRequest = onKapat,
            title = { Text(if (g.basarili) "Kadran saatte" else "Gönderilemedi") },
            text = { Text(g.mesaj) },
            confirmButton = { TextButton(onClick = onKapat) { Text("Tamam") } },
        )
    }
}
