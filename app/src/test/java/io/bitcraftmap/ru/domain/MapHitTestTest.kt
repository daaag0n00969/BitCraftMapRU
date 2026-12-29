package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MapHitTestTest {
    @Test
    fun picksNearestMarkerInsideTouchRadius() {
        val hit = MapHitTest.nearest(
            listOf(
                MapHitCandidate("far", 80f, 80f),
                MapHitCandidate("near", 12f, 10f),
                MapHitCandidate("other", 30f, 28f),
            ),
            tapX = 10f,
            tapY = 10f,
            radiusPx = 40f,
        )
        assertThat(hit?.id).isEqualTo("near")
    }

    @Test
    fun ignoresMarkersOutsideTouchRadius() {
        val hit = MapHitTest.nearest(
            listOf(MapHitCandidate("far", 90f, 90f)),
            tapX = 10f,
            tapY = 10f,
            radiusPx = 40f,
        )
        assertThat(hit).isNull()
    }

    @Test
    fun formatsTierLabelsAndCaveTitles() {
        assertThat(MapHitTest.tierLabel(0)).isEqualTo("T0")
        assertThat(MapHitTest.tierLabel(5)).isEqualTo("T5")
        assertThat(MapHitTest.tierLabel(null)).isEqualTo("T?")
        assertThat(MapHitTest.caveTitle("Большая люминитовая пещера")).isEqualTo("Большая люминитовая шахта")
        assertThat(MapHitTest.caveOre("Large Luminite Cave")).isEqualTo("Luminite")
        assertThat(MapHitTest.caveMarkerRadius(2)).isGreaterThan(MapHitTest.caveMarkerRadius(1))
        assertThat(MapHitTest.caveSizeLabel(1)).isEqualTo("Малая")
        assertThat(MapHitTest.caveSizeLabel(2)).isEqualTo("Большая")
        assertThat(MapHitTest.caveSizeLabel(3)).isEqualTo("Средняя")
        assertThat(MapHitTest.poiKindLabel(io.bitcraftmap.ru.data.PoiKind.TEMPLE)).isEqualTo("Храм")
        assertThat(MapHitTest.poiKindLabel(io.bitcraftmap.ru.data.PoiKind.DUNGEON)).isEqualTo("Подземелье")
        assertThat(MapHitTest.poiKindLabel(io.bitcraftmap.ru.data.PoiKind.BANK)).isEqualTo("Банк")
        listOf(0xFF7986CB, 0xFFBA68C8, 0xFFE57373, 0xFFF06292, 0xFFFFD54F).forEach { color ->
            assertThat(MapHitTest.tierTextIsDark(color)).isTrue()
            assertThat(MapHitTest.tierContrast(color)).isAtLeast(4.5)
        }
        assertThat(MapHitTest.tierTextSize(11f)).isLessThan(11f)
    }
}
