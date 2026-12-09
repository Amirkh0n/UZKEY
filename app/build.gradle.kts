plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "uz.ozkey.app"
    // Compose 1.13 requires API 37.1 to compile; targetSdk stays independent.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "uz.ozkey.app"
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 10
        versionName = "0.9.1"
    }

    // The release key is never in the repository: it comes from the environment.
    val keystore = providers.environmentVariable("OZKEY_KEYSTORE").orNull
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = providers.environmentVariable("OZKEY_STORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("OZKEY_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("OZKEY_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            // CI smoke test only: lets the minified build be installed on an emulator.
            val smoke = providers.gradleProperty("smokeSign").isPresent
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug").takeIf { smoke }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

// Checks every Hilt binding at compile time, including ones no screen injects yet.
ksp {
    arg("dagger.fullBindingGraphValidation", "ERROR")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:datastore"))
    implementation(project(":core:database"))
    implementation(project(":core:design"))
    implementation(project(":data"))
    implementation(project(":keyboard:engine"))
    implementation(project(":keyboard:service"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.androidx.activity.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
