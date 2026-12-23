import groovy.json.JsonSlurper
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.time.Instant

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.kapt)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}

fun quotedBuildConfig(value: String): String = "\"${value.trim().trim('"').replace("\\", "\\\\").replace("\"", "\\\"")}\""
// Sayanth Rock Mobile GitHub App (https://github.com/apps/sayanth-rock-mobile).
// Its client ID is a public identifier from the public GitHub App API, not a secret.
val bundledGitHubAppClientId = "Iv23liBz9KwjI8S24igW"
val bundledGitHubAppSlug = "sayanth-rock-mobile"
val bundledGitHubAppId = "4284482"
val githubAppClientId = sequenceOf(localProperties.getProperty("GITHUB_APP_CLIENT_ID"), System.getenv("GITHUB_APP_CLIENT_ID"), providers.gradleProperty("GITHUB_APP_CLIENT_ID").orNull, bundledGitHubAppClientId).firstOrNull { !it.isNullOrBlank() }.orEmpty()
val githubAppSlug = sequenceOf(localProperties.getProperty("GITHUB_APP_SLUG"), System.getenv("GITHUB_APP_SLUG"), providers.gradleProperty("GITHUB_APP_SLUG").orNull, bundledGitHubAppSlug).firstOrNull { !it.isNullOrBlank() }.orEmpty()
val githubAppId = sequenceOf(localProperties.getProperty("GITHUB_APP_ID"), System.getenv("GITHUB_APP_ID"), providers.gradleProperty("GITHUB_APP_ID").orNull, bundledGitHubAppId).firstOrNull { !it.isNullOrBlank() }.orEmpty()
val bundledGitHubClientId = bundledGitHubAppClientId
// OAuth client IDs are public identifiers (not secrets) and may be bundled in a native PKCE client.
// Registered gitlab.com application "GitHub Rock" (callback githubrock://oauth/gitlab/callback,
// scopes read_api + read_user, confidential: No). Build-time overrides remain available for forks
// and self-hosted configurations.
val bundledGitLabClientId = "878e3842a166ae161bb5d288a6d54076424f5e64f8e10a524944d6cf700ffda0"
val githubClientId = sequenceOf(localProperties.getProperty("GITHUB_CLIENT_ID"), System.getenv("GITHUB_CLIENT_ID"), bundledGitHubClientId).firstOrNull { !it.isNullOrBlank() }.orEmpty()
val gitlabClientId = sequenceOf(localProperties.getProperty("GITLAB_CLIENT_ID"), System.getenv("GITLAB_CLIENT_ID"), providers.gradleProperty("GITLAB_CLIENT_ID").orNull, bundledGitLabClientId).firstOrNull { !it.isNullOrBlank() }.orEmpty()
// Default keeps the registered legacy GitLab callback. Set GITLAB_REDIRECT_URI to
// githubrock://oauth/callback only after adding that exact URI to the GitLab
// application registration; unsupported values fall back to the legacy callback.
val gitlabRedirectUri = sequenceOf(localProperties.getProperty("GITLAB_REDIRECT_URI"), System.getenv("GITLAB_REDIRECT_URI"), providers.gradleProperty("GITLAB_REDIRECT_URI").orNull, "githubrock://oauth/gitlab/callback").firstOrNull { !it.isNullOrBlank() }.orEmpty()
val backendBaseUrl = sequenceOf(localProperties.getProperty("GITHUB_ROCK_BACKEND_URL"), System.getenv("GITHUB_ROCK_BACKEND_URL"), providers.gradleProperty("GITHUB_ROCK_BACKEND_URL").orNull, "").firstOrNull { !it.isNullOrBlank() }.orEmpty()
@Suppress("UNCHECKED_CAST")
val googleServicesJson = file("google-services.json").takeIf { it.exists() }?.let { gsFile ->
    runCatching { JsonSlurper().parse(gsFile) as? Map<String, Any?> }.getOrNull()
}
val gsProjectInfo = (googleServicesJson?.get("project_info") as? Map<*, *>)
val gsClients = (googleServicesJson?.get("client") as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
fun gsClientFor(packageName: String): Map<*, *>? = gsClients.firstOrNull { client ->
    ((client["client_info"] as? Map<*, *>)?.get("android_client_info") as? Map<*, *>)?.get("package_name") == packageName
} ?: gsClients.firstOrNull()
fun gsAppId(client: Map<*, *>?): String? = (client?.get("client_info") as? Map<*, *>)?.get("mobilesdk_app_id") as? String
fun gsApiKey(client: Map<*, *>?): String? =
    ((client?.get("api_key") as? List<*>)?.firstOrNull() as? Map<*, *>)?.get("current_key") as? String
val gsReleaseClient = gsClientFor("com.sayanthrock.githubrock")
val gsDebugClient = gsClientFor("com.sayanthrock.githubrock.debug")
val gsClientInfo = gsReleaseClient?.get("client_info") as? Map<*, *>
val gsFirstApiKey = gsApiKey(gsReleaseClient)
val firebaseDebugAppId = gsAppId(gsDebugClient).orEmpty()
val firebaseDebugApiKey = gsApiKey(gsDebugClient).orEmpty()
// google-services.json is the registered app config and must win over
// stale CI/local overrides, which otherwise cause "API key not valid".
val firebaseProjectId = sequenceOf(gsProjectInfo?.get("project_id") as? String, localProperties.getProperty("FIREBASE_PROJECT_ID"), System.getenv("FIREBASE_PROJECT_ID"), providers.gradleProperty("FIREBASE_PROJECT_ID").orNull).firstOrNull { !it.isNullOrBlank() }.orEmpty()
val firebaseAppId = sequenceOf(gsClientInfo?.get("mobilesdk_app_id") as? String, localProperties.getProperty("FIREBASE_APP_ID"), System.getenv("FIREBASE_APP_ID"), providers.gradleProperty("FIREBASE_APP_ID").orNull).firstOrNull { !it.isNullOrBlank() }.orEmpty()
val firebaseApiKey = sequenceOf(gsFirstApiKey, localProperties.getProperty("FIREBASE_API_KEY"), System.getenv("FIREBASE_API_KEY"), providers.gradleProperty("FIREBASE_API_KEY").orNull).firstOrNull { !it.isNullOrBlank() }.orEmpty()
val configuredVersionName = providers.gradleProperty("GITHUB_ROCK_VERSION_NAME").orNull?.trim()?.takeIf(String::isNotBlank) ?: "0.1.0"
val configuredVersionCode = providers.gradleProperty("GITHUB_ROCK_VERSION_CODE").orNull?.toIntOrNull()?.takeIf { it > 0 } ?: 1
val gitCommit = sequenceOf(System.getenv("GITHUB_SHA"), providers.gradleProperty("GITHUB_SHA").orNull).firstOrNull { !it.isNullOrBlank() } ?: "local"
val gitRef = sequenceOf(System.getenv("GITHUB_REF_NAME"), providers.gradleProperty("GITHUB_REF_NAME").orNull).firstOrNull { !it.isNullOrBlank() } ?: "local"
val buildTimestampUtc = System.getenv("GITHUB_RUN_STARTED_AT")?.takeIf { it.isNotBlank() } ?: Instant.now().toString()

android {
    namespace = "com.sayanthrock.githubrock"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.sayanthrock.githubrock"
        minSdk = 29
        targetSdk = 36
        versionCode = configuredVersionCode
        versionName = configuredVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
        buildConfigField("String", "GITHUB_CLIENT_ID", quotedBuildConfig(githubClientId))
        buildConfigField("String", "GITHUB_APP_CLIENT_ID", quotedBuildConfig(githubAppClientId))
        buildConfigField("String", "GITHUB_APP_SLUG", quotedBuildConfig(githubAppSlug))
        buildConfigField("String", "GITHUB_APP_ID", quotedBuildConfig(githubAppId))
        buildConfigField("String", "BACKEND_BASE_URL", quotedBuildConfig(backendBaseUrl))
        buildConfigField("String", "FIREBASE_PROJECT_ID", quotedBuildConfig(firebaseProjectId))
        buildConfigField("String", "FIREBASE_APP_ID", quotedBuildConfig(firebaseAppId))
        buildConfigField("String", "FIREBASE_API_KEY", quotedBuildConfig(firebaseApiKey))
        buildConfigField("String", "GITLAB_CLIENT_ID", quotedBuildConfig(gitlabClientId))
        buildConfigField("String", "GITLAB_REDIRECT_URI", quotedBuildConfig(gitlabRedirectUri))
        buildConfigField("String", "GITHUB_API_VERSION", "\"2022-11-28\"")
        buildConfigField("String", "GIT_COMMIT", quotedBuildConfig(gitCommit))
        buildConfigField("String", "GIT_REF", quotedBuildConfig(gitRef))
        buildConfigField("String", "BUILD_TIMESTAMP_UTC", quotedBuildConfig(buildTimestampUtc))
        buildConfigField("int", "ANDROID_MIN_SDK", "29")
        buildConfigField("int", "ANDROID_COMPILE_SDK", "36")
        buildConfigField("int", "ANDROID_TARGET_SDK", "36")
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"; versionNameSuffix = "-debug"
            // Debug package is registered separately in Firebase; use its own
            // app ID/API key, not the release client's (INVALID_APP_ID otherwise).
            if (firebaseDebugAppId.isNotBlank()) buildConfigField("String", "FIREBASE_APP_ID", quotedBuildConfig(firebaseDebugAppId))
            if (firebaseDebugApiKey.isNotBlank()) buildConfigField("String", "FIREBASE_API_KEY", quotedBuildConfig(firebaseDebugApiKey))
        }
        release { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") }
    }
    val keystorePath = System.getenv("GITHUB_ROCK_KEYSTORE_PATH")
    if (!keystorePath.isNullOrBlank()) {
        signingConfigs.create("githubRelease") { storeFile = file(keystorePath); storePassword = System.getenv("GITHUB_ROCK_KEYSTORE_PASSWORD"); keyAlias = System.getenv("GITHUB_ROCK_KEY_ALIAS"); keyPassword = System.getenv("GITHUB_ROCK_KEY_PASSWORD") }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("githubRelease")
    }
    // GitHub Rock distributes one installable APK rather than ABI-specific APKs.
    // Keep ABI splitting explicitly disabled so future Gradle/AGP changes cannot
    // silently turn the release into arm/x86 split artifacts.
    splits {
        abi {
            isEnable = false
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    buildFeatures { compose = true; buildConfig = true }
    packaging.resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/LICENSE.md", "META-INF/LICENSE-notice.md")
    testOptions.unitTests.isIncludeAndroidResources = true
    lint.abortOnError = true
}
kapt { correctErrorTypes = true }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(platform(libs.androidx.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.text.google.fonts)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.material.symbols.rounded)
    implementation(libs.material.symbols.rounded.filled)
    implementation("androidx.compose.runtime:runtime-saveable")
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    kapt(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation)
    implementation(libs.androidx.hilt.work)
    kapt(libs.androidx.hilt.compiler)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.paging)
    kapt(libs.androidx.room.compiler)
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.work)
    implementation(libs.coil.compose)
    implementation(libs.coil.svg)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.security)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.androidx.browser)
    implementation(libs.mlkit.translate)
    implementation(libs.mlkit.language.id)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.analytics)
    implementation("androidx.documentfile:documentfile:1.1.0")
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation(libs.compose.ui.test.junit4)
}

// Both release and .debug packages are registered Firebase Android apps
// in google-services.json, so google-services resource generation runs
// for every variant.
