import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH")

android {
    namespace = "com.example.comnhalacanh"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.comnhalacanh"
        minSdk = 24
        targetSdk = 37
        versionCode = providers
            .gradleProperty("appVersionCode")
            .map { it.toInt() }
            .getOrElse(1)

        versionName = providers
            .gradleProperty("appVersionName")
            .getOrElse("0.0.0-dev")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val configuredBaseUrl = (project.findProperty("API_BASE_URL") as String?)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { if (it.endsWith("/")) it else "$it/" }
            ?: "https://api.hdatuan.dev/"
        val apiOrigin = URI(configuredBaseUrl)
        require(apiOrigin.scheme in setOf("https", "http") && apiOrigin.host != null &&
            apiOrigin.rawUserInfo == null && apiOrigin.rawQuery == null && apiOrigin.rawFragment == null &&
            apiOrigin.rawPath == "/") { "API_BASE_URL must be an HTTP(S) origin without credentials, query or fragment" }
        buildConfigField("String", "API_BASE_URL", "\"$configuredBaseUrl\"")

        val googleWebClientId = providers.gradleProperty("GOOGLE_WEB_CLIENT_ID").get().trim()
        require(Regex("[0-9]+-[A-Za-z0-9_-]+\\.apps\\.googleusercontent\\.com").matches(googleWebClientId)) {
            "GOOGLE_WEB_CLIENT_ID must be an OAuth Web client ID from Google Cloud"
        }
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    }

    signingConfigs {
        if (keystorePath != null) {
            create("ciRelease") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
            if (keystorePath != null) {
                signingConfig = signingConfigs.getByName("ciRelease")
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.retrofit.moshi)
    implementation(libs.moshi.kotlin)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.okhttp.mockwebserver)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
