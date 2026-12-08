plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ir.ijk.socials"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.ijk.socials"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}
