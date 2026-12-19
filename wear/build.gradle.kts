import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Telefon ve saat uygulaması aynı paket adı ve aynı imzayla derlenmeli (Data Layer bunu şart koşar).
val imza = Properties().apply { rootProject.file("imza/imza.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }

android {
    namespace = "com.saklaz.kadran.saat"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.saklaz.kadran"
        // Kadran gönderme (Watch Face Push) Wear OS 6 = API 36 ister
        minSdk = 36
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
    buildFeatures { compose = true }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

kotlin { jvmToolchain(17) }

// Varsayılan kadran (ASEDEN) ve doğrulama belirteci tools modülünde üretilir.
val varsayilanKadran = rootProject.layout.buildDirectory.dir("varsayilan-kadran")
androidComponents.onVariants { variant ->
    variant.sources.assets?.addStaticSourceDirectory(varsayilanKadran.get().dir("assets").asFile.absolutePath)
    variant.sources.res?.addStaticSourceDirectory(varsayilanKadran.get().dir("res").asFile.absolutePath)
}
tasks.matching { it.name.startsWith("pre") && it.name.endsWith("Build") }.configureEach {
    dependsOn(":tools:varsayilanKadran")
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.wear.compose.material3)
    implementation(libs.wear.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.watchface.push)
    implementation(libs.play.wearable)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play)
}
