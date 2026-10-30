import java.util.Properties

plugins {
    id("com.google.gms.google-services")
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val ayooLocalProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

val ayooIntegrationProperties = Properties().apply {
    val file = rootProject.file("ayoo-integrations.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun ayooProperty(name: String, fallback: String): String =
    ayooIntegrationProperties.getProperty(name)
        ?: ayooLocalProperties.getProperty(name)
        ?: System.getenv(name)
        ?: fallback

val ayooOnlineApiBaseUrl = ayooProperty("AYOO_API_BASE_URL", "https://ayooph.8remixes.com/api/v1/")
val ayooGoogleWebClientId = ayooProperty("GOOGLE_OAUTH_WEB_CLIENT_ID", "11955389253-7rv4e0bhetvsh06ck250qoij7drival3.apps.googleusercontent.com")
val ayooGoogleMapsApiKey = ayooProperty("GOOGLE_MAPS_API_KEY", "")

android {
    namespace = "com.jcdevstudio.ayooriderapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jcdevstudio.ayooriderapp.ui"
        minSdk = 24
        targetSdk = 36
        versionCode = 23
        versionName = "1.19"
        buildConfigField("String", "GOOGLE_OAUTH_WEB_CLIENT_ID", "\"$ayooGoogleWebClientId\"")
        manifestPlaceholders["GOOGLE_MAPS_API_KEY"] = ayooGoogleMapsApiKey
        buildConfigField("String", "GOOGLE_MAPS_API_KEY", "\"$ayooGoogleMapsApiKey\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "APP_ENV", "\"production\"")
            buildConfigField("String", "API_BASE_URL", "\"$ayooOnlineApiBaseUrl\"")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "APP_ENV", "\"production\"")
            buildConfigField("String", "API_BASE_URL", "\"$ayooOnlineApiBaseUrl\"")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    splits {
        abi {
            // Package all supported device architectures in one APK.
            isEnable = false
        }
    }
}

dependencies {
    implementation("com.google.android.play:app-update:2.1.0")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("io.github.webrtc-sdk:android:144.7559.15")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.libraries.navigation:navigation:7.6.0")
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.mlkit:face-detection:16.1.7")
    implementation("com.google.ai.edge.litert:litert:1.4.0")
    implementation("com.google.firebase:firebase-messaging:24.1.0")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.0.3")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

tasks.named<Delete>("clean") {
    delete(layout.buildDirectory)
    setFollowSymlinks(false)
    doLast {
        val buildDir = layout.buildDirectory.get().asFile
        if (buildDir.exists()) {
            try {
                buildDir.deleteRecursively()
            } catch (e: Exception) {
                logger.warn("Could not completely delete build directory due to file locks: ${e.message}")
            }
        }
    }
}
