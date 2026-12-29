package io.bitcraftmap.ru.domain

import io.bitcraftmap.ru.data.ResourcePoint
import kotlin.math.floor

data class ResourceMarker(
    val x: Double,
    val z: Double,
    val count: Int,
    val resourceId: Int,
    val colorIndex: Int,
)

object ResourcePoints {
    val COLORS = listOf(
        0xFFEF5350, 0xFF42A5F5, 0xFF66BB6A, 0xFFFFCA28, 0xFFAB47BC, 0xFF26C6DA, 0xFFFF7043, 0xFF8D6E63,
    )

    fun colorFor(index: Int): Long = COLORS[index.mod(COLORS.size)]

    fun clusterCellSize(zoom: Double): Double = when {
        zoom >= -1.0 -> 0.0
        zoom >= -2.4 -> 160.0
        else -> 420.0
    }

    fun markers(
        points: List<ResourcePoint>,
        zoom: Double,
        viewport: MapViewport,
        colorIndex: Int,
        padding: Double = 60.0,
    ): List<ResourceMarker> {
        val visible = points.filter { point ->
            point.x in (viewport.minX - padding)..(viewport.maxX + padding) &&
                point.z in (viewport.minZ - padding)..(viewport.maxZ + padding)
        }
        val cell = clusterCellSize(zoom)
        if (cell <= 0.0) {
            return visible.map { ResourceMarker(it.x, it.z, 1, it.resourceId, colorIndex) }
        }
        return visible.groupBy { point ->
            floor(point.x / cell).toInt() to floor(point.z / cell).toInt()
        }.values.map { group ->
            ResourceMarker(
                x = group.map { it.x }.average(),
                z = group.map { it.z }.average(),
                count = group.size,
                resourceId = group.first().resourceId,
                colorIndex = colorIndex,
            )
        }
    }
}
