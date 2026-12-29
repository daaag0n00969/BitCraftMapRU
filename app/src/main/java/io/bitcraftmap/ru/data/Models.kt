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

data class ClaimOverview(
    val claim: Claim,
    val ownerPlayerUsername: String?,
    val treasury: String?,
    val upkeepCost: String?,
    val suppliesRunOut: Long?,
)

data class Citizen(
    val entityId: String,
    val userName: String,
    val skills: Map<Int, Int>,
    val totalLevel: Int,
    val highestLevel: Int,
)

data class CitizensResponse(
    val citizens: List<Citizen>,
    val count: Int,
    val skillNames: Map<Int, String>,
)

data class InventoryStack(
    val itemId: Int,
    val itemType: String,
    val quantity: Int,
    val name: String,
    val tier: Int,
    val tag: String?,
    val buildings: List<String>,
)

data class InventoryBuilding(
    val entityId: String,
    val buildingName: String,
    val buildingNickname: String?,
    val stacks: List<InventoryStack>,
)

data class ClaimInventories(
    val buildings: List<InventoryBuilding>,
    val summary: List<InventoryStack>,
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
    val size: Int? = null,
)

enum class PoiKind { CLAIM, CAVE, DUNGEON, TEMPLE, RUIN, EMPIRE_RESOURCE, TREE, TOWER, TIMER, BOOKMARK, MARKET, BANK, WAYSTONE }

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
    val itemType: Int = 0,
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
    val regionName: String? = null,
    val ownerUsername: String? = null,
)

data class MarketOrderBook(
    val sellOrders: List<MarketOrder>,
    val buyOrders: List<MarketOrder>,
    val lowestSell: String? = null,
    val highestBuy: String? = null,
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
