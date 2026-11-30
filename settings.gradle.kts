@file:Suppress("UnstableApiUsage")

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
        exclusiveContent {
            forRepository { maven("https://jitpack.io") }
            filter {
                includeGroup("com.github.TeamNewPipe")
            }
        }
    }
}

rootProject.name = "ArchiveTune-Windows"

// Unmodified pure-JVM modules from the original ArchiveTune project.
include(":core") // YouTube Music (InnerTube) client
include(":lrclib") // synced lyrics from lrclib.net
include(":desktop") // new Compose Desktop app
