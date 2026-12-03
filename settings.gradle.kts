pluginManagement {
    repositories {
        google()
        // Google-hosted Maven Central mirror reduces CI failures when Central rate-limits runners.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Keep Maven Central as fallback for artifacts not yet copied to the mirror.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
    }
}
rootProject.name = "Bekroid"
include(":app")

 
// Include QubeVM only for the optional Android 11+ VM edition.
if (providers.gradleProperty("withQubeVm").orNull == "true") {
    val qubeLibrary = file("vm/vendor/qube-android-lib")
    require(qubeLibrary.exists()) {
        "QubeVM source is missing. Run the VM preparation workflow first."
    }
    include(":qube-android-lib")
    project(":qube-android-lib").projectDir = qubeLibrary
}
