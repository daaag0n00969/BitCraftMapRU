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
}
