// Repository implementations and data sources. Knows the domain, nothing about the UI.
plugins {
  id("com.android.library")
  alias(libs.plugins.ksp)
}

// Built as an Android library only to reuse the cached Kotlin toolchain. It declares no
// Android dependencies and must not import android.*: keep it pure Kotlin.
android {
  namespace = "com.aurelia.seatselect.core.data"
  compileSdk = 37
  defaultConfig { minSdk = 26 }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  api(project(":core:domain"))
  implementation(libs.hilt.core)
  ksp(libs.hilt.compiler)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}

// Architecture guard: this layer must stay framework-free. Fails the build on android.* / androidx.*.
val checkPureKotlin = tasks.register("checkPureKotlin") {
  val sources = fileTree("src/main/kotlin")
  inputs.files(sources)
  doLast {
    val forbidden = Regex("^import androidx?\\.", RegexOption.MULTILINE)
    val offenders = sources.files.filter { forbidden.containsMatchIn(it.readText()) }.map { it.name }
    check(offenders.isEmpty()) { "Framework imports are not allowed in ${project.path}: $offenders" }
  }
}
tasks.named("preBuild") { dependsOn(checkPureKotlin) }
