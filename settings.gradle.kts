pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral(); maven("https://jitpack.io") } }
rootProject.name = "MultiRun"

include(":Bcore")
project(":Bcore").projectDir = file("BlackBox/Bcore")
include(":app")
project(":app").projectDir = file("BlackBox/app")

for (m in listOf("floatingview", "catloadinglibrary")) {
    val d = file("libs/$m")
    if (d.exists()) {
        include(":$m")
        project(":$m").projectDir = d
    }
}

fun hasBuild(d: java.io.File) =
    java.io.File(d, "build.gradle").exists() || java.io.File(d, "build.gradle.kts").exists()

file("BlackBox/Bcore").listFiles()
    ?.filter { it.isDirectory && hasBuild(it) }
    ?.forEach {
        include(":Bcore:${it.name}")
        project(":Bcore:${it.name}").projectDir = it
    }

file("BlackBox").listFiles()
    ?.filter { it.isDirectory && hasBuild(it) && it.name != "app" && it.name != "Bcore" }
    ?.forEach {
        include(":${it.name}")
        project(":${it.name}").projectDir = it
    }
