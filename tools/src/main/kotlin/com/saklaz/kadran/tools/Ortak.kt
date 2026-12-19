package com.saklaz.kadran.tools

import com.google.android.wearable.watchface.validator.client.DwfValidatorFactory
import com.saklaz.kadran.core.Design
import com.saklaz.kadran.core.FontCatalog
import com.saklaz.kadran.core.Imzaci
import com.saklaz.kadran.core.PreviewRenderer
import com.saklaz.kadran.core.WatchFaceBuilder
import com.saklaz.kadran.core.usedFonts
import com.saklaz.kadran.core.usedImageIds
import java.io.File
import java.util.Properties

/** Tasarımı imzalı kadran APK'sına çevirir (bilgisayar tarafı). */
fun kadranUret(d: Design, assets: File, imza: File, hedef: File, versionCode: Long) {
    val images = d.usedImageIds().associateWith { id -> "png" to File(assets, "builtin/$id.png").readBytes() }
    val fonts = d.usedFonts().associateWith { id -> File(assets, "fonts/" + FontCatalog.bundled.first { it.id == id }.file).readBytes() }
    val preview = AwtCanvas.renderPng(450, { PreviewRenderer.render(it, d) }, File(assets, "fonts")) { id ->
        AwtCanvas.loadImage(File(assets, "builtin/$id.png"))
    }
    val unsigned = WatchFaceBuilder.buildUnsigned(d, WatchFaceBuilder.Images(images, fonts, preview), versionCode)
    val tmp = File.createTempFile("kadran", ".apk").apply { writeBytes(unsigned); deleteOnExit() }
    val p = Properties().apply { File(imza, "imza.properties").inputStream().use { load(it) } }
    hedef.parentFile.mkdirs()
    Imzaci.imzala(tmp, hedef, File(imza, p.getProperty("yuzuStoreFile")).readBytes(), p.getProperty("yuzuAlias"), p.getProperty("yuzuPassword"))
}

/** Google'ın doğrulayıcısı: hataları ya da belirteci döndürür. */
fun dogrula(apk: File): Pair<List<String>, String> {
    val r = DwfValidatorFactory.create().validate(apk, WatchFaceBuilder.APP_PACKAGE)
    return r.failures().map { it.toString() } to r.validationToken()
}
