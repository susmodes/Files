plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.rezz.fileslite"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rezz.fileslite"
        minSdk = 21
        targetSdk = 35
        versionCode = 2
        versionName = "1.1-beta"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.documentfile:documentfile:1.0.1")
}
