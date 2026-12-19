plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":core"))
    implementation(libs.validator.push)
}

application { mainClass.set("com.saklaz.kadran.tools.VarsayilanKadranKt") }

val cikti = rootProject.layout.buildDirectory.dir("varsayilan-kadran")

// Saat uygulamasıyla gelen ASEDEN kadranını üretir, imzalar ve doğrulama belirtecini alır.
tasks.register<JavaExec>("varsayilanKadran") {
    group = "kadran"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.saklaz.kadran.tools.VarsayilanKadranKt")
    args(rootProject.file("mobile/src/main/assets").absolutePath, rootProject.file("imza").absolutePath, cikti.get().asFile.absolutePath)
    inputs.dir(rootProject.file("core/src/main"))
    inputs.dir(rootProject.file("mobile/src/main/assets"))
    outputs.dir(cikti)
}

// Bütün hazır tasarımları üretip Google'ın Watch Face Push doğrulayıcısından geçirir (CI denetimi).
tasks.register<JavaExec>("kadranlariDogrula") {
    group = "kadran"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.saklaz.kadran.tools.HepsiniDogrulaKt")
    args(rootProject.file("mobile/src/main/assets").absolutePath, rootProject.file("imza").absolutePath,
        rootProject.layout.buildDirectory.dir("dogrulama").get().asFile.absolutePath)
}
