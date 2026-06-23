plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

android {
    namespace = "com.chaijunction.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.chaijunction.app"
        minSdk = 21
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }

        // Room schema export (spec Section 2.2: exportSchema = true).
        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
            arg("room.incremental", "true")
        }
    }

    buildTypes {
        release {
            // Spec Phase 9 / T1-5 + T1-7: enable R8 minify and resource shrinking for release
            // builds to keep the APK under the 20 MB limit and protect against keep-rule
            // regressions for Room / Hilt / Vico / Drive API models.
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
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        // AGP 8.x: BuildConfig is opt-in. Needed so Timber can gate on BuildConfig.DEBUG.
        buildConfig = true
    }
    composeOptions {
        // Must match the Kotlin version pinned in the root build.gradle.kts (1.9.22 -> 1.5.8).
        kotlinCompilerExtensionVersion = "1.5.8"
    }
    packaging {
        resources {
            // Drive REST + google-api-client pull in overlapping META-INF files; dedupe.
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE"
            excludes += "/META-INF/LICENSE.txt"
            excludes += "/META-INF/license.txt"
            excludes += "/META-INF/NOTICE"
            excludes += "/META-INF/NOTICE.txt"
            excludes += "/META-INF/notice.txt"
            excludes += "/META-INF/ASL2.0"
            excludes += "/META-INF/*.kotlin_module"
        }
    }
}

dependencies {
    // ---- Spec Section 1.2: Core ----
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")

    // ---- Spec Section 1.2: Compose BOM ----
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    // Filled icons like History, Receipt, AddShoppingCart, Image live in the extended set (not
    // material-icons-core). Without this dependency those imports fail to compile.
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.navigation:navigation-compose:2.7.6")

    // ---- Spec Section 1.2: Room ----
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // ---- Spec Section 1.2: Hilt ----
    implementation("com.google.dagger:hilt-android:2.50")
    ksp("com.google.dagger:hilt-compiler:2.50")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

    // ---- Spec Section 1.2: Vico Charts ----
    implementation("com.patrykandpatrick.vico:compose-m3:1.13.1")

    // ---- Spec Section 1.2: WorkManager ----
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    // hilt-work bumped 1.1.0 → 1.2.0 because the project uses KSP (not kapt) and the KSP processor
    // for @HiltWorker annotation only ships in 1.2+. See Phase 6 / BK1-3.
    implementation("androidx.hilt:hilt-work:1.2.0")
    ksp("androidx.hilt:hilt-compiler:1.2.0")

    // ---- Spec Section 1.2: Coil ----
    implementation("io.coil-kt:coil-compose:2.5.0")

    // ---- Spec Section 1.2: Google Drive + Auth ----
    implementation("com.google.android.gms:play-services-auth:21.0.0")
    implementation("com.google.api-client:google-api-client-android:2.2.0")
    implementation("com.google.apis:google-api-services-drive:v3-rev20231128-2.0.0")

    // ---- Spec Section 1.2: Timber ----
    implementation("com.jakewharton.timber:timber:5.0.1")

    // ---- Spec Section 1.2: Coroutines ----
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // ---- Compose dev-only tooling (carried over from P0-1, not part of spec list) ----
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // ---- Local unit tests (required by D1-8 "Unit test passes for each function") ----
    testImplementation("junit:junit:4.13.2")
}
