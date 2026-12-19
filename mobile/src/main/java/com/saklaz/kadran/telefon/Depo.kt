package com.saklaz.kadran.telefon

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.net.Uri
import com.saklaz.kadran.core.Design
import com.saklaz.kadran.core.FontCatalog
import com.saklaz.kadran.core.Presets
import com.saklaz.kadran.core.designFromJson
import com.saklaz.kadran.core.toJson
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Tasarımlar, resimler ve fontlar: hepsi telefonun içinde, uygulamaya özel klasörde. */
class Depo(private val ctx: Context) {
    private val tasarimDir = File(ctx.filesDir, "tasarimlar").apply { mkdirs() }
    private val resimDir = File(ctx.filesDir, "resimler").apply { mkdirs() }
    private val bitmapCache = HashMap<String, Bitmap?>()
    private val fontCache = HashMap<String, Typeface?>()

    fun yeniId(): String = UUID.randomUUID().toString().take(8)

    // ---------- tasarımlar ----------

    fun tasarimlar(): List<Design> =
        tasarimDir.listFiles { f -> f.extension == "json" }.orEmpty()
            .mapNotNull { f -> runCatching { designFromJson(f.readText()) }.getOrNull() }
            .sortedByDescending { it.updatedAt }

    fun kaydet(d: Design): Design {
        val k = d.copy(updatedAt = System.currentTimeMillis())
        val f = File(tasarimDir, "${k.id}.json")
        val tmp = File(tasarimDir, "${k.id}.json.tmp")
        tmp.writeText(k.toJson())
        tmp.renameTo(f)
        return k
    }

    fun sil(d: Design) { File(tasarimDir, "${d.id}.json").delete() }

    fun kopyala(d: Design): Design = kaydet(d.copy(id = yeniId(), name = d.name + " (kopya)"))

    /** İlk açılışta hazır tasarımları ekler. */
    fun ilkKurulum() {
        if (tasarimDir.listFiles { f -> f.extension == "json" }.isNullOrEmpty()) {
            Presets.all("x").reversed().forEach { kaydet(it.copy(id = yeniId())) }
        }
    }

    // ---------- resimler ----------

    private fun resimDosya(id: String) = File(resimDir, "$id.png")

    fun resimBaytlari(id: String): ByteArray? =
        if (id in Presets.BUILTIN_IMAGES) runCatching { ctx.assets.open("builtin/$id.png").use { it.readBytes() } }.getOrNull()
        else resimDosya(id).takeIf { it.exists() }?.readBytes()

    fun bitmap(id: String): Bitmap? = synchronized(bitmapCache) {
        bitmapCache.getOrPut(id) { resimBaytlari(id)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } }
    }

    fun font(id: String): Typeface? = fontCache.getOrPut(id) {
        val info = FontCatalog.bundled.firstOrNull { it.id == id } ?: return@getOrPut null
        runCatching { Typeface.createFromAsset(ctx.assets, "fonts/${info.file}") }.getOrNull()
    }

    fun fontBaytlari(id: String): ByteArray? {
        val info = FontCatalog.bundled.firstOrNull { it.id == id } ?: return null
        return runCatching { ctx.assets.open("fonts/${info.file}").use { it.readBytes() } }.getOrNull()
    }

    private fun coz(uri: Uri): Bitmap {
        val src = ImageDecoder.createSource(ctx.contentResolver, uri)
        return ImageDecoder.decodeBitmap(src) { dec, info, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            // Çok büyük fotoğrafları açarken küçült (bellek için)
            val en = max(info.size.width, info.size.height)
            if (en > 2000) {
                val k = 2000f / en
                dec.setTargetSize((info.size.width * k).roundToInt(), (info.size.height * k).roundToInt())
            }
        }
    }

    private fun kaydetPng(b: Bitmap): String {
        val id = "r" + yeniId()
        val out = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.PNG, 100, out)
        resimDosya(id).writeBytes(out.toByteArray())
        synchronized(bitmapCache) { bitmapCache[id] = b }
        return id
    }

    /** Arka plan fotoğrafı: ortadan kare kırpılır, 450x450'ye küçültülür. */
    fun arkaPlanFotografi(uri: Uri): String {
        val b = coz(uri)
        val s = min(b.width, b.height)
        val kare = Bitmap.createBitmap(b, (b.width - s) / 2, (b.height - s) / 2, s, s)
        return kaydetPng(Bitmap.createScaledBitmap(kare, 450, 450, true))
    }

    /** Logo / resim öğesi: oran korunur, en uzun kenar en fazla 300 piksel. Döner: (id, genişlik, yükseklik). */
    fun logo(uri: Uri): Triple<String, Int, Int> {
        val b = coz(uri)
        val k = min(1f, 300f / max(b.width, b.height))
        val w = max(1, (b.width * k).roundToInt()); val h = max(1, (b.height * k).roundToInt())
        val kucuk = if (k < 1f) Bitmap.createScaledBitmap(b, w, h, true) else b
        return Triple(kaydetPng(kucuk), w, h)
    }

    /** Hiçbir tasarımın kullanmadığı resimleri temizler. */
    fun kullanilmayanResimleriSil() {
        val kullanilan = tasarimlar().flatMap { d ->
            buildList {
                d.background.imageId?.let { add(it) }
                d.elements.filterIsInstance<com.saklaz.kadran.core.Element.Picture>().forEach { add(it.imageId) }
            }
        }.toSet()
        resimDir.listFiles().orEmpty().filter { it.nameWithoutExtension !in kullanilan }.forEach { it.delete() }
    }
}
