package com.kylecorry.trail_sense.settings.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UnitPresetTest {
    @Test
    fun identifiesPresetsAndMixedUnits() {
        assertEquals(UnitPreset.Metric, UnitPreset.matching("meters", "c", "kg", "hpa"))
        assertEquals(UnitPreset.Imperial, UnitPreset.matching("feet_miles", "f", "lbs", null))
        assertNull(UnitPreset.matching("meters", "f", "kg", "hpa"))
        assertNull(UnitPreset.matching("meters", "c", "kg", "in"))
    }
}
