import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Upload-key signing for release builds. Values come from environment
// variables (GitHub Secrets in CI) or an untracked keystore.properties file.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

fun signingValue(envName: String, propertyName: String): String? =
    (System.getenv(envName) ?: keystoreProperties.getProperty(propertyName))
        ?.takeIf { it.isNotBlank() }

val uploadKeyStorePath = signingValue("UPLOAD_KEYSTORE_PATH", "storeFile")
val uploadKeyStorePassword = signingValue("UPLOAD_KEYSTORE_PASSWORD", "storePassword")
val uploadKeyAlias = signingValue("UPLOAD_KEY_ALIAS", "keyAlias")
val uploadKeyPassword = signingValue("UPLOAD_KEY_PASSWORD", "keyPassword")
val uploadKeyStoreFile = uploadKeyStorePath?.let { rootProject.file(it) }
val hasUploadKey = uploadKeyStoreFile?.exists() == true &&
    uploadKeyStorePassword != null &&
    uploadKeyAlias != null &&
    uploadKeyPassword != null

android {
    namespace = "com.ahadu.player"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.ahadu.player"
        minSdk = 26
        targetSdk = 37
        versionName = "1.9.0"

        // Android requires a higher version code to install an app update.
        val buildId = (findProperty("ahaduBuildId") as String?)?.toIntOrNull() ?: 0
        versionCode = maxOf(12, buildId)
        buildConfigField("int", "BUILD_ID", buildId.toString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        if (hasUploadKey) {
            create("release") {
                storeFile = uploadKeyStoreFile
                storePassword = uploadKeyStorePassword
                keyAlias = uploadKeyAlias
                keyPassword = uploadKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            optimization {
                enable = true
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }

    lint {
        baseline = file("lint-baseline.xml")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.cast)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
