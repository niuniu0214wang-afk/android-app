plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "com.mattress.device"
version = "0.1.0"

kotlin {
    jvmToolchain(17)
}

tasks.test {
    useJUnit()
}

dependencies {
    testImplementation(libs.junit)
}
