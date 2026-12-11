package com.kylecorry.trail_sense.shared

import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.shared.text.PlatformFormats
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.stubbing.Answer
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class ArrivalTimeTest {
    @Test
    fun distinguishesTodayTomorrowAndLaterAcrossYearEnd() {
        val prefs = mock<UserPreferences>()
        whenever(prefs.use24HourTime).thenReturn(true)
        val strings = mock<AppStrings>(defaultAnswer = Answer<Any> { "Tomorrow" })
        val platform = mock<PlatformFormats>()
        whenever(platform.formatDate(any(), any(), any(), any())).thenReturn("Jan 2")
        val formatter = FormatService(strings, platform, prefs)
        val zone = TimeZone.currentSystemDefault()
        val now = LocalDateTime(2026, 12, 31, 23, 30).toInstant(zone)
        fun arrival(date: String) = formatter.formatArrival(now, LocalDateTime.parse(date).toInstant(zone))

        assertEquals("23:50", arrival("2026-12-31T23:50"))
        assertEquals("Tomorrow 1:30", arrival("2027-01-01T01:30"))
        assertEquals("Jan 2 12:30", arrival("2027-01-02T12:30"))
    }
}
