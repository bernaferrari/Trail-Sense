package com.kylecorry.trail_sense.shared.resources

import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.number_days
import com.kylecorry.trail_sense.shared.generated.resources.weight_entries
import com.kylecorry.trail_sense.shared.text.ComposeAppStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class LocalizedSharedStringsTest {
    @Test
    fun pluralRulesAndArrayValuesFollowTheLoadedLocale() = runTest {
        val previous = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.US)
            val english = ComposeAppStrings.load { it.name }
            assertEquals("1 day", english.plural(Res.plurals.number_days, 1, 1))
            assertEquals("2 days", english.plural(Res.plurals.number_days, 2, 2))

            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ru"))
            val russian = ComposeAppStrings.load { it.name }
            assertEquals("21 день", russian.plural(Res.plurals.number_days, 21, 21))
            assertEquals("22 дня", russian.plural(Res.plurals.number_days, 22, 22))
            assertEquals("25 дней", russian.plural(Res.plurals.number_days, 25, 25))

            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
            val portuguese = ComposeAppStrings.load { it.name }
            assertEquals(listOf("Quilogramas", "Libras", "Pedra"), portuguese.array(Res.array.weight_entries))
            assertEquals("2 days", english.plural(Res.plurals.number_days, 2, 2))
        } finally {
            java.util.Locale.setDefault(previous)
        }
    }
}
