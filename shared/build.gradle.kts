import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinxSerialization)
}

val appVersion = "0.5.0"

// The AirLabs key is built in from local.properties (AIRLABS_API_KEY), else the environment. It never goes in the repo.
val airLabsKey: String = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.reader()?.use { load(it) }
}.getProperty("AIRLABS_API_KEY").orEmpty().ifBlank { providers.environmentVariable("AIRLABS_API_KEY").getOrElse("") }
    .trim().filter { it.isLetterOrDigit() || it == '-' || it == '_' }

/** Writes a small Kotlin file holding the build-time settings, so Android and iPhone both get them. */
val generateAppConfig = tasks.register("generateAppConfig") {
    val key = airLabsKey
    val version = appVersion
    val outDir = layout.buildDirectory.dir("generated/appconfig/kotlin")
    inputs.property("key", key)
    inputs.property("version", version)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().file("com/aviamitech/yogiflight/AppConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            "package com.aviamitech.yogiflight\n\n" +
                "internal object AppConfig {\n" +
                "    const val AIRLABS_API_KEY = \"$key\"\n" +
                "    const val VERSION = \"$version\"\n" +
                "}\n",
        )
    }
}

compose.resources {
    packageOfResClass = "com.aviamitech.yogiflight.resources"
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    // Not shipped: lets the shared rules and their tests run quickly on a PC.
    jvm()

    androidLibrary {
        namespace = "com.aviamitech.yogiflight.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateAppConfig)
        }
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.ui.backhandler)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)

            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.compose.material.icons.core)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }

    compilerOptions {
        optIn.add("kotlin.time.ExperimentalTime")
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}
