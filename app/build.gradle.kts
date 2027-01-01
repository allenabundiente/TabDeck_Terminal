import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.tabdeck.omarchy"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.tabdeck.omarchy"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
        // JGit uses Java 11+ APIs such as InputStream.readNBytes; desugaring backports them to API 26.
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
    }

    // BusyBox (Phase 3) is shipped as jniLibs/arm64-v8a/libbusybox.so.
    // Legacy packaging makes Android extract it to nativeLibraryDir, where exec is allowed.
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            // JGit core and its HTTP transport both ship localisation properties.
            pickFirsts += "OSGI-INF/l10n/plugin.properties"
            pickFirsts += "plugin.properties"
            excludes += "META-INF/DEPENDENCIES"
        }
    }
}

// Name the debug APK omatab-debug.apk. The applicationId and signing stay the
// same, so it still installs as an update over earlier builds.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set("omatab-debug.apk")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs.nio)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(files("libs/terminal-core-1.2.4.aar"))
    implementation(files("libs/terminal-ui-1.2.4.aar"))
    implementation(libs.jgit.core)
    implementation(libs.jgit.http.apache)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
