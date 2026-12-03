
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.otwin"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.otwin"
        minSdk = 24
        targetSdk = 37

        versionCode = 1
        versionName = "1.0"

        buildConfigField(
            "String",
            "PAYMENT_BACKEND_BASE_URL",
            "\"https://api.otw.in\""
        )

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf(
                    "androidx.**",
                    "kotlin.**",
                    "kotlinx.**"
                )
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        viewBinding = true
        buildConfig = true
    }
}

dependencies {

    // ==========================================
    // ANDROID JETPACK COMPOSE
    // ==========================================

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.activity.ktx)

    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)

    // ==========================================
    // FIREBASE BOM
    // ==========================================

    implementation(platform("com.google.firebase:firebase-bom:33.9.0"))

    // Firebase Authentication
    implementation("com.google.firebase:firebase-auth")

    // Firebase Firestore
    implementation("com.google.firebase:firebase-firestore")

    // Firebase Storage
    implementation("com.google.firebase:firebase-storage")

    // Firebase Cloud Messaging
    implementation("com.google.firebase:firebase-messaging")

    // Firebase Realtime Database
    implementation("com.google.firebase:firebase-database")

    // ==========================================
    // GOOGLE AUTHENTICATION
    // ==========================================

    implementation("com.google.android.gms:play-services-auth:21.2.0")

    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")

    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // ==========================================
    // NETWORKING & API
    // ==========================================

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-moshi:2.11.0")

    implementation("com.squareup.moshi:moshi-kotlin:1.15.2")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // ==========================================
    // IMAGE LOADING
    // ==========================================

    implementation("io.coil-kt:coil:2.7.0")

    // ==========================================
    // QR CODE
    // ==========================================

    implementation("com.google.zxing:core:3.5.4")

    // ==========================================
    // ANDROID UI & COMPONENTS
    // ==========================================

    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)

    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.2.0")

    // ==========================================
    // DATA STORAGE
    // ==========================================

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // ==========================================
    // LIFECYCLE
    // ==========================================

    implementation(libs.androidx.lifecycle.runtime.ktx)

    // ==========================================
    // MATERIAL DESIGN
    // ==========================================

    implementation(libs.material)

    // ==========================================
    // UNIT TESTING
    // ==========================================

    testImplementation(libs.junit)

    // ==========================================
    // ANDROID TESTING
    // ==========================================

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    // ==========================================
    // DEBUG TOOLS
    // ==========================================

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
