import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":core"))
    implementation(project(":lrclib"))

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)

    implementation(libs.coroutines.core)
    implementation(libs.coroutines.swing)
    implementation(libs.ktor.serialization.json)
    implementation(libs.vlcj)
}

compose.desktop {
    application {
        mainClass = "moe.rukamori.archivetune.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "ArchiveTune"
            packageVersion = "1.0.0"
            description = "ArchiveTune for Windows (unofficial desktop port)"
            vendor = "ArchiveTune contributors"
            windows {
                menuGroup = "ArchiveTune"
                perUserInstall = true
                shortcut = true
            }
        }
    }
}
