// The few classes that are added to NetherSX2 itself. They load the part with everything else.
plugins {
    id("com.android.library")
}

android {
    namespace = "io.github.theprismsystem.nethersx2.loader"
    compileSdk = 36
    defaultConfig { minSdk = 30 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

/** The classes as NetherSX2 gets them: build/dex/classes.dex. */
tasks.register<Exec>("dex") {
    val jars = listOf(":loader", ":emulator-api").map { project(it).layout.buildDirectory.file("intermediates/runtime_library_classes_jar/release/bundleLibRuntimeToJarRelease/classes.jar") }
    val output = layout.buildDirectory.dir("dex").get().asFile
    val sdk = android.sdkDirectory
    dependsOn(":loader:bundleLibRuntimeToJarRelease", ":emulator-api:bundleLibRuntimeToJarRelease")
    inputs.files(jars)
    outputs.dir(output)
    doFirst { output.mkdirs() }
    commandLine(
        "$sdk/build-tools/${android.buildToolsVersion}/d8", "--release", "--min-api", "${android.defaultConfig.minSdk}",
        "--lib", "$sdk/platforms/${android.compileSdkVersion}/android.jar", "--classpath", jars[1].get().asFile,
        "--output", output, jars[0].get().asFile,
    )
}

dependencies {
    compileOnly(project(":emulator-api"))
}
