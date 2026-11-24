// :core is pure Kotlin/JVM: no Android dependencies, so the search/ranking/config/calculator
// logic is unit-testable and benchmarkable on the host JVM with JMH.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jmh)
}

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(17)) }
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        freeCompilerArgs.add("-Xjvm-default=all")
    }
}

dependencies {
    // Deliberately zero runtime dependencies besides the Kotlin stdlib (startup cost, APK size).
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

// Benchmarks parse the example config (the test fixture), which has every kind of section.
tasks.named<ProcessResources>("processJmhResources") {
    from(rootProject.file("fixtures/assets/default-config.json"))
}

jmh {
    jmhVersion.set(libs.versions.jmh)
    // Overridable from the command line: ./gradlew :core:jmh -PjmhInclude=Search
    val include = providers.gradleProperty("jmhInclude").orNull
    if (include != null) includes.set(listOf(include))
    warmupIterations.set(providers.gradleProperty("jmhWarmup").map { it.toInt() }.orElse(3))
    iterations.set(providers.gradleProperty("jmhIterations").map { it.toInt() }.orElse(5))
    warmup.set("1s")
    timeOnIteration.set("1s")
    fork.set(1)
    benchmarkMode.set(listOf("avgt"))
    timeUnit.set("us")
    resultFormat.set("CSV")
    resultsFile.set(layout.buildDirectory.file("results/jmh/results.csv"))
    failOnError.set(true)
    // -PjmhProfilers=gc reports allocation per operation (verifies the zero-allocation hot path).
    providers.gradleProperty("jmhProfilers").orNull?.let { profilers.set(it.split(',')) }
}
