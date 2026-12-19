import java.security.KeyStore
import java.security.cert.X509Certificate
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val imza = Properties().apply { rootProject.file("imza/imza.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }

android {
    namespace = "com.saklaz.kadran.telefon"
    compileSdk = 36

    defaultConfig {
        // Saat uygulamasıyla aynı paket adı: telefon ile saat birbirini böyle tanır
        applicationId = "com.saklaz.kadran"
        minSdk = 29
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1) + 100
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    signingConfigs {
        create("kadran") {
            storeFile = rootProject.file("imza/" + (imza.getProperty("storeFile") ?: "uygulama.p12"))
            storePassword = imza.getProperty("password")
            keyAlias = imza.getProperty("alias")
            keyPassword = imza.getProperty("password")
            storeType = "PKCS12"
        }
    }

    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("kadran") }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("kadran")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}", "/META-INF/DEPENDENCIES", "/META-INF/LICENSE*", "/META-INF/NOTICE*",
                "/META-INF/*.kotlin_module", "/META-INF/versions/**", "/META-INF/INDEX.LIST", "/META-INF/io.netty.versions.properties",
            )
            pickFirsts += setOf("**/*.xsd", "**/*.properties")
        }
    }
}

kotlin { jvmToolchain(17) }

// Kadran imza anahtarı uygulamanın içine gömülür: telefon ürettiği kadranları bununla imzalar.
// Android her PKCS12 dosyasını açamadığı için anahtar burada düz PKCS#8 + X.509 biçimine çevrilir.
val imzaAssets = layout.buildDirectory.dir("generated/imzaAssets")
val imzaHazirla = tasks.register("imzaHazirla") {
    val p12 = rootProject.file("imza/" + (imza.getProperty("yuzuStoreFile") ?: "kadran-yuzu.p12"))
    val alias = imza.getProperty("yuzuAlias") ?: ""
    val sifre = imza.getProperty("yuzuPassword") ?: ""
    val hedef = imzaAssets.get().dir("imza").asFile
    inputs.file(p12)
    outputs.dir(hedef)
    doLast {
        val ks = KeyStore.getInstance("PKCS12")
        p12.inputStream().use { ks.load(it, sifre.toCharArray()) }
        val key = ks.getKey(alias, sifre.toCharArray())
        val cert = ks.getCertificate(alias) as X509Certificate
        hedef.mkdirs()
        File(hedef, "yuzu.pk8").writeBytes(key.encoded)
        File(hedef, "yuzu.crt").writeBytes(cert.encoded)
    }
}
androidComponents.onVariants { variant ->
    variant.sources.assets?.addStaticSourceDirectory(imzaAssets.get().asFile.absolutePath)
}
tasks.matching { it.name.startsWith("pre") && it.name.endsWith("Build") }.configureEach { dependsOn(imzaHazirla) }

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.play.wearable)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play)
    implementation(libs.validator.push.android)
    debugImplementation(libs.compose.ui.tooling)
}
