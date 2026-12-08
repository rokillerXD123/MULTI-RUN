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
            when ("${requested.group}:${requested.name}") {
                "me.weishu:free_reflection" ->
                    useTarget("com.github.tiann:FreeReflection:3.1.0")
                "com.github.nukc.stateview:kotlin" ->
                    useTarget("com.github.nukc:StateView:v3.0.2")
                "com.imuxuan:floatingview" ->
                    useTarget("com.github.leotyndale:EnFloatingView:1.6")
                "com.roger.catloadinglibrary:catloadinglibrary" ->
                    useTarget("com.github.Rogero0o.CatLoadingView:catloadinglibrary:master-SNAPSHOT")
            }
        }
    }
}
