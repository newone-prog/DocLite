import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}
val releaseKeystoreFile = file("release.keystore")
val hasReleaseSigning = releaseKeystoreFile.exists() && (
    !System.getenv("KEYSTORE_PASSWORD").isNullOrBlank() ||
        !keystoreProps.getProperty("storePassword").isNullOrBlank()
)

fun resolveLatestGitVersion(): String {
    return try {
        val process = ProcessBuilder("git", "tag", "--list", "v*", "--sort=-v:refname")
            .directory(rootProject.projectDir)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText().trim()
        val exit = process.waitFor()
        if (exit == 0 && output.isNotBlank()) {
            output.lineSequence().first().trim().removePrefix("v").ifBlank { "1.1.7" }
        } else {
            "1.1.7"
        }
    } catch (_: Exception) {
        "1.1.7"
    }
}

fun computeVersionCode(versionName: String): Int {
    val parts = versionName.removePrefix("v").split(".")
    val major = parts.getOrNull(0)?.toIntOrNull() ?: 1
    val minor = parts.getOrNull(1)?.toIntOrNull() ?: 1
    val patch = parts.getOrNull(2)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
    return (major * 10000 + minor * 100 + patch).coerceAtLeast(1)
}

android {
    namespace = "com.doclite.app"
    compileSdk = 34
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "com.doclite.app"
        minSdk = 24
        targetSdk = 34
        val resolvedVersionName = (project.findProperty("DOCLITE_VERSION_NAME") as? String)
            ?.removePrefix("v")
            ?.takeIf { it.isNotBlank() }
            ?: resolveLatestGitVersion()
        val resolvedVersionCode = (project.findProperty("DOCLITE_VERSION_CODE") as? String)
            ?.toIntOrNull()
            ?: computeVersionCode(resolvedVersionName)
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        val ghOwner = (project.findProperty("DOCLITE_GITHUB_OWNER") as? String) ?: "newone-prog"
        val ghRepo = (project.findProperty("DOCLITE_GITHUB_REPO") as? String) ?: "DocLite"
        buildConfigField("String", "GITHUB_OWNER", "\"$ghOwner\"")
        buildConfigField("String", "GITHUB_REPO", "\"$ghRepo\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = releaseKeystoreFile
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                    ?: keystoreProps.getProperty("storePassword", "")
                keyAlias = System.getenv("KEY_ALIAS")
                    ?: keystoreProps.getProperty("keyAlias", "")
                keyPassword = System.getenv("KEY_PASSWORD")
                    ?: keystoreProps.getProperty("keyPassword", "")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs = listOf("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.ui.tooling)
}
