import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val isPublicBuild = (project.findProperty("PUBLIC_BUILD") as? String)?.toBoolean() == true
val defaultClientId = if (isPublicBuild) "" else localProps.getProperty("IBROADCAST_CLIENT_ID", "")
val releaseStoreFile = localProps.getProperty("RELEASE_STORE_FILE", "")
val releaseStorePassword = localProps.getProperty("RELEASE_STORE_PASSWORD", "")
val releaseKeyAlias = localProps.getProperty("RELEASE_KEY_ALIAS", "")
val releaseKeyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD", "")

android {
    namespace = "com.ibroadcast.firetv"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ibroadcast.firetv"
        minSdk = 28 // Fire OS 7 (Fire TV Stick 4K Max 1st Gen) & Fire OS 8 (2nd Gen) + Google TV
        targetSdk = 34
        versionCode = 13
        versionName = "1.6.2"

        buildConfigField("String", "DEFAULT_CLIENT_ID", "\"$defaultClientId\"")
    }

    signingConfigs {
        if (releaseStoreFile.isNotBlank() && rootProject.file(releaseStoreFile).exists()) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let {
                signingConfig = it
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            // Required by projectM-TV-core's native crash dumper extraction
            useLegacyPackaging = true
        }
    }
}

dependencies {
    // Compose BOM
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // Networking & JSON
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")

    // Image loading (Album/Artist artwork)
    implementation("io.coil-kt:coil-compose:2.7.0")

    // QR code generation for OAuth 2.0 Device Code TV login
    implementation("com.google.zxing:core:3.5.3")

    // Media3 (ExoPlayer + MediaSession for Fire TV remote playback controls)
    val media3Version = "1.5.1"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-datasource-okhttp:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")

    // projectM 4.2 (real MilkDrop 2 visualizer engine + Cream of the Crop presets, LGPL-2.1)
    implementation(files("libs/projectM-TV-core.aar"))
}
