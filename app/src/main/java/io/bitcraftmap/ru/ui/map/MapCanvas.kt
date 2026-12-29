package io.bitcraftmap.ru.ui.map

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import io.bitcraftmap.ru.data.BiomeShape
import io.bitcraftmap.ru.data.Claim
import io.bitcraftmap.ru.data.Empire
import io.bitcraftmap.ru.data.GrowthTimer
import io.bitcraftmap.ru.data.MapPoi
import io.bitcraftmap.ru.data.ResourcePoint
import io.bitcraftmap.ru.data.TileCache
import io.bitcraftmap.ru.data.TowerTerritory
import io.bitcraftmap.ru.data.db.BookmarkEntity
import io.bitcraftmap.ru.domain.Biomes
import io.bitcraftmap.ru.domain.CaveLayer
import io.bitcraftmap.ru.domain.MapViewport
import io.bitcraftmap.ru.domain.PrismProjection
import io.bitcraftmap.ru.domain.Regions
import io.bitcraftmap.ru.domain.ResourcePoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.floor

data class MapLayers(
    val claims: List<Claim>,
    val empires: List<Empire>,
    val caves: List<MapPoi>,
    val timers: List<GrowthTimer>,
    val towers: List<TowerTerritory>,
    val biomes: List<BiomeShape>,
    val bookmarks: List<BookmarkEntity>,
    val resourceLayers: List<Pair<Int, List<ResourcePoint>>> = emptyList(),
    val pois: List<MapPoi> = emptyList(),
    val showBiomes: Boolean,
    val showClaims: Boolean,
    val showEmpires: Boolean,
    val showCaves: Boolean,
    val showTimers: Boolean,
    val showBookmarks: Boolean,
    val showRoads: Boolean,
    val gameBase: Boolean,
    val selectedRegionId: Int?,
)

