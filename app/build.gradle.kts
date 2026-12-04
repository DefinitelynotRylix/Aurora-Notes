import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val persistentKeystoreFile = rootProject.layout.projectDirectory.file("debug.keystore").asFile
val encodedKeystoreFile = layout.projectDirectory.file("signing/debug.keystore.b64")
if ((!persistentKeystoreFile.exists() || persistentKeystoreFile.length() == 0L) && encodedKeystoreFile.asFile.exists()) {
    val cleanBase64 = providers.fileContents(encodedKeystoreFile).asText.orNull
        ?.replace("\\s".toRegex(), "")
    if (!cleanBase64.isNullOrEmpty()) {
        persistentKeystoreFile.writeBytes(Base64.getDecoder().decode(cleanBase64))
    }
}

val releaseKeystoreFile = rootProject.layout.projectDirectory.file("release.keystore").asFile
if (!releaseKeystoreFile.exists() || releaseKeystoreFile.length() == 0L) {
    try {
        val process = ProcessBuilder(
            "keytool", "-genkey", "-v",
            "-keystore", releaseKeystoreFile.absolutePath,
            "-storepass", "AuroraNotes2026!",
            "-alias", "auroranoteskey",
            "-keypass", "AuroraNotes2026!",
            "-keyalg", "RSA",
            "-keysize", "2048",
            "-validity", "10000",
            "-dname", "CN=Aurora Notes, O=Aurora, C=US"
        ).start()
        process.waitFor()
    } catch (_: Exception) {}
}

val ghRunNumber = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toIntOrNull()
val computedVersionCode = if (ghRunNumber != null) 100 + ghRunNumber else 100
val computedVersionName = if (ghRunNumber != null) "1.3.$ghRunNumber" else "1.3.0"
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
        create("debugConfig") {
            storeFile = persistentKeystoreFile
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("releaseConfig") {
            storeFile = if (releaseKeystoreFile.exists() && releaseKeystoreFile.length() > 0L) releaseKeystoreFile else persistentKeystoreFile
            storePassword = "AuroraNotes2026!"
            keyAlias = "auroranoteskey"
            keyPassword = "AuroraNotes2026!"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
            isDebuggable = true
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("releaseConfig")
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
