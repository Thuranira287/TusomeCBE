import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "co.tusome.cbe.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "co.tusome.cbe"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-pilot"

        val localProperties = Properties()
        val localPropertiesFile = rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            localProperties.load(FileInputStream(localPropertiesFile))
        }

        val backendUrl = project.findProperty("TUTOR_BACKEND_BASE_URL") as? String
            ?: localProperties.getProperty("tutor.backend.base.url")
            ?: localProperties.getProperty("TUTOR_BACKEND_BASE_URL")
            ?: ""

        val contentUrl = project.findProperty("CONTENT_BASE_URL") as? String
            ?: localProperties.getProperty("content.base.url")
            ?: localProperties.getProperty("CONTENT_BASE_URL")
            ?: "https://REPLACE-WITH-YOUR-ORG.github.io/tusome-cbe"

        buildConfigField("String", "TUTOR_BACKEND_BASE_URL", "\"$backendUrl\"")
        buildConfigField("String", "CONTENT_BASE_URL", "\"$contentUrl\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":shared"))
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
}
