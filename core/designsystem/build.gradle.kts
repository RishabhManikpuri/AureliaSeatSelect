// Theme and reusable Compose components. Knows nothing about flights or seats.
plugins {
  id("com.android.library")
  alias(libs.plugins.compose.compiler)
}

android {
  namespace = "com.aurelia.seatselect.core.designsystem"
  compileSdk = 37
  defaultConfig { minSdk = 26 }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures { compose = true }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  api(platform(libs.androidx.compose.bom))
  api(libs.androidx.compose.ui)
  api(libs.androidx.compose.material3)
  api(libs.androidx.compose.ui.tooling.preview)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Align Compose's transitive lifecycle/savedstate with the versions the app uses.
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.savedstate.compose)
}

// No JVM tests here (visual components are checked with previews/screenshots), so skip the unit-test variant.
androidComponents {
  beforeVariants { (it as com.android.build.api.variant.HasHostTestsBuilder).hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable = false }
}
