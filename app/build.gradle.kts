import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Lettura sicura delle chiavi Supabase da local.properties
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

// Local development uses local.properties; GitHub Actions supplies the same values as environment variables.
fun configurationValue(name: String): String {
    val localValue = localProperties.getProperty(name)?.trim()?.removeSurrounding("\"")
    if (!localValue.isNullOrBlank()) {
        return localValue
    }

    return providers.environmentVariable(name).orNull?.trim()?.removeSurrounding("\"").orEmpty()
}

android {
    namespace = "com.rankly.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rankly.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val supabaseUrl = configurationValue("SUPABASE_URL")
        val supabaseKey = configurationValue("SUPABASE_ANON_KEY")
        buildConfigField("String", "SUPABASE_URL", "\"${supabaseUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${supabaseKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
    }

    val releaseKeystorePath = configurationValue("ANDROID_KEYSTORE_PATH")
    val releaseKeystorePassword = configurationValue("ANDROID_KEYSTORE_PASSWORD")
    val releaseKeyAlias = configurationValue("ANDROID_KEY_ALIAS")
    val releaseKeyPassword = configurationValue("ANDROID_KEY_PASSWORD")
    val hasReleaseSigning = releaseKeystorePath.isNotBlank() &&
        file(releaseKeystorePath).exists() &&
        releaseKeystorePassword.isNotBlank() &&
        releaseKeyAlias.isNotBlank() &&
        releaseKeyPassword.isNotBlank()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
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
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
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
    // Icone Material di base (Home, Star, Add, Person, …): versione gestita dal Compose BOM.
    implementation(libs.androidx.material.icons.core)
    implementation(libs.androidx.datastore.preferences)

    // Supabase & Ktor engine per Android
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.realtime)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
}
