
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.hridoyksa.halkaboroloxrpc"
    compileSdk = 35
    ndkVersion = "27.0.12077973"

    defaultConfig {
        applicationId = "com.hridoyksa.halkaboroloxrpc"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.1"
    }

    buildFeatures {
        prefab = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(files("libs/discord_partner_sdk.aar"))
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.core:core:1.15.0")
}
