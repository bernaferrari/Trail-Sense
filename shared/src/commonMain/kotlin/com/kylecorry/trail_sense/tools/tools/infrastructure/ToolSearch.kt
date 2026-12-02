package com.kylecorry.trail_sense.tools.tools.infrastructure

import com.kylecorry.trail_sense.shared.text.search.AggregateSearchStrategy
import com.kylecorry.trail_sense.shared.text.search.KeywordMatchSearchStrategy
import com.kylecorry.trail_sense.shared.text.search.MultilingualFuzzySearchStrategy
import com.kylecorry.trail_sense.shared.text.search.SearchItem
import com.kylecorry.trail_sense.shared.text.search.TextMatchStrategy
import com.kylecorry.trail_sense.shared.text.search.TitleMatchSearchStrategy

class ToolSearch<T : ToolDescriptor>(
    private val tools: List<T>,
    private val keywords: Map<Long, Set<String>>
) {

    private val strategy = AggregateSearchStrategy(
        TitleMatchSearchStrategy(TextMatchStrategy.StartsWith) to 0.5f,
        TitleMatchSearchStrategy(TextMatchStrategy.Contains) to 0.2f,
        KeywordMatchSearchStrategy() to 0.2f,
        MultilingualFuzzySearchStrategy() to 0.1f
    )

    fun search(query: String): List<T> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()

        return tools.mapNotNull { tool ->
            val item = SearchItem(
                tool.id.toString(),
                tool.name,
                keywords[tool.id] ?: emptySet()
            )
            val score = strategy.getSearchScore(term, item)
            // A fuzzy-only result needs at least 80% similarity.
            if (score >= 0.08f) tool to score else null
        }.sortedByDescending { it.second }
            .map { it.first }
    }
}
