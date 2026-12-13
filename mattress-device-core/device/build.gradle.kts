plugins {
    alias(libs.plugins.android.library)
}

group = "com.mattress.device"
version = "0.1.0"

android {
    namespace = "com.mattress.device"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":protocol"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.paho.mqtt)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.core)
}
