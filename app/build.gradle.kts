import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// ---------------------------------------------------------------------------
// Versionierung: Application-ID und Signaturschlüssel NIE ändern.
// Für jedes Update versionCode erhöhen (siehe UPDATE.md).
// ---------------------------------------------------------------------------
val appVersionName = "1.0.0"
val appVersionCode = 1

// Release-Signatur: keystore.properties (nicht im Git) oder Umgebungsvariablen.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(propKey: String, envKey: String): String? =
    (keystoreProps.getProperty(propKey) ?: System.getenv(envKey))?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "WETTERAPP_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "WETTERAPP_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "WETTERAPP_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "WETTERAPP_KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile != null && releaseStorePassword != null &&
    releaseKeyAlias != null && releaseKeyPassword != null

// Kontaktangabe für den User-Agent (von MET Norway verlangt). Bitte anpassen:
// ./gradlew assembleRelease -Pwetterapp.contact=mailto:du@example.org
val contact = (project.findProperty("wetterapp.contact") as String?)
    ?: "https://github.com/CyberMolch/WetterApp"

// Öffentlicher Update-Kanal (Branch "updates" im öffentlichen Repository).
val updateUrl = (project.findProperty("wetterapp.updateUrl") as String?)
    ?: "https://raw.githubusercontent.com/CyberMolch/WetterApp/updates/update.json"

android {
    namespace = "de.wetterapp.mobile"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.wetterapp.mobile"
        minSdk = 29
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "USER_AGENT_CONTACT", "\"$contact\"")
        buildConfigField("String", "UPDATE_URL", "\"$updateUrl\"")
        vectorDrawables { useSupportLibrary = true }
        // Universelle APK für alle aktuellen Geräte (32-bit-x86 entfällt, spart ca. 10 MB).
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.kotlin_module")
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    lint {
        abortOnError = false
        checkReleaseBuilds = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.add("-opt-in=kotlin.RequiresOptIn")
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.maplibre.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}

// Kopiert die signierte Release-APK mit dem gewünschten Dateinamen nach dist/.
tasks.register<Copy>("exportReleaseApk") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.dir("outputs/apk/release")) { include("app-release.apk") }
    rename { "WetterApp-Android-$appVersionName-release.apk" }
    into(rootProject.layout.projectDirectory.dir("dist"))
    doFirst {
        if (!hasReleaseSigning) {
            throw GradleException("Keine Release-Signatur konfiguriert. Siehe SIGNING.md.")
        }
    }
}

tasks.register<Copy>("exportDebugApk") {
    dependsOn("assembleDebug")
    from(layout.buildDirectory.dir("outputs/apk/debug")) { include("app-debug.apk") }
    rename { "WetterApp-Android-$appVersionName-debug.apk" }
    into(rootProject.layout.projectDirectory.dir("dist"))
}
