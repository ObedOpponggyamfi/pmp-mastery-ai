plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Phones use the two ARM types. CI adds x86_64 for the emulator with -Pabis=x86_64
val abis = (project.findProperty("abis") as String? ?: "arm64-v8a,armeabi-v7a").split(",")

android {
    namespace = "com.pmpmastery.ai"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.pmpmastery.ai"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += abis }
    }
    signingConfigs {
        // A fixed test key, so each new debug build installs over the last one and keeps the learner's data.
        // It is not a release key. Create a private one before publishing on Google Play.
        getByName("debug") { storeFile = file("debug-signing.p12"); storeType = "PKCS12"; storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android" }
    }
    // The release build strips unused code. It keeps the test key so it installs over earlier builds and keeps the learner's data.
    buildTypes { release { isMinifyEnabled = true; isShrinkResources = true; signingConfig = signingConfigs.getByName("debug"); proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true; buildConfig = true }
    packaging {
        resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/LICENSE*", "META-INF/versions/9/OSGI-INF/MANIFEST.MF", "org/bouncycastle/pqc/**")
        jniLibs.useLegacyPackaging = true
    }
    lint { abortOnError = false; checkReleaseBuilds = false }
}

// The on-device model library is built with a newer Kotlin than this project, so its version stamp is not checked.
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17); freeCompilerArgs.add("-Xskip-metadata-version-check") } }

room { schemaDirectory("$projectDir/schemas") }
android { sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas") }

dependencies {
    implementation(project(":engine"))
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons.core)
    implementation(libs.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.coroutines.android)
    implementation(libs.litertlm)
    implementation(libs.pdfbox)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.espresso)
    debugImplementation(libs.compose.ui.test.manifest)
}
