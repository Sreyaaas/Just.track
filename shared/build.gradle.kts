plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

kotlin {
  jvmToolchain(17)

  androidLibrary {
    namespace = "com.justtrack.shared"
    compileSdk = 36
    minSdk = 26
    withHostTest {}
  }

  // Built on a Mac; Windows skips these targets.
  listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
    target.binaries.framework {
      baseName = "Shared"
      isStatic = true
    }
  }

  sourceSets {
    commonMain.dependencies {
      api(libs.androidx.room.runtime)
      api(libs.kotlinx.coroutines.core)
      api(libs.kotlinx.serialization.json)
      api(libs.kotlinx.datetime)
    }
    getByName("androidHostTest").dependencies {
      implementation(libs.junit)
      implementation(libs.kotlinx.coroutines.test)
    }
    iosMain.dependencies {
      implementation(libs.androidx.sqlite.bundled)
    }
  }
}

dependencies {
  add("kspAndroid", libs.androidx.room.compiler)
  add("kspIosArm64", libs.androidx.room.compiler)
  add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}
