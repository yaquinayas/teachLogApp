plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "co.edu.unicauca.teachlog"
    compileSdk = 37

    flavorDimensions += "environment"

    defaultConfig {
        applicationId = "co.edu.unicauca.teachlog"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    productFlavors {
        create("dev") {
            dimension = "environment"
            val localServicesHost = providers.gradleProperty("LOCAL_SERVICES_HOST")
                .orElse("192.168.1.5")
                .get()
            val wearableBaseUrl = providers.gradleProperty("WEARABLE_BASE_URL")
                .orElse("http://$localServicesHost:8084/")
                .get()

            buildConfigField("String", "ENVIRONMENT", "\"DEV\"")
            buildConfigField("String", "LOCAL_SERVICES_HOST", "\"$localServicesHost\"")
            buildConfigField("String", "AUTH_BASE_URL", "\"http://$localServicesHost:8080/\"")
            buildConfigField("String", "FORMS_BASE_URL", "\"http://$localServicesHost:8081/\"")
            buildConfigField("String", "TRACKING_BASE_URL", "\"http://$localServicesHost:8082/\"")
            buildConfigField("String", "WEARABLE_BASE_URL", "\"$wearableBaseUrl\"")
        }

        create("prod") {
            dimension = "environment"
            buildConfigField("String", "ENVIRONMENT", "\"PROD\"")
            buildConfigField("String", "LOCAL_SERVICES_HOST", "\"\"")
            buildConfigField(
                "String",
                "AUTH_BASE_URL",
                "\"https://authservice-345918349432.us-central1.run.app/\"",
            )
            buildConfigField(
                "String",
                "FORMS_BASE_URL",
                "\"https://formservice-345918349432.europe-west1.run.app/\"",
            )
            buildConfigField(
                "String",
                "TRACKING_BASE_URL",
                "\"https://v2-activitytrack-345918349432.us-central1.run.app/\"",
            )
            buildConfigField(
                "String",
                "WEARABLE_BASE_URL",
                "\"https://wearableservice-345918349432.us-central1.run.app/\"",
            )
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.health.connect.client)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // HTTP
    implementation("com.squareup.retrofit2:retrofit:2.9.0")

    // JSON
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")

    // Convertidor Retrofit + Kotlinx
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:0.8.0")

    // OkHttp
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Logging (solo dev)
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.datastore:datastore-preferences:1.2.1")

    val nav_version = "2.9.7"

    // Jetpack Compose integration
    implementation("androidx.navigation:navigation-compose:$nav_version")

    // Views/Fragments integration
    implementation("androidx.navigation:navigation-fragment:$nav_version")
    implementation("androidx.navigation:navigation-ui:$nav_version")

    // Feature module support for Fragments
    implementation("androidx.navigation:navigation-dynamic-features-fragment:$nav_version")

    // Testing Navigation
    androidTestImplementation("androidx.navigation:navigation-testing:$nav_version")

    // JSON serialization library, works with the Kotlin serialization plugin
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}
