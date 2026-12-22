import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// Offline level generator. Lives beside the engine but is never packaged into the app.
val levelgen: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}
configurations["levelgenImplementation"].extendsFrom(configurations.implementation.get(), configurations.api.get())

dependencies {
    api(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

tasks.register<JavaExec>("generateLevels") {
    group = "sort puzzle"
    description = "Regenerates the shipped level pack (deterministic for a given generator version)."
    classpath = levelgen.runtimeClasspath
    mainClass.set("com.sortpuzzle.engine.levelgen.GenerateLevelsKt")
    args(rootProject.file("app/src/main/assets/levels/levels.json").absolutePath)
}
