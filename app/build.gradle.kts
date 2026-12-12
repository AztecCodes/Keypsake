import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

/*
 * Release signing. The key never goes into the repository: it is read from keystore.properties
 * (local builds, git-ignored) or from environment variables (CI). Without either, release
 * builds are unsigned, as F-Droid expects (it signs with its own key).
 */
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(property: String, env: String): String? =
    keystoreProperties.getProperty(property) ?: System.getenv(env)?.takeIf { it.isNotEmpty() }

val releaseStoreFile = signingValue("storeFile", "SIGNING_STORE_FILE")

/*
 * The donate screen (Bitcoin/Monero) is included unless built with -Pdonations=false. Google
 * Play only allows donations outside its billing system for tax-exempt organizations, so the
 * app bundle for Google Play is built without it (see .github/workflows/release.yml).
 */
val donations = providers.gradleProperty("donations").map { it.toBoolean() }.getOrElse(true)

android {
    namespace = "com.aztec.pgpforandroid"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.aztec.pgpforandroid"
        minSdk = 26
        targetSdk = 36
        versionCode = 11
        versionName = "2.10"
        buildConfigField("boolean", "DONATIONS", donations.toString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = signingValue("storePassword", "SIGNING_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SIGNING_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SIGNING_KEY_PASSWORD")
                // v3 (Android 9+) allows rotating the signing key later; v2 covers Android 8.
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            if (releaseStoreFile != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    androidResources {
        // Lists the translated languages for Android 13+ per-app language settings.
        generateLocaleConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "META-INF/versions/**/module-info.class",
                "META-INF/{AL2.0,LGPL2.1,LICENSE*,NOTICE*}"
            )
        }
    }

    dependenciesInfo {
        // The dependency block is an encrypted blob only Google can read; F-Droid rejects APKs
        // that contain it. App bundles (Google Play) keep it.
        includeInApk = false
        includeInBundle = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

// Show the full failure (assertion message, stack trace) in the console, so CI logs explain
// failing tests without downloading the reports.
tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.core)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.navigation.fragment)
    implementation(libs.androidx.navigation.ui)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.livedata)
    implementation(libs.androidx.preference)
    implementation(libs.material)

    implementation(libs.androidx.biometric)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)

    implementation(libs.bouncycastle.bcprov)
    implementation(libs.bouncycastle.bcpg)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
}

// Javadoc: doclint reports missing comments on public/protected members and malformed Javadoc
// anywhere as compiler warnings (app sources only, not tests).
tasks.withType<JavaCompile>().matching { !it.name.contains("Test") }.configureEach {
    options.compilerArgs.addAll(
        listOf(
            "-Xdoclint:missing/protected,syntax/private,reference/private,html/private,accessibility/private",
            "-Xdoclint/package:com.aztec.pgpforandroid.*,-com.aztec.pgpforandroid.databinding",
            "-Xmaxwarns", "1000"
        )
    )
}
