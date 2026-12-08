plugins {
    id("com.android.application") version "7.4.2" apply false
    id("com.android.library") version "7.4.2" apply false
    id("org.jetbrains.kotlin.android") version "1.8.22" apply false
    id("org.jetbrains.kotlin.kapt") version "1.8.22" apply false
}

extra["compileSdkVersion"] = 30
extra["buildToolsVersion"] = "30.0.3"
extra["minSdkVersion"] = 21
extra["targetSdkVersion"] = 28
extra["versionCode"] = 1
extra["versionName"] = "1.0"
extra["xVersion"] = "1.1.0"
extra["blackReflection"] = "1.1.2"

subprojects {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
        jcenter()
    }
    configurations.all {
        resolutionStrategy.eachDependency {
            if (requested.group == "me.weishu" && requested.name == "free_reflection") {
                useTarget("com.github.tiann:FreeReflection:3.1.0")
            }
        }
    }
}
