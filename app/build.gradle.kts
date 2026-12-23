plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "live.automateai.stillhere"
    compileSdk = 35

    defaultConfig {
        applicationId = "live.automateai.stillhere"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") } // headsets and Apple silicon; the emulator on Windows
    }

    // Two builds of one app. `app` is what people install. `film` adds the equipment for scripted takes:
    // commands from adb and a drawn hand. Its code, assets and permissions are not in `app` at all.
    flavorDimensions += "rig"
    productFlavors {
        create("app") { dimension = "rig" }
        create("film") {
            dimension = "rig"
            applicationIdSuffix = ".film"
            versionNameSuffix = "-film"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signed with the debug key so the APK installs as it is. Change before any store.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions { jvmTarget = "11" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":core"))

    implementation(platform(libs.spatial.bom))
    implementation(libs.spatial.core)
    implementation(libs.spatial.foundation)
    implementation(libs.spatial.tracking)
    implementation(libs.spatial.sense)
    implementation(libs.spatial.ui.foundation)
    implementation(libs.spatial.ui.platform)
    implementation(libs.spatial.ui.design)

    implementation(libs.androidx.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.activity.compose)
}

// PICO ships its own build of these Compose artifacts.
configurations.all {
    exclude("androidx.compose.ui", "ui")
    exclude("androidx.compose.ui", "ui-graphics")
    exclude("androidx.compose.ui", "ui-text")
    exclude("androidx.compose.foundation", "foundation")
}
