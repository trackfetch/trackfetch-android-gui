import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.chaquopy)
}

val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val trackfetchVersion = providers.gradleProperty("trackfetchVersion")
    .orElse(versionProps.getProperty("trackfetchVersion", "2.5.0"))
val clientVersion = providers.gradleProperty("clientVersion")
    .orElse(versionProps.getProperty("clientVersion", "0.1.0"))
val trackfetchPath = providers.gradleProperty("trackfetchPath").orElse("../trackfetch")
// Optional pinned wheel (URL or path) used for releases/CI. When set it wins
// over the sibling checkout, so a tagged build can consume an immutable
// artefact while local development keeps using the working tree.
val trackfetchWheel = providers.gradleProperty("trackfetchWheel")
// Version code is derived from x.x.x-y.y.y: client*1_000_000 + engine.
// Components must be 0..99; Android's 32-bit versionCode fits typical versions.
fun semverNumber(version: String): Long {
    val parts = version.split(".")
    val numbers = parts.map { it.toIntOrNull() }
    require(parts.size == 3 && numbers.all { it != null && it in 0..99 }) {
        "Expected x.y.z with components in 0..99: $version"
    }
    val (major, minor, patch) = numbers.map { it!! }
    return major * 10_000L + minor * 100L + patch
}
val derivedVersionCode = semverNumber(clientVersion.get()) * 1_000_000L +
    semverNumber(trackfetchVersion.get())
require(derivedVersionCode in 1..Int.MAX_VALUE) {
    "Derived versionCode $derivedVersionCode is out of range; pass -PversionCode=..."
}
val appVersionCode = providers.gradleProperty("versionCode")
    .orElse(derivedVersionCode.toString())
// Chaquopy repo has no Pillow wheel for cp314 yet; 3.13 is fully supported.
val chaquopyPythonVersion = providers.gradleProperty("chaquopyPythonVersion").orElse("3.13")
val chaquopyPythonCommand = providers.gradleProperty("chaquopyPython").orElse("python3.13")

val keystoreFile = rootProject.file("keystore.properties")

android {
    namespace = "com.trackfetch.android"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.trackfetch.android"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode.get().toInt()
        versionName = "${clientVersion.get()}-${trackfetchVersion.get()}"

        ndk {
            // Release target is Android phones only. Add x86_64 temporarily for
            // an emulator if needed, but never to a published APK.
            abiFilters += listOf("arm64-v8a")
        }

        buildConfigField("boolean", "ALLOW_RUNTIME_CODE_UPDATE", "true")
        buildConfigField("String", "TRACKFETCH_VERSION", "\"${trackfetchVersion.get()}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "distribution"
    productFlavors {
        // GitHub sideload build. A future "play" flavor will disable runtime
        // code updates without touching UI or engine code.
        create("github") {
            dimension = "distribution"
        }
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = rootProject.file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystoreFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1,*.md}"
            jniLibs.useLegacyPackaging = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

chaquopy {
    defaultConfig {
        version = chaquopyPythonVersion.get()
        buildPython(chaquopyPythonCommand.get())

        pip {
            // trackfetch 2.5.0 declares `mcp` as a runtime dependency, but the
            // Android client only imports `trackfetch.bridge`. Installing with
            // --no-deps keeps the MCP server (and pydantic/cryptography/uvicorn
            // ...) out of the APK. The real engine dependencies are listed
            // explicitly below, including their transitive requirements.
            options("--no-deps")

            val wheel = trackfetchWheel.orNull
            if (wheel != null) {
                install(wheel)
            } else {
                install(rootProject.file(trackfetchPath.get()).absolutePath)
            }

            install("mutagen==1.47.0")
            install("Pillow==11.0.0")
            install("requests==2.32.5")
            install("urllib3==2.5.0")
            install("certifi==2025.8.3")
            install("idna==3.11")
            install("charset-normalizer==3.4.3")
            install("spotipy==2.25.2")
            install("redis==6.4.0")
            install("Unidecode==1.4.0")
            install("yt-dlp==2025.11.12")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation("org.json:json:20261213")

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
