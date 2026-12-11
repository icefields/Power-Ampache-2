buildscript {
    dependencies {
        classpath(libs.hilt.android.gradle.plugin)
    }
}
// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
allprojects {
    // This moves the "build" directory for all modules to /tmp
    // It prevents "Path too long" errors on Ext4 partitions
    layout.buildDirectory.set(file("/tmp/powerampache-build/${project.name}"))
    // Dagger 2.61 (latest) ships a kotlin-metadata-jvm reader that tops out at
    // Kotlin 2.4.0 metadata; Kotlin 2.5.0 classes carry 2.5.0 metadata and the
    // Hilt processors reject them. Since Dagger 2.57 the library is unshaded,
    // so pin it to the compiler's version until Dagger ships native 2.5 support.
    configurations.configureEach {
        resolutionStrategy.force("org.jetbrains.kotlin:kotlin-metadata-jvm:2.5.0")
    }
}
tasks.register("clean", Delete::class){
    delete(rootProject.layout.buildDirectory)
}
