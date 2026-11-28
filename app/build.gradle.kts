plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Published HTTPS is configured in gradle.properties; local builds may override it.
val publishedApiUrl = providers.gradleProperty("safework.apiUrl").orElse("")
val localApiUrl = providers.gradleProperty("safework.localApiUrl").orElse(
    publishedApiUrl.map { it.ifBlank { "http://127.0.0.1:18086/" } })
fun quoted(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
val firebaseResources = mapOf("google_app_id" to "safework.firebase.appId", "google_api_key" to "safework.firebase.apiKey",
    "gcm_defaultSenderId" to "safework.firebase.senderId", "project_id" to "safework.firebase.projectId")
val firebaseValues = firebaseResources.mapValues { providers.gradleProperty(it.value).orNull.orEmpty() }
val firebaseConfigured = firebaseValues.values.all { it.isNotBlank() }

android {
    namespace = "com.nexorape.safework"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nexorape.safework"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("boolean", "FIREBASE_CONFIGURED", firebaseConfigured.toString())
        if (firebaseConfigured) firebaseValues.forEach { (name, value) -> resValue("string", name, value) }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    buildTypes {
        debug { buildConfigField("String", "API_URL", quoted(localApiUrl.get())) }
        release { buildConfigField("String", "API_URL", quoted(publishedApiUrl.get())) }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:34.19.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation(project(":business"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.gson)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}
