package com.saklaz.kadran.telefon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saklaz.kadran.core.Background
import com.saklaz.kadran.core.BackgroundType
import com.saklaz.kadran.core.CANVAS
import com.saklaz.kadran.core.CompShape
import com.saklaz.kadran.core.DataSource
import com.saklaz.kadran.core.DateFormat
import com.saklaz.kadran.core.Element
import com.saklaz.kadran.core.GaugeSource
import com.saklaz.kadran.core.HandStyle
import com.saklaz.kadran.core.Numerals
import com.saklaz.kadran.core.Provider
import com.saklaz.kadran.core.ShapeKind
import com.saklaz.kadran.core.TickStyle
import com.saklaz.kadran.core.TimeFormat
import com.saklaz.kadran.core.kindLabel
import com.saklaz.kadran.core.withAmbient
import com.saklaz.kadran.core.withFrame

fun saatBicimAdi(f: TimeFormat) = when (f) {
    TimeFormat.HH_MM -> "10:08"; TimeFormat.HH_MM_SS -> "10:08:32"; TimeFormat.H12_MM -> "10:08 (12 sa)"
    TimeFormat.H12_MM_AMPM -> "10:08 ÖÖ"; TimeFormat.HH -> "Sadece saat"; TimeFormat.MM -> "Sadece dakika"
}

fun tarihBicimAdi(f: DateFormat) = when (f) {
    DateFormat.DOW_DAY_MON -> "Cmt 19 Ara"; DateFormat.DOW_FULL -> "Cumartesi"; DateFormat.DAY_MONTH_FULL -> "19 Aralık"
    DateFormat.NUMERIC -> "19.12.2026"; DateFormat.DAY_ONLY -> "19"; DateFormat.FULL -> "Cumartesi, 19 Aralık"
}

