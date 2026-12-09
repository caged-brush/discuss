import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

val newsApiKey = providers.gradleProperty("DISCUSS_NEWS_API_KEY")
    .orElse(providers.environmentVariable("DISCUSS_NEWS_API_KEY"))
    .orElse(providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.map { contents ->
        Properties().apply { load(contents.reader()) }.getProperty("DISCUSS_NEWS_API_KEY", "")
    })
    .getOrElse("")
val escapedNewsApiKey = newsApiKey.replace("\\", "\\\\").replace("\"", "\\\"")

val deepseekApiKey = providers.gradleProperty("DISCUSS_DEEPSEEK_API_KEY")
    .orElse(providers.environmentVariable("DISCUSS_DEEPSEEK_API_KEY"))
    .orElse(providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.map { contents ->
        Properties().apply { load(contents.reader()) }.getProperty("DISCUSS_DEEPSEEK_API_KEY", "")
    })
    .getOrElse("")
val escapedDeepseekApiKey = deepseekApiKey.replace("\\", "\\\\").replace("\"", "\\\"")

val deepseekBaseUrl = providers.gradleProperty("DISCUSS_DEEPSEEK_BASE_URL")
    .orElse(providers.environmentVariable("DISCUSS_DEEPSEEK_BASE_URL"))
    .orElse(providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.map { contents ->
        Properties().apply { load(contents.reader()) }.getProperty("DISCUSS_DEEPSEEK_BASE_URL", "https://api.deepseek.com")
    })
    .getOrElse("https://api.deepseek.com")
val escapedDeepseekBaseUrl = deepseekBaseUrl.replace("\\", "\\\\").replace("\"", "\\\"")

val deepseekModel = providers.gradleProperty("DISCUSS_DEEPSEEK_MODEL")
    .orElse(providers.environmentVariable("DISCUSS_DEEPSEEK_MODEL"))
    .orElse(providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.map { contents ->
        Properties().apply { load(contents.reader()) }.getProperty("DISCUSS_DEEPSEEK_MODEL", "deepseek-chat")
    })
    .getOrElse("deepseek-chat")
val escapedDeepseekModel = deepseekModel.replace("\\", "\\\\").replace("\"", "\\\"")

// Reads a key from a Gradle property, an environment variable or local.properties, in that order.
fun secret(name: String): String =
    providers.gradleProperty(name)
        .orElse(providers.environmentVariable(name))
        .orElse(providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.map { contents ->
            Properties().apply { load(contents.reader()) }.getProperty(name, "")
        })
        .getOrElse("")
        .trim()

fun String.asJavaLiteral(): String = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val gnewsApiKey = secret("DISCUSS_GNEWS_API_KEY")
val guardianApiKey = secret("DISCUSS_GUARDIAN_API_KEY")
val newsdataApiKey = secret("DISCUSS_NEWSDATA_API_KEY")
val currentsApiKey = secret("DISCUSS_CURRENTS_API_KEY")
val thenewsapiApiKey = secret("DISCUSS_THENEWSAPI_API_KEY")

android {
    namespace = "com.example.myapplication"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.suleimanjibril.discuss"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "NEWS_API_KEY", "\"$escapedNewsApiKey\"")
        buildConfigField("String", "DEEPSEEK_API_KEY", "\"$escapedDeepseekApiKey\"")
        buildConfigField("String", "DEEPSEEK_BASE_URL", "\"$escapedDeepseekBaseUrl\"")
        buildConfigField("String", "DEEPSEEK_MODEL", "\"$escapedDeepseekModel\"")
        buildConfigField("String", "GNEWS_API_KEY", gnewsApiKey.asJavaLiteral())
        buildConfigField("String", "GUARDIAN_API_KEY", guardianApiKey.asJavaLiteral())
        buildConfigField("String", "NEWSDATA_API_KEY", newsdataApiKey.asJavaLiteral())
        buildConfigField("String", "CURRENTS_API_KEY", currentsApiKey.asJavaLiteral())
        buildConfigField("String", "THENEWSAPI_API_KEY", thenewsapiApiKey.asJavaLiteral())
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.news.api)
    implementation(libs.osmdroid)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.database)
    implementation(libs.firebase.auth)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.livedata)

    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.protolite.well.known.types)
    implementation(libs.recyclerview)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
