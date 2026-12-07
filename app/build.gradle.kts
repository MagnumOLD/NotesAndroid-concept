plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val githubRunNumber = providers.environmentVariable("GITHUB_RUN_NUMBER")
    .orElse("0")
    .get()
    .toInt()

val gitCommit = providers.environmentVariable("APP_GIT_COMMIT")
    .orElse(providers.environmentVariable("GITHUB_SHA"))
    .orElse(
        providers.exec {
            commandLine("git", "rev-parse", "--short=7", "HEAD")
        }.standardOutput.asText.map { it.trim() }
    )
    .get()
    .take(7)

android {
    namespace = "com.magnumold.notes"
    compileSdk = 35

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.magnumold.notes.concept"
        minSdk = 23
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // GitHub Actions run numbers are unique and increasing for this workflow.
        // Keep local builds on the original development version.
        versionCode = if (githubRunNumber > 0) 100_000 + githubRunNumber else 1
        versionName = if (githubRunNumber > 0) "1.0.$githubRunNumber" else "1.0.0-concept"
        buildConfigField("String", "GIT_COMMIT", "\"$gitCommit\"")
    }

    testOptions {
        unitTests.all {
            // The explicit Test receiver is required by the Kotlin DSL action overload.
            // Use Maven Central's canonical endpoint for Robolectric runtime artifacts.
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
            it.systemProperty("robolectric.dependency.repo.id", "mavenCentral")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
