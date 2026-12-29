package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import io.bitcraftmap.ru.data.MapPoi
import io.bitcraftmap.ru.data.PoiKind
import io.bitcraftmap.ru.data.ResourceEntry
import org.junit.Test

class MapSearchTest {
    private val dictionary = RuDictionary(emptyMap())
    private val index = MapSearchIndex(
        dictionary = dictionary,
        resources = listOf(
            ResourceEntry(1, "Ferralith Vein", 1, "Ore Vein", null),
            ResourceEntry(2, "Rich Ferralith Vein", 1, "Ore Vein", null),
            ResourceEntry(3, "Sticks", 1, "Stick", null),
            ResourceEntry(4, "Oak Tree", 1, "Tree", null),
            ResourceEntry(5, "Bamboo", 1, "Fiber Plant", null),
            ResourceEntry(6, "Blueberry Bush", 1, "Berry", null),
        ),
        caves = listOf(
            MapPoi("c1", "Large Ferralith Cave", 12000.0, 16000.0, PoiKind.CAVE, 1),
        ),
        dungeons = listOf(
            MapPoi("d1", "Giant Skitch Dungeon", 13000.0, 15000.0, PoiKind.DUNGEON),
        ),
    )

    @Test
    fun searchMineQueryFindsCavesAndOre() {
        val hits = MapSearch.search("шахт", index)
        assertThat(hits.map { it.title }).contains("Большая ферралитовая пещера")
        assertThat(hits.any { it.title.contains("жила", ignoreCase = true) || it.subtitle.contains("Vein") }).isTrue()
        assertThat(hits.none { it.title == "Large Ferralith Cave" && it.subtitle.contains("Large Ferralith Cave") }).isTrue()
    }

    @Test
    fun searchOreQueryFindsTranslatedVeins() {
        val hits = MapSearch.search("руд", index)
        val vein = hits.find { it.subtitle.contains("Ferralith Vein") }
        assertThat(vein).isNotNull()
        assertThat(vein!!.title).isEqualTo("Ферралитовая жила")
        assertThat(vein.subtitle).isEqualTo("Ресурс · T1 · Ferralith Vein")
    }

    @Test
    fun dungeonSynonymFindsDungeons() {
        val hits = MapSearch.search("данж", index)
        assertThat(hits.any { it.subtitle.startsWith("Подземелье") }).isTrue()
    }

    @Test
    fun searchFindsResourcesByRussianAndEnglishNames() {
        val russian = MapSearch.search("бамбук", index)
        val english = MapSearch.search("  Bamboo  ", index)
        val berry = MapSearch.search("черник", index)
        assertThat(russian.any { it.title == "Бамбук" && it.subtitle.contains("Bamboo") }).isTrue()
        assertThat(english.any { it.title == "Бамбук" }).isTrue()
        assertThat(berry.any { it.title == "Куст черники" }).isTrue()
    }
}