/** Seçili öğenin ayarları. */
@Composable
fun OgeAyarlari(
    e: Element,
    onChange: (Element) -> Unit,
    onSil: () -> Unit,
    onCogalt: () -> Unit,
    onResimDegistir: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(e.kindLabel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(top = 8.dp))
            TextButton(onClick = onCogalt) { Text("Çoğalt") }
            TextButton(onClick = onSil) { Text("Sil") }
        }
        when (e) {
            is Element.DigitalTime -> {
                Secim("Biçim", TimeFormat.entries.toList(), e.format, ::saatBicimAdi) { onChange(e.copy(format = it)) }
                Anahtar("Saat üstte, dakika altta", e.stacked) { onChange(e.copy(stacked = it)) }
                YaziStili(e.style, { onChange(e.copy(style = it)) })
                Anahtar("Dakika ayrı renkte", e.minuteColor != null) { onChange(e.copy(minuteColor = if (it) 0xFF6EA8F5 else null)) }
                e.minuteColor?.let { mc -> RenkSecici("Dakika rengi", mc) { onChange(e.copy(minuteColor = it)) } }
            }
            is Element.AnalogHands -> {
                Secim("Akrep-yelkovan biçimi", HandStyle.entries.toList(), e.style, { it.label }) { onChange(e.copy(style = it)) }
                RenkSecici("Akrep (saat)", e.hourColor) { onChange(e.copy(hourColor = it)) }
                RenkSecici("Yelkovan (dakika)", e.minuteColor) { onChange(e.copy(minuteColor = it)) }
                Anahtar("Saniye ibresi", e.showSeconds) { onChange(e.copy(showSeconds = it)) }
                if (e.showSeconds) RenkSecici("Saniye ibresi", e.secondColor) { onChange(e.copy(secondColor = it)) }
                RenkSecici("Orta nokta", e.centerColor) { onChange(e.copy(centerColor = it)) }
            }
            is Element.Dial -> {
                Secim("Çizgiler", TickStyle.entries.toList(), e.ticks, { it.label }) { onChange(e.copy(ticks = it)) }
                Secim("Rakamlar", Numerals.entries.toList(), e.numerals, { it.label }) { onChange(e.copy(numerals = it)) }
                RenkSecici("Çizgi rengi", e.color) { onChange(e.copy(color = it)) }
                RenkSecici("Vurgu rengi (12-3-6-9)", e.accentColor) { onChange(e.copy(accentColor = it)) }
                if (e.numerals != Numerals.NONE) {
                    Baslik("Rakamların yazısı")
                    YaziStili(e.numeralStyle, { onChange(e.copy(numeralStyle = it)) }, 10..70)
                }
            }
            is Element.DateText -> {
                Secim("Biçim", DateFormat.entries.toList(), e.format, ::tarihBicimAdi) { onChange(e.copy(format = it)) }
                Anahtar("BÜYÜK HARF", e.uppercase) { onChange(e.copy(uppercase = it)) }
                YaziStili(e.style, { onChange(e.copy(style = it)) }, 10..90)
            }
            is Element.DataText -> {
                Secim("Gösterilen bilgi", DataSource.entries.toList(), e.source, { it.label }) { onChange(e.copy(source = it)) }
                MetinAlani("Önüne yazı (ör. ♥ )", e.prefix) { onChange(e.copy(prefix = it.take(12))) }
                MetinAlani("Arkasına yazı (ör.  adım)", e.suffix) { onChange(e.copy(suffix = it.take(12))) }
                YaziStili(e.style, { onChange(e.copy(style = it)) }, 10..90)
            }
            is Element.Gauge -> {
                Secim("Gösterilen bilgi", GaugeSource.entries.toList(), e.source, { it.label }) { onChange(e.copy(source = it)) }
                SayiAyar("Başlangıç açısı (0 = tepe)", e.startAngle, -180..360, "°") { onChange(e.copy(startAngle = it)) }
                SayiAyar("Yay uzunluğu", e.sweep, 10..360, "°") { onChange(e.copy(sweep = it)) }
                SayiAyar("Kalınlık", e.thickness, 1..40) { onChange(e.copy(thickness = it)) }
                RenkSecici("Dolu kısım", e.color) { onChange(e.copy(color = it)) }
                RenkSecici("Boş kısım", e.trackColor, saydamlik = true) { onChange(e.copy(trackColor = it)) }
                Anahtar("Yuvarlak uçlar", e.rounded) { onChange(e.copy(rounded = it)) }
            }
            is Element.Label -> {
                MetinAlani("Yazı", e.text) { onChange(e.copy(text = it.take(40))) }
                YaziStili(e.style, { onChange(e.copy(style = it)) })
            }
            is Element.Picture -> {
                OutlinedButton(onClick = onResimDegistir, modifier = Modifier.padding(vertical = 4.dp)) { Text("Resmi değiştir") }
                SayiAyar("Görünürlük", e.alpha * 100 / 255, 5..100, "%") { onChange(e.copy(alpha = it * 255 / 100)) }
                if (e.ambient) SayiAyar("Her zaman açık ekranda görünürlük", e.ambientAlpha * 100 / 255, 5..100, "%") {
                    onChange(e.copy(ambientAlpha = it * 255 / 100))
                }
            }
            is Element.Complication -> {
                Text("Saatte kadrana uzun basıp bu yuvanın bilgisini istediğin zaman değiştirebilirsin. Buradaki ilk açılıştaki seçimdir.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Secim("Başlangıç bilgisi", Provider.entries.toList(), e.provider, { it.label }) { onChange(e.copy(provider = it)) }
                Secim("Biçim", CompShape.entries.toList(), e.shape, { it.label }) { onChange(e.copy(shape = it)) }
                MetinAlani("Yuva adı (saatte düzenlerken görünür)", e.title) { onChange(e.copy(title = it.take(20))) }
                RenkSecici("Zemin", e.bgColor, saydamlik = true) { onChange(e.copy(bgColor = it)) }
                RenkSecici("Halka ve simge", e.ringColor) { onChange(e.copy(ringColor = it)) }
                RenkSecici("Yazı", e.textColor) { onChange(e.copy(textColor = it)) }
            }
            is Element.Shape -> {
                Secim("Şekil", ShapeKind.entries.toList(), e.kind, { it.label }) { onChange(e.copy(kind = it)) }
                RenkSecici("Renk", e.color, saydamlik = true) { onChange(e.copy(color = it)) }
                if (e.kind == ShapeKind.RING || e.kind == ShapeKind.LINE) SayiAyar("Kalınlık", e.thickness, 1..40) { onChange(e.copy(thickness = it)) }
            }
        }
        Baslik("Ekran her zaman açık")
        Anahtar("Her zaman açık ekranda göster", e.ambient,
            "Saat bileğin inikken ekran sönük modda kalır. Az öğe göstermek pili korur.") { onChange(e.withAmbient(it)) }

        Baslik("Konum ve boyut")
        Text("Önizlemede parmakla sürükleyerek taşıyabilir, sağ alt köşedeki sarı kareden çekerek boyutlandırabilirsin.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SayiAyar("Soldan", e.x, -100..CANVAS) { onChange(e.withFrame(x = it)) }
        SayiAyar("Üstten", e.y, -100..CANVAS) { onChange(e.withFrame(y = it)) }
        SayiAyar("Genişlik", e.w, 8..CANVAS) { onChange(e.withFrame(w = it)) }
        SayiAyar("Yükseklik", e.h, 8..CANVAS) { onChange(e.withFrame(h = it)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onChange(e.withFrame(x = (CANVAS - e.w) / 2)) }) { Text("Yatayda ortala") }
            OutlinedButton(onClick = { onChange(e.withFrame(y = (CANVAS - e.h) / 2)) }) { Text("Dikeyde ortala") }
        }
    }
}

