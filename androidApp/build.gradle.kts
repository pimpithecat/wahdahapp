import java.util.Properties

// A plain Android application compiled by AGP's built-in Kotlin: since AGP 9 an application
// module cannot also apply the Kotlin Multiplatform plugin. Everything shared lives in `shared`.
plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.glance.appwidget)
}

// ── Store signing ─────────────────────────────────────────────────────────────────
// The upload key lives outside the repository. `keystore.properties` at the repository root
// (git-ignored; keystore.properties.example shows the shape) names it. A release build without
// the file must stop rather than succeed unsigned: scripts/release.sh guards the same thing, and
// an unsigned AAB only fails later, at Play. A debug build still needs no key.
val keystoreProperties: Properties? = rootProject.file("keystore.properties")
    .takeIf { it.isFile }
    ?.let { file -> Properties().also { props -> file.inputStream().use { props.load(it) } } }

val asksForRelease = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
if (asksForRelease && keystoreProperties == null) {
    throw GradleException(
        "androidApp: a release build needs keystore.properties at the repository root " +
            "(see keystore.properties.example). Refusing to produce an unsigned artefact.",
    )
}

android {
    namespace = "world.taqwa.app"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    signingConfigs {
        keystoreProperties?.let { props ->
            create("release") {
                storeFile = rootProject.file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    // The app is written in seven languages; the other seventy-odd locales in the APK were
    // AndroidX's own strings. Android's resource system still spells Indonesian "in". The bundle
    // keeps every language on every phone because the app can be switched to any of them on any
    // phone (locales_config.xml) and the widget labels must follow.
    androidResources {
        localeFilters += listOf("en", "ar", "fr", "tr", "in", "ur", "bn")
    }
    bundle {
        language {
            enableSplit = false
        }
    }


    defaultConfig {
        applicationId = "com.wahdahapp.id"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 50
        versionName = "1.3.11"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildTypes {
        release {
            // Code shrinking only. The first attempt also shrank resources and deleted res/raw
            // (nothing references the sounds by R id, only by android.resource:// URI), which
            // crashed the sound sheet and silenced the channels; the Glance widgets went with it.
            // Resources are kept whole until each is either referenced by id or listed in
            // res/raw/keep.xml, and every sound, both widgets and a real alarm are checked on a
            // device before shrinking is trusted again.
            isMinifyEnabled = true
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
}

kotlin {
    jvmToolchain(21)
}
