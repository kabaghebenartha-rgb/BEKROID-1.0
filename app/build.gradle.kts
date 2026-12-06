plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.bekroid.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bekroid.android"
        minSdk = 29
        targetSdk = 35
        versionCode = 12
        versionName = "0.10.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Explicitly include both APK signature schemes for broad Android
    // PackageInstaller compatibility. Android 7+ verifies v2; v1 remains
    // useful for older or non-standard package parsing paths.
    signingConfigs {
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    flavorDimensions += "engine"
    // One Android 10+ universal edition: desktop shell and QEMU VM engine in one APK.
    productFlavors {
        create("vm") {
            dimension = "engine"
            minSdk = 29
            // Keep the previous standard Bekroid installation and its local data intact.
            applicationIdSuffix = ".vm"
            buildConfigField("boolean", "HAS_VM_ENGINE", "true")
            buildConfigField("boolean", "HAS_BEKROID_PC_OS_GUEST", project.file("src/vm/assets/pc-os/manifest.json").isFile.toString())
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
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
    if (providers.gradleProperty("withQubeVm").orNull == "true") {
        add("vmImplementation", project(":qube-android-lib"))
    }
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("com.google.android.material:material:1.12.0")
    testImplementation("junit:junit:4.13.2")
}
