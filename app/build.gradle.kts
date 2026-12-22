plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.trailpack.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.trailpack.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Weather API config. Open-Meteo is free and does not need an API key.
        buildConfigField("String", "WEATHER_BASE_URL", "\"https://api.open-meteo.com/\"")
        buildConfigField("String", "WEATHER_TIMEZONE", "\"Asia/Kuala_Lumpur\"")

        // Address search for pickup places (OpenStreetMap Nominatim, free, no API key)
        buildConfigField("String", "GEOCODER_BASE_URL", "\"https://nominatim.openstreetmap.org/\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// Room writes each database version's schema here (needed for migrations)
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // LiveData + ViewModel
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // WorkManager for the return reminder
    implementation(libs.androidx.work.runtime.ktx)

    // Retrofit for the weather API
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging)

    // OpenStreetMap for pickup locations and the nearby map
    implementation(libs.osmdroid)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
}
