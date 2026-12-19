package com.saklaz.kadran.telefon

import android.content.Context
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.DataOutputStream
import java.io.File

/** Telefon -> saat: Wear OS veri katmanı (Galaxy Wearable bağlantısının üstünden, internet gerekmez). */
class SaatBaglanti(private val ctx: Context) {

    companion object {
        const val YETENEK = "saklaz_kadran_saat"
        const val MAGIC = "KDRN1"
        const val YOL_APK = "/kadran/apk"
        const val YOL_SONUC = "/kadran/sonuc"
        const val YOL_DURUM_SOR = "/kadran/durum-sor"
        const val YOL_DURUM = "/kadran/durum"
    }

    data class SaatDurumu(val ad: String, val kadranKurulu: Boolean, val aktif: Boolean, val izinli: Boolean, val surum: String)

    class SaatYok(mesaj: String) : Exception(mesaj)

    /** Saklaz Kadran saat uygulamasının kurulu olduğu bağlı saat. */
    suspend fun saat(): Node {
        val cap = Wearable.getCapabilityClient(ctx).getCapability(YETENEK, CapabilityClient.FILTER_REACHABLE).await()
        cap.nodes.firstOrNull { it.isNearby }?.let { return it }
        cap.nodes.firstOrNull()?.let { return it }
        val bagli = Wearable.getNodeClient(ctx).connectedNodes.await()
        if (bagli.isEmpty()) throw SaatYok("Bağlı saat bulunamadı. Saatin telefona bağlı olduğundan emin ol (Galaxy Wearable).")
        throw SaatYok("${bagli.first().displayName} bağlı ama üzerinde Saklaz Kadran saat uygulaması yok. Önce saat uygulamasını bir kez kurman gerekiyor.")
    }

    private suspend fun mesajBekle(yol: String, gonder: suspend () -> Unit, sureMs: Long): String? {
        val gelen = CompletableDeferred<String>()
        val dinleyici = MessageClient.OnMessageReceivedListener { e ->
            if (e.path == yol) gelen.complete(String(e.data, Charsets.UTF_8))
        }
        val mc = Wearable.getMessageClient(ctx)
        mc.addListener(dinleyici).await()
        return try {
            gonder()
            withTimeoutOrNull(sureMs) { gelen.await() }
        } finally {
            runCatching { mc.removeListener(dinleyici).await() }
        }
    }

    suspend fun durum(): SaatDurumu {
        val node = saat()
        val cevap = mesajBekle(YOL_DURUM, {
            Wearable.getMessageClient(ctx).sendMessage(node.id, YOL_DURUM_SOR, ByteArray(0)).await()
        }, 15_000) ?: throw SaatYok("${node.displayName} cevap vermedi. Saatin ekranını açıp tekrar dene.")
        val p = cevap.split('|')
        return SaatDurumu(node.displayName, p.getOrNull(0) == "kurulu", p.getOrNull(1) == "aktif", p.getOrNull(2) == "izinli", p.getOrNull(3) ?: "?")
    }

    /** APK'yı saate yollar, saat kurup sonucu bildirene kadar bekler. Döner: (başarılı mı, mesaj). */
    suspend fun gonder(apk: File, token: String, ad: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val node = saat()
        val cevap = mesajBekle(YOL_SONUC, {
            val cc = Wearable.getChannelClient(ctx)
            val kanal = cc.openChannel(node.id, YOL_APK).await()
            val out = cc.getOutputStream(kanal).await()
            DataOutputStream(out.buffered(64 * 1024)).use { d ->
                d.writeUTF(MAGIC)
                val tb = token.toByteArray(Charsets.UTF_8)
                d.writeInt(tb.size); d.write(tb)
                d.writeUTF(ad.take(60))
                d.writeLong(apk.length())
                apk.inputStream().use { it.copyTo(d, 64 * 1024) }
                d.flush()
            }
        }, 180_000) ?: return@withContext false to "Kadran saate gitti ama saat 3 dakika içinde sonucu bildirmedi. Saatte kadran listesine bak."
        val ok = cevap.startsWith("OK|")
        ok to cevap.substringAfter('|')
    }
}
