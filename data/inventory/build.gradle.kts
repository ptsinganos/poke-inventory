plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.ptsinganos.pokeinventory.data.inventory"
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
    implementation(project(":domain"))
    implementation(project(":core:database"))
    implementation(libs.room.ktx)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
