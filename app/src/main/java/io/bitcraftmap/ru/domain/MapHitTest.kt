package io.bitcraftmap.ru.domain

import kotlin.math.hypot

data class MapHitCandidate(
    val id: String,
    val screenX: Float,
    val screenY: Float,
)

object MapHitTest {
    fun nearest(
        candidates: List<MapHitCandidate>,
        tapX: Float,
        tapY: Float,
        radiusPx: Float,
    ): MapHitCandidate? =
        candidates.minByOrNull { hypot(it.screenX - tapX, it.screenY - tapY) }
            ?.takeIf { hypot(it.screenX - tapX, it.screenY - tapY) <= radiusPx }

    fun tierLabel(tier: Int?): String = if (tier == null) "T?" else "T$tier"

    fun caveTitle(translated: String): String =
        translated.replace("пещера", "шахта", ignoreCase = true)

    fun caveOre(englishName: String): String? {
        val ores = listOf(
            "Ferralith", "Pyrelite", "Emarium", "Elenvar", "Luminite",
            "Rathium", "Aurumite", "Celestium", "Umbracite", "Astralite",
        )
        return ores.firstOrNull { englishName.contains(it, ignoreCase = true) }
    }

    fun caveMarkerRadius(size: Int?): Float = when (size) {
        1 -> 11f
        2 -> 15f
        else -> 13f
    }

    fun caveSizeLabel(size: Int?): String = when (size) {
        1 -> "Малая"
        2 -> "Большая"
        null -> "—"
        else -> "Средняя"
    }

    fun poiKindLabel(kind: io.bitcraftmap.ru.data.PoiKind): String = when (kind) {
        io.bitcraftmap.ru.data.PoiKind.CLAIM -> "Поселение"
        io.bitcraftmap.ru.data.PoiKind.CAVE -> "Шахта"
        io.bitcraftmap.ru.data.PoiKind.DUNGEON -> "Подземелье"
        io.bitcraftmap.ru.data.PoiKind.TEMPLE -> "Храм"
        io.bitcraftmap.ru.data.PoiKind.RUIN -> "Руины"
        io.bitcraftmap.ru.data.PoiKind.EMPIRE_RESOURCE -> "Имперский ресурс"
        io.bitcraftmap.ru.data.PoiKind.TREE -> "Дерево"
        io.bitcraftmap.ru.data.PoiKind.TOWER -> "Башня"
        io.bitcraftmap.ru.data.PoiKind.TIMER -> "Таймер"
        io.bitcraftmap.ru.data.PoiKind.BOOKMARK -> "Метка"
        io.bitcraftmap.ru.data.PoiKind.MARKET -> "Рынок"
        io.bitcraftmap.ru.data.PoiKind.BANK -> "Банк"
        io.bitcraftmap.ru.data.PoiKind.WAYSTONE -> "Путевой камень"
    }

    fun tierTextSize(radiusPx: Float): Float = radiusPx * 0.68f

    fun tierTextIsDark(argb: Long): Boolean {
        val background = relativeLuminance(argb)
        val black = contrastRatio(background, 0.0)
        val white = contrastRatio(background, 1.0)
        return black >= white
    }

    fun tierContrast(argb: Long): Double {
        val background = relativeLuminance(argb)
        val foreground = if (tierTextIsDark(argb)) 0.0 else 1.0
        return contrastRatio(background, foreground)
    }

    private fun relativeLuminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val value = ((argb shr shift) and 0xFF) / 255.0
            return if (value <= 0.04045) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun contrastRatio(first: Double, second: Double): Double {
        val lighter = maxOf(first, second)
        val darker = minOf(first, second)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
