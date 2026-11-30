plugins {
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
}

tasks.named<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}

val orionRules = libs.orion
subprojects {
    plugins.withId("dev.detekt") {
        extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
            buildUponDefaultConfig.set(true)
            config.setFrom(rootProject.file("config/detekt/detekt.yml"))
            baseline.set(layout.projectDirectory.file("detekt-baseline.xml"))
            source.setFrom(fileTree("src") {
                include("main/java/**/*.kt", "main/kotlin/**/*.kt", "*Main/kotlin/**/*.kt")
            })
        }
        dependencies.add("detektPlugins", orionRules)
        tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
            jvmTarget = JavaVersion.VERSION_17.toString()
        }
    }
}