@Composable
fun MapCanvas(
    camera: MapCamera,
    tiles: TileCache,
    layers: MapLayers,
    onTapGame: (Double, Double, Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val clusterPaint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 22f
            isFakeBoldText = true
        }
    }
    val tierPaint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 20f
            isFakeBoldText = true
        }
    }
    val labelPaint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.LEFT
            textSize = 22f
            isFakeBoldText = true
        }
    }
    val scope = rememberCoroutineScope()
    val currentCamera by rememberUpdatedState(camera)
    val currentOnTapGame by rememberUpdatedState(onTapGame)
    val native = PrismProjection.nativeZoom(camera.zoom)
    val base = if (layers.gameBase) PrismProjection.GAME_TILES else PrismProjection.TERRAIN_TILES

    val visible = remember(camera.centerX, camera.centerZ, camera.zoom, camera.viewWidth, camera.viewHeight, native) {
        visibleTiles(camera, native)
    }

    LaunchedEffect(visible, base, layers.showRoads) {
        val needed = visible.toMutableList()
        needed.forEach { tile ->
            val key = "$base/${tile.z}/${tile.x}/${tile.y}"
            if (!bitmaps.containsKey(key)) {
                scope.launch {
                    val bmp = withContext(Dispatchers.IO) { tiles.get(base, tile) }
                    if (bmp != null) bitmaps[key] = bmp
                }
            }
            if (layers.showRoads) {
                val roadKey = "${PrismProjection.ROAD_TILES}/${tile.z}/${tile.x}/${tile.y}"
                if (!bitmaps.containsKey(roadKey)) {
                    scope.launch {
                        val bmp = withContext(Dispatchers.IO) { tiles.get(PrismProjection.ROAD_TILES, tile) }
                        if (bmp != null) bitmaps[roadKey] = bmp
                    }
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("map_canvas")
            .onSizeChanged {
                camera.viewWidth = it.width.toFloat()
                camera.viewHeight = it.height.toFloat()
            }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    currentCamera.panBy(pan.x, pan.y)
                    if (zoom != 1f) currentCamera.zoomBy(zoom, centroid)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val (x, z) = currentCamera.screenToGame(offset)
                    currentOnTapGame(x, z, offset)
                }
            },
    ) {
        drawRect(Color(0xFF18364E))
        val scaleUp = PrismProjection.scale(camera.zoom) / PrismProjection.scale(native.toDouble())
        visible.forEach { tile ->
            val key = "$base/${tile.z}/${tile.x}/${tile.y}"
            val bmp = bitmaps[key] ?: return@forEach
            val leftNative = tile.x * PrismProjection.TILE_SIZE.toDouble()
            val topNative = tile.y * PrismProjection.TILE_SIZE.toDouble()
            val c = PrismProjection.project(camera.centerX, camera.centerZ, camera.zoom)
            val left = size.width / 2f + ((leftNative * scaleUp) - c.x).toFloat()
            val top = size.height / 2f + ((topNative * scaleUp) - c.y).toFloat()
            val drawSize = (PrismProjection.TILE_SIZE * scaleUp).toFloat()
            drawImage(
                image = bmp.asImageBitmap(),
                dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(drawSize.toInt() + 1, drawSize.toInt() + 1),
            )
            if (layers.showRoads) {
                val road = bitmaps["${PrismProjection.ROAD_TILES}/${tile.z}/${tile.x}/${tile.y}"]
                if (road != null) {
                    drawImage(
                        image = road.asImageBitmap(),
                        dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()),
                        dstSize = androidx.compose.ui.unit.IntSize(drawSize.toInt() + 1, drawSize.toInt() + 1),
                    )
                }
            }
        }

        if (layers.showBiomes) {
            layers.biomes.forEach { shape ->
                if (shape.points.size < 3) return@forEach
                val path = Path()
                shape.points.forEachIndexed { index, (ax, ay) ->
                    val (gx, gz) = PrismProjection.atlasToGame(ax, ay)
                    val p = camera.gameToScreen(gx, gz)
                    if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                path.close()
                val color = Color(Biomes.byEn(shape.biome)?.color ?: 0xFF686C70).copy(alpha = 0.28f)
                drawPath(path, color)
            }
            Regions.ALL.forEach { region ->
                val cell = PrismProjection.REGION_CELL
                val x0 = PrismProjection.PLAYABLE_ORIGIN + region.col * cell
                val z1 = PrismProjection.PLAYABLE_ORIGIN + (3 - region.rowFromNorth) * cell
                val z0 = z1 - cell
                val a = camera.gameToScreen(x0, z1)
                val b = camera.gameToScreen(x0 + cell, z0)
                val selected = layers.selectedRegionId == region.id
                drawRect(
                    color = if (selected) Color(0xAAF0D060) else Color(0x66FFFFFF),
                    topLeft = Offset(minOf(a.x, b.x), minOf(a.y, b.y)),
                    size = Size(kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y)),
                    style = Stroke(width = if (selected) 4f else 2f),
                )
            }
        }

        if (layers.showEmpires) {
            layers.towers.forEach { tower ->
                if (tower.outline.size >= 3) {
                    val path = Path()
                    tower.outline.forEachIndexed { index, (x, z) ->
                        val p = camera.gameToScreen(x, z)
                        if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                    path.close()
                    val fill = parseColor(tower.fillColor).copy(alpha = 0.22f)
                    drawPath(path, fill)
                    drawPath(path, parseColor(tower.fillColor), style = Stroke(2f))
                }
                val p = camera.gameToScreen(tower.x, tower.z)
                drawCircle(parseColor(tower.fillColor), 6f, p)
            }
            layers.empires.forEach { empire ->
                val p = camera.gameToScreen(empire.x.toDouble(), empire.z.toDouble())
                drawCircle(Color(0xFFE0C060), 8f, p)
            }
        }

        val markerPad = 24.dp.toPx()
        layers.pois.forEach { poi ->
            if (layers.showClaims && (poi.kind == io.bitcraftmap.ru.data.PoiKind.BANK || poi.kind == io.bitcraftmap.ru.data.PoiKind.MARKET)) {
                return@forEach
            }
            val p = camera.gameToScreen(poi.x, poi.z)
            if (p.x < -markerPad || p.y < -markerPad || p.x > size.width + markerPad || p.y > size.height + markerPad) return@forEach
            val color = when (poi.kind) {
                io.bitcraftmap.ru.data.PoiKind.TEMPLE -> Color(0xFFFFF176)
                io.bitcraftmap.ru.data.PoiKind.DUNGEON -> Color(0xFFCE93D8)
                io.bitcraftmap.ru.data.PoiKind.RUIN -> Color(0xFFBCAAA4)
                io.bitcraftmap.ru.data.PoiKind.BANK -> Color(0xFF80CBC4)
                io.bitcraftmap.ru.data.PoiKind.MARKET -> Color(0xFFFFCC80)
                else -> Color(0xFF90CAF9)
            }
            drawCircle(color, 9.dp.toPx(), p)
        }

        if (layers.showCaves) {
            val viewport = cameraViewport(camera)
            CaveLayer.markers(layers.caves, camera.zoom, viewport).forEach { marker ->
                val p = camera.gameToScreen(marker.x, marker.z)
                if (p.x < -markerPad || p.y < -markerPad || p.x > size.width + markerPad || p.y > size.height + markerPad) return@forEach
                val color = Color(CaveLayer.tierColor(marker.tier))
                if (marker.count > 1) {
                    val radius = (10f + marker.count.coerceAtMost(40) * 0.25f).dp.toPx()
                    drawCircle(color.copy(alpha = 0.88f), radius, p)
                    drawCircle(Color.White, radius, p, style = Stroke(1.6.dp.toPx()))
                    clusterPaint.textSize = 11.dp.toPx()
                    drawContext.canvas.nativeCanvas.drawText(
                        marker.count.toString(),
                        p.x,
                        p.y - (clusterPaint.descent() + clusterPaint.ascent()) / 2f,
                        clusterPaint,
                    )
                } else {
                    val radius = io.bitcraftmap.ru.domain.MapHitTest.caveMarkerRadius(marker.cave?.size).dp.toPx()
                    drawCircle(color, radius, p)
                    drawCircle(Color.White, radius, p, style = Stroke(1.6.dp.toPx()))
                    drawTierLabel(p, radius, CaveLayer.tierColor(marker.tier), marker.tier, tierPaint)
                }
            }
        }

        if (layers.resourceLayers.isNotEmpty()) {
            val viewport = cameraViewport(camera)
            layers.resourceLayers.forEachIndexed { index, (_, points) ->
                ResourcePoints.markers(points, camera.zoom, viewport, index).forEach { marker ->
                    val p = camera.gameToScreen(marker.x, marker.z)
                    if (p.x < -markerPad || p.y < -markerPad || p.x > size.width + markerPad || p.y > size.height + markerPad) return@forEach
                    val color = Color(ResourcePoints.colorFor(marker.colorIndex))
                    if (marker.count > 1) {
                        drawCircle(color.copy(alpha = 0.85f), 9.dp.toPx(), p)
                    } else {
                        drawCircle(color, 4.2.dp.toPx(), p)
                    }
                }
            }
        }

        if (layers.showTimers) {
            layers.timers.forEach { timer ->
                val p = camera.gameToScreen(timer.x.toDouble(), timer.z.toDouble())
                drawCircle(Color(0xFFEF8A3A), 5.dp.toPx(), p)
            }
        }

        if (layers.showClaims) {
            layers.claims.forEach { claim ->
                if (layers.selectedRegionId != null && claim.regionId != null && claim.regionId != layers.selectedRegionId) {
                    return@forEach
                }
                val p = camera.gameToScreen(claim.x.toDouble(), claim.z.toDouble())
                val color = when {
                    claim.tier >= 7 -> Color(0xFFE8C547)
                    claim.tier >= 4 -> Color(0xFF7DCEA0)
                    else -> Color(0xFF5DADE2)
                }
                val radius = (12f + claim.tier * 0.4f).dp.toPx()
                drawCircle(color, radius, p)
                drawCircle(Color.White, radius, p, style = Stroke(1.5.dp.toPx()))
                drawTierLabel(p, radius, claimMarkerColor(claim.tier), claim.tier, tierPaint)
                var badgeY = p.y - radius
                val badgeX = p.x + radius + 5.dp.toPx()
                if (claim.hasBank) {
                    drawCircle(Color(0xFF80CBC4), 3.5.dp.toPx(), Offset(badgeX, badgeY))
                    badgeY += 8.dp.toPx()
                }
                if (claim.hasMarket) {
                    drawCircle(Color(0xFFFFCC80), 3.5.dp.toPx(), Offset(badgeX, badgeY))
                }
                if (camera.zoom >= -1.8) {
                    labelPaint.textSize = 11.dp.toPx()
                    val labelX = p.x + radius + if (claim.hasBank || claim.hasMarket) 12.dp.toPx() else 4.dp.toPx()
                    drawContext.canvas.nativeCanvas.drawText(claim.name, labelX, p.y + 4.dp.toPx(), labelPaint)
                }
            }
        }

        if (layers.showBookmarks) {
            layers.bookmarks.forEach { mark ->
                val p = camera.gameToScreen(mark.x, mark.z)
                drawCircle(Color(0xFFFF6B6B), 7f, p)
            }
        }
    }
}

