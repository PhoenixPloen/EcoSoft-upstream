// Top-level build file. Kotlin is provided by AGP's built-in Kotlin support, so
// no org.jetbrains.kotlin.android plugin is applied here (see plan/D1-T2).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.compose.compiler) apply false
    id("com.google.android.libraries.mapsplatform.secrets-gradle-plugin") version "2.0.1" apply false
}
