import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties
import java.time.LocalDate

val sdpVersionFile = rootProject.file("gradle/version.properties")
require(sdpVersionFile.isFile) {
    "Missing SwipeGap version metadata: ${sdpVersionFile.absolutePath}"
}
val sdpVersionLines = sdpVersionFile.readLines()
val canonicalVersionPropertyRegex = Regex("^[A-Za-z][A-Za-z0-9]*=[^=]*$")
val invalidVersionPropertyLine = sdpVersionLines.firstOrNull { line ->
    line.isNotEmpty() && !line.startsWith('#') && !line.startsWith('!') &&
        !canonicalVersionPropertyRegex.matches(line)
}
require(invalidVersionPropertyLine == null) {
    "SwipeGap version metadata contains a non-canonical property line"
}
val sdpVersionKeys = sdpVersionLines
    .asSequence()
    .filter { it.isNotEmpty() && !it.startsWith('#') && !it.startsWith('!') }
    .map { it.substringBefore('=').trim() }
    .toList()
listOf("versionName", "versionCode", "upstreamBase", "upstreamVersionCode").forEach { key ->
    require(sdpVersionKeys.count { it == key } == 1) {
        "SwipeGap version metadata must contain exactly one $key entry"
    }
}
val sdpVersionProperties = Properties().apply {
    sdpVersionFile.inputStream().use(::load)
}

fun requiredSdpVersionProperty(name: String): String =
    sdpVersionProperties.getProperty(name)?.trim()?.takeIf { it.isNotEmpty() }
        ?: error("Missing required SwipeGap version property: $name")

val sdpVersionName = requiredSdpVersionProperty("versionName")
val sdpVersionCodeText = requiredSdpVersionProperty("versionCode")
val sdpUpstreamBase = requiredSdpVersionProperty("upstreamBase")
val sdpUpstreamVersionCodeText = requiredSdpVersionProperty("upstreamVersionCode")
val calVerMatch = Regex("^([0-9]{2})\\.([0-9]{4})\\.([1-9][0-9]*)$").matchEntire(sdpVersionName)
val validCalVer = calVerMatch?.let { match ->
    val (year, mmdd, serial) = match.destructured
    serial.toIntOrNull() != null && runCatching {
        LocalDate.of(2000 + year.toInt(), mmdd.take(2).toInt(), mmdd.takeLast(2).toInt())
    }.isSuccess
} == true
val historicalStable = sdpVersionName.matches(Regex("^[0-4]\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)$"))
require(validCalVer || historicalStable) {
    "Invalid stable SwipeGap versionName (CalVer YY.MMDD.R or historical SemVer): $sdpVersionName"
}
require(sdpVersionCodeText.matches(Regex("^[1-9][0-9]*$"))) {
    "Invalid SwipeGap versionCode: $sdpVersionCodeText"
}
val sdpVersionCode = sdpVersionCodeText.toIntOrNull()?.takeIf { it > 0 }
    ?: error("SwipeGap versionCode is outside the supported integer range: $sdpVersionCodeText")
val sdpUpstreamVersionCode = sdpUpstreamVersionCodeText.toIntOrNull()?.takeIf { it > 0 }
    ?: error("SwipeGap upstreamVersionCode is outside the supported integer range: $sdpUpstreamVersionCodeText")
require(sdpUpstreamVersionCodeText.matches(Regex("^[1-9][0-9]*$"))) {
    "Invalid SwipeGap upstreamVersionCode: $sdpUpstreamVersionCodeText"
}
require(sdpVersionCode > sdpUpstreamVersionCode) {
    "SwipeGap versionCode must be greater than upstreamVersionCode $sdpUpstreamVersionCode"
}
require(sdpUpstreamBase.matches(Regex("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)$"))) {
    "Invalid SwipeGap upstreamBase: $sdpUpstreamBase"
}

// Track both HEAD and exact tags as Gradle inputs, including tags added to an existing commit.
val (commitId, commitSeconds) = providers.exec {
    workingDir = rootDir
    commandLine("git", "log", "-1", "--format=%H %ct")
}.standardOutput.asText.get().trim().split(" ")
// CI builds the stable version before the annotated tag exists. Keep local debug suffixes.
val releaseCandidate = providers.gradleProperty("swipegapCandidate").orNull == "true"
val unsignedRelease = releaseCandidate || providers.gradleProperty("swipegapUnsigned").orNull == "true"
val exactTag = if (releaseCandidate) "v$sdpVersionName" else providers.exec {
    workingDir = rootDir
    commandLine("git", "describe", "--tags", "--exact-match")
    isIgnoreExitValue = true
}.standardOutput.asText.get().trim()

val debugSuffixPairList by lazy {
    javax.xml.parsers.DocumentBuilderFactory
        .newInstance()
        .newDocumentBuilder()
        .parse(file("$projectDir/src/main/res/values/strings.xml"))
        .documentElement.getElementsByTagName("string").run {
            (0 until length).mapNotNull { i ->
                val node = item(i)
                if (node.attributes.getNamedItem("debug_suffix") != null) {
                    val key = node.attributes.getNamedItem("name").nodeValue
                    val value = node.textContent
                    key to value
                } else {
                    null
                }
            }
        }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlinx.atomicfu)
    alias(libs.plugins.google.ksp)
    alias(libs.plugins.remap)
    alias(libs.plugins.loc)
}

abstract class OfflineDocuments : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val documents: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun writeAssets() {
        val folder = output.get().asFile.resolve("offline")
        documents.forEach { source ->
            val file = folder.resolve(if (source.name.startsWith("terms.")) "docs/${source.name}" else source.name)
            source.copyTo(file, overwrite = true)
        }
    }
}