internal fun cameraViewport(camera: MapCamera): MapViewport {
    val corners = listOf(
        camera.screenToGame(Offset(0f, 0f)),
        camera.screenToGame(Offset(camera.viewWidth, 0f)),
        camera.screenToGame(Offset(0f, camera.viewHeight)),
        camera.screenToGame(Offset(camera.viewWidth, camera.viewHeight)),
    )
    return MapViewport(
        minX = corners.minOf { it.first },
        maxX = corners.maxOf { it.first },
        minZ = corners.minOf { it.second },
        maxZ = corners.maxOf { it.second },
    )
}

private fun visibleTiles(camera: MapCamera, native: Int): List<PrismProjection.TileId> {
    val corners = listOf(
        camera.screenToGame(Offset(0f, 0f)),
        camera.screenToGame(Offset(camera.viewWidth, 0f)),
        camera.screenToGame(Offset(0f, camera.viewHeight)),
        camera.screenToGame(Offset(camera.viewWidth, camera.viewHeight)),
    )
    val xs = corners.map { it.first }
    val zs = corners.map { it.second }
    val minX = xs.min()
    val maxX = xs.max()
    val minZ = zs.min()
    val maxZ = zs.max()
    val samples = listOf(
        PrismProjection.tileOf(minX, minZ, native.toDouble()),
        PrismProjection.tileOf(maxX, minZ, native.toDouble()),
        PrismProjection.tileOf(minX, maxZ, native.toDouble()),
        PrismProjection.tileOf(maxX, maxZ, native.toDouble()),
    )
    val minTX = samples.minOf { it.x } - 1
    val maxTX = samples.maxOf { it.x } + 1
    val minTY = samples.minOf { it.y } - 1
    val maxTY = samples.maxOf { it.y } + 1
    val out = mutableListOf<PrismProjection.TileId>()
    for (x in minTX..maxTX) {
        for (y in minTY..maxTY) {
            if (y >= 0) continue
            out += PrismProjection.TileId(native, x, y)
        }
    }
    return out.take(80)
}

