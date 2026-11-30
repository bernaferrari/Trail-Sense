plugins {
    id("andromeda.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":shared"))
            implementation(libs.kotlinx.atomicfu)
            api(libs.gadulka)
        }
        iosMain.dependencies { implementation(libs.audioCapture) }
        wasmJsMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-browser:0.5.0")
        }
        androidMain.dependencies {
            implementation(libs.ksensor.core)
            implementation(libs.kotlinx.coroutines.android)
            implementation(project(":core"))
            implementation(libs.androidx.core.ktx)
            implementation(libs.luna)
        }
    }
}
