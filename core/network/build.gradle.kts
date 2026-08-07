import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

val localSecrets = Properties().apply {
    val secretsFile = rootProject.file("secrets.properties")
    if (secretsFile.isFile) {
        secretsFile.inputStream().use { stream -> load(stream) }
    }
}

val developmentApiKey = providers.gradleProperty("ZST_API_KEY")
    .orElse(providers.environmentVariable("ZST_API_KEY"))
    .orElse(localSecrets.getProperty("ZST_API_KEY", ""))
    .get()

val productionGatewayUrl = providers.gradleProperty("VELOCITY_API_BASE_URL")
    .orElse(providers.environmentVariable("VELOCITY_API_BASE_URL"))
    .orElse(localSecrets.getProperty("VELOCITY_API_BASE_URL", "https://velocity.invalid/"))
    .get()
    .trim()
    .let { value -> if (value.endsWith('/')) value else "$value/" }

check(productionGatewayUrl.startsWith("https://")) {
    "VELOCITY_API_BASE_URL must use HTTPS."
}

fun String.asBuildConfigString(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.velocity.core.network"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        debug {
            buildConfigField(
                "String",
                "API_BASE_URL",
                "https://api.zstlab.cyou/".asBuildConfigString(),
            )
            buildConfigField("String", "ZST_API_KEY", developmentApiKey.asBuildConfigString())
        }
        release {
            // Production talks only to the VELOCITY gateway. The upstream key stays server-side.
            buildConfigField("String", "API_BASE_URL", productionGatewayUrl.asBuildConfigString())
            buildConfigField("String", "ZST_API_KEY", "".asBuildConfigString())
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.retrofit.core)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
