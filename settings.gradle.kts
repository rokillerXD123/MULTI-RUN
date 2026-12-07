pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral(); maven("https://jitpack.io") } }
rootProject.name = "MultiRun"
include(":app")
include(":Bcore")
project(":Bcore").projectDir = file("BlackBox/Bcore")
