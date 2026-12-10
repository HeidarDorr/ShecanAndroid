plugins { id("com.android.application") }
val personalKeystore = providers.environmentVariable("SHECAN_KEYSTORE_FILE").orNull
android {
    namespace = "ir.personal.shecan"
    compileSdk {
        version = release(37) { minorApiLevel = 0 }
    }
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "ir.personal.shecan"
        minSdk = 34
        targetSdk = 37
        versionCode = 3
        versionName = "0.2.1"
    }
    buildFeatures { buildConfig = true }
    signingConfigs {
        if (personalKeystore != null) {
            create("personal") {
                storeFile = file(personalKeystore)
                storePassword = providers.environmentVariable("SHECAN_STORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("SHECAN_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("SHECAN_KEY_PASSWORD").get()
            }
        }
    }
    buildTypes {
        getByName("debug") { applicationIdSuffix = ".debug" }
        getByName("release") {
            if (personalKeystore != null) signingConfig = signingConfigs.getByName("personal")
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = true; checkReleaseBuilds = true }
}
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
dependencies {
    implementation("androidx.work:work-runtime:2.11.0")
}
