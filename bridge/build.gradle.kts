import java.util.Base64
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.tumbil.bridge"
    compileSdk = 36

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.tumbil.bridge"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        create("stable") {
            val encoded = System.getenv("TUMBIL_KEYSTORE_B64")
            if (!encoded.isNullOrBlank()) {
                val keystore = layout.buildDirectory.file("keystore/tumbil.jks").get().asFile
                keystore.parentFile?.mkdirs()
                keystore.writeBytes(Base64.getDecoder().decode(encoded))
                storeFile = keystore
                storePassword = System.getenv("TUMBIL_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TUMBIL_KEY_ALIAS") ?: "tumbil"
                keyPassword = System.getenv("TUMBIL_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            if (!System.getenv("TUMBIL_KEYSTORE_B64").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
        release {
            isMinifyEnabled = false
            if (!System.getenv("TUMBIL_KEYSTORE_B64").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    compileOnly(libs.libxposed.api)
    implementation(project(":core"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.datetime)
}
