package com.saklaz.kadran.tools

import com.saklaz.kadran.core.Background
import com.saklaz.kadran.core.BackgroundType
import com.saklaz.kadran.core.Presets
import java.io.File
import kotlin.system.exitProcess

/** Bütün hazır tasarımları doğrular. Kullanım: HepsiniDogrula <assets> <imza> <çıktı> */
fun main(args: Array<String>) {
    val assets = File(args[0]); val imza = File(args[1]); val out = File(args[2]).apply { mkdirs() }
    var hata = 0
    val tasarimlar = Presets.all("dogrulama") +
        Presets.minimal("foto").copy(name = "Fotoğraflı", background = Background(type = BackgroundType.PHOTO, imageId = Presets.ASEDEN_MARK))
    for ((i, d) in tasarimlar.withIndex()) {
        val apk = File(out, "kadran-$i.apk")
        kadranUret(d, assets, imza, apk, 1000L + i)
        val (hatalar, token) = dogrula(apk)
        println((if (hatalar.isEmpty() && token.isNotBlank()) "TAMAM " else "HATA  ") + d.name + " (${apk.length()} bayt)")
        hatalar.forEach { println("    $it") }
        if (hatalar.isNotEmpty() || token.isBlank()) hata++
    }
    if (hata > 0) exitProcess(1)
}
