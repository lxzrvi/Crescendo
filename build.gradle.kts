// Top-level build file
plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9 compiles Kotlin itself (built-in Kotlin). Declaring KGP here pins the Kotlin version
    // (2.5.x) used by AGP's built-in Kotlin support so Kotlin-2.5-built libraries resolve.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.services) apply false
}
