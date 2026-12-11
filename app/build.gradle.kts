import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

/** Number of commits, so every build from a newer commit installs over an older one. */
fun gitCommitCount(): Int = runCatching {
  providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }
    .standardOutput.asText.get().trim().toInt()
}.getOrDefault(1)

/** The latest release tag, plus how many commits have landed since it: "1.1.0" or "1.1.0.14". */
fun gitVersionName(): String = runCatching {
  val described = providers.exec { commandLine("git", "describe", "--tags", "--long", "--match", "v*") }
    .standardOutput.asText.get().trim()
  val (tag, ahead) = Regex("""^v?(.+)-(\d+)-g[0-9a-f]+$""").find(described)!!.destructured
  if (ahead == "0") tag else "$tag.$ahead"
}.getOrDefault("1.0.0")

android {
  namespace = "com.justtrack.app"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.justtrack.app"
    minSdk = 26
    targetSdk = 36
    versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: gitCommitCount()
    versionName = System.getenv("VERSION_NAME")?.takeIf { it.isNotBlank() }?.removePrefix("v") ?: gitVersionName()
  }

  signingConfigs {
    create("release") {
      val envPath = System.getenv("ANDROID_KEYSTORE_PATH")
      if (!envPath.isNullOrBlank()) {
        storeFile = file(envPath)
        storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
        keyAlias = System.getenv("ANDROID_KEY_ALIAS")
        keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
      } else {
        val localPropsFile = listOf(
          rootProject.file("keystore.properties"),
          file("${System.getProperty("user.home")}/.just-track-keystore.properties"),
        ).firstOrNull { it.exists() }
        if (localPropsFile != null) {
          val props = Properties().apply { localPropsFile.inputStream().use { load(it) } }
          storeFile = file(props.getProperty("storeFile"))
          storePassword = props.getProperty("storePassword")
          keyAlias = props.getProperty("keyAlias")
          keyPassword = props.getProperty("keyPassword")
        }
      }
    }
  }

  buildTypes {
    release {
      val releaseSigning = signingConfigs.getByName("release")
      if (releaseSigning.storeFile != null) {
        signingConfig = releaseSigning
      }
      isMinifyEnabled = true
      isShrinkResources = true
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
    buildConfig = false
    shaders = false
  }

  testOptions {
    unitTests.isIncludeAndroidResources = true
    // Each Android version the tests run on is loaded whole; the default 512 MB runs out.
    unitTests.all { it.maxHeapSize = "2g" }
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

dependencies {
  implementation(project(":shared"))
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.biometric)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose & Material 3
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)

  // Room (SQLite local persistence)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.room.ktx)
  ksp(libs.androidx.room.compiler)

  // Jetpack Glance (Home-screen Widget)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)

  // Serialization
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.zxing.core)
  // Reads payment screenshots. The reader itself is part of Google Play services, so this adds very little.
  implementation(libs.mlkit.text)

  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Screen tests on the JVM: real Compose screens across Android versions, widths and font sizes
  testImplementation(composeBom)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.androidx.test.ext.junit)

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
