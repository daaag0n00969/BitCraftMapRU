package io.bitcraftmap.ru.domain

data class RegionInfo(
    val id: Int,
    val nameEn: String,
    val nameRu: String,
    val rowFromNorth: Int,
    val col: Int,
)

object Regions {
    val ACTIVE_IDS = listOf(7, 8, 9, 12, 13, 14, 17, 18, 19)

    val ALL: List<RegionInfo> = listOf(
        RegionInfo(17, "Morven", "Морвен", 0, 0),
        RegionInfo(18, "Keldan", "Келдан", 0, 1),
        RegionInfo(19, "Veska", "Веска", 0, 2),
        RegionInfo(12, "Dalen", "Дален", 1, 0),
        RegionInfo(13, "Hexalis", "Гексалис", 1, 1),
        RegionInfo(14, "Evara", "Эвара", 1, 2),
        RegionInfo(7, "Talora", "Талора", 2, 0),
        RegionInfo(8, "Ossura", "Оссура", 2, 1),
        RegionInfo(9, "Serek", "Серек", 2, 2),
    )

    val GRID: Array<Array<RegionInfo>> = arrayOf(
        arrayOf(ALL[0], ALL[1], ALL[2]),
        arrayOf(ALL[3], ALL[4], ALL[5]),
        arrayOf(ALL[6], ALL[7], ALL[8]),
    )

    fun byId(id: Int): RegionInfo? = ALL.find { it.id == id }

    fun displayName(id: Int, englishFallback: String? = null): String {
        val known = byId(id)
        return if (known != null) {
            "R${known.id} · ${known.nameRu}"
        } else {
            englishFallback ?: "Регион $id"
        }
    }
}

object Biomes {
    data class BiomeInfo(val nameEn: String, val nameRu: String, val color: Long)

    val ALL = listOf(
        BiomeInfo("Meadows", "Луга", 0xFFA9B969),
        BiomeInfo("Calm Forest", "Тихий лес", 0xFF54794B),
        BiomeInfo("Pine Forest", "Сосновый лес", 0xFF355D52),
        BiomeInfo("Jungle", "Джунгли", 0xFF357631),
        BiomeInfo("Autumn Forest", "Осенний лес", 0xFFB77342),
        BiomeInfo("Rocky Gardens", "Каменистые сады", 0xFF827087),
        BiomeInfo("Swamp", "Болото", 0xFF436267),
        BiomeInfo("Plains", "Равнины", 0xFFB1A25D),
        BiomeInfo("Sap Woods", "Смоляной лес", 0xFF6B6743),
        BiomeInfo("Snowy Peaks", "Снежные вершины", 0xFFD6E7EC),
        BiomeInfo("Tundra", "Тундра", 0xFF9A9DB9),
        BiomeInfo("Desert", "Пустыня", 0xFFD6AD76),
        BiomeInfo("Ocean", "Океан", 0xFF18364E),
    )

    fun byEn(name: String): BiomeInfo? = ALL.find { it.nameEn.equals(name, ignoreCase = true) }

    fun ru(name: String): String = byEn(name)?.nameRu ?: name
}
