plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.detekt)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

group = "com.kylecorry.trail_sense"
version = "1.0.0"

kotlin {
    android {
        namespace = "com.kylecorry.trail_sense.shared"
        compileSdk {
            version = release(37) {
                minorApiLevel = 2
            }
        }
        androidResources { enable = true }
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    jvm {
        testRuns["test"].executionTask.configure { useJUnitPlatform() }
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "TrailSenseShared"
            isStatic = true
        }
    }
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            binaries.executable()
            testTask {
                useKarma { useChromeHeadless() }
            }
        }
    }
    applyDefaultHierarchyTemplate()
    sourceSets {
        val portableMain = create("portableMain") { dependsOn(commonMain.get()) }
        val portableTest = create("portableTest") { dependsOn(commonTest.get()) }
        iosTest.get().dependsOn(portableTest)
        jvmTest.get().dependsOn(portableTest)
        wasmJsTest.get().dependsOn(portableTest)
        val desktopAndWebMain = create("desktopAndWebMain") { dependsOn(portableMain) }
        val desktopAndIosMain = create("desktopAndIosMain") { dependsOn(portableMain) }
        portableMain.dependencies {
            implementation("de.comahe.i18n4k:i18n4k-cldr-plural-rules:0.11.2")
        }
        val filePickerMain = create("filePickerMain") {
            dependsOn(commonMain.get())
            dependencies {
                implementation(libs.andromeda.files)
                implementation(libs.andromeda.pdf)
            }
        }
        val mobileSharingMain = create("mobileSharingMain") { dependsOn(filePickerMain) }
        val kitePdfMain = create("kitePdfMain") {
            dependsOn(commonMain.get())
            dependencies { implementation(libs.kitepdf.pdf) }
        }
        androidMain.get().dependsOn(kitePdfMain)
        iosMain.get().dependsOn(kitePdfMain)
        wasmJsMain.get().dependsOn(kitePdfMain)
        androidMain.get().dependsOn(mobileSharingMain)
        iosMain.get().dependsOn(mobileSharingMain)
        jvmMain.get().dependsOn(filePickerMain)
        iosMain.get().dependsOn(desktopAndIosMain)
        wasmJsMain.get().dependsOn(desktopAndWebMain)
        jvmMain.get().dependsOn(desktopAndIosMain)
        jvmMain.get().dependsOn(desktopAndWebMain)

        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.pdfbox)
            implementation(libs.kotlinx.coroutines.swing)
        }
        jvmTest.dependencies {
            implementation(kotlin("test-junit5"))
            runtimeOnly(libs.junit.jupiter.engine)
            runtimeOnly(libs.junit.platform.launcher)
        }
    }
    sourceSets.wasmJsMain.dependencies {
        implementation("org.jetbrains.kotlinx:kotlinx-browser:0.5.0")
        implementation(npm("pdfjs-dist", "6.5.438"))
    }

    sourceSets {
        commonMain.dependencies {
            // Domain models and calculations the shared UI and navigation build on
            api(project(":core"))
            api(project(":feature:guides"))
            api(project(":feature:maps"))
            implementation(project(":feature:navigation"))
            api(project(":feature:weather"))
            api(libs.sol)
            // Navigation 3 keys and the app's back stack
            api(libs.androidx.navigation3.runtime)
            implementation(libs.multiplatform.navigation3.ui)
            implementation(libs.cmp.adaptive.navigation3)
            // System back (gesture, button) as common navigation events
            implementation(libs.cmp.navigationevent.compose)
            // Screen view models and lifecycle effects
            implementation(libs.cmp.lifecycle.viewmodel.compose)
            implementation(libs.cmp.lifecycle.runtime.compose)
            implementation(libs.cmp.lifecycle.viewmodel.navigation3)
            implementation(libs.andromeda.qr)
            implementation(libs.andromeda.bitmaps)
            implementation(libs.andromeda.device)
            implementation(libs.andromeda.haptics)
            api(libs.kotlinx.serialization.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.atomicfu)
            implementation(libs.androidx.collection)
            implementation(libs.andromeda.markdown)

            // Compose Multiplatform artifacts
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(libs.cmp.material3)
            implementation(compose.ui)
            // @Preview on common composables (Android Studio renders them from the Android target)
            implementation(libs.cmp.ui.tooling.preview)
            implementation(compose.materialIconsExtended)
            // Google Sans Flex (OFL), the family's M3 Expressive typeface
            implementation(compose.components.resources)

            // Portable expressive theming
            implementation("com.materialkolor:material-kolor-material3:6.0.0")
            implementation(libs.filekit.core)
            implementation(libs.filekit.dialogs)
            implementation(libs.filekit.dialogs.compose)
            implementation(libs.andromeda.csv)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.multiplatform.settings.test)
        }

        iosMain.dependencies {
            implementation(libs.andromeda.camera)
            implementation(libs.andromeda.permissions)
            implementation(libs.andromeda.permissions.compose)
            implementation(libs.andromeda.clipboard)
        }

        androidMain.dependencies {
            api(libs.compose.foundation)
            api(libs.compose.material3)
            api(libs.compose.ui)
            implementation(libs.andromeda.camera)
            implementation(libs.andromeda.permissions)
            implementation(libs.andromeda.permissions.compose)
            implementation(libs.andromeda.clipboard)
        }
    }
}

