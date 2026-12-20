package com.saklaz.kadran.telefon

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saklaz.kadran.core.Background
import com.saklaz.kadran.core.BackgroundType
import com.saklaz.kadran.core.CANVAS
import com.saklaz.kadran.core.Design
import com.saklaz.kadran.core.Element
import com.saklaz.kadran.core.Presets
import com.saklaz.kadran.core.designFromJson
import com.saklaz.kadran.core.WffGenerator
import com.saklaz.kadran.core.withFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class Gonderim {
    data object Yok : Gonderim()
    data class Suruyor(val adim: String) : Gonderim()
    data class Bitti(val basarili: Boolean, val mesaj: String) : Gonderim()
}

data class EkranDurumu(
    val tasarimlar: List<Design> = emptyList(),
    val acik: Design? = null,
    val secili: String? = null,
    val aod: Boolean = false,
    val geriAlinabilir: Boolean = false,
    val gonderim: Gonderim = Gonderim.Yok,
    val saatBilgisi: String? = null,
    val uyari: String? = null,
    /** Başka uygulamadan gelen kadran "saate gönder" isteğiyle geldi; göndermeden önce kullanıcıya sorulur. */
    val disaridanGonderSor: Boolean = false,
)

class KadranViewModel(app: Application) : AndroidViewModel(app) {
    val depo = Depo(app)
    private val uretici = KadranUretici(app, depo)
    private val baglanti = SaatBaglanti(app)

    private val _d = MutableStateFlow(EkranDurumu())
    val durum: StateFlow<EkranDurumu> = _d.asStateFlow()

