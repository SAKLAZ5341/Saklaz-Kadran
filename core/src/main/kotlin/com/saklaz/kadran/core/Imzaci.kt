package com.saklaz.kadran.core

import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import java.io.ByteArrayInputStream
import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

/** Kadran APK'sını kadran anahtarıyla (APK imza şeması v2) imzalar. */
object Imzaci {
    fun imzala(girdi: File, cikti: File, p12: ByteArray, alias: String, sifre: String) {
        val ks = KeyStore.getInstance("PKCS12")
        ks.load(ByteArrayInputStream(p12), sifre.toCharArray())
        val key = ks.getKey(alias, sifre.toCharArray()) as PrivateKey
        val cert = ks.getCertificate(alias) as X509Certificate
        val sc = ApkSigner.SignerConfig.Builder("KADRAN", key, listOf(cert)).build()
        ApkSigner.Builder(listOf(sc))
            .setInputApk(girdi).setOutputApk(cikti)
            .setV1SigningEnabled(false).setV2SigningEnabled(true)
            .build().sign()
        val r = ApkVerifier.Builder(cikti).build().verify()
        check(r.isVerified) { "İmza doğrulanamadı: " + r.errors.joinToString() }
    }
}

/** Telefon tarafı: PKCS12 yerine düz anahtar ve sertifikayla imzalama. */
object DuzImzaci {
    fun anahtar(pk8: ByteArray): PrivateKey =
        java.security.KeyFactory.getInstance("RSA").generatePrivate(java.security.spec.PKCS8EncodedKeySpec(pk8))

    fun sertifika(der: ByteArray): X509Certificate =
        java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(der)) as X509Certificate

    fun imzala(girdi: File, cikti: File, key: PrivateKey, cert: X509Certificate) {
        val sc = ApkSigner.SignerConfig.Builder("KADRAN", key, listOf(cert)).build()
        ApkSigner.Builder(listOf(sc))
            .setInputApk(girdi).setOutputApk(cikti)
            .setV1SigningEnabled(false).setV2SigningEnabled(true)
            .build().sign()
        val r = ApkVerifier.Builder(cikti).build().verify()
        check(r.isVerified) { "İmza doğrulanamadı: " + r.errors.joinToString() }
    }
}
