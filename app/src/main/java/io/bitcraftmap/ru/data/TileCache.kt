package io.bitcraftmap.ru.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import io.bitcraftmap.ru.domain.PrismProjection
import java.io.File

class TileCache(
    private val http: BitCraftHttp,
    cacheRoot: File,
) {
    private val diskDir = File(cacheRoot, "tiles").apply { mkdirs() }
    private val memory = object : LruCache<String, Bitmap>(12 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun get(base: String, tile: PrismProjection.TileId): Bitmap? {
        val key = key(base, tile)
        memory.get(key)?.let { return it }
        val file = File(diskDir, key.replace('/', '_') + ".webp")
        if (file.exists() && file.length() > 0) {
            decode(file.readBytes())?.let {
                memory.put(key, it)
                return it
            }
        }
        return try {
            val bytes = http.getBytes(tile.url(base))
            file.writeBytes(bytes)
            decode(bytes)?.also { memory.put(key, it) }
        } catch (_: Exception) {
            null
        }
    }

    fun diskBytes(): Long = diskDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun clear() {
        memory.evictAll()
        diskDir.listFiles()?.forEach { it.delete() }
    }

    private fun decode(bytes: ByteArray): Bitmap? =
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

    private fun key(base: String, tile: PrismProjection.TileId): String {
        val layer = when {
            base.contains("/game/") -> "game"
            base.contains("/roads/") -> "roads"
            else -> "terrain"
        }
        return "$layer/${tile.z}/${tile.x}/${tile.y}"
    }
}
