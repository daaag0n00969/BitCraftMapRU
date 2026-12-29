package io.bitcraftmap.ru.domain

import io.bitcraftmap.ru.data.MapPoi
import kotlin.math.hypot
import kotlin.math.roundToInt

data class CaveMarker(
    val x: Double,
    val z: Double,
    val count: Int,
    val tier: Int?,
    val cave: MapPoi?,
)

data class MapViewport(
    val minX: Double,
    val maxX: Double,
    val minZ: Double,
    val maxZ: Double,
)

object CaveLayer {
    fun filter(
        caves: List<MapPoi>,
        visible: Boolean,
        tier: Int?,
        regionId: Int?,
    ): List<MapPoi> {
        if (!visible) return emptyList()
        return caves.filter { cave ->
            (tier == null || cave.tier == tier) &&
                (regionId == null || PrismProjection.regionIdAt(cave.x, cave.z) == regionId)
        }
    }

    fun inViewport(caves: List<MapPoi>, viewport: MapViewport, padding: Double = 80.0): List<MapPoi> =
        caves.filter { cave ->
            cave.x in (viewport.minX - padding)..(viewport.maxX + padding) &&
                cave.z in (viewport.minZ - padding)..(viewport.maxZ + padding)
        }

    fun clusterCellSize(zoom: Double): Double = when {
        zoom >= -1.2 -> 0.0
        zoom >= -2.6 -> 220.0
        else -> 560.0
    }

    fun markers(caves: List<MapPoi>, zoom: Double, viewport: MapViewport): List<CaveMarker> {
        val visible = inViewport(caves, viewport)
        val cell = clusterCellSize(zoom)
        if (cell <= 0.0) {
            return visible.map { CaveMarker(it.x, it.z, 1, it.tier, it) }
        }
        return visible.groupBy { cave ->
            val cx = kotlin.math.floor(cave.x / cell).toInt()
            val cz = kotlin.math.floor(cave.z / cell).toInt()
            cx to cz
        }.values.map { group ->
            if (group.size == 1) {
                val cave = group.first()
                CaveMarker(cave.x, cave.z, 1, cave.tier, cave)
            } else {
                CaveMarker(
                    x = group.map { it.x }.average(),
                    z = group.map { it.z }.average(),
                    count = group.size,
                    tier = group.mapNotNull { it.tier }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key,
                    cave = null,
                )
            }
        }
    }

    fun nearest(markers: List<CaveMarker>, x: Double, z: Double, zoom: Double): CaveMarker? {
        val radius = (90.0 / PrismProjection.scale(zoom)).coerceAtLeast(36.0)
        return markers.minByOrNull { hypot(it.x - x, it.z - z) }
            ?.takeIf { hypot(it.x - x, it.z - z) <= radius }
    }

    fun northEast(x: Double, z: Double): Pair<Int, Int> =
        (z / 3.0).roundToInt() to (x / 3.0).roundToInt()

    fun tierColor(tier: Int?): Long = when (tier) {
        1 -> 0xFFB0BEC5
        2 -> 0xFF81C784
        3 -> 0xFF4FC3F7
        4 -> 0xFF7986CB
        5 -> 0xFFBA68C8
        6 -> 0xFFFFB74D
        7 -> 0xFFFF8A65
        8 -> 0xFFE57373
        9 -> 0xFFF06292
        10 -> 0xFFFFD54F
        else -> 0xFF8E6BBE
    }
}
