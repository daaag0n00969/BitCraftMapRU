package io.bitcraftmap.ru.data

import io.bitcraftmap.ru.domain.ReleasePolicy
import io.bitcraftmap.ru.domain.GithubAsset
import io.bitcraftmap.ru.domain.GithubRelease
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object JsonParsers {
    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseClaimsResponse(raw: String): Pair<List<Claim>, Int> {
        val root = json.parseToJsonElement(raw).jsonObject
        val claims = root["claims"]?.jsonArray?.mapNotNull { parseClaim(it.jsonObject) }.orEmpty()
        val count = root["count"]?.jsonPrimitive?.intOrNull ?: claims.size
        return claims to count
    }

    fun parseClaim(obj: JsonObject): Claim? {
        val id = obj.str("entityId") ?: return null
        val name = obj.str("name") ?: return null
        return Claim(
            entityId = id,
            name = name,
            tier = obj.int("tier") ?: 0,
            regionId = obj.int("regionId"),
            regionName = obj.str("regionName"),
            x = obj.int("locationX") ?: obj.int("x") ?: 0,
            z = obj.int("locationZ") ?: obj.int("z") ?: 0,
            empireEntityId = obj.str("empireEntityId"),
            empireName = obj.str("empireName"),
            memberCount = obj.int("memberCount"),
            supplies = obj.str("supplies"),
            neutral = obj.bool("neutral") ?: false,
            numTiles = obj.int("numTiles"),
        )
    }

    fun parseClaimDetail(raw: String): Claim? {
        val root = json.parseToJsonElement(raw)
        val obj = when (root) {
            is JsonObject -> root["claim"]?.jsonObject ?: root
            else -> return null
        }
        return parseClaim(obj)
    }

    fun parseEmpires(raw: String): List<Empire> {
        val root = json.parseToJsonElement(raw)
        val arr = when (root) {
            is JsonObject -> root["empires"]?.jsonArray ?: JsonArray(emptyList())
            is JsonArray -> root
            else -> JsonArray(emptyList())
        }
        return arr.mapNotNull { el ->
            val o = el.jsonObject
            Empire(
                entityId = o.str("entityId") ?: return@mapNotNull null,
                name = o.str("name") ?: return@mapNotNull null,
                x = o.int("locationX") ?: 0,
                z = o.int("locationZ") ?: 0,
                numClaims = o.int("numClaims") ?: 0,
                capitalClaimName = o.str("capitalClaimName"),
                capitalRegionId = o.int("capitalRegionId"),
                capitalRegionName = o.str("capitalRegionName"),
                memberCount = o.str("memberCount") ?: o.int("memberCount")?.toString(),
                leader = o.str("leader"),
            )
        }
    }

    fun parseBccResources(raw: String): List<ResourceEntry> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["resources"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            ResourceEntry(
                id = o.int("id") ?: return@mapNotNull null,
                name = o.str("name") ?: return@mapNotNull null,
                tier = o.int("tier") ?: 0,
                tag = o.str("tag"),
                iconPath = o.str("icon_path"),
            )
        }.orEmpty()
    }

    fun parseBitjitaResources(raw: String): List<ResourceEntry> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["resources"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            ResourceEntry(
                id = o.int("id") ?: return@mapNotNull null,
                name = o.str("name") ?: return@mapNotNull null,
                tier = o.int("tier") ?: 0,
                tag = o.str("tag"),
                iconPath = o.str("icon_asset_name"),
            )
        }.orEmpty()
    }

    fun parseItems(raw: String): List<ItemEntry> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["items"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            ItemEntry(
                id = o.str("id") ?: o.int("id")?.toString() ?: return@mapNotNull null,
                name = o.str("name") ?: return@mapNotNull null,
                tier = o.int("tier") ?: 0,
                tag = o.str("tag"),
                description = o.str("description"),
            )
        }.orEmpty()
    }

    fun parseCreatures(raw: String): List<CreatureEntry> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["creatures"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            CreatureEntry(
                enemyType = o.int("enemyType") ?: return@mapNotNull null,
                name = o.str("name") ?: return@mapNotNull null,
                tier = o.int("tier") ?: 0,
                tag = o.str("tag"),
                huntable = o.bool("huntable") ?: false,
                maxHealth = o.int("maxHealth") ?: 0,
                description = o.str("description"),
            )
        }.orEmpty()
    }

    fun parseRuDictionary(raw: String): Map<String, String> {
        val obj = json.parseToJsonElement(raw).jsonObject
        return obj.mapNotNull { (k, v) ->
            val value = v.jsonPrimitive.contentOrNull ?: return@mapNotNull null
            k to value
        }.toMap()
    }

    fun parseWorldMap(raw: String): Pair<List<BiomeShape>, List<ResourceEntry>> {
        val root = json.parseToJsonElement(raw).jsonObject
        val shapes = root["shapes"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val cell = o["cell"]?.jsonArray ?: return@mapNotNull null
            val points = o["points"]?.jsonArray?.mapNotNull { p ->
                val a = p.jsonArray
                val x = a.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                val y = a.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                x to y
            }.orEmpty()
            BiomeShape(
                biome = o.str("biome") ?: return@mapNotNull null,
                cellRow = cell.getOrNull(0)?.jsonPrimitive?.intOrNull ?: 0,
                cellCol = cell.getOrNull(1)?.jsonPrimitive?.intOrNull ?: 0,
                points = points,
            )
        }.orEmpty()
        val resources = root["resources"]?.jsonArray?.mapIndexedNotNull { index, el ->
            val a = el.jsonArray
            val name = a.getOrNull(0)?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
            val tier = a.getOrNull(1)?.jsonPrimitive?.intOrNull ?: 0
            val tag = a.getOrNull(2)?.jsonPrimitive?.contentOrNull
            val biomes = a.getOrNull(3)?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            ResourceEntry(id = -(index + 1), name = name, tier = tier, tag = tag, iconPath = null, biomes = biomes)
        }.orEmpty()
        return shapes to resources
    }

    fun parseCraftingCatalog(raw: String): Pair<Map<String, String>, List<RecipeEntry>> {
        val root = json.parseToJsonElement(raw).jsonObject
        val names = mutableMapOf<String, String>()
        root["items"]?.jsonObject?.forEach { (key, value) ->
            val name = value.jsonObject.str("name") ?: return@forEach
            names[key] = name
        }
        val recipes = root["recipes"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            RecipeEntry(
                id = o.str("id") ?: return@mapNotNull null,
                name = o.str("name") ?: return@mapNotNull null,
                profession = o.str("profession"),
                level = o.int("level") ?: 0,
                inputs = o["inputs"]?.jsonObject?.mapValues { it.value.jsonPrimitive.intOrNull ?: 0 }.orEmpty(),
                outputs = o["outputs"]?.jsonObject?.mapValues { it.value.jsonPrimitive.intOrNull ?: 0 }.orEmpty(),
            )
        }.orEmpty()
        return names to recipes
    }

    fun parseGeoJsonPoints(raw: String, kind: PoiKind): List<MapPoi> {
        val root = json.parseToJsonElement(raw)
        val features = when (root) {
            is JsonObject -> root["features"]?.jsonArray ?: JsonArray(emptyList())
            is JsonArray -> root
            else -> JsonArray(emptyList())
        }
        return features.mapIndexedNotNull { index, el ->
            val f = el.jsonObject
            val geom = f["geometry"]?.jsonObject ?: return@mapIndexedNotNull null
            if (geom.str("type") != "Point") return@mapIndexedNotNull null
            val coords = geom["coordinates"]?.jsonArray ?: return@mapIndexedNotNull null
            val x = coords.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapIndexedNotNull null
            val z = coords.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapIndexedNotNull null
            val props = f["properties"]?.jsonObject ?: JsonObject(emptyMap())
            val name = props.str("name") ?: props.str("popupText") ?: kind.name
            val id = props.str("entityId") ?: props.str("towerEntityId") ?: "$kind-$index"
            MapPoi(
                id = id,
                name = name.substringBefore(" (N:"),
                x = x,
                z = z,
                kind = kind,
                tier = props.int("tier"),
                extra = props.str("owner") ?: props.str("size")?.let { "размер $it" },
            )
        }
    }

    fun parseClaimsGeoJson(raw: String): List<Claim> {
        return parseGeoJsonPoints(raw, PoiKind.CLAIM).map { poi ->
            Claim(
                entityId = poi.id,
                name = poi.name,
                tier = poi.tier ?: 0,
                regionId = io.bitcraftmap.ru.domain.PrismProjection.regionIdAt(poi.x, poi.z),
                regionName = null,
                x = poi.x.toInt(),
                z = poi.z.toInt(),
                empireEntityId = null,
                empireName = null,
                memberCount = null,
                supplies = null,
                neutral = false,
                numTiles = null,
            )
        }
    }

    fun parseTowers(raw: String): List<TowerTerritory> {
        val root = json.parseToJsonElement(raw).jsonObject
        val features = root["features"]?.jsonArray.orEmpty()
        val outlines = mutableMapOf<String, List<Pair<Double, Double>>>()
        features.forEach { el ->
            val f = el.jsonObject
            val props = f["properties"]?.jsonObject ?: return@forEach
            if (props.str("featureKind") != "tower-outline") return@forEach
            val id = props.str("towerEntityId") ?: return@forEach
            val geom = f["geometry"]?.jsonObject ?: return@forEach
            outlines[id] = flattenPolygon(geom)
        }
        return features.mapNotNull { el ->
            val f = el.jsonObject
            val props = f["properties"]?.jsonObject ?: return@mapNotNull null
            if (props.str("featureKind") != "tower-marker") return@mapNotNull null
            val geom = f["geometry"]?.jsonObject ?: return@mapNotNull null
            val coords = geom["coordinates"]?.jsonArray ?: return@mapNotNull null
            val id = props.str("towerEntityId") ?: return@mapNotNull null
            TowerTerritory(
                id = id,
                name = (props.str("name") ?: "Башня").substringBefore(" (N:"),
                owner = props.str("owner"),
                x = coords.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null,
                z = coords.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null,
                fillColor = props.str("fillColor"),
                outline = outlines[id].orEmpty(),
            )
        }
    }

    fun parseTimers(raw: String): List<GrowthTimer> {
        val arr = json.parseToJsonElement(raw).jsonArray
        return arr.mapNotNull { el ->
            val o = el.jsonObject
            GrowthTimer(
                entityId = o.str("entityId") ?: return@mapNotNull null,
                resourceId = o.int("resourceId") ?: 0,
                regionId = o.int("regionId") ?: 0,
                x = o.int("x") ?: 0,
                z = o.int("z") ?: 0,
                endTimestamp = o.str("endTimestamp").orEmpty(),
            )
        }
    }

    fun parseMarketHubs(raw: String): List<MarketHub> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["hubs"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            MarketHub(
                claimId = o.str("claimId") ?: return@mapNotNull null,
                claimName = o.str("claimName") ?: return@mapNotNull null,
                regionId = o.int("regionId") ?: 0,
                regionName = o.str("regionName"),
                tradedValue = o.long("tradedValue") ?: 0L,
            )
        }.orEmpty()
    }

    fun parseMarketplaces(raw: String): Map<String, Pair<Int, Int>> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["marketplaces"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val id = o.str("claimId") ?: return@mapNotNull null
            id to ((o.int("x") ?: 0) to (o.int("z") ?: 0))
        }?.toMap().orEmpty()
    }

    fun parseMarketSearch(raw: String): List<MarketItemHit> {
        val root = json.parseToJsonElement(raw).jsonObject
        val items = root["data"]?.jsonObject?.get("items")?.jsonArray
            ?: root["items"]?.jsonArray
            ?: JsonArray(emptyList())
        return items.mapNotNull { el ->
            val o = el.jsonObject
            MarketItemHit(
                id = o.str("id") ?: return@mapNotNull null,
                name = o.str("name") ?: return@mapNotNull null,
                tier = o.int("tier") ?: 0,
                tag = o.str("tag"),
                sellOrders = o.int("sellOrders") ?: 0,
                buyOrders = o.int("buyOrders") ?: 0,
            )
        }
    }

    fun parseMarketOrders(raw: String): Pair<List<MarketOrder>, List<MarketOrder>> {
        val root = json.parseToJsonElement(raw).jsonObject
        fun side(key: String, label: String) = root[key]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            MarketOrder(
                entityId = o.str("entityId") ?: return@mapNotNull null,
                claimEntityId = o.str("claimEntityId").orEmpty(),
                claimName = o.str("claimName"),
                price = o.str("priceThreshold") ?: o.str("price") ?: "0",
                quantity = o.str("quantity") ?: "0",
                regionId = o.int("regionId"),
                x = o.int("locationX") ?: o.int("x"),
                z = o.int("locationZ") ?: o.int("z"),
                side = label,
            )
        }.orEmpty()
        return side("sellOrders", "sell") to side("buyOrders", "buy")
    }

    fun parseGithubRelease(raw: String): GithubRelease {
        val o = json.parseToJsonElement(raw).jsonObject
        val assets = o["assets"]?.jsonArray?.map { el ->
            val a = el.jsonObject
            GithubAsset(
                name = a.str("name").orEmpty(),
                downloadUrl = a.str("browser_download_url").orEmpty(),
                digest = a.str("digest"),
                size = a.long("size") ?: 0L,
            )
        }.orEmpty()
        return GithubRelease(
            tagName = o.str("tag_name").orEmpty(),
            name = o.str("name"),
            body = o.str("body"),
            draft = o.bool("draft") ?: false,
            prerelease = o.bool("prerelease") ?: false,
            assets = assets,
        )
    }

    fun eligibleUpdate(raw: String, currentCode: Int, currentName: String) =
        ReleasePolicy.candidate(
            parseGithubRelease(raw),
            io.bitcraftmap.ru.domain.AppVersion(currentName, currentCode),
        )

    private fun flattenPolygon(geom: JsonObject): List<Pair<Double, Double>> {
        val type = geom.str("type")
        val coords = geom["coordinates"] ?: return emptyList()
        val ring = when (type) {
            "Polygon" -> coords.jsonArray.firstOrNull()?.jsonArray
            "MultiPolygon" -> coords.jsonArray.firstOrNull()?.jsonArray?.firstOrNull()?.jsonArray
            "LineString" -> coords.jsonArray
            else -> null
        } ?: return emptyList()
        return ring.mapNotNull { p ->
            val a = p.jsonArray
            val x = a.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val z = a.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            x to z
        }
    }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonPrimitive) {
            if (el.isString) return el.content
            return el.contentOrNull ?: el.content
        }
        return null
    }

    private fun JsonObject.int(key: String): Int? {
        val el = this[key] ?: return null
        val p = el as? JsonPrimitive ?: return null
        return p.intOrNull ?: p.content.toIntOrNull() ?: p.doubleOrNull?.toInt()
    }

    private fun JsonObject.long(key: String): Long? {
        val el = this[key] ?: return null
        val p = el as? JsonPrimitive ?: return null
        return p.longOrNull ?: p.content.toLongOrNull()
    }

    private fun JsonObject.bool(key: String): Boolean? {
        val el = this[key] ?: return null
        val p = el as? JsonPrimitive ?: return null
        return p.booleanOrNull ?: when (p.content) {
            "1", "true" -> true
            "0", "false" -> false
            else -> null
        }
    }
}
