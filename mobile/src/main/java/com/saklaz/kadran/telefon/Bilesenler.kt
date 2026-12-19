package com.saklaz.kadran.telefon

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.saklaz.kadran.core.Align
import com.saklaz.kadran.core.FontCatalog
import com.saklaz.kadran.core.TextStyle
import com.saklaz.kadran.core.Weight
import kotlin.math.roundToInt

val RenkPaleti = listOf(
    0xFFFFFFFF, 0xFFB0B8C4, 0xFF5A6270, 0xFF000000, 0xFF6EA8F5, 0xFF16325C, 0xFF00BCD4, 0xFF3DDC84,
    0xFF8BC34A, 0xFFFFEB3B, 0xFFE8C35A, 0xFFFF8A3D, 0xFFFF5A5F, 0xFFE91E63, 0xFF9C27B0, 0xFF795548,
)

@Composable
fun Baslik(metin: String) {
    Text(metin, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
fun SayiAyar(etiket: String, deger: Int, aralik: IntRange, birim: String = "", onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(etiket, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text("$deger$birim", style = MaterialTheme.typography.bodyMedium)
        }
        Slider(
            value = deger.toFloat().coerceIn(aralik.first.toFloat(), aralik.last.toFloat()),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = aralik.first.toFloat()..aralik.last.toFloat(),
        )
    }
}

@Composable
fun Anahtar(etiket: String, deger: Boolean, aciklama: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!deger) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(etiket, style = MaterialTheme.typography.bodyMedium)
            if (aciklama != null) Text(aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = deger, onCheckedChange = onChange)
    }
}

@Composable
fun <T> Secim(etiket: String?, secenekler: List<T>, deger: T, ad: (T) -> String, onChange: (T) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (etiket != null) Text(etiket, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (s in secenekler) FilterChip(selected = s == deger, onClick = { onChange(s) }, label = { Text(ad(s)) })
        }
    }
}

@Composable
fun MetinAlani(etiket: String, deger: String, onChange: (String) -> Unit) {
    OutlinedTextField(value = deger, onValueChange = onChange, label = { Text(etiket) }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
}

fun Long.composeRenk() = Color(this.toInt())

fun hexYaz(v: Long): String {
    val a = (v ushr 24) and 0xFF
    val rgb = String.format("%06X", v and 0xFFFFFF)
    return if (a == 0xFFL) rgb else String.format("%02X", a) + rgb
}

fun hexOku(s: String): Long? {
    val t = s.trim().removePrefix("#")
    return when (t.length) {
        6 -> t.toLongOrNull(16)?.let { 0xFF000000 or it }
        8 -> t.toLongOrNull(16)
        else -> null
    }
}

/** Renk seçici: hazır renkler, onaltılık kod ve isteğe bağlı saydamlık. */
@Composable
fun RenkSecici(etiket: String, deger: Long, saydamlik: Boolean = false, onChange: (Long) -> Unit) {
    var hex by remember { mutableStateOf(hexYaz(deger)) }
    LaunchedEffect(deger) { if (hexOku(hex) != deger) hex = hexYaz(deger) }
    val alfa = ((deger ushr 24) and 0xFF).toInt()
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).background(deger.composeRenk(), CircleShape).border(1.dp, Color.Gray, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(etiket, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            OutlinedTextField(
                value = hex, singleLine = true, modifier = Modifier.width(130.dp),
                onValueChange = { y -> hex = y.uppercase().take(9); hexOku(hex)?.let(onChange) },
                textStyle = MaterialTheme.typography.bodySmall,
            )
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (r in RenkPaleti) {
                val secili = (r and 0xFFFFFF) == (deger and 0xFFFFFF)
                Box(
                    Modifier.size(30.dp).background(r.composeRenk(), CircleShape)
                        .border(if (secili) 3.dp else 1.dp, if (secili) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                        .clickable { onChange(((alfa.toLong()) shl 24) or (r and 0xFFFFFF)) },
                )
            }
        }
        if (saydamlik) {
            SayiAyar("Görünürlük", alfa * 100 / 255, 0..100, "%") { y ->
                val a = (y * 255 / 100).toLong()
                onChange((a shl 24) or (deger and 0xFFFFFF))
            }
        }
    }
}

@Composable
fun YaziStili(st: TextStyle, onChange: (TextStyle) -> Unit, boyut: IntRange = 10..160) {
    Secim("Yazı tipi", FontCatalog.all.map { it.first }, st.font, { FontCatalog.label(it) }) { onChange(st.copy(font = it)) }
    SayiAyar("Boyut", st.size, boyut) { onChange(st.copy(size = it)) }
    Secim("Kalınlık", Weight.entries.toList(), st.weight, { agirlikAdi(it) }) { onChange(st.copy(weight = it)) }
    Secim("Hizalama", Align.entries.toList(), st.align, { when (it) { Align.START -> "Sola"; Align.CENTER -> "Ortaya"; Align.END -> "Sağa" } }) {
        onChange(st.copy(align = it))
    }
    RenkSecici("Yazı rengi", st.color) { onChange(st.copy(color = it)) }
}

fun agirlikAdi(w: Weight) = when (w) {
    Weight.THIN -> "Çok ince"; Weight.LIGHT -> "İnce"; Weight.NORMAL -> "Normal"; Weight.MEDIUM -> "Orta"
    Weight.SEMI_BOLD -> "Yarı kalın"; Weight.BOLD -> "Kalın"; Weight.BLACK -> "Çok kalın"
}
