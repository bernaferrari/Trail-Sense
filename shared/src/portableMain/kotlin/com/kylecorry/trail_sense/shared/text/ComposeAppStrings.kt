package com.kylecorry.trail_sense.shared.text

import androidx.compose.ui.text.intl.Locale
import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.allStringArrayResources
import com.kylecorry.trail_sense.shared.generated.resources.allStringResources
import com.kylecorry.trail_sense.shared.generated.resources.shared_plural_forms
import de.comahe.i18n4k.cldr.plurals.PluralRule
import de.comahe.i18n4k.cldr.plurals.PluralRuleType
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getStringArray
import org.jetbrains.compose.resources.getSystemResourceEnvironment

/** Reads shared strings from Compose resources in the device's language. */
internal class ComposeAppStrings private constructor(
    override val language: String,
    private val systemStrings: (SystemString) -> String,
    private val strings: Map<StringResource, String>,
    private val arrays: Map<StringArrayResource, List<String>>,
    private val forms: Map<String, Map<String, String>>,
    private val rule: PluralRule
) : AppStrings {
    override fun get(resource: StringResource, vararg args: Any?): String {
        return AndroidStringFormat.format(strings.getValue(resource), *args)
    }

    override fun array(resource: StringArrayResource): List<String> = arrays.getValue(resource)

    override fun plural(resource: PluralStringResource, quantity: Int, vararg args: Any?): String {
        val variants = forms.getValue(resource.key)
        val category = rule.select(quantity.toLong())?.id ?: "other"
        return AndroidStringFormat.format(variants[category] ?: variants.getValue("other"), *args)
    }

    override fun system(string: SystemString): String = systemStrings(string)

    companion object {
        suspend fun load(systemStrings: (SystemString) -> String): ComposeAppStrings {
            val locale = Locale.current
            val environment = getSystemResourceEnvironment()
            val strings = Res.allStringResources.values.associateWith { getString(environment, it) }
            val arrays = Res.allStringArrayResources.values
                .filterNot { it == Res.array.shared_plural_forms }
                .associateWith { getStringArray(environment, it) }
            val forms = getStringArray(environment, Res.array.shared_plural_forms)
                .chunked(3)
                .groupBy({ it[0] }, { it[1] to it[2] })
                .mapValues { (_, pairs) -> pairs.toMap() }
            return ComposeAppStrings(
                locale.language,
                systemStrings,
                strings,
                arrays,
                forms,
                PluralRule.createOrDefault(locale.language, locale.region, PluralRuleType.CARDINAL)
            )
        }
    }
}
