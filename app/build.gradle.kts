plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.mykaraoke.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.mykaraoke.app"
        minSdk = 23
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0-simpmusic"
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = false
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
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
                "META-INF/CONTRIBUTORS.md",
                "META-INF/*.md",
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties",
                "DebugProbesKt.bin"
            )
            pickFirsts += setOf(
                "META-INF/kotlin-stdlib*.kotlin_module",
                "META-INF/services/**"
            )
        }
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")

    // SimpMusic library (Innertube + PipePipe + FaradayJS/QuickJS + BravePipe + Lyrics + Spotify)
    implementation(project(":simpmusic"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.material)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Media3 ExoPlayer & SonicAudioProcessor (native playback, vocal cut, pitch/speed)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.datasource.okhttp)

    // OkHttp
    implementation(libs.okhttp)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}

configurations.all {
    resolutionStrategy {
        force(
            "androidx.core:core:1.13.1",
            "androidx.core:core-ktx:1.13.1",
            "androidx.appcompat:appcompat:1.7.0",
            "androidx.appcompat:appcompat-resources:1.7.0",
            "androidx.constraintlayout:constraintlayout:2.1.4",
            "androidx.fragment:fragment:1.5.4",
            "androidx.recyclerview:recyclerview:1.3.2",
            "androidx.viewpager2:viewpager2:1.1.0-beta02",
            "androidx.transition:transition:1.5.0",
            "androidx.activity:activity:1.9.3",
            "androidx.activity:activity-ktx:1.9.3",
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
