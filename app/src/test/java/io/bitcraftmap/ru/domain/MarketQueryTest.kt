package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MarketQueryTest {
    private val dictionary = RuDictionary(
        mapOf(
            "Argent Ore" to "Аргентитовая руда",
            "Auric Ore" to "Золотая руда",
            "Copper Ore" to "Медная руда",
            "Argent Ingot" to "Серебряный слиток",
        ),
    )

    @Test
    fun russianOreQueryMapsToEnglishOreTerms() {
        val terms = MarketQuery.englishSearchTerms("руд", dictionary)
        assertThat(terms.map { it.lowercase() }).contains("ore")
        assertThat(terms.any { it.contains("Ore", ignoreCase = true) || it.equals("ore", true) }).isTrue()
    }

    @Test
    fun englishQueryPassesThrough() {
        assertThat(MarketQuery.englishSearchTerms("ore", dictionary)).containsExactly("ore")
    }
}
