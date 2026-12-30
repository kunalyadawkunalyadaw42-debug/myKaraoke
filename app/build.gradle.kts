plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.dotmelo.music"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dotmelo.ui"
        minSdk = 23
        targetSdk = 35
        versionCode = 7
        versionName = "1.0.0-ui-only"
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/DEPENDENCIES",
                "DebugProbesKt.bin"
            )
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    // Pure AndroidX UI dependencies only — no song library, no network, no playback backend
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
}

configurations.all {
    resolutionStrategy {
        force(
            "androidx.lifecycle:lifecycle-runtime:2.8.7",
            "androidx.lifecycle:lifecycle-runtime-ktx:2.8.7",
            "androidx.lifecycle:lifecycle-viewmodel:2.8.7",
            "androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7",
            "androidx.lifecycle:lifecycle-viewmodel-savedstate:2.8.7",
            "androidx.lifecycle:lifecycle-process:2.8.7",
            "androidx.lifecycle:lifecycle-livedata:2.8.7",
            "androidx.lifecycle:lifecycle-livedata-core:2.8.7",
            "androidx.lifecycle:lifecycle-runtime-ktx-android:2.8.7",
            "androidx.lifecycle:lifecycle-common:2.8.7",
            "androidx.annotation:annotation:1.10.0",
            "androidx.annotation:annotation-jvm:1.10.0",
            "androidx.annotation:annotation-experimental:1.4.1",
            "androidx.concurrent:concurrent-futures:1.2.0",
            "androidx.startup:startup-runtime:1.2.0",
            "androidx.customview:customview:1.1.0",
            "androidx.drawerlayout:drawerlayout:1.1.1",
            "androidx.emoji2:emoji2-views-helper:1.3.0",
            "androidx.exifinterface:exifinterface:1.3.7",
            "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0",
            "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0",
            "org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.11.0",
            "org.jetbrains.kotlinx:kotlinx-coroutines-bom:1.11.0",
            "org.jetbrains.kotlin:kotlin-stdlib:2.5.0",
            "org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.2.10",
            "org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.2.10",
            "com.google.errorprone:error_prone_annotations:2.38.0",
            "com.google.guava:listenablefuture:9999.0-empty-to-avoid-conflict-with-guava",
            "androidx.collection:collection:1.4.4",
            "androidx.collection:collection-jvm:1.4.4",
            "androidx.arch.core:core-common:2.2.0",
            "androidx.arch.core:core-runtime:2.2.0"
        )
    }
}