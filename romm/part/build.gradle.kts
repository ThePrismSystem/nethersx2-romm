// Everything of the RomM integration that the loader doesn't need: an APK of its own that goes into
// NetherSX2's assets.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "io.github.theprismsystem.nethersx2.romm"
    compileSdk = 36
    ndkVersion = "29.0.14206865"

    defaultConfig {
        minSdk = 30 // resource loaders
        targetSdk = 36 // for lint; the one in NetherSX2 is what counts
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake { arguments += listOf("-DANDROID_STL=c++_static", "-DROMM_LIBS=${rootProject.file("sdk/lib")}") }
        }
    }

    // The part's resources are used beside NetherSX2's, which have the usual package ID.
    androidResources { additionalParameters += listOf("--package-id", "0x7e", "--allow-reserved-package-id") }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug") // it's never installed, only loaded
        }
    }

    sourceSets.getByName("main").jniLibs.srcDir(rootProject.file("sdk/lib")) // from build-libromm.sh

    externalNativeBuild {
        cmake {
            path = rootProject.file("RomM-On-Demand/android/native/CMakeLists.txt")
            version = "3.31.6"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    compileOnly(project(":emulator-api"))
    compileOnly(project(":loader"))
    implementation(project(":romm-kit"))
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    testImplementation("junit:junit:4.13.2")
}
