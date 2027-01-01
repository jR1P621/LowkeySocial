plugins {
    id("com.android.application")
}

val appVersionCode = providers.gradleProperty("versionCode").map { it.toInt() }.orElse(1)
val appVersionName = providers.gradleProperty("versionName").orElse("0.0.1")

android {
    namespace = "app.lowkeycodes.lowkey.social"
    compileSdk = 37
    defaultConfig {
        applicationId = "app.lowkeycodes.lowkey.social"
        minSdk = 24
        targetSdk = 37
        versionCode = appVersionCode.get()
        versionName = appVersionName.get()
    }
    signingConfigs {
        create("release") {
            storeFile = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull?.let { file(it) }
            storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
            keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
            keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.18.0")
}
