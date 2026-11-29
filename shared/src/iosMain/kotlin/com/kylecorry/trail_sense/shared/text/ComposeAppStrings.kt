package com.kylecorry.trail_sense.shared.text

internal suspend fun loadIosAppStrings() = ComposeAppStrings.load(::iosSystemString)
