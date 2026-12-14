import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val ghRunNumber = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toIntOrNull()
val computedVersionCode = providers.environmentVariable("AURORA_VERSION_CODE").orNull?.toIntOrNull()
    ?: if (ghRunNumber != null) 100 + ghRunNumber else 200
val computedVersionName = providers.environmentVariable("AURORA_VERSION_NAME").orNull?.takeIf { it.isNotBlank() }
    ?: if (ghRunNumber != null) {
        if (ghRunNumber >= 100) "1.4.${ghRunNumber - 100}" else "1.3.$ghRunNumber"
    } else "1.4.0"
val ghRepository = providers.environmentVariable("GITHUB_REPOSITORY").orNull ?: "DefinitelynotRylix/Aurora-Notes"

base {
    archivesName.set("Aurora Notes")
}

android {
    namespace = "com.aurora.notes"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.aurora.notes"
        minSdk = 26
        targetSdk = 37
        versionCode = computedVersionCode
        versionName = computedVersionName

        buildConfigField("String", "GITHUB_REPO", "\"$ghRepository\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val keystorePass = providers.environmentVariable("AURORA_KEYSTORE_PASS").orNull ?: "AuroraNotes2026!"
            storeFile = layout.projectDirectory.file("signing/aurora-release.p12").asFile
            storeType = "PKCS12"
            storePassword = keystorePass
            keyAlias = "aurora_release"
            keyPassword = keystorePass
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
            enableV4Signing = false
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("release")
        }
        release {
            isDebuggable = false
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            keepDebugSymbols += "**/libandroidx.graphics.path.so"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.input.motionprediction)

    // Room SQLite Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Android Biometric Auth
    implementation(libs.androidx.biometric)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.gson)
}
