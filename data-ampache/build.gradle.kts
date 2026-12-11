import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    id("kotlin-parcelize")
}

android {
    namespace = "luci.sixsixsix.powerampache2.data"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        minSdk = 28

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")

        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    // the exported Room schemas are the assets MigrationTestHelper reads a database version from
    sourceSets {
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// KGP 2.5: the kotlinOptions DSL is gone; the JVM target lives in the compilerOptions DSL
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":errorlogger"))
    implementation(project(":MrLog"))

    // TODO: START those do not belong in the data layer
    implementation(libs.androidx.core.ktx)
    // --- Dagger Hilt --- //
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.common)
    implementation(libs.androidx.hilt.work)
    //implementation("androidx.hilt:hilt-lifecycle-viewmodel:1.0.0-alpha03")
    // TODO: END those do not belong in the data layer


    // --- Retrofit --- //
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    //implementation("com.squareup.retrofit2:converter-moshi:$retrofit2Version")

    // JSON serialization
    implementation(libs.gson)

//    // --- Coil, image-loader --- //
    implementation(libs.coil)
    implementation(libs.coil.network.okhttp)

    // --- Room --- //
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    // Kotlin Extensions and Coroutines support for Room
    implementation(libs.room.ktx)

//    // ERROR REPORT
//    implementation(libs.acra.mail)

//    implementation(libs.media3.exoplayer)
    // Common functionality for media database components
//    implementation(libs.media3.database)
    // Common functionality for loading data
//    implementation(libs.media3.datasource)
    // Common functionality used across multiple media libraries
//    implementation(libs.media3.common)
    implementation(libs.media3.datasource.okhttp)
//    implementation(libs.media3.session)

//    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.documentfile)

    testImplementation(libs.junit)
     testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.room.testing)
    // the device tests run suspend calls inside kotlinx.coroutines.test.runTest
    androidTestImplementation(libs.kotlinx.coroutines.test)
    // the test app carries the WorkManager that hilt-work pulls in, too old for a
    // target SDK of 31 or higher (it crashes at start while checking for a force stop)
    androidTestImplementation(libs.androidx.work.runtime.ktx)
}