private fun claimMarkerColor(tier: Int): Long = when {
    tier >= 7 -> 0xFFE8C547
    tier >= 4 -> 0xFF7DCEA0
    else -> 0xFF5DADE2
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTierLabel(
    center: Offset,
    radius: Float,
    markerColor: Long,
    tier: Int?,
    paint: android.graphics.Paint,
) {
    paint.color = if (io.bitcraftmap.ru.domain.MapHitTest.tierTextIsDark(markerColor)) {
        android.graphics.Color.BLACK
    } else {
        android.graphics.Color.WHITE
    }
    paint.textSize = io.bitcraftmap.ru.domain.MapHitTest.tierTextSize(radius)
    val baseline = center.y - (paint.descent() + paint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(
        io.bitcraftmap.ru.domain.MapHitTest.tierLabel(tier),
        center.x,
        baseline,
        paint,
    )
}

private fun parseColor(hex: String?): Color {
    if (hex.isNullOrBlank()) return Color(0xFF88AACC)
    val clean = hex.removePrefix("#")
    return try {
        val value = clean.toLong(16)
        if (clean.length <= 6) Color(0xFF000000 or value) else Color(value)
    } catch (_: Exception) {
        Color(0xFF88AACC)
    }
}

@Suppress("unused")
private fun floorTile(v: Double) = floor(v)
