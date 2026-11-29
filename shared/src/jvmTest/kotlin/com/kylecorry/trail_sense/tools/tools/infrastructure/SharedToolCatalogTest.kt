package com.kylecorry.trail_sense.tools.tools.infrastructure

import com.kylecorry.trail_sense.shared.text.ComposeAppStrings
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class SharedToolCatalogTest {
    @Test
    fun sharedHostsDoNotOfferClockOrLightMeter() = runTest {
        val strings = ComposeAppStrings.load { it.name }
        val ids = sharedTools(
            strings,
            hasMotion = true,
            hasCompass = true,
            hasTorch = true,
            hasCamera = true
        ).map { it.id }

        assertFalse(ToolIds.CLOCK in ids)
        assertFalse(ToolIds.LIGHT_METER in ids)
        assertTrue(ToolIds.NAVIGATION in ids)
    }
}
