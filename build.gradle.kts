plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.spotless)
}

spotless {
    kotlin {
        target("*/src/**/*.kt", "core/*/src/**/*.kt", "data/*/src/**/*.kt", "feature/*/src/**/*.kt")
        ktlint(libs.versions.ktlint.get())
    }
    kotlinGradle {
        target(
            "*.gradle.kts",
            "*/*.gradle.kts",
            "core/*/*.gradle.kts",
            "data/*/*.gradle.kts",
            "feature/*/*.gradle.kts"
        )
        ktlint(libs.versions.ktlint.get())
    }
}
