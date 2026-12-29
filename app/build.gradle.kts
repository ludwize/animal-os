plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val keystorePath: String? = System.getenv("KP_KEYSTORE_FILE")
val keystorePassword: String? = System.getenv("KP_KEYSTORE_PASSWORD")
// Separate Play upload key (signing/upload.jks.enc). Play App Signing re-signs the app, so this key only proves uploads.
val uploadKeystorePath: String? = System.getenv("KP_UPLOAD_KEYSTORE_FILE")
val uploadKeystorePassword: String? = System.getenv("KP_UPLOAD_PASSWORD")
val buildNumber: Int = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
val repoSlug: String = System.getenv("GITHUB_REPOSITORY") ?: "ludwize/animal-os"

android {
    namespace = "com.ludwize.animalcare"
    compileSdk = 36

    defaultConfig {
        // Never change applicationId: the in-app updater and local data depend on it.
        applicationId = "com.ludwize.animalcare"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
        buildConfigField("int", "BUILD_NUMBER", "$buildNumber")
    }

    signingConfigs {
        create("release") {
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = "animalos"
                keyPassword = keystorePassword
            }
        }
        create("upload") {
            if (uploadKeystorePath != null) {
                storeFile = file(uploadKeystorePath)
                storePassword = uploadKeystorePassword
                keyAlias = "upload"
                keyPassword = uploadKeystorePassword
            }
        }
    }


    // "github": sideloaded APK with self-update from GitHub Releases.
    // "play": Google Play build (AAB), no self-update, no INTERNET / REQUEST_INSTALL_PACKAGES.
    // "github" keeps com.ludwize.animalcare so the sideloaded install updates in place and keeps its data.
    flavorDimensions += "dist"
    productFlavors {
        create("github") {
            dimension = "dist"
            buildConfigField("String", "GITHUB_REPO", "\"$repoSlug\"")
            signingConfig = if (keystorePath != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
        create("play") {
            dimension = "dist"
            // Final Play package ID (Dec 22 2026). Can never change after the first Play upload.
            applicationId = "net.kravos.sharo"
            // Play signs with its own upload key when CI has it (Play App Signing re-signs for users);
            // otherwise it falls back to the release key, and CI prints a warning.
            signingConfig = when {
                uploadKeystorePath != null -> signingConfigs.getByName("upload")
                keystorePath != null -> signingConfigs.getByName("release")
                else -> signingConfigs.getByName("debug")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // signing is set per flavor (github: release key, play: upload key)
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    "githubImplementation"("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}
