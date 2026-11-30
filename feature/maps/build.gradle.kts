plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.detekt)
}

group = "com.kylecorry.trail_sense"
version = "1.0.0"

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.cmp.ui.graphics)
        }
        commonTest.dependencies {
            implementation("com.squareup.okio:okio:3.18.2")
        }
    }
}
