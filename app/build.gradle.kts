plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// One ABI for a normal build, or a comma-separated list for a universal APK:
//   ./gradlew :app:assembleRelease -PgeckoAbi=armeabi-v7a,arm64-v8a
val geckoAbis: List<String> = ((findProperty("geckoAbi") as String?) ?: "armeabi-v7a")
    .split(",")
    .map { it.trim() }
    .filter { it.isNotEmpty() }

android {
    namespace = "com.watchbrowser"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.watchbrowser"
        minSdk = 30
        targetSdk = 34
        versionCode = 2
        versionName = "1.0.1"
        vectorDrawables.useSupportLibrary = true
        ndk {
            // The physical watch is 32-bit ARM; x86_64 is only used for emulator smoke tests.
            abiFilters += geckoAbis
        }
    }

    buildTypes {
        release {
            // R8 is enabled by default. Pass -Pminify=false for a release APK
            // without shrinking when a native library misbehaves under R8.
            isMinifyEnabled = (findProperty("minify") as String?)?.toBoolean() ?: true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.wear.compose:compose-material:1.4.0")
    implementation("androidx.wear.compose:compose-foundation:1.4.0")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    val geckoVersion = "140.0.20250630155423"
    if (geckoAbis.size == 1) {
        implementation("org.mozilla.geckoview:geckoview-${geckoAbis[0]}:$geckoVersion") {
            exclude(group = "org.mozilla.geckoview", module = "geckoview-exoplayer2")
        }
    } else {
        // The "geckoview" artifact has native code for every ABI; abiFilters above
        // keeps only the ones requested in -PgeckoAbi.
        implementation("org.mozilla.geckoview:geckoview:$geckoVersion") {
            exclude(group = "org.mozilla.geckoview", module = "geckoview-exoplayer2")
        }
    }

    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")
}