    private val gecmis = ArrayDeque<Design>()
    private var kayitIsi: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            depo.ilkKurulum()
            val liste = depo.tasarimlar()
            _d.update { it.copy(tasarimlar = liste) }
        }
    }

    private fun listeyiYenile() {
        viewModelScope.launch(Dispatchers.IO) { val l = depo.tasarimlar(); _d.update { it.copy(tasarimlar = l) } }
    }

    // ---------- liste ----------

    fun ac(d: Design) {
        gecmis.clear()
        _d.update { it.copy(acik = d, secili = null, aod = false, geriAlinabilir = false) }
    }

    fun kapat() {
        val d = _d.value.acik
        kayitIsi?.cancel()
        _d.update { it.copy(acik = null, secili = null, disaridanGonderSor = false) }
        if (d != null) viewModelScope.launch(Dispatchers.IO) { depo.kaydet(d); depo.kullanilmayanResimleriSil(); listeyiYenile() }
    }

    fun yeni(sablon: Design) {
        val d = sablon.copy(id = depo.yeniId())
        viewModelScope.launch(Dispatchers.IO) { depo.kaydet(d); listeyiYenile() }
        ac(d)
    }

    /**
     * Başka bir uygulamadan (Saklaz asistanı) gelen tasarım. Telefonda olmayan resimler ve fotoğraf arka planı
     * atılır, yeni kimlikle kaydedilir ve düzenleyicide açılır. gonder=true ise hemen saate gönderilir.
     */
    fun disaridanAl(json: String, gonder: Boolean) = viewModelScope.launch {
        val onceki = _d.value.acik
        val d = withContext(Dispatchers.IO) {
            onceki?.let { depo.kaydet(it) }
            runCatching { designFromJson(json) }.getOrNull()?.let { gelen ->
                val bg = if (gelen.background.type == BackgroundType.PHOTO)
                    gelen.background.copy(type = BackgroundType.SOLID, imageId = null) else gelen.background
                depo.kaydet(gelen.copy(
                    id = depo.yeniId(),
                    name = gelen.name.take(40).ifBlank { "Saklaz kadranı" },
                    background = bg,
                    elements = gelen.elements.filter { e -> e !is Element.Picture || e.imageId in Presets.BUILTIN_IMAGES }.take(40),
                ))
            }
        }
        if (d == null) {
            _d.update { it.copy(uyari = "Saklaz'dan gelen kadran tasarımı okunamadı.") }
            return@launch
        }
        listeyiYenile()
        ac(d)
        // Etkinlik dışa açık: telefondaki herhangi bir uygulama buraya tasarım yollayabilir.
        // Bu yüzden kadran hiçbir zaman kendiliğinden saate gitmez; gönderme isteği varsa önce sorulur.
        _d.update {
            if (gonder) it.copy(disaridanGonderSor = true)
            else it.copy(uyari = "Saklaz'dan gelen kadran açıldı. Beğenirsen Saate gönder'e bas.")
        }
    }

    fun disaridanGonderOnayla() {
        _d.update { it.copy(disaridanGonderSor = false) }
        saateGonder()
    }

    fun disaridanGonderVazgec() = _d.update { it.copy(disaridanGonderSor = false) }

    fun kopyala(d: Design) = viewModelScope.launch(Dispatchers.IO) { depo.kopyala(d); listeyiYenile() }

    fun sil(d: Design) = viewModelScope.launch(Dispatchers.IO) { depo.sil(d); depo.kullanilmayanResimleriSil(); listeyiYenile() }

    fun uyariKapat() = _d.update { it.copy(uyari = null) }

    // ---------- düzenleme ----------

    /** Tasarımı değiştirir. geriAlKaydi=false: sürükleme gibi art arda gelen küçük değişiklikler. */
    fun degistir(geriAlKaydi: Boolean = true, f: (Design) -> Design) {
        val eski = _d.value.acik ?: return
        val yeni = f(eski)
        if (yeni == eski) return
        if (geriAlKaydi) { gecmis.addLast(eski); while (gecmis.size > 60) gecmis.removeFirst() }
        _d.update { it.copy(acik = yeni, geriAlinabilir = gecmis.isNotEmpty()) }
        otomatikKaydet()
    }

    /** Sürükleme başlarken bir kez çağrılır. */
    fun geriAlNoktasi() {
        _d.value.acik?.let { gecmis.addLast(it); while (gecmis.size > 60) gecmis.removeFirst() }
        _d.update { it.copy(geriAlinabilir = true) }
    }

    fun geriAl() {
        val onceki = gecmis.removeLastOrNull() ?: return
        _d.update { s -> s.copy(acik = onceki, geriAlinabilir = gecmis.isNotEmpty(), secili = s.secili?.takeIf { id -> onceki.elements.any { it.id == id } }) }
        otomatikKaydet()
    }

    private fun otomatikKaydet() {
        kayitIsi?.cancel()
        kayitIsi = viewModelScope.launch(Dispatchers.IO) {
            delay(800)
            _d.value.acik?.let { depo.kaydet(it) }
        }
    }

    fun sec(id: String?) = _d.update { it.copy(secili = id) }
    fun aodDegistir() = _d.update { it.copy(aod = !it.aod) }

    fun ogeGuncelle(e: Element, geriAlKaydi: Boolean = true) =
        degistir(geriAlKaydi) { d -> d.copy(elements = d.elements.map { if (it.id == e.id) e else it }) }

    fun ogeEkle(e: Element) {
        val d = _d.value.acik ?: return
        if (e is Element.Complication && d.elements.count { it is Element.Complication } >= WffGenerator.MAX_SLOTS) {
            _d.update { it.copy(uyari = "Bir kadranda en fazla ${WffGenerator.MAX_SLOTS} komplikasyon olabilir (saatin sınırı).") }
            return
        }
        degistir { it.copy(elements = it.elements + e) }
        sec(e.id)
    }

    fun ogeSil(id: String) {
        degistir { d -> d.copy(elements = d.elements.filterNot { it.id == id }) }
        if (_d.value.secili == id) sec(null)
    }

    fun ogeCogalt(id: String) {
        val d = _d.value.acik ?: return
        val e = d.elements.firstOrNull { it.id == id } ?: return
        val k = KopyaYardimci.kopya(e, depo.yeniId())
        ogeEkle(k.withFrame(x = (e.x + 16).coerceAtMost(CANVAS - e.w), y = (e.y + 16).coerceAtMost(CANVAS - e.h)))
    }

    /** yukari=true: öne getir (daha sonra çizilir). */
    fun ogeTasi(id: String, yukari: Boolean) = degistir { d ->
        val l = d.elements.toMutableList()
        val i = l.indexOfFirst { it.id == id }
        val j = if (yukari) i + 1 else i - 1
        if (i < 0 || j !in l.indices) d else { val t = l[i]; l[i] = l[j]; l[j] = t; d.copy(elements = l) }
    }

    fun arkaPlan(b: Background) = degistir { it.copy(background = b) }
    fun adDegistir(ad: String) = degistir { it.copy(name = ad.take(40)) }

    fun arkaPlanFotografi(uri: Uri) = viewModelScope.launch {
        val id = runCatching { withContext(Dispatchers.IO) { depo.arkaPlanFotografi(uri) } }
            .getOrElse { _d.update { s -> s.copy(uyari = "Fotoğraf açılamadı: ${it.message}") }; return@launch }
        degistir { d -> d.copy(background = d.background.copy(type = BackgroundType.PHOTO, imageId = id)) }
    }

    /** Yeni resim öğesi ya da seçili resim öğesinin resmini değiştirme. */
    fun logoSec(uri: Uri, degistirilecek: Element.Picture?) = viewModelScope.launch {
        val (id, w, h) = runCatching { withContext(Dispatchers.IO) { depo.logo(uri) } }
            .getOrElse { _d.update { s -> s.copy(uyari = "Resim açılamadı: ${it.message}") }; return@launch }
        // Kutuyu resmin oranına göre ayarla (en uzun kenar 140)
        val k = 140f / maxOf(w, h)
        val bw = (w * k).toInt().coerceAtLeast(8); val bh = (h * k).toInt().coerceAtLeast(8)
        if (degistirilecek != null) {
            val oran = w.toFloat() / h
            val yw = degistirilecek.w; val yh = (yw / oran).toInt().coerceIn(8, CANVAS)
            ogeGuncelle(degistirilecek.copy(imageId = id, h = yh))
        } else {
            ogeEkle(Element.Picture(depo.yeniId(), (CANVAS - bw) / 2, (CANVAS - bh) / 2, bw, bh, imageId = id))
        }
    }

    // ---------- saat ----------

    fun saatDurumuSor() = viewModelScope.launch {
        _d.update { it.copy(saatBilgisi = "Saat aranıyor…") }
        val metin = runCatching { baglanti.durum() }.fold(
            onSuccess = { s ->
                buildString {
                    append("${s.ad} bağlı. ")
                    append(if (s.kadranKurulu) "Senin kadranın saatte kurulu" else "Saate henüz kadran gönderilmedi")
                    if (s.kadranKurulu) append(if (s.aktif) " ve şu an ekranda." else ", ama şu an başka kadran seçili.")
                    else append('.')
                    if (!s.izinli) append(" Saatteki Saklaz Kadran uygulamasından bir kez \"Ekrana getir\" iznini verirsen gönderdiğin kadran otomatik açılır.")
                }
            },
            onFailure = { it.message ?: "Saate ulaşılamadı." },
        )
        _d.update { it.copy(saatBilgisi = metin) }
    }

    fun saateGonder() {
        val d = _d.value.acik ?: return
        if (_d.value.gonderim is Gonderim.Suruyor) return
        viewModelScope.launch {
            depo.kaydet(d)
            _d.update { it.copy(gonderim = Gonderim.Suruyor("Kadran hazırlanıyor…")) }
            val sonuc = runCatching {
                val uretim = withContext(Dispatchers.Default) { uretici.uret(d) }
                _d.update { it.copy(gonderim = Gonderim.Suruyor("Saate gönderiliyor…")) }
                baglanti.gonder(uretim.apk, uretim.token, d.name)
            }.getOrElse { (false to (it.message ?: it.javaClass.simpleName)) }
            _d.update { it.copy(gonderim = Gonderim.Bitti(sonuc.first, sonuc.second)) }
        }
    }

    fun gonderimKapat() = _d.update { it.copy(gonderim = Gonderim.Yok) }
}

/** Bir öğenin yeni kimlikli kopyası. */
object KopyaYardimci {
    fun kopya(e: Element, id: String): Element = when (e) {
        is Element.DigitalTime -> e.copy(id = id)
        is Element.AnalogHands -> e.copy(id = id)
        is Element.Dial -> e.copy(id = id)
        is Element.DateText -> e.copy(id = id)
        is Element.DataText -> e.copy(id = id)
        is Element.Gauge -> e.copy(id = id)
        is Element.Label -> e.copy(id = id)
        is Element.Picture -> e.copy(id = id)
        is Element.Complication -> e.copy(id = id)
        is Element.Shape -> e.copy(id = id)
    }
}
