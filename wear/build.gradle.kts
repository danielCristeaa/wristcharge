import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val appVersionName = project.findProperty("WRISTCHARGE_VERSION_NAME") as String
val baseVersionCode = (project.findProperty("WRISTCHARGE_VERSION_CODE") as String).toInt()

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

fun releaseSigningValue(propertyKey: String, envKey: String): String? =
    keystoreProperties.getProperty(propertyKey)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }

val releaseStoreFilePath = releaseSigningValue("storeFile", "WRISTCHARGE_STORE_FILE")
val releaseStorePassword = releaseSigningValue("storePassword", "WRISTCHARGE_STORE_PASSWORD")
val releaseKeyAlias = releaseSigningValue("keyAlias", "WRISTCHARGE_KEY_ALIAS")
val releaseKeyPassword = releaseSigningValue("keyPassword", "WRISTCHARGE_KEY_PASSWORD")

val hasReleaseSigning = !releaseStoreFilePath.isNullOrBlank() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

val releasePackagingTaskPrefixes = listOf(
    "assemble",
    "bundle",
    "package",
    "sign",
    "install",
    "publish",
)
val isReleaseSigningRequired = gradle.startParameter.taskNames.any { taskName ->
    val simpleName = taskName.substringAfterLast(':')
    simpleName.contains("Release", ignoreCase = true) &&
        releasePackagingTaskPrefixes.any { prefix ->
            simpleName.startsWith(prefix, ignoreCase = true)
        }
}

if (isReleaseSigningRequired) {
    if (!hasReleaseSigning) {
        throw GradleException(
            "Release signing is not configured. Create keystore.properties at the repo root " +
                "(see keystore.properties.example) or set WRISTCHARGE_STORE_FILE, " +
                "WRISTCHARGE_STORE_PASSWORD, WRISTCHARGE_KEY_ALIAS, and WRISTCHARGE_KEY_PASSWORD."
        )
    }
    val resolvedStoreFile = rootProject.file(releaseStoreFilePath!!)
    if (!resolvedStoreFile.isFile) {
        throw GradleException("Release keystore file not found: ${resolvedStoreFile.absolutePath}")
    }
}

android {
    namespace = "io.github.danielcristeaa.wristcharge"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.danielcristeaa.wristcharge"
        minSdk = 30
        targetSdk = 35
        versionCode = baseVersionCode * 10 + 2
        versionName = appVersionName
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFilePath!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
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
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.all {
            it.useJUnitPlatform()
        }
    }
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.wear.compose.foundation)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