@Composable
fun ArkaPlanAyarlari(b: Background, onChange: (Background) -> Unit, onFotografSec: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Secim("Arka plan türü", BackgroundType.entries.toList(), b.type, {
            when (it) { BackgroundType.SOLID -> "Düz renk"; BackgroundType.LINEAR -> "Geçişli"; BackgroundType.RADIAL -> "Ortadan geçiş"; BackgroundType.PHOTO -> "Fotoğraf" }
        }) { t ->
            if (t == BackgroundType.PHOTO && b.imageId == null) onFotografSec() else onChange(b.copy(type = t))
        }
        when (b.type) {
            BackgroundType.SOLID -> RenkSecici("Renk", b.color) { onChange(b.copy(color = it)) }
            BackgroundType.LINEAR -> {
                RenkSecici("Başlangıç rengi", b.color) { onChange(b.copy(color = it)) }
                RenkSecici("Bitiş rengi", b.color2) { onChange(b.copy(color2 = it)) }
                SayiAyar("Yön", b.angle, 0..359, "°") { onChange(b.copy(angle = it)) }
            }
            BackgroundType.RADIAL -> {
                RenkSecici("Orta renk", b.color) { onChange(b.copy(color = it)) }
                RenkSecici("Kenar rengi", b.color2) { onChange(b.copy(color2 = it)) }
            }
            BackgroundType.PHOTO -> {
                Button(onClick = onFotografSec, modifier = Modifier.padding(vertical = 6.dp)) {
                    Text(if (b.imageId == null) "Fotoğraf seç" else "Başka fotoğraf seç")
                }
                SayiAyar("Karartma (yazılar okunsun diye)", b.dim, 0..90, "%") { onChange(b.copy(dim = it)) }
                Anahtar("Her zaman açık ekranda fotoğrafı soluk göster", b.photoInAmbient,
                    "Kapalıyken sönük ekran siyah olur, pil daha az harcanır.") { onChange(b.copy(photoInAmbient = it)) }
            }
        }
    }
}
