// The classes of NetherSX2 that the RomM code calls. They are only compiled against: in the app, the
// emulator's own are used.
plugins {
    id("com.android.library")
}

android {
    namespace = "xyz.aethersx2.android.api"
    compileSdk = 36
    defaultConfig { minSdk = 30 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
