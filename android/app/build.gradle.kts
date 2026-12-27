import com.github.triplet.gradle.androidpublisher.ReleaseStatus
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.play.publisher)
}

// Off unless the build asks: -PkeeperJourney, set to true in gradle.properties since 1.5.0.
val keeperJourneyEnabled = (findProperty("keeperJourney") as? String)?.toBoolean() ?: false

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
  if (keystorePropsFile.exists()) {
    keystorePropsFile.inputStream().use { load(it) }
  }
}

android {
  namespace = "com.elsewheremusic.app"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.elsewheremusic.app"
    minSdk = 26
    targetSdk = 36
    versionCode = 31
    versionName = "1.7.14"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    buildConfigField("boolean", "KEEPER_JOURNEY", keeperJourneyEnabled.toString())
  }

  signingConfigs {
    val storePath = keystoreProps.getProperty("storeFile") ?: System.getenv("ELSEWHERE_KEYSTORE_PATH")
    if (!storePath.isNullOrBlank()) {
      create("release") {
        storeFile = file(storePath)
        storePassword = keystoreProps.getProperty("storePassword") ?: System.getenv("ELSEWHERE_KEYSTORE_PASSWORD")
        keyAlias = keystoreProps.getProperty("keyAlias") ?: System.getenv("ELSEWHERE_KEY_ALIAS")
        keyPassword = keystoreProps.getProperty("keyPassword") ?: System.getenv("ELSEWHERE_KEY_PASSWORD")
      }
    }
  }

  if (project.hasProperty("preview")) {
    sourceSets.getByName("debug").res.srcDir("src/preview/res")
  }

  buildTypes {
    debug {
      // ./gradlew installDebug -Ppreview installs next to the Play app (own id, own data).
      if (project.hasProperty("preview")) applicationIdSuffix = ".preview"
    }
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      signingConfig = signingConfigs.findByName("release")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

// Gradle Play Publisher, keyless: it uses your gcloud Application Default Credentials and
// that already impersonates the publisher service account (the org policy blocks JSON keys).
// One-time login: see android/RELEASE.md. No key file exists or is read.
play {
  useApplicationDefaultCredentials.set(true)
  track.set("internal")
  defaultToAppBundles.set(true)
  // COMPLETED publishes straight to Internal testing (app accepted by Play 2026-12-10). Use DRAFT only to stage.
  releaseStatus.set(ReleaseStatus.COMPLETED)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material3.adaptive)
  implementation(libs.androidx.window.core)
  implementation(libs.androidx.compose.material.icons.extended)

  // Serialization, Audio, Cast & Artwork
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.androidx.appcompat)
  implementation(libs.androidx.mediarouter)
  implementation(libs.play.services.cast.framework)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.exoplayer.hls)
  implementation(libs.androidx.media3.common)
  implementation(libs.androidx.media3.session)
  implementation(libs.coil.compose)
  implementation(libs.zxing.core)
  implementation(libs.okhttp)
  implementation(libs.play.app.update)
  implementation(libs.play.app.update.ktx)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}
