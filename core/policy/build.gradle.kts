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

val replay = kotlin.targets.getByName("jvm").compilations.getByName("test")
tasks.register<JavaExec>("replayDecisions") {
    classpath(replay.output.allOutputs, replay.runtimeDependencyFiles)
    mainClass.set("io.github.wskeei.swipegap.policy.InterventionTestKt")
    standardInput = System.`in`
}
