package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.abs

class PrismProjectionTest {
    @Test
    fun mapSizeAndApothemMatchBitcraftmap() {
        assertThat(PrismProjection.MAP_WIDTH).isEqualTo(38400.0)
        assertThat(PrismProjection.MAP_HEIGHT).isEqualTo(38400.0)
        assertThat(PrismProjection.APOTHEM).isWithin(1e-9).of(2.0 / Math.sqrt(3.0))
    }

    @Test
    fun originProjectsToZeroAndNorthIsNegativeY() {
        val origin = PrismProjection.project(0.0, 0.0, 0.0)
        assertThat(origin.x).isEqualTo(0.0)
        assertThat(origin.y).isWithin(0.0).of(0.0)
        val north = PrismProjection.project(0.0, 38400.0, 0.0)
        assertThat(north.y).isLessThan(0.0)
        assertThat(abs(north.y + 38400.0 / PrismProjection.APOTHEM)).isLessThan(1e-6)
    }

    @Test
    fun tileYIsNegativeForWorldPoints() {
        val tile = PrismProjection.tileOf(8993.0, 19228.0, -5.0)
        assertThat(tile.z).isEqualTo(-5)
        assertThat(tile.y).isLessThan(0)
        assertThat(tile.x).isAtLeast(0)
        val url = tile.url(PrismProjection.TERRAIN_TILES)
        assertThat(url).contains("/-5/")
        assertThat(url).endsWith(".webp")
        assertThat(url).doesNotContain("/0.webp")
    }

    @Test
    fun zoomMinusFiveCoversFiveByFiveTiles() {
        val southWest = PrismProjection.tileOf(0.0, 1.0, -5.0)
        val northEast = PrismProjection.tileOf(38399.0, 38399.0, -5.0)
        assertThat(southWest.x).isEqualTo(0)
        assertThat(southWest.y).isEqualTo(-1)
        assertThat(northEast.x).isEqualTo(4)
        assertThat(northEast.y).isEqualTo(-5)
    }

    @Test
    fun unprojectRoundTrip() {
        val zoom = -1.5
        val p = PrismProjection.project(12345.0, 23456.0, zoom)
        val (x, z) = PrismProjection.unproject(p.x, p.y, zoom)
        assertThat(x).isWithin(1e-6).of(12345.0)
        assertThat(z).isWithin(1e-6).of(23456.0)
    }

    @Test
    fun regionGridPutsVeskaInNorthEast() {
        assertThat(PrismProjection.regionIdAt(24348.0, 26826.0)).isEqualTo(19)
        assertThat(PrismProjection.regionIdAt(9000.0, 9000.0)).isEqualTo(7)
        assertThat(PrismProjection.regionIdAt(19200.0, 19200.0)).isEqualTo(13)
        assertThat(PrismProjection.regionIdAt(2000.0, 2000.0)).isNull()
    }

    @Test
    fun atlasNorthWestMapsToHighZ() {
        val (x, z) = PrismProjection.atlasToGame(0.0, 0.0)
        assertThat(x).isEqualTo(7680.0)
        assertThat(z).isEqualTo(30720.0)
        val south = PrismProjection.atlasToGame(0.0, 2400.0)
        assertThat(south.second).isEqualTo(7680.0)
    }
}
