plugins {
    alias(libs.plugins.hilt)
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}
android {
    namespace = "com.unscroll.app"
    compileSdk = 36
    defaultConfig { testInstrumentationRunner = "com.unscroll.app.OverlaySmokeTest"; applicationId = "com.unscroll.app"; minSdk = 28; targetSdk = 36; versionCode = 1; versionName = "0.1.0" }
    buildFeatures { compose = true; aidl = true }
    buildToolsVersion = "36.0.0"
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        create("performance") {
            initWith(getByName("release"))
            isDebuggable=false
            isMinifyEnabled=true
            isShrinkResources=true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig=signingConfigs.getByName("debug")
            matchingFallbacks+=listOf("release")
        }
    }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
    implementation(libs.hilt.android); ksp(libs.hilt.compiler)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui); implementation(libs.compose.preview); debugImplementation(libs.compose.tooling)
    implementation(libs.material3); implementation(libs.icons); implementation(libs.activity)
    implementation(libs.lifecycle); implementation(libs.viewmodel); implementation(libs.navigation)
    implementation(libs.room.runtime); implementation(libs.room.ktx); ksp(libs.room.compiler)
    implementation(libs.datastore); implementation(libs.coroutines)
    implementation(libs.shizuku.api); implementation(libs.shizuku.provider)
    testImplementation(libs.junit)
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
