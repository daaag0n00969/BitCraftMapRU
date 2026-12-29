package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import io.bitcraftmap.ru.data.JsonParsers
import io.bitcraftmap.ru.data.MapPoi
import io.bitcraftmap.ru.data.PoiKind
import org.junit.Test

class CaveLayerTest {
    private val caves = JsonParsers.parseGeoJsonPoints(
        """
        [
          {"type":"Feature","properties":{"name":"Large Luminite Cave (N: 5200, E: 4487)","size":2,"tier":5},"geometry":{"type":"Point","coordinates":[13460,15600]}},
          {"type":"Feature","properties":{"name":"Large Ferralith Cave (N: 5404, E: 4070)","size":2,"tier":1},"geometry":{"type":"Point","coordinates":[12210,16212]}},
          {"type":"Feature","properties":{"name":"Ferralith Cave (N: 5405, E: 4071)","size":1,"tier":1},"geometry":{"type":"Point","coordinates":[12220,16220]}}
        ]
        """.trimIndent(),
        PoiKind.CAVE,
    )

    @Test
    fun parsesCaveTierSizeAndCoordinates() {
        val cave = caves.first()
        assertThat(cave.name).isEqualTo("Large Luminite Cave")
        assertThat(cave.tier).isEqualTo(5)
        assertThat(cave.size).isEqualTo(2)
        assertThat(CaveLayer.northEast(cave.x, cave.z)).isEqualTo(5200 to 4487)
        assertThat(RuDictionary(emptyMap()).translate(cave.name)).isEqualTo("Большая люминитовая пещера")
    }

    @Test
    fun hidesLayerAndFiltersByTierAndViewport() {
        assertThat(CaveLayer.filter(caves, visible = false, tier = null, regionId = null)).isEmpty()
        val tier1 = CaveLayer.filter(caves, visible = true, tier = 1, regionId = null)
        assertThat(tier1).hasSize(2)
        assertThat(tier1.all { it.tier == 1 }).isTrue()

        val viewport = MapViewport(minX = 12000.0, maxX = 14000.0, minZ = 15000.0, maxZ = 17000.0)
        val visible = CaveLayer.inViewport(tier1, viewport, padding = 0.0)
        assertThat(visible.map(MapPoi::name)).containsExactly("Large Ferralith Cave", "Ferralith Cave")

        val regionId = PrismProjection.regionIdAt(12210.0, 16212.0)
        val inRegion = CaveLayer.filter(caves, visible = true, tier = null, regionId = regionId)
        assertThat(inRegion).isNotEmpty()
        assertThat(inRegion.all { PrismProjection.regionIdAt(it.x, it.z) == regionId }).isTrue()
    }

    @Test
    fun clustersDistantCavesWhenZoomedOut() {
        val viewport = MapViewport(0.0, 40000.0, 0.0, 40000.0)
        val zoomedIn = CaveLayer.markers(caves, zoom = -0.5, viewport = viewport)
        val zoomedOut = CaveLayer.markers(caves, zoom = -4.0, viewport = viewport)
        assertThat(zoomedIn).hasSize(3)
        assertThat(zoomedOut.size).isLessThan(caves.size)
        assertThat(zoomedOut.sumOf { it.count }).isEqualTo(3)
    }
}
