plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.eliane.v2"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.eliane.v2" // distinto da Eliane original: instala ao lado
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-fase1"
        ndk { abiFilters += "arm64-v8a" }
    }
    // Host OpenCode embarcado: executavel ELF renomeado lib*.so em jniLibs,
    // extraido para nativeLibraryDir (unico local executavel com W^X/targetSdk>=29).
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
    // org.json do Android e stub em teste unitario local; usar a lib real.
    testImplementation("org.json:json:20240303")
}
