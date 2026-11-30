package com.kylecorry.trail_sense.tools.survival_guide.infrastructure

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kylecorry.trail_sense.shared.text.RawText
import com.kylecorry.trail_sense.shared.text.RawTextReader
import com.kylecorry.trail_sense.tools.survival_guide.domain.Chapter
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurvivalGuideSearchTest {

    @Test
    fun summaryUsesTheOriginalSubsectionIndex() = runTest {
        val text = """
            ## Camp meals
            Plan simple food for a hike.

            ### First steps
            Lay out the cooking area and check the weather.

            ### Dehydrate meals
            <!-- K: dehydrate -->
            Dry cooked meals before packing them.
        """.trimIndent()
        val chapter = chapter()
        val reader = reader(text)
        val loader = GuideLoader({ listOf(chapter) }, reader)
        val search = SurvivalGuideSearch(loader, language = "fr", overviewTitle = "Overview")

        val result = search.search("dehydrate meals").first { it.heading == "Camp meals" }

        assertEquals("Dehydrate meals", result.bestSubsection?.heading)
        assertEquals(1, result.bestSubsection?.headingIndex)
        assertTrue(SurvivalGuideSearch.shouldUseSubsection(result))
        val summary = search.getSummary(result)
        assertTrue(summary.contains("Dry cooked meals before packing them."))
        assertFalse(summary.contains("Lay out the cooking area"))
    }

    @Test
    fun skippedSubsectionsPreserveTheirOriginalIndexes() = runTest {
        val loader = GuideLoader({ emptyList() }, reader(""))
        val search = object : BaseSurvivalGuideSearch(loader) {
            override fun getSectionScore(query: String, section: GuideSection): Float {
                return if (section.keywords.contains(query)) 1f else 0f
            }
        }
        val chapter = chapter()
        val section = GuideSection(
            level = 2,
            chapter = chapter,
            title = "Camp meals",
            keywords = setOf("meals"),
            summary = null,
            content = null,
            subsections = listOf(
                GuideSection(
                    level = 3,
                    chapter = chapter,
                    title = "First steps",
                    keywords = emptySet(),
                    summary = null,
                    content = null
                ),
                GuideSection(
                    level = 3,
                    chapter = chapter,
                    title = "Dehydrate meals",
                    keywords = setOf("dehydrate"),
                    summary = null,
                    content = null
                )
            )
        )

        val result = search.searchChapter("dehydrate", GuideDetails(chapter, listOf(section))).single()

        assertEquals(1, result.bestSubsection?.headingIndex)
        assertEquals("Dehydrate meals", result.bestSubsection?.heading)
    }

    @Test
    fun loadingWithoutContentDoesNotRetainSectionContent() = runTest {
        val loader = GuideLoader({ listOf(chapter()) }, reader("""
            ## Camp meals
            Plan simple food for a hike.

            ### Packing
            Pack food in sealed bags.
        """.trimIndent()))

        val details = loader.load(false).single()

        assertNull(details.sections.single().content)
        assertNull(details.sections.single().subsections.single().content)
        val reloaded = loader.load(chapter(), true).sections.single().subsections.single()
        assertEquals("Pack food in sealed bags.", reloaded.content?.trim())
    }

    private fun chapter(): Chapter {
        return Chapter(
            title = "Cooking",
            resource = RawText("test_cooking"),
            icon = ImageVector.Builder(
                name = "Test",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f
            ).build()
        )
    }

    private fun reader(contents: String): RawTextReader {
        return object : RawTextReader {
            override suspend fun read(text: RawText): String = contents
        }
    }
}
