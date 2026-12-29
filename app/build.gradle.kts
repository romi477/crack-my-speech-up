plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val nativeLibs = layout.buildDirectory.dir("nativeLibs")

android {
    namespace = "com.example.crackmyspeechup"
    compileSdk {
        version = release(37)
    }
    ndkVersion = "30.0.16248370"

    defaultConfig {
        applicationId = "com.example.crackmyspeechup"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.9.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            // The Anthropic SDK relies on reflection, which code shrinking can break.
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    sourceSets {
        getByName("main").jniLibs.directories += nativeLibs.get().asFile.path
        getByName("test").kotlin.directories += "src/sharedTest/java"
        getByName("androidTest").kotlin.directories += "src/sharedTest/java"
    }
    buildFeatures {
        compose = true
    }
}

// Needs Rust with the aarch64-linux-android target, and cargo-ndk.
val buildNative = tasks.register<Exec>("buildNative") {
    val native = rootProject.layout.projectDirectory.dir("native")
    inputs.files(native.file("Cargo.toml"), native.file("Cargo.lock"), native.dir("src"), native.dir("tinyasr"))
    outputs.dir(nativeLibs)
    workingDir(native)
    environment("ANDROID_NDK_HOME", "${androidComponents.sdkComponents.sdkDirectory.get()}/ndk/${android.ndkVersion}")
    // The full path, because Android Studio does not read the shell's PATH.
    commandLine(
        "${System.getProperty("user.home")}/.cargo/bin/cargo", "ndk", "-t", "arm64-v8a", "-P", "26",
        "-o", nativeLibs.get().asFile.path, "build", "--release",
    )
}
tasks.named("preBuild") { dependsOn(buildNative) }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.anthropic.java)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.rules)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}