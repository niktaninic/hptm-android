// :ride - czysty Kotlin (JVM): format przebiegu od serwera i odtwarzanie go w czasie (tempo, pauza, pętla).
// cała ciężka robota (trasa, prędkości, postoje) dzieje się na serwerze; tu tylko interpolacja między próbkami.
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
