package com.kylecorry.trail_sense.tools.turn_back.ui

import com.kylecorry.andromeda.preferences.Preferences
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class TurnBackRequestTest {
    @Test
    fun submillisecondRequestTimesRemainCurrentAfterPreferenceMillisecondTruncation() {
        val preferences = Preferences(MapSettings())
        val turnBack = Instant.parse("2026-03-01T12:00:00.123456789Z")
        val returnTime = Instant.parse("2026-03-01T16:00:00.987654321Z")
        preferences.putInstant(TurnBackKeys.PREF_TURN_BACK_TIME, turnBack)
        preferences.putInstant(TurnBackKeys.PREF_TURN_BACK_RETURN_TIME, returnTime)
        val request = TurnBackAlertRequest(turnBack, returnTime, revision = 7)

        assertTrue(isCurrentTurnBackRequest(preferences, request, revision = 7))
    }

    @Test
    fun staleRevisionAndChangedTimesAreNotCurrent() {
        val preferences = Preferences(MapSettings())
        val turnBack = Instant.parse("2026-03-01T12:00:00Z")
        val returnTime = Instant.parse("2026-03-01T16:00:00Z")
        preferences.putInstant(TurnBackKeys.PREF_TURN_BACK_TIME, turnBack)
        preferences.putInstant(TurnBackKeys.PREF_TURN_BACK_RETURN_TIME, returnTime)
        val request = TurnBackAlertRequest(turnBack, returnTime, revision = 7)

        assertFalse(isCurrentTurnBackRequest(preferences, request, revision = 8))
        preferences.putInstant(TurnBackKeys.PREF_TURN_BACK_RETURN_TIME, Instant.parse("2026-03-01T17:00:00Z"))
        assertFalse(isCurrentTurnBackRequest(preferences, request, revision = 7))
    }
}
