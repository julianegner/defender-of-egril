plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.androidAssetPack) apply false
    alias(libs.plugins.jetbrainsCompose) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinJvm) apply false
    id("io.gitlab.arturbosch.detekt") version "1.23.8"
}

// Detekt is limited to unused-code rules (see config/detekt/detekt.yml) and scans
// the Kotlin source roots of all modules from the root project.
detekt {
    buildUponDefaultConfig = false
    config.setFrom(files("config/detekt/detekt.yml"))
    parallel = true
    // Existing findings would fail the build; results are reported and uploaded as an artifact instead.
    ignoreFailures = true
    reports {
        html.required = true
        sarif.required = true
    }
    source.setFrom(
        files(
            "frontend/composeApp/src",
            "frontend/assetPack/src",
            "shared/mapgen/src",
            "shared/png-encoder/src",
            "servers/backend/src",
        ),
    )
}
