plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.ptsinganos.pokeinventory.camera"
    compileSdk {
        val (major, minor) = libs.versions.compileSdk.get().split(".").map(String::toInt)
        version = release(major) { minorApiLevel = minor }
    }
    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    testImplementation(libs.junit)
}
