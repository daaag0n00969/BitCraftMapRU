package io.bitcraftmap.ru.ui.map

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import io.bitcraftmap.ru.domain.PrismProjection

class MapCamera(
    initialX: Double = 19200.0,
    initialZ: Double = 19200.0,
    initialZoom: Double = -3.2,
) {
    var centerX by mutableDoubleStateOf(initialX)
    var centerZ by mutableDoubleStateOf(initialZ)
    var zoom by mutableDoubleStateOf(initialZoom)
    var viewWidth by mutableStateOf(1f)
    var viewHeight by mutableStateOf(1f)

    fun gameToScreen(x: Double, z: Double): Offset {
        val p = PrismProjection.project(x, z, zoom)
        val c = PrismProjection.project(centerX, centerZ, zoom)
        return Offset(
            (viewWidth / 2f + (p.x - c.x)).toFloat(),
            (viewHeight / 2f + (p.y - c.y)).toFloat(),
        )
    }

    fun screenToGame(offset: Offset): Pair<Double, Double> {
        val c = PrismProjection.project(centerX, centerZ, zoom)
        val pixelX = c.x + (offset.x - viewWidth / 2f)
        val pixelY = c.y + (offset.y - viewHeight / 2f)
        return PrismProjection.unproject(pixelX, pixelY, zoom)
    }

    fun panBy(dx: Float, dy: Float) {
        val s = PrismProjection.scale(zoom)
        val (x, z) = PrismProjection.clampGame(
            centerX - dx / s,
            centerZ + dy / s * PrismProjection.APOTHEM,
        )
        centerX = x
        centerZ = z
    }

    fun zoomBy(factor: Float, focus: Offset) {
        val before = screenToGame(focus)
        zoom = (zoom + kotlin.math.ln(factor.toDouble()) / kotlin.math.ln(2.0))
            .coerceIn(PrismProjection.MIN_ZOOM, PrismProjection.MAX_ZOOM)
        val after = screenToGame(focus)
        val (x, z) = PrismProjection.clampGame(
            centerX + (before.first - after.first),
            centerZ + (before.second - after.second),
        )
        centerX = x
        centerZ = z
    }

    fun flyTo(x: Double, z: Double, targetZoom: Double = zoom.coerceAtLeast(-1.0)) {
        val (cx, cz) = PrismProjection.clampGame(x, z)
        centerX = cx
        centerZ = cz
        zoom = targetZoom.coerceIn(PrismProjection.MIN_ZOOM, PrismProjection.MAX_ZOOM)
    }
}
