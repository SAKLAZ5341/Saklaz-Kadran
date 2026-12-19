package com.saklaz.kadran.saat

import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.wear.watchfacepush.WatchFacePushManager
import androidx.wear.watchfacepush.WatchFacePushManagerFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** Gelen kadran APK'sını Watch Face Push ile saate kurar. */
class Kurucu(private val context: Context) {

    private val manager: WatchFacePushManager by lazy { WatchFacePushManagerFactory.createWatchFacePushManager(context) }

    data class Sonuc(val basarili: Boolean, val mesaj: String)

    data class Durum(val kurulu: String?, val surum: Long?, val aktif: Boolean, val bosYuva: Int, val izin: Boolean)

    fun izinVar(): Boolean = context.checkSelfPermission(IZIN_AKTIF) == PackageManager.PERMISSION_GRANTED

    suspend fun durum(): Durum = withContext(Dispatchers.IO) {
        try {
            val l = manager.listWatchFaces()
            val f = l.installedWatchFaceDetails.firstOrNull()
            val aktif = f?.let { runCatching { manager.isWatchFaceActive(it.packageName) }.getOrDefault(false) } ?: false
            Durum(f?.packageName, f?.versionCode, aktif, l.remainingSlotCount, izinVar())
        } catch (e: Exception) {
            Log.w(TAG, "liste alınamadı", e)
            Durum(null, null, false, 0, izinVar())
        }
    }

    /** APK dosyasını kurar: aynı yuvada kadran varsa günceller, yoksa ekler; izin varsa aktif yapar. */
    suspend fun kur(scope: CoroutineScope, apk: File, token: String): Sonuc = withContext(Dispatchers.IO) {
        try {
            val liste = manager.listWatchFaces()
            val mevcut = liste.installedWatchFaceDetails.firstOrNull()
            val slotId: String
            if (mevcut != null) {
                boru(scope, apk).use { manager.updateWatchFace(mevcut.slotId, it, token) }
                slotId = mevcut.slotId
            } else {
                val det = boru(scope, apk).use { manager.addWatchFace(it, token) }
                slotId = det.slotId
            }
            val sonra = manager.listWatchFaces().installedWatchFaceDetails.firstOrNull()
            val aktif = sonra?.let { runCatching { manager.isWatchFaceActive(it.packageName) }.getOrDefault(false) } ?: false
            if (aktif) return@withContext Sonuc(true, "Kadran saate kuruldu ve şu an ekranda.")
            if (izinVar()) {
                try {
                    manager.setWatchFaceAsActive(slotId)
                    return@withContext Sonuc(true, "Kadran saate kuruldu ve ekrana getirildi.")
                } catch (e: WatchFacePushManager.SetWatchFaceAsActiveException) {
                    Log.w(TAG, "aktif yapılamadı", e)
                }
            }
            Sonuc(true, "Kadran saate kuruldu. Ekrana getirmek için saatte kadrana uzun basıp Saklaz Kadran'ı seç.")
        } catch (e: WatchFacePushManager.AddWatchFaceException) {
            Log.e(TAG, "ekleme hatası", e); Sonuc(false, "Saat kadranı kabul etmedi (ekleme): ${e.message}")
        } catch (e: WatchFacePushManager.UpdateWatchFaceException) {
            Log.e(TAG, "güncelleme hatası", e); Sonuc(false, "Saat kadranı kabul etmedi (güncelleme): ${e.message}")
        } catch (e: WatchFacePushManager.ListWatchFacesException) {
            Log.e(TAG, "liste hatası", e); Sonuc(false, "Saatteki kadranlar okunamadı: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "beklenmeyen hata", e); Sonuc(false, "Kurulum hatası: ${e.javaClass.simpleName} ${e.message ?: ""}")
        }
    }

    /** Kullanıcı istediğinde kadranı aktif yapar (izin ilk seferde sorulur). */
    suspend fun aktifYap(): Sonuc = withContext(Dispatchers.IO) {
        try {
            val f = manager.listWatchFaces().installedWatchFaceDetails.firstOrNull()
                ?: return@withContext Sonuc(false, "Saatte henüz Saklaz kadranı yok. Telefondan bir kadran gönder.")
            manager.setWatchFaceAsActive(f.slotId)
            Sonuc(true, "Kadran ekrana getirildi.")
        } catch (e: Exception) {
            Sonuc(false, "Ekrana getirilemedi. Kadrana uzun basıp Saklaz Kadran'ı seçebilirsin.")
        }
    }

    /** APK'yı Watch Face Push'a boru (pipe) üzerinden akıtır. */
    private fun boru(scope: CoroutineScope, apk: File): ParcelFileDescriptor {
        val (oku, yaz) = ParcelFileDescriptor.createPipe()
        scope.launch(Dispatchers.IO) {
            yaz.use {
                try {
                    apk.inputStream().use { input -> FileOutputStream(yaz.fileDescriptor).use { input.copyTo(it) } }
                } catch (_: IOException) {
                    // Kurulum reddedilirse boru erken kapanır; beklenen durum.
                }
            }
        }
        return oku
    }

    companion object {
        const val TAG = "SaklazKadran"
        const val IZIN_AKTIF = "com.google.wear.permission.SET_PUSHED_WATCH_FACE_AS_ACTIVE"
    }
}