dependencies {
    add("androidMainApi", platform(libs.compose.bom))
}

val syncSharedRawTexts = tasks.register<Sync>("syncSharedRawTexts") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    // English guides are maintained in guides/en-US; the copies in app resources are updated separately.
    from(rootProject.layout.projectDirectory.dir("guides/en-US")) {
        include("*.txt")
        into("files/trailtext/raw")
    }
    from(rootProject.layout.projectDirectory.dir("app/src/main/res")) {
        include("raw*/*.txt", "raw*/*.md", "raw*/*.json")
        into("files/trailtext")
    }
    from(rootProject.layout.projectDirectory.dir("app/src/main/assets")) {
        include(
            "survival_guide/**",
            "field_guide/**",
            "dem/**",
            "tides/**",
            "precipitation/**",
            "temperatures/**",
            "geoids.webp",
            "land.webp"
        )
        into("files/trailimages")
    }
    into(layout.buildDirectory.dir("generated/sharedRawResources/commonMain"))
}

val mergeSharedResources = tasks.register<Sync>("mergeSharedResources") {
    from(layout.projectDirectory.dir("src/commonMain/composeResources"))
    from(syncSharedRawTexts)
    into(layout.buildDirectory.dir("generated/sharedAppResources/commonMain"))
}

compose.resources {
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = mergeSharedResources.map { layout.buildDirectory.dir("generated/sharedAppResources/commonMain").get() }
    )
}

/**
 * Lists the app's bundled text files (`app/src/main/res/raw`) as [RawText] constants in `RawTexts`, so common code
 * names them the way Android code names `R.raw` resources. The files themselves stay in the app, which reads them.
 */
@CacheableTask
abstract class GenerateRawTextsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val rawFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val guideFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val names = rawFiles.files.filter { it.parentFile.name == "raw" }.map { it.nameWithoutExtension }.toSortedSet()
        val paths = (
            rawFiles.files.filter { it.extension in setOf("txt", "md", "json") }
                .map { "${it.parentFile.name}/${it.name}" } +
                guideFiles.files.map { "raw/${it.name}" }
            ).toSortedSet()
        val out = outputDir.get().asFile
        out.deleteRecursively()
        val file = File(out, "com/kylecorry/trail_sense/shared/text/RawTexts.kt")
        file.parentFile.mkdirs()
        file.writeText(buildString {
            appendLine("// Generated by :shared:generateRawTexts from app/src/main/res/raw. Do not edit.")
            appendLine("package com.kylecorry.trail_sense.shared.text")
            appendLine()
            appendLine("@Suppress(\"ObjectPropertyName\", \"unused\")")
            appendLine("object RawTexts {")
            names.forEach { appendLine("    val $it = RawText(\"$it\")") }
            appendLine("}")
            appendLine()
            appendLine("internal val bundledRawTextPaths = setOf(")
            paths.forEach { appendLine("    \"$it\",") }
            appendLine(")")
        })
    }
}

val generateRawTexts = tasks.register<GenerateRawTextsTask>("generateRawTexts") {
    rawFiles.from(
        rootProject.layout.projectDirectory.dir("app/src/main/res").asFileTree.matching {
            include("raw/*", "raw*/*.txt", "raw*/*.md", "raw*/*.json")
            exclude("raw/*.xml")
        }
    )
    guideFiles.from(
        rootProject.layout.projectDirectory.dir("guides/en-US").asFileTree.matching { include("*.txt") }
    )
    outputDir.set(layout.buildDirectory.dir("generated/rawTexts/commonMain/kotlin"))
}

kotlin.sourceSets.commonMain {
    kotlin.srcDir(generateRawTexts.map { it.outputDir })
}

compose.desktop {
    application {
        mainClass = "com.kylecorry.trail_sense.desktop.MainKt"
        nativeDistributions {
            packageName = "Trail Sense"
            packageVersion = "1.0.0"
            modules("java.sql", "java.logging", "java.prefs")
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb
            )
        }
    }
}
