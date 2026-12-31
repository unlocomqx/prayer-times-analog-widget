import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val signing = Properties().apply {
    val file = File(System.getProperty("user.home"), ".android/prayer-clock/signing.properties")
    if (file.exists()) file.inputStream().use(::load)
}

android {
    namespace = "io.github.unlocomqx.prayerclock"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.unlocomqx.prayerclock"
        minSdk = 31
        targetSdk = 36
        versionCode = 10
        versionName = "1.1.7"
    }

    signingConfigs {
        if (signing.isNotEmpty()) create("release") {
            storeFile = file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("password")
            keyAlias = "prayer-clock"
            keyPassword = signing.getProperty("password")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("com.batoulapps.adhan:adhan:1.2.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
}
