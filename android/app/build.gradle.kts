plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.dbct.player"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.dbct.player"
        minSdk = 26
        targetSdk = 34
        versionCode = 16
        versionName = "3.5"

        ndk {
            // Supports 99.9% of Android phones & tablets
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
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
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    // Option A: Real MX-style HW+/SW Engine (4K IMAX, AC3/EAC3/DTS/TrueHD, Dual Audio, Embedded SRT/ASS/PGS)
    implementation("org.videolan.android:libvlc-all:3.6.0")
    // Direct Built-In YouTube Downloader (yt-dlp + FFmpeg bundled inside APK — zero external apps!)
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
}
