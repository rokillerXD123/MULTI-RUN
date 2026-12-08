plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.multirun.app"
    compileSdk = 33
    defaultConfig {
        applicationId = "com.multirun.app"
        minSdk = 21
        targetSdk = 28
        versionCode = 1; versionName = "1.0"
    }
    buildTypes { release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("debug") } }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    kotlinOptions { jvmTarget = "1.8" }
}
dependencies { implementation(project(":Bcore")) }
