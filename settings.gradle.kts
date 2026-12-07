pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral(); maven("https://jitpack.io") } }
rootProject.name = "MultiRun"
include(":app")
include(":Bcore")
project(":Bcore").projectDir = file("BlackBox/Bcore")

// BlackBox core also needs its nested helper module
val fake = file("BlackBox/Bcore/black-fake")
if (fake.exists()) {
    include(":Bcore:black-fake")
    project(":Bcore:black-fake").projectDir = fake
}
