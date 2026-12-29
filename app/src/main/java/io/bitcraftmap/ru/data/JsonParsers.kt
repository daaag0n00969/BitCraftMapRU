package io.bitcraftmap.ru.data

import io.bitcraftmap.ru.domain.ReleasePolicy
import io.bitcraftmap.ru.domain.GithubAsset
import io.bitcraftmap.ru.domain.GithubRelease
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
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

    fun parseClaimDetail(raw: String): Claim? = parseClaimOverview(raw)?.claim

    fun parseClaimOverview(raw: String): ClaimOverview? {
        val root = json.parseToJsonElement(raw)
        val obj = when (root) {
            is JsonObject -> root["claim"]?.jsonObject ?: root
            else -> return null
        }
        val claim = parseClaim(obj) ?: return null
        return ClaimOverview(
            claim = claim,
            ownerPlayerUsername = obj.str("ownerPlayerUsername"),
            treasury = obj.str("treasury"),
            upkeepCost = obj.str("upkeepCost") ?: obj["upkeepCost"]?.jsonPrimitive?.contentOrNull,
            suppliesRunOut = obj.long("suppliesRunOut"),
        )
    }

    fun parseCitizens(raw: String): CitizensResponse {
        val root = json.parseToJsonElement(raw).jsonObject
        val skillNames = root["skillNames"]?.jsonObject?.mapNotNull { (k, v) ->
            val id = k.toIntOrNull() ?: return@mapNotNull null
            id to (v.jsonPrimitive.contentOrNull ?: return@mapNotNull null)
        }?.toMap().orEmpty()
        val citizens = root["citizens"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val skills = o["skills"]?.jsonObject?.mapNotNull { (k, v) ->
                val id = k.toIntOrNull() ?: return@mapNotNull null
                val level = v.jsonPrimitive.intOrNull ?: v.jsonPrimitive.content.toIntOrNull() ?: return@mapNotNull null
                id to level
            }?.toMap().orEmpty()
            Citizen(
                entityId = o.str("entityId") ?: return@mapNotNull null,
                userName = o.str("userName") ?: return@mapNotNull null,
                skills = skills,
                totalLevel = o.int("totalLevel") ?: skills.values.sum(),
                highestLevel = o.int("highestLevel") ?: (skills.values.maxOrNull() ?: 0),
            )
        }.orEmpty()
        return CitizensResponse(
            citizens = citizens,
            count = root.int("count") ?: citizens.size,
            skillNames = skillNames,
        )
    }

    fun parseInventories(raw: String): ClaimInventories {
        val root = json.parseToJsonElement(raw).jsonObject
        val itemMeta = mutableMapOf<Pair<Int, String>, Triple<String, Int, String?>>()
        val iconMeta = mutableMapOf<Pair<Int, String>, String?>()
        fun ingest(arrName: String, type: String) {
            root[arrName]?.jsonArray?.forEach { el ->
                val o = el.jsonObject
                val id = o.int("id") ?: return@forEach
                itemMeta[id to type] = Triple(o.str("name") ?: id.toString(), o.int("tier") ?: 0, o.str("tag"))
                iconMeta[id to type] = o.str("iconAssetName")
            }
        }
        ingest("items", "item")
        ingest("cargos", "cargo")
        val buildings = root["buildings"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val stacks = mutableListOf<InventoryStack>()
            o["inventory"]?.jsonArray?.forEach { slotEl ->
                val contents = slotEl.jsonObject["contents"]?.jsonObject ?: return@forEach
                val itemId = contents.int("item_id") ?: return@forEach
                val type = contents.str("item_type") ?: "item"
                val qty = contents.int("quantity") ?: 0
                val meta = itemMeta[itemId to type]
                stacks += InventoryStack(
                    itemId = itemId,
                    itemType = type,
                    quantity = qty,
                    name = meta?.first ?: itemId.toString(),
                    tier = meta?.second ?: 0,
                    tag = meta?.third,
                    buildings = emptyList(),
                    iconAssetName = iconMeta[itemId to type],
                )
            }
            InventoryBuilding(
                entityId = o.str("entityId") ?: return@mapNotNull null,
                buildingName = o.str("buildingName") ?: "Хранилище",
                buildingNickname = o.str("buildingNickname"),
                stacks = stacks,
            )
        }.orEmpty()
        val grouped = linkedMapOf<Pair<Int, String>, InventoryStack>()
        buildings.forEach { building ->
            val label = building.buildingNickname?.takeIf { it.isNotBlank() } ?: building.buildingName
            building.stacks.forEach { stack ->
                val key = stack.itemId to stack.itemType
                val prev = grouped[key]
                grouped[key] = if (prev == null) {
                    stack.copy(buildings = listOf(label))
                } else {
                    prev.copy(
                        quantity = prev.quantity + stack.quantity,
                        buildings = (prev.buildings + label).distinct(),
                        iconAssetName = prev.iconAssetName ?: stack.iconAssetName,
                    )
                }
            }
        }
        return ClaimInventories(buildings = buildings, summary = grouped.values.sortedBy { it.name })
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
                iconAssetName = o.str("iconAssetName"),
                rarity = o.str("rarityStr"),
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

    fun parseItemProfessions(raw: String): Map<String, String> {
        val root = json.parseToJsonElement(raw).jsonObject
        val professions = mutableMapOf<String, String>()
        root["items"]?.jsonObject?.forEach { (key, value) ->
            val profession = value.jsonObject.str("profession") ?: return@forEach
            if (profession.isNotBlank()) professions[key] = profession
        }
        return professions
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
                size = props.int("size"),
            )
        }
    }

    fun parseClaimsGeoJson(raw: String): List<Claim> {
        val root = json.parseToJsonElement(raw)
        val features = when (root) {
            is JsonObject -> root["features"]?.jsonArray ?: JsonArray(emptyList())
            is JsonArray -> root
            else -> JsonArray(emptyList())
        }
        return features.mapNotNull { el ->
            val f = el.jsonObject
            val geom = f["geometry"]?.jsonObject ?: return@mapNotNull null
            if (geom.str("type") != "Point") return@mapNotNull null
            val coords = geom["coordinates"]?.jsonArray ?: return@mapNotNull null
            val x = coords.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val z = coords.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val props = f["properties"]?.jsonObject ?: JsonObject(emptyMap())
            val name = (props.str("name") ?: return@mapNotNull null).substringBefore(" (N:")
            val id = props.str("entityId") ?: return@mapNotNull null
            Claim(
                entityId = id,
                name = name,
                tier = props.int("tier") ?: 0,
                regionId = io.bitcraftmap.ru.domain.PrismProjection.regionIdAt(x, z),
                regionName = null,
                x = x.toInt(),
                z = z.toInt(),
                empireEntityId = null,
                empireName = null,
                memberCount = null,
                supplies = null,
                neutral = false,
                numTiles = null,
                hasBank = props.bool("has_bank") ?: props.bool("hasBank") ?: false,
                hasMarket = props.bool("has_market") ?: props.bool("hasMarket") ?: false,
                hasWaystone = props.bool("has_waystone") ?: props.bool("hasWaystone") ?: false,
            )
        }
    }

    fun parsePlayerSearch(raw: String): List<Pair<String, String>> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["players"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val id = o.str("entityId") ?: return@mapNotNull null
            val name = o.str("username") ?: return@mapNotNull null
            id to name
        }.orEmpty()
    }

    fun parsePlayerDetail(raw: String): io.bitcraftmap.ru.domain.MapPlayer? {
        val root = json.parseToJsonElement(raw)
        val obj = when (root) {
            is JsonObject -> root["player"]?.jsonObject ?: root
            else -> return null
        }
        val id = obj.str("entityId") ?: return null
        val name = obj.str("username") ?: return null
        val x = obj.int("teleportLocationX") ?: obj.int("locationX") ?: return null
        val z = obj.int("teleportLocationZ") ?: obj.int("locationZ") ?: return null
        return io.bitcraftmap.ru.domain.MapPlayer(id, name, x.toDouble(), z.toDouble())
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
                itemType = o.int("itemType") ?: 0,
            )
        }
    }

    fun parseMarketOrders(raw: String): Pair<List<MarketOrder>, List<MarketOrder>> {
        val book = parseMarketOrderBook(raw)
        return book.sellOrders to book.buyOrders
    }

    fun parseMarketOrderBook(raw: String): MarketOrderBook {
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
                x = o.int("claimLocationX") ?: o.int("locationX") ?: o.int("x"),
                z = o.int("claimLocationZ") ?: o.int("locationZ") ?: o.int("z"),
                side = label,
                regionName = o.str("regionName"),
                ownerUsername = o.str("ownerUsername"),
            )
        }.orEmpty()
        val stats = root["stats"]?.jsonObject
        return MarketOrderBook(
            sellOrders = side("sellOrders", "sell").sortedBy { it.price.toDoubleOrNull() ?: Double.MAX_VALUE },
            buyOrders = side("buyOrders", "buy").sortedByDescending { it.price.toDoubleOrNull() ?: Double.MIN_VALUE },
            lowestSell = stats?.str("lowestSell"),
            highestBuy = stats?.str("highestBuy"),
        )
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

    fun parseResourceLocations(raw: String, resourceId: Int): List<ResourcePoint> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["locations"]?.jsonArray?.mapNotNull { el ->
            val loc = el.jsonObject["location"]?.jsonObject ?: el.jsonObject
            val x = loc.int("x") ?: return@mapNotNull null
            val z = loc.int("z") ?: return@mapNotNull null
            ResourcePoint(resourceId, x.toDouble(), z.toDouble())
        }.orEmpty()
    }

    fun parseClaimBuildings(raw: String): List<ClaimBuilding> {
        val root = json.parseToJsonElement(raw)
        val arr = when (root) {
            is JsonArray -> root
            is JsonObject -> root["buildings"]?.jsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return arr.mapNotNull { el ->
            val o = el.jsonObject
            val functions = o["functions"]?.jsonArray?.firstOrNull()?.jsonObject
            ClaimBuilding(
                entityId = o.str("entityId") ?: return@mapNotNull null,
                name = o.str("buildingName") ?: return@mapNotNull null,
                typeName = o.str("buildingTypeName"),
                iconAssetName = o.str("iconAssetName"),
                craftingSlots = functions?.int("crafting_slots") ?: 0,
            )
        }
    }

    fun parseClaimResearch(raw: String): ClaimResearch {
        val root = json.parseToJsonElement(raw).jsonObject
        val techs = root["technologies"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val needs = parseResearchNeeds(o)
            val suppliesCost = o.int("suppliesCost") ?: o.int("supplies") ?: 0
            ClaimResearchTech(
                id = o.str("id") ?: return@mapNotNull null,
                name = o.str("name") ?: return@mapNotNull null,
                tier = o.int("tier") ?: 0,
                techType = o.str("techType"),
                researched = o.bool("isResearched") ?: (o.str("status") == "researched"),
                supplies = suppliesCost.toString(),
                items = needs.map { it.name to it.quantity },
                requirements = o["requirements"]?.jsonArray?.mapNotNull { req ->
                    val primitive = req as? JsonPrimitive ?: return@mapNotNull null
                    primitive.intOrNull?.toString() ?: primitive.contentOrNull
                }.orEmpty(),
                suppliesCost = suppliesCost,
                needs = needs,
            )
        }.orEmpty()
        return ClaimResearch(root.str("path"), techs)
    }

    private fun parseResearchNeeds(tech: JsonObject): List<ResearchNeed> {
        val named = tech["items"]?.jsonArray?.mapNotNull { itemEl ->
            val item = itemEl.jsonObject
            val itemId = item.int("itemId") ?: item.int("id") ?: item.int("item_id") ?: return@mapNotNull null
            itemId to (item.str("name") ?: return@mapNotNull null)
        }?.toMap().orEmpty()
        val input = tech["input"]?.jsonArray
        if (input != null && input.isNotEmpty()) {
            return input.mapNotNull { el ->
                val item = el.jsonObject
                val itemId = item.int("item_id") ?: item.int("itemId") ?: return@mapNotNull null
                val type = item.str("item_type") ?: item.str("itemType") ?: "item"
                val prefix = if (type.equals("cargo", true) || type == "1") "cargo" else "item"
                ResearchNeed(
                    key = "$prefix:$itemId",
                    name = item.str("name") ?: named[itemId] ?: itemId.toString(),
                    quantity = item.int("quantity") ?: item.int("qty") ?: 1,
                )
            }
        }
        return tech["items"]?.jsonArray?.mapNotNull { itemEl ->
            val item = itemEl.jsonObject
            val itemId = item.int("itemId") ?: item.int("id") ?: item.int("item_id")
            val name = item.str("name") ?: itemId?.toString() ?: return@mapNotNull null
            val type = item.str("item_type") ?: item.str("itemType") ?: "item"
            val prefix = if (type.equals("cargo", true) || type == "1") "cargo" else "item"
            ResearchNeed(
                key = itemId?.let { "$prefix:$it" },
                name = name,
                quantity = item.int("quantity") ?: item.int("qty") ?: 1,
            )
        }.orEmpty()
    }

    fun parsePublicCrafts(raw: String, claimEntityId: String? = null): List<PublicCraft> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["craftResults"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val claimId = o.str("claimEntityId")
            if (claimEntityId != null && claimId != claimEntityId) return@mapNotNull null
            val crafted = o["craftedItem"]?.jsonArray?.firstOrNull()?.jsonObject
            PublicCraft(
                entityId = o.str("entityId") ?: return@mapNotNull null,
                buildingEntityId = o.str("buildingEntityId").orEmpty(),
                buildingName = o.str("buildingName") ?: "Станок",
                ownerUsername = o.str("ownerUsername"),
                recipeId = o.int("recipeId") ?: 0,
                progress = o.long("progress") ?: 0L,
                totalActionsRequired = o.long("totalActionsRequired") ?: 0L,
                craftCount = o.int("craftCount") ?: 0,
                itemId = crafted?.int("item_id"),
                claimEntityId = claimId,
                isPublic = o.bool("isPublic") ?: true,
            )
        }.orEmpty()
    }

    fun parseConstruction(raw: String): ClaimConstruction {
        val root = json.parseToJsonElement(raw).jsonObject
        val projects = root["projects"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            ConstructionProject(
                name = o.str("buildingName") ?: o.str("name") ?: "Стройка",
                progress = o.str("progress") ?: o.int("progress")?.toString(),
            )
        }.orEmpty()
        fun bag(name: String) = root[name]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val label = o.str("name") ?: o.int("id")?.toString() ?: return@mapNotNull null
            label to (o.int("quantity") ?: 0)
        }.orEmpty()
        return ClaimConstruction(projects, bag("items") + bag("cargos"))
    }

    fun parseMarketListings(raw: String, side: String): List<MarketListing> {
        val root = json.parseToJsonElement(raw).jsonObject
        val claimName = root["claim"]?.jsonObject?.str("name")
        return root["listings"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            MarketListing(
                itemName = o.str("itemName") ?: o.str("name") ?: return@mapNotNull null,
                quantity = o.str("quantity") ?: o.int("quantity")?.toString() ?: "0",
                price = o.str("price") ?: o.str("priceThreshold") ?: "0",
                side = o.str("side") ?: side,
                claimName = o.str("claimName") ?: claimName,
            )
        }.orEmpty()
    }

    fun parsePlayerEquipment(raw: String): List<PlayerEquipmentSlot> {
        val root = json.parseToJsonElement(raw).jsonObject
        return root["equipment"]?.jsonArray?.map { el ->
            val o = el.jsonObject
            val item = o["item"]?.jsonObject
            PlayerEquipmentSlot(
                slot = o.str("primary") ?: "slot",
                itemName = item?.str("name"),
                tier = item?.int("tier"),
            )
        }.orEmpty()
    }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        if (el is JsonPrimitive) {
            if (el.isString) return el.content
            return el.contentOrNull ?: el.content
        }
        return null
    }

    private fun JsonObject.int(key: String): Int? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        val p = el as? JsonPrimitive ?: return null
        return p.intOrNull ?: p.content.toIntOrNull() ?: p.doubleOrNull?.toInt()
    }

    private fun JsonObject.long(key: String): Long? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        val p = el as? JsonPrimitive ?: return null
        return p.longOrNull ?: p.content.toLongOrNull()
    }

    private fun JsonObject.bool(key: String): Boolean? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        val p = el as? JsonPrimitive ?: return null
        return p.booleanOrNull ?: when (p.content) {
            "1", "true" -> true
            "0", "false" -> false
            else -> null
        }
    }
}
