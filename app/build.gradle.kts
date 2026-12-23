plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Environment variable (GitHub Actions) wins over gradle.properties.
fun cfg(name: String): String =
    (System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: (project.findProperty(name) as String?)
        ?: "").trim()

android {
    namespace = "com.jashan.triarch"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jashan.triarch"
        minSdk = 26
        targetSdk = 34
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = "1.0.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"

        buildConfigField("String", "SUPABASE_URL", "\"${cfg("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${cfg("SUPABASE_ANON_KEY")}\"")
        buildConfigField("String", "AUTH_EMAIL_DOMAIN", "\"${cfg("AUTH_EMAIL_DOMAIN").ifBlank { "mailinator.com" }}\"")
    }

    // A fixed key committed to the repo so every build installs *over* the previous one.
    // (This is a hobby app for friends - do not reuse this key for anything serious.)
    signingConfigs {
        create("friends") {
            storeFile = file("friends.jks")
            storePassword = "triarch"
            keyAlias = "triarch"
            keyPassword = "triarch"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("friends")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("friends")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
