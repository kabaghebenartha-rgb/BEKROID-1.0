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
        versionCode = 10
        versionName = "0.10.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "engine"
    productFlavors {
        create("standard") {
            dimension = "engine"
            minSdk = 29
            buildConfigField("boolean", "HAS_VM_ENGINE", "false")
        }
        create("vm") {
            dimension = "engine"
            minSdk = 30
            applicationIdSuffix = ".vm"
            versionNameSuffix = "-vm"
            buildConfigField("boolean", "HAS_VM_ENGINE", "true")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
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
