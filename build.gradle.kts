import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget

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


subprojects {
    if (!path.startsWith(":feature:")) return@subprojects
    val featureName = name
    plugins.withId("com.android.kotlin.multiplatform.library") {
        extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension> {
            targets.configureEach {
                if (this is KotlinMultiplatformAndroidLibraryTarget) {
                    namespace = "com.kylecorry.trail_sense.feature.$featureName"
                    compileSdk {
                        version = release(37) { minorApiLevel = 2 }
                    }
                    minSdk = 24
                    compilerOptions {
                        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
                    }
                }
            }
            jvm {
                testRuns["test"].executionTask.configure { useJUnitPlatform() }
                compilerOptions {
                    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
                }
            }
            iosArm64()
            iosSimulatorArm64()
            @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
            wasmJs {
                browser()
            }
            sourceSets {
                commonMain.dependencies {
                    api(project(":core"))
                }
                commonTest.dependencies {
                    implementation(kotlin("test"))
                    implementation(libs.kotlinx.coroutines.test)
                }
                jvmTest.dependencies {
                    implementation(kotlin("test-junit5"))
                    runtimeOnly(libs.junit.jupiter.engine)
                    runtimeOnly(libs.junit.platform.launcher)
                }
            }
        }
    }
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
