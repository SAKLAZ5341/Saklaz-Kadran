package com.saklaz.kadran.tools

import com.saklaz.kadran.core.Presets
import java.io.File
import kotlin.system.exitProcess

/** Kullanım: VarsayilanKadran <mobile assets> <imza klasörü> <çıktı klasörü> */
fun main(args: Array<String>) {
    val assets = File(args[0]); val imza = File(args[1]); val out = File(args[2])
    val apk = File(out, "assets/default_watchface.apk")
    // Varsayılan kadranın sürümü 1: telefondan gönderilenler her zaman daha yüksek sürümle gelir
    kadranUret(Presets.aseden("varsayilan"), assets, imza, apk, 1)
    val (hatalar, token) = dogrula(apk)
    if (hatalar.isNotEmpty() || token.isBlank()) {
        System.err.println("Varsayılan kadran doğrulanamadı:"); hatalar.forEach { System.err.println("  $it") }
        exitProcess(1)
    }
    val res = File(out, "res/values/wf_token.xml"); res.parentFile.mkdirs()
    res.writeText("<resources>\n    <string name=\"default_wf_token\" translatable=\"false\">$token</string>\n</resources>\n")
    println("Varsayılan kadran hazır: ${apk.length()} bayt, belirteç ${token.length} karakter")
}
