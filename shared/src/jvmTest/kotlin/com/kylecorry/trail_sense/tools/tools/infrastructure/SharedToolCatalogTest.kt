package com.kylecorry.trail_sense.tools.tools.infrastructure

import com.kylecorry.trail_sense.shared.text.ComposeAppStrings
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SharedToolCatalogTest {
    @Test
    fun sharedHostsDoNotOfferClockOrLightMeter() {
        val ids = sharedTools(
            ComposeAppStrings { it.name },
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
