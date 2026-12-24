import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.maven.MavenModule
import org.gradle.maven.MavenPomArtifact
import org.w3c.dom.Element

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.datapulse.qvxnrt"
    minSdk = 24
    targetSdk = 37
    versionCode = 1
    versionName = "0.1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

abstract class GenerateOpenSourceLicensesTask : DefaultTask() {
  @get:Input
  abstract val licenseEntries: ListProperty<String>

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @TaskAction
  fun generate() {
    val dir = outputDir.get().asFile
    dir.mkdirs()
    val outFile = dir.resolve("open_source_licenses.json")
    fun esc(s: String): String = buildString(s.length + 4) {
      for (ch in s) {
        when (ch) {
          '\\' -> append("\\\\")
          '"' -> append("\\\"")
          '\n' -> append("\\n")
          '\r' -> append("\\r")
          '\t' -> append("\\t")
          else -> append(ch)
        }
      }
    }
    val json = licenseEntries.get().sorted().joinToString(
      prefix = "[\n",
      postfix = "\n]\n",
      separator = ",\n"
    ) { raw ->
      val parts = raw.split("|", limit = 5)
      val name = esc(parts.getOrElse(0) { "" })
      val coords = esc(parts.getOrElse(1) { "" })
      val version = esc(parts.getOrElse(2) { "" })
      val license = esc(parts.getOrElse(3) { "" })
      val url = esc(parts.getOrElse(4) { "" })
      """  {"name":"$name","coordinates":"$coords","version":"$version","license":"$license","url":"$url"}"""
    }
    outFile.writeText(json, Charsets.UTF_8)
  }
}

fun extractPomInfo(pomFile: java.io.File): Triple<String?, String?, String?> {
  return runCatching {
    val doc = DocumentBuilderFactory.newInstance().apply {
      setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }.newDocumentBuilder().parse(pomFile)
    doc.documentElement.normalize()
    val children = doc.documentElement.childNodes
    var projectName: String? = null
    var licenseName: String? = null
    var licenseUrl: String? = null
    for (i in 0 until children.length) {
      val node = children.item(i) as? Element ?: continue
      when (node.tagName) {
        "name" -> projectName = node.textContent?.trim()?.takeIf { it.isNotEmpty() }
        "licenses" -> {
          val licNodes = node.getElementsByTagName("license")
          if (licNodes.length > 0) {
            val lic = licNodes.item(0) as Element
            licenseName = lic.getElementsByTagName("name").item(0)?.textContent?.trim()?.takeIf { it.isNotEmpty() }
            licenseUrl = lic.getElementsByTagName("url").item(0)?.textContent?.trim()?.takeIf { it.isNotEmpty() }
          }
        }
      }
    }
    Triple(projectName, licenseName, licenseUrl)
  }.getOrDefault(Triple(null, null, null))
}

val generateOpenSourceLicenses = tasks.register<GenerateOpenSourceLicensesTask>(
  "generateOpenSourceLicenses"
) {
  val entriesProvider = provider {
    val moduleIds = configurations.named("releaseRuntimeClasspath")
      .get()
      .incoming
      .resolutionResult
      .allComponents
      .mapNotNull { it.id as? ModuleComponentIdentifier }
      .distinctBy { "${it.group}:${it.module}:${it.version}" }
      .sortedBy { "${it.group}:${it.module}" }

    val pomResults = dependencies.createArtifactResolutionQuery()
      .forComponents(moduleIds)
      .withArtifacts(MavenModule::class.java, MavenPomArtifact::class.java)
      .execute()

    val pomByKey = mutableMapOf<String, Triple<String?, String?, String?>>()
    for (comp in pomResults.resolvedComponents) {
      val id = comp.id as? ModuleComponentIdentifier ?: continue
      val pomArtifact = comp.getArtifacts(MavenPomArtifact::class.java)
        .filterIsInstance<org.gradle.api.artifacts.result.ResolvedArtifactResult>()
        .firstOrNull() ?: continue
      pomByKey["${id.group}:${id.module}:${id.version}"] = extractPomInfo(pomArtifact.file)
    }

    moduleIds.map { id ->
      val key = "${id.group}:${id.module}:${id.version}"
      val (pomName, pomLicName, pomLicUrl) = pomByKey[key] ?: Triple(null, null, null)
      val displayName = pomName ?: id.module
      val licenseName = pomLicName ?: when {
        id.group.startsWith("androidx.") || id.group.startsWith("com.google.") ||
          id.group.startsWith("org.jetbrains.") -> "Apache License 2.0"
        else -> "See repository"
      }
      val licenseUrl = pomLicUrl ?: if (licenseName.contains("Apache", ignoreCase = true)) {
        "https://www.apache.org/licenses/LICENSE-2.0.txt"
      } else ""
      listOf(displayName, "${id.group}:${id.module}", id.version, licenseName, licenseUrl)
        .joinToString("|") { it.replace("|", "/") }
    }
  }
  licenseEntries.set(entriesProvider)
}

androidComponents {
  onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(
      generateOpenSourceLicenses,
      GenerateOpenSourceLicensesTask::outputDir
    )
  }
}

