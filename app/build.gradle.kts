plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "hiero.orizuru"
    compileSdk = 35

    defaultConfig {
        applicationId = "hiero.orizuru"
        minSdk = 35
        targetSdk = 35
        versionCode = 6
        versionName = "0.3.1"
    }
    // Release builds are signed with the key in ORIZURU_KEYSTORE (a .jks file) and ORIZURU_KEYSTORE_PASSWORD, taken from the environment
    // or ~/.gradle/gradle.properties. One key for every release lets a new APK install over the old one.
    fun secret(name: String) = providers.environmentVariable(name).orElse(providers.gradleProperty(name)).orNull
    val keystore = secret("ORIZURU_KEYSTORE")
    val keystorePassword = secret("ORIZURU_KEYSTORE_PASSWORD")
    if (keystore != null && keystorePassword != null) signingConfigs.create("release") {
        storeFile = file(keystore)
        storePassword = keystorePassword
        keyAlias = "orizuru"
        keyPassword = keystorePassword
    }
    buildTypes {
        release { signingConfig = signingConfigs.findByName("release") }
    }
    // The same app twice, with the same id and key, so that one installs over the other. Only "counter" declares notification access
    // (src/counter/AndroidManifest.xml), because Play Protect can block a downloaded APK that does.
    flavorDimensions += "notifications"
    productFlavors {
        create("standard") {
            dimension = "notifications"
            isDefault = true
            buildConfigField("boolean", "COUNTS", "false")
        }
        create("counter") {
            dimension = "notifications"
            buildConfigField("boolean", "COUNTS", "true")
        }
    }
    buildFeatures { aidl = true; buildConfig = true }
    // Every values-<language> folder appears by itself under Android's "App languages".
    androidResources { generateLocaleConfig = true }
    // A translation may have gaps: they are shown in English. LanguagesTest checks the rest.
    lint { disable += "MissingTranslation" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation("com.github.d4rken-org.porter-api:sdk:0.9.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // the one in Android is only a stub in unit tests
}
