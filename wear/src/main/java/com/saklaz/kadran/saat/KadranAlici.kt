package com.saklaz.kadran.saat

import android.util.Log
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import java.io.DataInputStream
import java.io.File

/**
 * Telefondan gelen kadranı alır.
 * Kanal yolu /kadran/apk: [KDRN1][token uzunluğu+token][ad][apk uzunluğu+apk]
 * Sonuç /kadran/sonuc mesajıyla telefona döner: "OK|mesaj" ya da "HATA|mesaj".
 */
class KadranAlici : WearableListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onChannelOpened(channel: ChannelClient.Channel) {
        if (channel.path != Protokol.YOL_APK) return
        val client = Wearable.getChannelClient(this)
        // Servis geri çağrısı arka planda çalışır; kurulum bitene kadar burada bekliyoruz.
        runBlocking {
            val sonuc = try {
                val input = client.getInputStream(channel).await()
                val dosya = File(cacheDir, "gelen_kadran.apk")
                val (token, ad) = DataInputStream(input.buffered()).use { din ->
                    val magic = din.readUTF()
                    require(magic == Protokol.MAGIC) { "Tanınmayan veri" }
                    val tl = din.readInt(); require(tl in 1..1_000_000) { "Belirteç bozuk" }
                    val token = String(ByteArray(tl).also { din.readFully(it) }, Charsets.UTF_8)
                    val ad = din.readUTF()
                    val n = din.readLong(); require(n in 1..50_000_000L) { "Dosya boyutu bozuk" }
                    dosya.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024); var kalan = n
                        while (kalan > 0) {
                            val r = din.read(buf, 0, minOf(buf.size.toLong(), kalan).toInt())
                            if (r < 0) error("Dosya yarım geldi")
                            out.write(buf, 0, r); kalan -= r
                        }
                    }
                    token to ad
                }
                Log.i(Kurucu.TAG, "kadran geldi: $ad ${dosya.length()} bayt")
                Kurucu(this@KadranAlici).kur(scope, dosya, token).also { Gecmis.kaydet(this@KadranAlici, ad, it) }
            } catch (e: Exception) {
                Log.e(Kurucu.TAG, "alma hatası", e)
                Kurucu.Sonuc(false, "Kadran alınamadı: ${e.message ?: e.javaClass.simpleName}")
            } finally {
                runCatching { client.close(channel).await() }
            }
            gonder(channel.nodeId, Protokol.YOL_SONUC, (if (sonuc.basarili) "OK|" else "HATA|") + sonuc.mesaj)
        }
    }

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != Protokol.YOL_DURUM_SOR) return
        runBlocking {
            val d = Kurucu(this@KadranAlici).durum()
            val metin = buildString {
                append(if (d.kurulu != null) "kurulu" else "bos").append('|')
                append(if (d.aktif) "aktif" else "pasif").append('|')
                append(if (d.izin) "izinli" else "izinsiz").append('|')
                append(BuildInfo.surum(this@KadranAlici))
            }
            gonder(event.sourceNodeId, Protokol.YOL_DURUM, metin)
        }
    }

    private suspend fun gonder(node: String, yol: String, metin: String) {
        runCatching { Wearable.getMessageClient(this).sendMessage(node, yol, metin.toByteArray(Charsets.UTF_8)).await() }
            .onFailure { Log.e(Kurucu.TAG, "sonuç gönderilemedi", it) }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

object Protokol {
    const val MAGIC = "KDRN1"
    const val YOL_APK = "/kadran/apk"
    const val YOL_SONUC = "/kadran/sonuc"
    const val YOL_DURUM_SOR = "/kadran/durum-sor"
    const val YOL_DURUM = "/kadran/durum"
}

object BuildInfo {
    fun surum(ctx: android.content.Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
}

/** Son kurulum sonucunu saklar; saat uygulaması ekranında gösterilir. */
object Gecmis {
    fun kaydet(ctx: android.content.Context, ad: String, s: Kurucu.Sonuc) {
        ctx.getSharedPreferences("gecmis", android.content.Context.MODE_PRIVATE).edit()
            .putString("ad", ad).putString("mesaj", s.mesaj).putBoolean("ok", s.basarili)
            .putLong("zaman", System.currentTimeMillis()).apply()
    }

    fun oku(ctx: android.content.Context): Triple<String, String, Boolean>? {
        val p = ctx.getSharedPreferences("gecmis", android.content.Context.MODE_PRIVATE)
        val ad = p.getString("ad", null) ?: return null
        return Triple(ad, p.getString("mesaj", "") ?: "", p.getBoolean("ok", false))
    }
}
