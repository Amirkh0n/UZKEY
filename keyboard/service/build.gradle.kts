plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "uz.ozkey.keyboard.service"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":keyboard:engine"))
    implementation(libs.hilt.android)
    implementation(libs.androidx.emojipicker)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit)
}
