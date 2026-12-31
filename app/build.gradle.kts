plugins {
    alias(libs.plugins.ksp)
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "org.snoretrace.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "org.snoretrace.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 7
        versionName = "0.7.0-rc1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    androidResources { noCompress += "tflite" }
    sourceSets["androidTest"].assets.directories.add("build/test-fixtures")
}

dependencies {
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.activity.compose)
    implementation(libs.compose.material3)
    implementation(libs.coroutines.android)
    implementation(libs.litert)

    testImplementation(libs.junit)
    androidTestImplementation(composeBom)
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.espresso.core)
}

ksp { arg("room.schemaLocation", file("schemas").absolutePath) }
