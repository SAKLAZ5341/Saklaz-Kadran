plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    api(libs.serialization.json)
    api(libs.apksig)
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    // Yerel denemede eski apksig sürümü için (CI'da yeni sürüm kullanılır)
    jvmArgs("--add-exports", "java.base/sun.security.x509=ALL-UNNAMED", "--add-exports", "java.base/sun.security.pkcs=ALL-UNNAMED")
    // Yerel denemede WFF şeması ile doğrulama (şema yoksa test atlanır)
    System.getenv("WFF_XSD")?.let { systemProperty("wff.xsd", it) }
    System.getenv("KADRAN_OUT")?.let { systemProperty("kadran.out", it) }
    systemProperty("kadran.imza", rootProject.file("imza").absolutePath)
}
