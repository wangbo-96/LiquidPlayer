buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath(libs.build.android)
        classpath(libs.build.kotlin.android)
        classpath(libs.build.kotlin.compose)
        classpath(libs.build.kotlin.serialization)
        classpath(libs.build.ksp)
    }
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}
