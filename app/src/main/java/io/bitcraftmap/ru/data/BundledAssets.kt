package io.bitcraftmap.ru.data

import android.content.res.AssetManager
import java.io.FileNotFoundException
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * Android упаковывает `*.gz` ассеты, снимая суффикс `.gz` и распаковывая содержимое.
 * Исходник `crafting-catalog.json.gz` в APK становится `crafting-catalog.json`.
 */
object BundledAssets {
    const val RU_DICTIONARY = "ru.json"
    const val WORLD_MAP = "world-map.json"
    const val CLAIMS = "claims.geojson"
    const val CAVES = "caves.geojson"
    const val CRAFTING_CATALOG_PACKAGED = "crafting-catalog.json"
    const val CRAFTING_CATALOG_SOURCE = "crafting-catalog.json.gz"

    fun readText(assets: AssetManager, name: String): String =
        assets.open(name).bufferedReader().use { it.readText() }

    fun readCraftingCatalog(assets: AssetManager): String {
        val names = assets.list("")?.toSet().orEmpty()
        return when {
            CRAFTING_CATALOG_PACKAGED in names -> readText(assets, CRAFTING_CATALOG_PACKAGED)
            CRAFTING_CATALOG_SOURCE in names -> gunzip(assets.open(CRAFTING_CATALOG_SOURCE))
            else -> throw FileNotFoundException(
                "Не найден каталог крафта: ожидались $CRAFTING_CATALOG_PACKAGED или $CRAFTING_CATALOG_SOURCE",
            )
        }
    }

    fun gunzip(stream: InputStream): String =
        GZIPInputStream(stream).bufferedReader().use { it.readText() }
}
