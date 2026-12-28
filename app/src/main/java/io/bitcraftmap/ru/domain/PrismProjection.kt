package io.bitcraftmap.ru.domain

import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Проекция bitcraftmap / prism: игровые small-hex координаты X (восток) и Z (север).
 * Совпадает с Leaflet CRS из bitcraftmap:
 * project(lat=Z, lng=X) = (X, -Z / apothem), scale(z) = 2^z, тайлы 256 px, ось Y отрицательная.
 */
object PrismProjection {
    const val MAP_WIDTH = 38400.0
    const val MAP_HEIGHT = 38400.0
    /** Игровые регионы 7–19 лежат в центральном квадрате 23040, со смещением (38400-23040)/2. */
    const val PLAYABLE_ORIGIN = 7680.0
    const val PLAYABLE_SIZE = 23040.0
    const val REGION_CELL = 7680.0
    const val TILE_SIZE = 256
    const val MIN_ZOOM = -5.0
    const val MAX_ZOOM = 5.0
    const val MIN_NATIVE_ZOOM = -5
    const val MAX_NATIVE_ZOOM = 0
    val APOTHEM: Double = 2.0 / sqrt(3.0)

    const val TERRAIN_TILES = "https://prism.brico.app/release/maps/terrain/tiles"
    const val GAME_TILES = "https://prism.brico.app/release/maps/game/tiles"
    const val ROAD_TILES = "https://prism.brico.app/release/roads/tiles"

    data class MapPoint(val x: Double, val y: Double)

    data class TileId(val z: Int, val x: Int, val y: Int) {
        fun url(base: String): String = "$base/$z/$x/$y.webp"
    }

    fun scale(zoom: Double): Double = 2.0.pow(zoom)

    fun nativeZoom(zoom: Double): Int =
        floor(zoom).toInt().coerceIn(MIN_NATIVE_ZOOM, MAX_NATIVE_ZOOM)

    /** Проекционные пиксели при заданном зуме. Y отрицательный, север вверх. */
    fun project(gameX: Double, gameZ: Double, zoom: Double): MapPoint {
        val s = scale(zoom)
        return MapPoint(gameX * s, -gameZ / APOTHEM * s)
    }

    fun unproject(pixelX: Double, pixelY: Double, zoom: Double): Pair<Double, Double> {
        val s = scale(zoom)
        val gameX = pixelX / s
        val gameZ = -pixelY / s * APOTHEM
        return gameX to gameZ
    }

    fun tileOf(gameX: Double, gameZ: Double, zoom: Double): TileId {
        val native = nativeZoom(zoom)
        val p = project(gameX, gameZ, native.toDouble())
        return TileId(
            z = native,
            x = floor(p.x / TILE_SIZE).toInt(),
            y = floor(p.y / TILE_SIZE).toInt(),
        )
    }

    fun tileBounds(tile: TileId): DoubleArray {
        val size = TILE_SIZE.toDouble()
        val left = tile.x * size
        val top = tile.y * size
        return doubleArrayOf(left, top, left + size, top + size)
    }

    fun worldPixelBounds(zoom: Double): DoubleArray {
        val nw = project(0.0, MAP_HEIGHT, zoom)
        val se = project(MAP_WIDTH, 0.0, zoom)
        return doubleArrayOf(nw.x, nw.y, se.x, se.y)
    }

    fun clampGame(x: Double, z: Double): Pair<Double, Double> =
        x.coerceIn(0.0, MAP_WIDTH) to z.coerceIn(0.0, MAP_HEIGHT)

    fun regionIdAt(gameX: Double, gameZ: Double): Int? {
        if (gameX < 0 || gameZ < 0 || gameX > MAP_WIDTH || gameZ > MAP_HEIGHT) return null
        val localX = gameX - PLAYABLE_ORIGIN
        val localZ = gameZ - PLAYABLE_ORIGIN
        if (localX < 0 || localZ < 0 || localX > PLAYABLE_SIZE || localZ > PLAYABLE_SIZE) return null
        val col = (localX / REGION_CELL).toInt().coerceIn(0, 2)
        val rowFromSouth = (localZ / REGION_CELL).toInt().coerceIn(0, 2)
        val rowFromNorth = 2 - rowFromSouth
        return Regions.GRID[rowFromNorth][col].id
    }

    fun regionCenter(regionId: Int): Pair<Double, Double>? {
        val region = Regions.byId(regionId) ?: return null
        val x = PLAYABLE_ORIGIN + (region.col + 0.5) * REGION_CELL
        val z = PLAYABLE_ORIGIN + ((2 - region.rowFromNorth) + 0.5) * REGION_CELL
        return x to z
    }

    /** Атлас Pandorum 2400×2400, cell [rowFromNorth, col], Y вниз. */
    fun atlasToGame(atlasX: Double, atlasY: Double, atlasW: Double = 2400.0, atlasH: Double = 2400.0): Pair<Double, Double> {
        val gameX = PLAYABLE_ORIGIN + atlasX / atlasW * PLAYABLE_SIZE
        val gameZ = PLAYABLE_ORIGIN + (1.0 - atlasY / atlasH) * PLAYABLE_SIZE
        return gameX to gameZ
    }
}
