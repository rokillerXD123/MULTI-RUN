pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral(); maven("https://jitpack.io") } }
rootProject.name = "MultiRun"
include(":app")
include(":Bcore")
project(":Bcore").projectDir = file("BlackBox/Bcore")

// Include every helper module that lives inside BlackBox/Bcore
file("BlackBox/Bcore").listFiles()
    ?.filter {
        it.isDirectory &&
            (java.io.File(it, "build.gradle").exists() || java.io.File(it, "build.gradle.kts").exists())
    }
    ?.forEach {
        include(":Bcore:${it.name}")
        project(":Bcore:${it.name}").projectDir = it
    }
