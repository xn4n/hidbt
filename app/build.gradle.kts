plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.ai2sh.hidbt"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.ai2sh.hidbt"
        minSdk = 28
        targetSdk = 35
        versionCode = 2
        versionName = "0.0.2"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    // CI provides the fixed key, so every APK can update the last one. Other builds use the local debug key.
    val keystore = System.getenv("SIGNING_KEYSTORE")
    if (!keystore.isNullOrEmpty()) {
        signingConfigs.create("fixed") {
            storeFile = file(keystore)
            storePassword = System.getenv("SIGNING_PASSWORD")
            keyAlias = "hidbt"
            keyPassword = System.getenv("SIGNING_PASSWORD")
        }
    }
    buildTypes {
        debug { signingConfigs.findByName("fixed")?.let { signingConfig = it } }
        release {
            signingConfigs.findByName("fixed")?.let { signingConfig = it }
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
}
