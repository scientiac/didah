import com.android.build.api.variant.FilterConfiguration

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val appVersionName: String =
  (project.findProperty("versionName") as String?)?.removePrefix("v")?.takeIf { it.isNotBlank() }
    ?: "1.0.3"

fun computeBaseVersionCode(version: String): Int {
  val parts = version.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
  val major = parts.getOrElse(0) { 1 }
  val minor = parts.getOrElse(1) { 0 }
  val patch = parts.getOrElse(2) { 0 }
  return major * 1_000_000 + minor * 10_000 + patch * 10
}

val baseVersionCode = computeBaseVersionCode(appVersionName)
val abiOffsets = mapOf(
  "armeabi-v7a" to 1,
  "arm64-v8a" to 2,
  "x86" to 3,
  "x86_64" to 4,
)

val buildAbiSplits =
  (project.findProperty("splitAbis") as String?)?.toBoolean()
    ?: gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }

val keystorePath = System.getenv("KEYSTORE_PATH")
val hasReleaseSigning = !keystorePath.isNullOrBlank() && file(keystorePath).exists()

android {
  namespace = "com.didah.app"
  compileSdk = 37
  compileSdkMinor = 2
  buildToolsVersion = "37.0.0"

  defaultConfig {
    applicationId = "com.didah.app"
    minSdk = 26
    targetSdk = 37
    versionCode = baseVersionCode
    versionName = appVersionName
  }

  signingConfigs {
    if (hasReleaseSigning) {
      create("release") {
        storeFile = file(keystorePath!!)
        storePassword = System.getenv("KEYSTORE_PASSWORD")
        keyAlias = System.getenv("KEY_ALIAS")
        keyPassword = System.getenv("KEY_PASSWORD")
      }
    }
  }

  splits {
    abi {
      isEnable = buildAbiSplits
      reset()
      include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
      isUniversalApk = false
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (hasReleaseSigning) {
        signingConfig = signingConfigs.getByName("release")
      }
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

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

androidComponents {
  onVariants(selector().withBuildType("release")) { variant ->
    variant.outputs.forEach { output ->
      val abi = output.filters.find { it.filterType == FilterConfiguration.FilterType.ABI }?.identifier
      val offset = abiOffsets[abi] ?: 0
      output.versionCode.set(baseVersionCode + offset)
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  debugImplementation(libs.androidx.compose.ui.tooling)

  implementation(libs.androidx.datastore.preferences)
  implementation(libs.kotlinx.coroutines.android)

  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
}
