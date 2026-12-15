import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val ksFile = rootProject.file("keystore.properties")
val ks = Properties().apply { if (ksFile.exists()) ksFile.inputStream().use { load(it) } }

android {
    namespace = "pl.paker.phonebackup"
    compileSdk = 35

    defaultConfig {
        applicationId = "pl.paker.phonebackup"
        minSdk = 24
        targetSdk = 35
        versionCode = 5
        versionName = "1.2.2"
    }

    // Wlasny klucz podpisu: android/keystore.properties (patrz keystore.properties.przyklad).
    // Bez niego wersja release jest podpisana kluczem testowym (debug) - dobra do instalacji recznej.
    // W GitHub Actions klucz trafia do zmiennych PAKER_KS_FILE / PAKER_KS_PASS (alias "paker").
    val envKs = System.getenv("PAKER_KS_FILE")
    signingConfigs {
        if (envKs != null) create("release") {
            storeFile = file(envKs)
            storePassword = System.getenv("PAKER_KS_PASS")
            keyAlias = "paker"
            keyPassword = System.getenv("PAKER_KS_PASS")
        } else if (ksFile.exists()) create("release") {
            storeFile = file(ks.getProperty("storeFile"))
            storePassword = ks.getProperty("storePassword")
            keyAlias = ks.getProperty("keyAlias")
            keyPassword = ks.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = if (envKs != null || ksFile.exists()) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
