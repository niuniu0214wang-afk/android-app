import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.legacy.kapt)
    alias(libs.plugins.hilt)
}

val mattressKeystoreProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

// CI/diagnostic builds can use an isolated output directory so Android Studio's
// background build cannot partially overwrite Hilt/ASM generated classes.
System.getenv("MJ_ISOLATED_APP_BUILD_DIR")?.takeIf { it.isNotBlank() }?.let {
    layout.buildDirectory.set(file(it))
}

android {
    namespace = "com.majia.mjmattress"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.sennixcore.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "1.0.12"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("mattress") {
            storeFile = rootProject.file("mattress.p12")
            storeType = "PKCS12"
            storePassword = mattressKeystoreProperties.getProperty("MATTRESS_STORE_PASSWORD")
            keyAlias = mattressKeystoreProperties.getProperty("MATTRESS_KEY_ALIAS")
            keyPassword = mattressKeystoreProperties.getProperty("MATTRESS_KEY_PASSWORD")
        }
    }

    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            signingConfig = signingConfigs.getByName("mattress")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.okhttp3)
    implementation(libs.okhttp3.logging)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.device)
    implementation(libs.timber)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    kapt(libs.hilt.compiler)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
}

// AGP 9.1.1 can omit two Hilt-generated nested classes while copying the
// hiltJavaCompile output through transformDebugClassesWithAsm. D8 then rejects
// the remaining nest members. Restore the generated classes before dexing.
tasks.matching { it.name == "transformDebugClassesWithAsm" }.configureEach {
    doLast {
        val generatedClasses = layout.buildDirectory.dir(
            "intermediates/classes/debug/hiltJavaCompileDebug/com/majia/mjmattress"
        )
        val transformedClasses = layout.buildDirectory.dir(
            "intermediates/classes/debug/transformDebugClassesWithAsm/dirs/com/majia/mjmattress"
        )
        copy {
            from(generatedClasses)
            into(transformedClasses)
            include(
                "DaggerKApplication_HiltComponents_SingletonC\$ActivityCBuilder.class",
                "DaggerKApplication_HiltComponents_SingletonC\$ActivityCImpl.class",
            )
        }
    }
}
