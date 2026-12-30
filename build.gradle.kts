// Top-level build file (UI-only DotMelo Home Design)
buildscript {
    configurations.classpath {
        resolutionStrategy {
            force("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
        }
    }
}
plugins {
    alias(libs.plugins.android.application) apply false
}