package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import io.bitcraftmap.ru.data.JsonParsers
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class TranslationCoverageTest {
    private val dictionary = RuDictionary(
        JsonParsers.parseRuDictionary(asset("ru.json")),
    )

    @Test
    fun bundledResourceAndItemNamesAreMostlyTranslated() {
        val resources = JsonParsers.parseWorldMap(asset("world-map.json")).second.map { it.name }.distinct()
        val items = JsonParsers.parseCraftingCatalog(catalog()).first.values.distinct()
        assertCoverage(resources, RESOURCE_EXCEPTIONS, MIN_RESOURCE_COVERAGE)
        assertCoverage(items, ITEM_EXCEPTIONS, MIN_ITEM_COVERAGE)
    }

    @Test
    fun leftoverCatalogNamesTranslateToRussian() {
        assertThat(dictionary.translate("Bamboo")).isEqualTo("Бамбук")
        assertThat(dictionary.translate("Ancient Oak Tree")).isEqualTo("Древний дуб")
        assertThat(dictionary.translate("Blueberry Bush")).isEqualTo("Куст черники")
        assertThat(dictionary.translate("  Ancient   Brazier  ")).isEqualTo("Древняя жаровня")
        assertThat(dictionary.translate("Ferralith Vein")).isEqualTo("Ферралитовая жила")
        assertThat(dictionary.translate("Stick")).isEqualTo("Палка")
        assertThat(dictionary.translate("Sticks")).isEqualTo("Ветки")
    }

    @Test
    fun searchMatchesRussianEnglishAndCollapsedSpaces() {
        val bamboo = listOf("Bamboo", dictionary.translate("Bamboo"))
        val bush = listOf("Blueberry Bush", dictionary.translate("Blueberry Bush"))
        assertThat(SearchQuery.matches(bamboo, "бамбук")).isTrue()
        assertThat(SearchQuery.matches(bamboo, "Bamboo")).isTrue()
        assertThat(SearchQuery.matches(bamboo, "  Bamboo  ")).isTrue()
        assertThat(SearchQuery.matches(bush, "черник")).isTrue()
        assertThat(SearchQuery.matches(bush, "Blueberry")).isTrue()
        assertThat(SearchQuery.matches(bush, "Blueberry   Bush")).isTrue()
        assertThat(SearchQuery.matches(bush, "папоротник")).isFalse()
    }

    private fun assertCoverage(
        names: List<String>,
        exceptions: Set<String>,
        minimum: Double,
    ) {
        val counted = names.filter { NameNormalizer.normalize(it) !in exceptions }
        val translated = counted.filter { dictionary.hasTranslation(it) }
        val ratio = translated.size.toDouble() / counted.size.coerceAtLeast(1)
        val missing = counted.filterNot { dictionary.hasTranslation(it) }.sorted()
        assertThat(ratio).isAtLeast(minimum)
        assertThat(missing).isEmpty()
    }

    private fun asset(name: String): String = File("src/main/assets/$name").readText()

    private fun catalog(): String {
        val gz = File("src/main/assets/crafting-catalog.json.gz")
        val plain = File("src/main/assets/crafting-catalog.json")
        return when {
            plain.exists() -> plain.readText()
            gz.exists() -> GZIPInputStream(gz.inputStream()).bufferedReader().use { it.readText() }
            else -> error("crafting catalog missing")
        }
    }

    companion object {
        const val MIN_RESOURCE_COVERAGE = 0.98
        const val MIN_ITEM_COVERAGE = 0.98
        val RESOURCE_EXCEPTIONS = emptySet<String>()
        val ITEM_EXCEPTIONS = emptySet<String>()
    }
}
