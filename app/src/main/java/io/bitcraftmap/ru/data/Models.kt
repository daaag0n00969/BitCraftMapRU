package io.bitcraftmap.ru.data

data class Claim(
    val entityId: String,
    val name: String,
    val tier: Int,
    val regionId: Int?,
    val regionName: String?,
    val x: Int,
    val z: Int,
    val empireEntityId: String?,
    val empireName: String?,
    val memberCount: Int?,
    val supplies: String?,
    val neutral: Boolean,
    val numTiles: Int?,
    val hasBank: Boolean = false,
    val hasMarket: Boolean = false,
    val hasWaystone: Boolean = false,
)

data class Empire(
    val entityId: String,
    val name: String,
    val x: Int,
    val z: Int,
    val numClaims: Int,
    val capitalClaimName: String?,
    val capitalRegionId: Int?,
    val capitalRegionName: String?,
    val memberCount: String?,
    val leader: String?,
)

data class ResourceEntry(
    val id: Int,
    val name: String,
    val tier: Int,
    val tag: String?,
    val iconPath: String?,
    val biomes: List<String> = emptyList(),
)

data class ItemEntry(
    val id: String,
    val name: String,
    val tier: Int,
    val tag: String?,
    val description: String?,
)

data class RecipeEntry(
    val id: String,
    val name: String,
    val profession: String?,
    val level: Int,
    val inputs: Map<String, Int>,
    val outputs: Map<String, Int>,
)

data class CreatureEntry(
    val enemyType: Int,
    val name: String,
    val tier: Int,
    val tag: String?,
    val huntable: Boolean,
    val maxHealth: Int,
    val description: String?,
)

data class MapPoi(
    val id: String,
    val name: String,
    val x: Double,
    val z: Double,
    val kind: PoiKind,
    val tier: Int? = null,
    val extra: String? = null,
)

enum class PoiKind { CLAIM, CAVE, DUNGEON, TEMPLE, RUIN, EMPIRE_RESOURCE, TREE, TOWER, TIMER, BOOKMARK, MARKET }

data class BiomeShape(
    val biome: String,
    val cellRow: Int,
    val cellCol: Int,
    val points: List<Pair<Double, Double>>,
)

data class MarketHub(
    val claimId: String,
    val claimName: String,
    val regionId: Int,
    val regionName: String?,
    val tradedValue: Long,
    val x: Int? = null,
    val z: Int? = null,
)

data class MarketItemHit(
    val id: String,
    val name: String,
    val tier: Int,
    val tag: String?,
    val sellOrders: Int,
    val buyOrders: Int,
)

data class MarketOrder(
    val entityId: String,
    val claimEntityId: String,
    val claimName: String?,
    val price: String,
    val quantity: String,
    val regionId: Int?,
    val x: Int?,
    val z: Int?,
    val side: String,
)

data class GrowthTimer(
    val entityId: String,
    val resourceId: Int,
    val regionId: Int,
    val x: Int,
    val z: Int,
    val endTimestamp: String,
)

data class TowerTerritory(
    val id: String,
    val name: String,
    val owner: String?,
    val x: Double,
    val z: Double,
    val fillColor: String?,
    val outline: List<Pair<Double, Double>> = emptyList(),
)

data class SourceStatus(
    val bitjitaOk: Boolean = true,
    val bccOk: Boolean = true,
    val prismOk: Boolean = true,
    val pandorumOk: Boolean = true,
) {
    val anyOffline: Boolean get() = !bitjitaOk || !bccOk || !prismOk || !pandorumOk
}
