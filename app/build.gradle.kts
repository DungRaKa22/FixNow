import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

val geminiApiKey = localProperties.getProperty("GEMINI_API_KEY") ?: (project.findProperty("GEMINI_API_KEY") as? String) ?: ""
val openaiApiKey = localProperties.getProperty("OPENAI_API_KEY") ?: (project.findProperty("OPENAI_API_KEY") as? String) ?: ""
val cloudinaryCloudName = localProperties.getProperty("CLOUDINARY_CLOUD_NAME") ?: (project.findProperty("CLOUDINARY_CLOUD_NAME") as? String) ?: "fixnow"
val cloudinaryUploadPreset = localProperties.getProperty("CLOUDINARY_UPLOAD_PRESET") ?: (project.findProperty("CLOUDINARY_UPLOAD_PRESET") as? String) ?: "fixnow_unsigned"
val googleWebClientId = localProperties.getProperty("GOOGLE_WEB_CLIENT_ID") ?: (project.findProperty("GOOGLE_WEB_CLIENT_ID") as? String) ?: ""
val releaseStoreFilePath = localProperties.getProperty("RELEASE_STORE_FILE") ?: ""
val releaseStorePassword = localProperties.getProperty("RELEASE_STORE_PASSWORD") ?: ""
val releaseKeyAlias = localProperties.getProperty("RELEASE_KEY_ALIAS") ?: ""
val releaseKeyPassword = localProperties.getProperty("RELEASE_KEY_PASSWORD") ?: ""
val hasReleaseSigning = releaseStoreFilePath.isNotBlank() && rootProject.file(releaseStoreFilePath).exists()

android {
    namespace = "com.fixnow.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.fixnow.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiApiKey\"")
        buildConfigField("String", "OPENAI_API_KEY", "\"$openaiApiKey\"")
        buildConfigField("String", "CLOUDINARY_CLOUD_NAME", "\"$cloudinaryCloudName\"")
        buildConfigField("String", "CLOUDINARY_UPLOAD_PRESET", "\"$cloudinaryUploadPreset\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFilePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        viewBinding = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    // AndroidX & Material
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation(libs.activity.ktx)
    implementation(libs.core.splashscreen)

    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime:2.8.7")
    implementation("androidx.lifecycle:lifecycle-common-java8:2.8.7")

    // Firebase (BOM 33.5.1) & Google Sign-In Credential Manager
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation(libs.credentials)
    implementation(libs.credentials.play.services.auth)
    implementation(libs.googleid)

    // GeoFire & Location
    implementation("com.firebase:geofire-android-common:3.2.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // OpenStreetMap (osmdroid)
    implementation("org.osmdroid:osmdroid-android:6.1.18")

    // Media & Image loading
    implementation("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")

    // Cloudinary
    implementation("com.cloudinary:cloudinary-android:2.8.0")

    // Network & JSON
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")

    // Room Database
    implementation("androidx.room:room-runtime:2.6.1")
    annotationProcessor("androidx.room:room-compiler:2.6.1")

    // Testing
    testImplementation(libs.junit)
    testImplementation("androidx.arch.core:core-testing:2.2.0")
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-intents:3.7.0")
}
