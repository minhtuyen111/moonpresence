plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val discordAppId = (project.findProperty("DISCORD_APP_ID") as String).trim()

android {
    namespace = "com.example.moonpresence"
    compileSdk = 34
    ndkVersion = "26.1.10909125"

    defaultConfig {
        applicationId = "com.example.moonpresence"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        buildConfigField("long", "APP_ID", "${discordAppId}L")
        manifestPlaceholders["discordScheme"] = "discord-$discordAppId"
    }

    buildFeatures { buildConfig = true }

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
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(files("libs/discord_partner_sdk.aar"))
}
