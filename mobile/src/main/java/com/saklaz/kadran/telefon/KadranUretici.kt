package com.saklaz.kadran.telefon

import android.content.Context
import android.graphics.Bitmap
import com.google.android.wearable.watchface.validator.client.DwfValidatorFactory
import com.saklaz.kadran.core.Design
import com.saklaz.kadran.core.DuzImzaci
import com.saklaz.kadran.core.PreviewRenderer
import com.saklaz.kadran.core.WatchFaceBuilder
import com.saklaz.kadran.core.usedFonts
import com.saklaz.kadran.core.usedImageIds
import java.io.ByteArrayOutputStream
import java.io.File

/** Tasarım -> imzalı, Google doğrulayıcısından geçmiş kadran APK'sı + doğrulama belirteci. */
class KadranUretici(private val ctx: Context, private val depo: Depo) {

    class Sonuc(val apk: File, val token: String)

    class UretimHatasi(mesaj: String) : Exception(mesaj)

    fun uret(d: Design): Sonuc {
        val images = d.usedImageIds().associateWith { id ->
            "png" to (depo.resimBaytlari(id) ?: throw UretimHatasi("Bir resim bulunamadı, lütfen yeniden seçin."))
        }
        val fonts = d.usedFonts().associateWith { id ->
            depo.fontBaytlari(id) ?: throw UretimHatasi("Yazı tipi dosyası bulunamadı: $id")
        }
        val onizleme = AndroidCanvas.bitmap(450, depo::font, depo::bitmap) { PreviewRenderer.render(it, d) }
        val png = ByteArrayOutputStream().also { onizleme.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

        val imzasiz = WatchFaceBuilder.buildUnsigned(d, WatchFaceBuilder.Images(images, fonts, png), WatchFaceBuilder.nextVersionCode())
        val dir = File(ctx.cacheDir, "uretim").apply { mkdirs() }
        val ham = File(dir, "imzasiz.apk").apply { writeBytes(imzasiz) }
        val imzali = File(dir, "kadran.apk")

        val key = DuzImzaci.anahtar(ctx.assets.open("imza/yuzu.pk8").use { it.readBytes() })
        val cert = DuzImzaci.sertifika(ctx.assets.open("imza/yuzu.crt").use { it.readBytes() })
        DuzImzaci.imzala(ham, imzali, key, cert)
        ham.delete()

        val r = DwfValidatorFactory.create().validate(imzali, ctx.packageName)
        val hatalar = r.failures()
        if (hatalar.isNotEmpty()) {
            throw UretimHatasi("Kadran saatin kurallarına uymadı:\n" + hatalar.joinToString("\n") { "• $it" }.take(1500))
        }
        val token = r.validationToken() ?: throw UretimHatasi("Doğrulama belirteci alınamadı.")
        return Sonuc(imzali, token)
    }
}
