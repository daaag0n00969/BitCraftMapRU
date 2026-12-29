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
    }
}