androidComponents.onVariants { variant ->
    val task = tasks.register<OfflineDocuments>("generate${variant.name.replaceFirstChar { it.uppercase() }}Documents") {
        documents.from(rootProject.files("PRIVACY.md", "PRIVACY.en.md", "docs/terms.md", "docs/terms.en.md", "CHANGELOG.md", "LICENSE"))
    }
    variant.sources.assets?.addGeneratedSourceDirectory(task, OfflineDocuments::output)
}

android {
    namespace = rootProject.ext["android.namespace"].toString()
    compileSdk = rootProject.ext["android.compileSdk"] as Int
    buildToolsVersion = rootProject.ext["android.buildToolsVersion"].toString()

    defaultConfig {
        minSdk = rootProject.ext["android.minSdk"] as Int
        targetSdk = rootProject.ext["android.targetSdk"] as Int

        applicationId = "io.github.wskeei.swipegap"
        versionCode = sdpVersionCode
        versionName = sdpVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        androidResources {
            localeFilters += listOf("zh", "en")
        }
        ndk {
            // noinspection ChromeOsAbiSupport
            abiFilters += listOf("arm64-v8a", "x86_64")
        }

        manifestPlaceholders["commitId"] = commitId
        manifestPlaceholders["commitTime"] = commitSeconds + "000"
        manifestPlaceholders["tagName"] = exactTag
    }

    buildFeatures {
        compose = true
        aidl = true
        resValues = true
    }

    val releaseSigningConfig = if (unsignedRelease) {
        null
    } else if (project.hasProperty("GKD_STORE_FILE")) {
        signingConfigs.create("github") {
            storeFile = file(project.properties["GKD_STORE_FILE"] as String)
            storePassword = project.findProperty("GKD_STORE_PASSWORD")?.toString()
            keyAlias = project.findProperty("GKD_KEY_ALIAS")?.toString()
            keyPassword = project.findProperty("GKD_KEY_PASSWORD")?.toString()
        }
    } else {
        signingConfigs.getByName("debug")
    }

    buildTypes {
        all {
            if (exactTag.isEmpty()) versionNameSuffix = "-" + commitId.take(7)
        }
        release {
            signingConfig = releaseSigningConfig
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            // Opt-in device replay must not upgrade an existing debug installation.
            applicationIdSuffix = if (providers.gradleProperty("swipegapPerfLab").orNull == "true") {
                ".perflab"
            } else ".debug"
            resValue("color", "better_black", "#FF5D92")
            debugSuffixPairList.onEach { (key, value) ->
                resValue("string", key, "$value-debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = rootProject.ext["android.javaVersion"] as JavaVersion
        targetCompatibility = rootProject.ext["android.javaVersion"] as JavaVersion
    }
    dependenciesInfo.includeInApk = false
    packaging.resources.excludes += setOf(
        // https://github.com/Kotlin/kotlinx.coroutines/issues/2023
        "META-INF/**", "**/attach_hotspot_windows.dll",

        "**.properties", "**.bin", "**/*.proto",
        "**/kotlin-tooling-metadata.json",

        // ktor
        "**/custom.config.conf",
        "**/custom.config.yaml",
    )
}

kotlin {
    compilerOptions {
        jvmTarget.set(rootProject.ext["kotlin.jvmTarget"] as JvmTarget)
        freeCompilerArgs.addAll(
            "-opt-in=kotlin.contracts.ExperimentalContracts",
            "-opt-in=kotlinx.coroutines.FlowPreview",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=kotlinx.serialization.ExperimentalSerializationApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
}

// https://developer.android.com/jetpack/androidx/releases/room?hl=zh-cn#compiler-options
room {
    schemaDirectory("$projectDir/schemas")
}

composeCompiler {
    reportsDestination = layout.buildDirectory.dir("compose_compiler")
    stabilityConfigurationFiles.addAll(
        rootProject.layout.projectDirectory.file("stability_config.conf"),
    )
}

loc {
    template = "{packageName}.{methodName}({fileName}:{lineNumber})"
}

dependencies {
    implementation(libs.kotlin.stdlib)

    implementation(project(":selector"))
    implementation(project(":core:policy"))
    implementation(project(":core:analytics"))
    implementation(project(":core:designsystem"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.service)

    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.animation)
    implementation(libs.compose.animation.graphics)
    implementation(libs.compose.icons.core)
    implementation(libs.compose.preview)
    debugImplementation(libs.compose.tooling)

    implementation(libs.compose.activity)
    implementation(libs.compose.material3)

    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.uiautomator)

    compileOnly(project(":hidden_api"))
    implementation(libs.rikka.shizuku.api)
    implementation(libs.rikka.shizuku.provider)
    implementation(libs.lsposed.hiddenapibypass)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.paging)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.paging.compose)

    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.content.negotiation)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    implementation(libs.google.accompanist.drawablepainter)

    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    // https://github.com/Kotlin/kotlinx-atomicfu/issues/145
    implementation(libs.kotlinx.atomicfu)

    implementation(libs.activityResultLauncher)

    implementation(libs.reorderable)

    implementation(libs.androidx.splashscreen)

    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.coil.gif)
    implementation(libs.telephoto.zoomable)

    implementation(libs.exp4j)

    implementation(libs.toaster)
    implementation(libs.permissions)
    implementation(libs.device)

    implementation(libs.json5)
    compileOnly(libs.loc.annotation)


    implementation(libs.vico.compose)
    implementation(libs.vico.core)
}
