import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

kotlin {
    jvm {
        compilerOptions.jvmTarget.set(rootProject.ext["kotlin.jvmTarget"] as JvmTarget)
    }
    js {
        useEsModules()
        compilerOptions {
            target.set("es2015")
            freeCompilerArgs.add("-Xes-long-as-bigint")
        }
        browser()
        binaries.executable()
    }
    sourceSets {
        jvmTest.dependencies { implementation(libs.junit) }
    }
}

// The static export evaluates this module at build time. No Kotlin runtime in browser code.
tasks.register<Sync>("websiteDemo") {
    dependsOn("jsProductionExecutableCompileSync")
    from(layout.buildDirectory.dir("compileSync/js/main/productionExecutable/kotlin")) {
        include("*.mjs")
        exclude("*dom_api_compat*")
        filter { line -> if (line.startsWith("//# sourceMappingURL=")) null else line }
    }
    into(rootProject.layout.projectDirectory.dir("website/app/generated"))
}
