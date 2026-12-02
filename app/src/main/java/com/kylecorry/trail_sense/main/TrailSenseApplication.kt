package com.kylecorry.trail_sense.main

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraXConfig
import com.kylecorry.trail_sense.BuildConfig
import com.kylecorry.trail_sense.settings.backup.BackupService
import com.kylecorry.trail_sense.shared.debugging.AppBuild

class TrailSenseApplication : Application(), CameraXConfig.Provider {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        BackupService.recoverInterruptedRestore(this)
    }

    override fun onCreate() {
        super.onCreate()
        AppBuild.configure(BuildConfig.DEBUG, BuildConfig.BUILD_TYPE)
        TrailSenseApplicationInitializer.initialize(this)
    }

    override fun getCameraXConfig(): CameraXConfig {
        return CameraXConfig.Builder.fromConfig(Camera2Config.defaultConfig())
            .setMinimumLoggingLevel(Log.ERROR).build()
    }
}
