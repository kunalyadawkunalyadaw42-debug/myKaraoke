plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.maxrave.simpmusic.engine"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging {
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
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")

    // Kotlin & Coroutines & Serialization
    api("org.jetbrains.kotlin:kotlin-stdlib:2.5.0")
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.5.0")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-protobuf:1.13.0")
    api("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")

    // Ktor 3.6.2 (SimpMusic exact version for Kotlin 2.5.0)
    val ktor = "3.6.2"
    api("io.ktor:ktor-client-core:$ktor")
    implementation("io.ktor:ktor-client-cio:$ktor")
    implementation("io.ktor:ktor-client-okhttp:$ktor")
    implementation("io.ktor:ktor-client-encoding:$ktor")
    implementation("io.ktor:ktor-client-content-negotiation:$ktor")
    implementation("io.ktor:ktor-client-logging:$ktor")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktor")
    implementation("io.ktor:ktor-serialization-kotlinx-xml:$ktor")
    implementation("io.ktor:ktor-serialization-kotlinx-protobuf:$ktor")

    // OkHttp + DoH + Okio + Brotli + Gson
    api("com.squareup.okhttp3:okhttp:5.5.1")
    api("com.squareup.okhttp3:okhttp-dnsoverhttps:5.5.1")
    api("com.squareup.okio:okio:3.18.2")
    implementation("org.brotli:dec:0.1.2")
    implementation("com.google.code.gson:gson:2.13.1")

    // HTML / YAML / TOTP
    implementation("com.mohamedrejeb.ksoup:ksoup-html:0.6.0")
    implementation("com.mohamedrejeb.ksoup:ksoup-entities:0.6.0")
    implementation("com.charleskorn.kaml:kaml:0.85.0")
    implementation("dev.turingcomplete:kotlin-onetimepassword:2.4.1")

    // SimpMusic multi-tier YouTube extraction (PipePipe + BravePipe + QuickJS Faraday cipher decoder)
    implementation("io.github.dokar3:quickjs-kt:1.1.3")
    implementation("com.github.maxrave-dev:PipePipeExtractor:78e6f0d162") {
        exclude(group = "com.google.protobuf", module = "protobuf-java")
    }
    implementation("com.github.maxrave-dev:BravePipeExtractor:405cae1209") {
        exclude(group = "com.google.protobuf", module = "protobuf-java")
    }

    // Lyrics romanization (Japanese & Chinese)
    implementation("com.atilika.kuromoji:kuromoji-ipadic:0.9.0")
    implementation("com.belerweb:pinyin4j:2.5.1")
}

configurations.all {
    exclude(group = "com.google.protobuf", module = "protobuf-java")
}
