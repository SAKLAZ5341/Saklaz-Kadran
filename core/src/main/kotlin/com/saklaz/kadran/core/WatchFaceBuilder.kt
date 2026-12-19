package com.saklaz.kadran.core

/** Tasarım + resimler + fontlar -> imzasız kadran APK'sı. */
object WatchFaceBuilder {
    /** Telefon uygulamasının paket adı. Saate itilen kadranlar bunun altında olmak zorunda. */
    const val APP_PACKAGE = "com.saklaz.kadran"
    /** Watch Face Push kuralı: <uygulama>.watchfacepush.<ad>. Hep aynı ad: saatte tek yuva var, her gönderim onu günceller. */
    const val WATCHFACE_PACKAGE = "$APP_PACKAGE.watchfacepush.kadranim"

    class Images(
        /** imageId -> (uzantı "png"/"jpg", içerik) */
        val images: Map<String, Pair<String, ByteArray>>,
        /** fontId -> ttf */
        val fonts: Map<String, ByteArray>,
        /** 450x450 önizleme PNG */
        val preview: ByteArray,
    )

    fun buildUnsigned(design: Design, res: Images, versionCode: Int, packageName: String = WATCHFACE_PACKAGE): ByteArray {
        val wff = WffGenerator.generate(design)
        val drawables = LinkedHashMap<String, Pair<String, ByteArray>>()
        drawables["preview"] = "png" to res.preview
        for (id in design.usedImageIds()) {
            val img = res.images[id] ?: error("Resim bulunamadı: $id")
            drawables[imageResName(id)] = img
        }
        val fonts = LinkedHashMap<String, ByteArray>()
        for (fid in design.usedFonts()) {
            val f = FontCatalog.bundled.first { it.id == fid }
            fonts[fontResName(fid)] = res.fonts[fid] ?: error("Font bulunamadı: ${f.label}")
        }
        return ApkPacker.pack(
            ApkPacker.Input(
                packageName = packageName,
                versionCode = versionCode,
                versionName = "1.$versionCode",
                watchfaceXml = wff.xml.toByteArray(Charsets.UTF_8),
                strings = wff.strings,
                drawables = drawables,
                fonts = fonts,
                properties = mapOf("kadran.design_id" to design.id, "kadran.design_name" to design.name.take(60)),
            ),
        )
    }

    /** Her gönderimde artan sürüm numarası (saniye cinsinden, 2026'dan beri). */
    fun nextVersionCode(nowMillis: Long = System.currentTimeMillis()): Int =
        ((nowMillis / 1000L) - 1_766_000_000L).coerceIn(2L, Int.MAX_VALUE.toLong()).toInt()
}
