import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(rootProject.ext["kotlin.jvmTarget"] as JvmTarget)
        }
    }
    js {
        compilerOptions {
            target.set("es2015")
        }
        binaries.executable()
        useEsModules()
        generateTypeScriptDefinitions()
        browser {}
    }
    sourceSets {
        all {
            languageSettings.optIn("kotlin.js.ExperimentalJsExport")
        }
        commonMain {
            dependencies {
                implementation(libs.kotlin.stdlib)
            }
        }
        jvmTest {
            dependencies {
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlin.test)
            }
        }
    }
}

// Local, read-only page replay. Keep the CLI and JSON adapter off production classpaths.
val pageTest = kotlin.targets.getByName("jvm").compilations.getByName("test")
tasks.register<JavaExec>("verifyPages") {
    classpath(pageTest.output.allOutputs, pageTest.runtimeDependencyFiles)
    mainClass.set("li.songe.selector.PageReplayKt")
    standardInput = System.`in`
}
