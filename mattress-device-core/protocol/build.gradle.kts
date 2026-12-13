plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "com.mattress.device"
version = "0.1.0"

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
}

tasks.test {
    useJUnit()
}

dependencies {
    testImplementation(libs.junit)
}
