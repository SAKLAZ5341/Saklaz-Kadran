package com.saklaz.kadran.tools

import com.saklaz.kadran.core.Presets
import com.saklaz.kadran.core.PreviewRenderer
import java.io.File

/**
 * Hazır tasarımların önizlemelerini PNG olarak çizer (görsel kontrol için).
 * Kullanım: OnizlemeCiz <assets klasörü> <çıktı klasörü>
 */
fun main(args: Array<String>) {
    val assets = File(args[0]); val out = File(args[1]).apply { mkdirs() }
    val images = { id: String -> AwtCanvas.loadImage(File(assets, "builtin/$id.png")) }
    for ((i, d) in Presets.all("onizleme").withIndex()) {
        for (amb in listOf(false, true)) {
            val png = AwtCanvas.renderPng(450, { PreviewRenderer.render(it, d, ambient = amb, hints = true) }, File(assets, "fonts"), images)
            File(out, "$i-${if (amb) "aod" else "normal"}.png").writeBytes(png)
        }
    }
    println("önizlemeler: ${out.absolutePath}")
}
