plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.alejandrokiriatos.radarcomercial"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.alejandrokiriatos.radarcomercial"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.2.0-local-preview"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isReturnDefaultValues = true }
}
dependencies {
    implementation("com.google.mlkit:text-recognition:16.0.1")
    testImplementation("junit:junit:4.13.2")
}
