pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral(); maven("https://jitpack.io") } }
rootProject.name = "MultiRun"
include(":app")
include(":Bcore")
project(":Bcore").projectDir = file("BlackBox/Bcore")

fun hasBuild(d: java.io.File) =
    java.io.File(d, "build.gradle").exists() || java.io.File(d, "build.gradle.kts").exists()

// Helper modules inside BlackBox/Bcore
file("BlackBox/Bcore").listFiles()
    ?.filter { it.isDirectory && hasBuild(it) }
    ?.forEach {
        include(":Bcore:${it.name}")
        project(":Bcore:${it.name}").projectDir = it
    }

// Other top-level BlackBox modules (such as android-mirror), except BlackBox's own demo app
file("BlackBox").listFiles()
    ?.filter { it.isDirectory && hasBuild(it) && it.name != "app" && it.name != "Bcore" }
    ?.forEach {
        include(":${it.name}")
        project(":${it.name}").projectDir = it
    }
