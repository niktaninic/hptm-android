// :ride - plain Kotlin (JVM): the ride format from the server and playing it back in time (rate, pause, loop).
// all the heavy lifting (route, speeds, stops) happens on the server; here it's just interpolating between samples.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    api(libs.serialization.json)
    testImplementation(libs.junit)
}
