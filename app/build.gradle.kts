plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "cloud.nikt.hptm"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "cloud.nikt.hptm"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("hptmVersionCode").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("hptmVersionName").orNull ?: "0.1.0"
        // phone (arm64) and emulator / android in a vm (x86_64). otherwise maplibre ships libraries for 4 architectures
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        buildConfigField("String", "SERVER_URL", "\"${providers.gradleProperty("serverUrl").get()}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // screenshots on the JVM (Robolectric + Roborazzi) - app/src/test/zrzuty/
    testOptions { unitTests.isIncludeAndroidResources = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":ride"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.serialization.json)
    // map from our server (versioned vector tiles, dark/light style)
    implementation(libs.maplibre)
    // Google Play location service (Maps, Bump...) - without setMockMode it mixes the real position with ours
    implementation(libs.play.location)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.coroutines.test)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.compose.ui.test.manifest)
}
