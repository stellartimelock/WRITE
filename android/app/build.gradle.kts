import org.gradle.api.GradleException

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Read a signing value from a Gradle property first, then from an
 * environment variable of the same name. Used so the PC can sign Play
 * builds with the existing house key without putting secrets in git.
 */
fun writeSigningValue(name: String): String? {
    val fromProperty = (project.findProperty(name) as String?)?.trim().orEmpty()
    if (fromProperty.isNotEmpty()) return fromProperty
    return System.getenv(name)?.trim()?.takeIf { it.isNotEmpty() }
}

val writeKeystorePath = writeSigningValue("WRITE_KEYSTORE")
val writeKeyAlias = writeSigningValue("WRITE_KEY_ALIAS")
val writeStorePassword = writeSigningValue("WRITE_STORE_PASSWORD")
val writeKeyPassword = writeSigningValue("WRITE_KEY_PASSWORD")

fun playSigningReady(): Boolean {
    val path = writeKeystorePath
    return !path.isNullOrBlank() &&
        !writeKeyAlias.isNullOrBlank() &&
        !writeStorePassword.isNullOrBlank() &&
        !writeKeyPassword.isNullOrBlank() &&
        file(path).isFile
}

android {
    namespace = "com.stellartimelock.write"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.stellartimelock.write"
        minSdk = 26
        // Play requires API 36 for new apps / updates as of 31 Aug 2026.
        targetSdk = 36
        versionCode = 12
        versionName = "1.9.2"
    }

    flavorDimensions += "distribution"
    productFlavors {
        // Phone sideload (FlipSend / build-apk.sh). Same package id as Play.
        create("sideload") {
            dimension = "distribution"
            isDefault = true
        }
        // Google Play App Bundle. applicationId stays com.stellartimelock.write.
        create("play") {
            dimension = "distribution"
        }
    }

    signingConfigs {
        create("play") {
            if (playSigningReady()) {
                storeFile = file(writeKeystorePath!!)
                storePassword = writeStorePassword
                keyAlias = writeKeyAlias
                keyPassword = writeKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Only attach the house key when it is fully configured.
            // An empty signing config would let AGP fall back to a debug key.
            if (playSigningReady()) {
                signingConfig = signingConfigs.getByName("play")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

// Play Store does not need a playDebug APK. Keeping it off means
// `./gradlew assembleDebug` still only builds the sideload debug APK.
androidComponents {
    beforeVariants(selector().withFlavor("distribution" to "play").withBuildType("debug")) { variant ->
        variant.enable = false
    }
}

// Fail Play release clearly instead of signing with a debug key.
gradle.taskGraph.whenReady {
    val playReleaseRequested = allTasks.any { it.name.contains("PlayRelease") }
    if (!playReleaseRequested) return@whenReady

    val missing = buildList {
        if (writeKeystorePath.isNullOrBlank()) add("WRITE_KEYSTORE")
        if (writeKeyAlias.isNullOrBlank()) add("WRITE_KEY_ALIAS")
        if (writeStorePassword.isNullOrBlank()) add("WRITE_STORE_PASSWORD")
        if (writeKeyPassword.isNullOrBlank()) add("WRITE_KEY_PASSWORD")
    }
    if (missing.isNotEmpty()) {
        throw GradleException(
            """
            Play release stopped: the house signing key is not configured.

            Missing: ${missing.joinToString(", ")}

            Set these as environment variables, or as Gradle properties
            (for example in the PC file ~/.gradle/gradle.properties).
            Use the existing house key. Do not create a new key.
            A debug key will not be used.

            Example:
              export WRITE_KEYSTORE=/path/to/house.keystore
              export WRITE_KEY_ALIAS=your-alias
              export WRITE_STORE_PASSWORD=...
              export WRITE_KEY_PASSWORD=...
              cd android && ./gradlew bundlePlayRelease

            The signed file is:
              app/build/outputs/bundle/playRelease/app-play-release.aab
            """.trimIndent()
        )
    }
    val keystoreFile = file(writeKeystorePath!!)
    if (!keystoreFile.isFile) {
        throw GradleException(
            "Play release stopped: WRITE_KEYSTORE is not a file: $writeKeystorePath"
        )
    }
}

// Keep the old debug APK path so the PC script build-apk.sh still works.
val copySideloadDebugApkForPcScript by tasks.registering(Copy::class) {
    dependsOn("assembleSideloadDebug")
    from(layout.buildDirectory.dir("outputs/apk/sideload/debug"))
    include("app-sideload-debug.apk")
    into(layout.buildDirectory.dir("outputs/apk/debug"))
    rename { "app-debug.apk" }
}

afterEvaluate {
    tasks.named("assembleSideloadDebug") {
        finalizedBy(copySideloadDebugApkForPcScript)
    }
    tasks.findByName("assembleDebug")?.finalizedBy(copySideloadDebugApkForPcScript)
    if (tasks.findByName("testDebugUnitTest") == null) {
        tasks.register("testDebugUnitTest") {
            group = "verification"
            description = "Sideload debug unit tests"
            dependsOn("testSideloadDebugUnitTest")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.documentfile)
    // RTF read, same library FILES+ 2.6.2 uses (Apache-2.0). Not a dependency on FILES.
    implementation(libs.rtfparserkit)
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
}
