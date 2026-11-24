// Baseline + Startup Profile generator (androidx.baselineprofile producer).
// The generated rules are copied by scripts/perf.sh (PROFILE=1) or scripts/baseline-profile.sh
// into app/src/main/generated/baselineProfiles/. Devices are only ever addressed with adb -s.
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "io.github.akonan.tachyon.baselineprofile"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

baselineProfile {
    // Connected-device tasks are never used by our scripts; this only declares the producer.
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit.bench)
    implementation(libs.androidx.test.runner.bench)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro)
}
