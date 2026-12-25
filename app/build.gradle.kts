plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.asiaflix.prime"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.asiaflix.prime"
        // Android 6.0 (API 23) to Android 15+ — 32-bit & 64-bit universal compatibility
        minSdk = 23
        targetSdk = 34
        versionCode = 2707
        versionName = "2.7.1225.1200"
        buildConfigField("String", "SITE_URL", "\"https://asiaflixprime.pages.dev\"")
        buildConfigField("String", "APK_BASE_VERSION", "\"v2.7.1225.1200\"")
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("RELEASE_KEYSTORE_PATH") ?: "release.keystore"
            val ksFile = file(ksPath)
            if (ksFile.exists()) {
                storeFile = ksFile
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD") ?: "AsiaFlixPrime2026"
                keyAlias = System.getenv("RELEASE_KEY_ALIAS") ?: "asiaflix"
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD") ?: "AsiaFlixPrime2026"
            }
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            val ksPath = System.getenv("RELEASE_KEYSTORE_PATH") ?: "release.keystore"
            signingConfig = if (file(ksPath).exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        buildConfig = true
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
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.webkit:webkit:1.11.0")
    implementation("androidx.browser:browser:1.8.0")
}
