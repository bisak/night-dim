import java.util.Properties

plugins {
    id("com.android.application")
}

val signing = Properties().apply {
    val file = file(System.getenv("NIGHT_DIM_SIGNING") ?: rootProject.file("signing.properties").path)
    if (file.exists()) file.inputStream().use(::load)
}

android {
    namespace = "io.github.bisak.nightdim"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.bisak.nightdim"
        minSdk = 31
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (signing.isNotEmpty()) {
            create("release") {
                storeFile = file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = true
        disable += setOf(
            "ApplySharedPref",
            "BatteryLife",
            "OldTargetApi",
            "GradleDependency",
            "AndroidGradlePluginVersion",
            "NewerVersionAvailable",
        )
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
}
