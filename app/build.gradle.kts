plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.aztec.pgpforandroid"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.aztec.pgpforandroid"
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "2.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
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
