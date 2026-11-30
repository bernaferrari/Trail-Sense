package com.kylecorry.trail_sense.tools.survival_guide.infrastructure

import com.kylecorry.trail_sense.main.getAppService
import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.overview
import com.kylecorry.trail_sense.shared.text.AppStrings
import com.kylecorry.trail_sense.tools.survival_guide.domain.Chapters

internal fun guideLoader() = GuideLoader(Chapters::getChapters, getAppService())

fun survivalGuideSearch(): SurvivalGuideSearch {
    val strings = getAppService<AppStrings>()
    return SurvivalGuideSearch(guideLoader(), strings.language, strings.get(Res.string.overview))
}
