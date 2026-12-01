plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ernify.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ernify.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
        buildConfigField("String", "TMDB_API_KEY", "\"" + (System.getenv("TMDB_API_KEY") ?: rootProject.file("local.properties").takeIf { it.exists() }?.readLines()?.firstOrNull { it.startsWith("tmdb.api.key=") }?.substringAfter("=") ?: "") + "\"")
        buildConfigField("String", "TMDB_API_KEY", "\"" + (System.getenv("TMDB_API_KEY") ?: rootProject.file("local.properties").takeIf { it.exists() }?.readLines()?.firstOrNull { it.startsWith("tmdb.api.key=") }?.substringAfter("=") ?: "") + "\"")
        buildConfigField("String", "TMDB_API_KEY", "\"" + (System.getenv("TMDB_API_KEY") ?: rootProject.file("local.properties").takeIf { it.exists() }?.readLines()?.firstOrNull { it.startsWith("tmdb.api.key=") }?.substringAfter("=") ?: "") + "\"")
        buildConfigField("String", "TMDB_API_KEY", "\"" + (System.getenv("TMDB_API_KEY") ?: rootProject.file("local.properties").takeIf { it.exists() }?.readLines()?.firstOrNull { it.startsWith("tmdb.api.key=") }?.substringAfter("=") ?: "") + "\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.11.00"))
    implementation("androidx.activity:activity-compose:1.12.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
}
