plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.ptsinganos.pokeinventory.imaging"
    compileSdk {
        val (major, minor) = libs.versions.compileSdk.get().split(".").map(String::toInt)
        version = release(major) { minorApiLevel = minor }
    }

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.opencv)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
