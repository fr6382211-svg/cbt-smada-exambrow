import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

fun resolveSigningProp(propKey: String, envKey: String): String {
    val envVal = System.getenv(envKey)?.trim().orEmpty()
    if (envVal.isNotEmpty()) return envVal
    return keystoreProperties.getProperty(propKey)?.trim().orEmpty()
}

val releaseKeystorePath = resolveSigningProp("storeFile", "EXAMBROW_KEYSTORE_PATH")
val releaseStorePassword = resolveSigningProp("storePassword", "EXAMBROW_KEYSTORE_PASSWORD")
val releaseKeyAlias = resolveSigningProp("keyAlias", "EXAMBROW_KEY_ALIAS")
val releaseKeyPassword = resolveSigningProp("keyPassword", "EXAMBROW_KEY_PASSWORD")
val hasReleaseKeystore = releaseKeystorePath.isNotEmpty() &&
    rootProject.file(releaseKeystorePath).exists() &&
    releaseStorePassword.isNotEmpty() &&
    releaseKeyAlias.isNotEmpty() &&
    releaseKeyPassword.isNotEmpty()

val resolvedVersionCode = (project.findProperty("examVersionCode") as? String)
    ?.trim()
    ?.toIntOrNull()
    ?.coerceAtLeast(1)
    ?: 1
val resolvedVersionName = (project.findProperty("examVersionName") as? String)
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: "1.0"

android {
    namespace = "com.example.exambrow"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.exambrow"
        minSdk = 24
        targetSdk = 35
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = rootProject.file(releaseKeystorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.android.volley:volley:1.2.1")

    testImplementation("junit:junit:4.13.2")
}
