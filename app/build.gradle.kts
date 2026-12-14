plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.apocalypse.mic"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.apocalypse.mic"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}
