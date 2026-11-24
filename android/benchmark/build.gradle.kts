// Jetpack Macrobenchmark for the launcher (startup, HOME resume, typing, launch latency).
// A self-instrumenting test APK that drives the `benchmark` build of :app from outside.
// Run through scripts/perf.sh (installs with adb -s emulator-*; never via connected* tasks).
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "io.github.akonan.tachyon.benchmark"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        // Matches the app's `benchmark` build type (release-like, R8, debug-signed, not debuggable).
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

// Only the benchmark variant exists; debug would target a debuggable app (meaningless numbers).
androidComponents {
    beforeVariants(selector().all()) { it.enable = it.buildType == "benchmark" }
}

dependencies {
    implementation(libs.androidx.test.ext.junit.bench)
    implementation(libs.androidx.test.runner.bench)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro)
}
