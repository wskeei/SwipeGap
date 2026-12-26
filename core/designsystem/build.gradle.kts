import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

kotlin {
    jvm {
        compilerOptions.jvmTarget.set(rootProject.ext["kotlin.jvmTarget"] as JvmTarget)
    }
    js { browser() }
    sourceSets {
        jvmTest.dependencies { implementation(libs.junit) }
    }
}
