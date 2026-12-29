package io.bitcraftmap.ru.data

import android.content.Context
import io.bitcraftmap.ru.domain.MapPlayer
import io.bitcraftmap.ru.domain.MarketQuery
import io.bitcraftmap.ru.domain.RuDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class WorldRepository(
    private val context: Context,
    private val http: BitCraftHttp,
) {
    private val mutex = Mutex()
    private val cacheDir = File(context.cacheDir, "payloads").apply { mkdirs() }

    @Volatile var dictionary: RuDictionary = RuDictionary(emptyMap())
        private set
    @Volatile var biomeShapes: List<BiomeShape> = emptyList()
        private set
    @Volatile var pandorumResources: List<ResourceEntry> = emptyList()
        private set
    @Volatile var resources: List<ResourceEntry> = emptyList()
        private set
    @Volatile var items: List<ItemEntry> = emptyList()
        private set
    @Volatile var recipes: List<RecipeEntry> = emptyList()
        private set
    @Volatile var recipeItemNames: Map<String, String> = emptyMap()
        private set
    @Volatile var recipeItemProfessions: Map<String, String> = emptyMap()
        private set
    @Volatile var creatures: List<CreatureEntry> = emptyList()
        private set
    @Volatile var claims: List<Claim> = emptyList()
        private set
    @Volatile var empires: List<Empire> = emptyList()
        private set
    @Volatile var caves: List<MapPoi> = emptyList()
        private set
    @Volatile var dungeons: List<MapPoi> = emptyList()
        private set
    @Volatile var temples: List<MapPoi> = emptyList()
        private set
    @Volatile var ruins: List<MapPoi> = emptyList()
        private set
    @Volatile var trees: List<MapPoi> = emptyList()
        private set
    @Volatile var empireResources: List<MapPoi> = emptyList()
        private set
    @Volatile var claimFlags: List<Claim> = emptyList()
        private set
    @Volatile var towers: List<TowerTerritory> = emptyList()
        private set
    @Volatile var timers: List<GrowthTimer> = emptyList()
        private set
    @Volatile var hubs: List<MarketHub> = emptyList()
        private set
    @Volatile var marketplaces: Map<String, Pair<Int, Int>> = emptyMap()
        private set
    @Volatile var status: SourceStatus = SourceStatus()
        private set

    suspend fun loadBundled() = withContext(Dispatchers.IO) {
        runCatching {
            val ru = BundledAssets.readText(context.assets, BundledAssets.RU_DICTIONARY)
            dictionary = RuDictionary(JsonParsers.parseRuDictionary(ru))
        }
        runCatching {
            val world = BundledAssets.readText(context.assets, BundledAssets.WORLD_MAP)
            val parsed = JsonParsers.parseWorldMap(world)
            biomeShapes = parsed.first
            pandorumResources = parsed.second
        }
        runCatching {
            val catalog = BundledAssets.readCraftingCatalog(context.assets)
            val craft = JsonParsers.parseCraftingCatalog(catalog)
            recipeItemNames = craft.first
            recipes = craft.second
            recipeItemProfessions = JsonParsers.parseItemProfessions(catalog)
        }
        runCatching {
            val bundledClaims = JsonParsers.parseClaimsGeoJson(
                BundledAssets.readText(context.assets, BundledAssets.CLAIMS),
            )
            claimFlags = bundledClaims
            claims = bundledClaims
        }
        runCatching {
            caves = JsonParsers.parseGeoJsonPoints(
                BundledAssets.readText(context.assets, BundledAssets.CAVES),
                PoiKind.CAVE,
            )
        }
        if (resources.isEmpty()) resources = pandorumResources
    }

    suspend fun refreshAll() = mutex.withLock {
        withContext(Dispatchers.IO) {
            coroutineScope {
                val claimsJob = async { fetchClaims() }
                val empiresJob = async { fetchEmpires() }
                val resourcesJob = async { fetchResources() }
                val itemsJob = async { fetchItems() }
                val creaturesJob = async { fetchCreatures() }
                val geoJob = async { fetchGeoLayers() }
                val timersJob = async { fetchTimers() }
                val marketJob = async { fetchMarketMeta() }
                claimsJob.await()
                empiresJob.await()
                resourcesJob.await()
                itemsJob.await()
                creaturesJob.await()
                geoJob.await()
                timersJob.await()
                marketJob.await()
            }
        }
    }

    suspend fun searchMarket(query: String, claimEntityId: String? = null): List<MarketItemHit> = withContext(Dispatchers.IO) {
        val q = query.trim()
        val terms = if (q.isEmpty()) {
            emptyList()
        } else {
            MarketQuery.englishSearchTerms(
                q,
                dictionary,
                items.map { it.name } + resources.map { it.name },
            )
        }
        if (q.isNotEmpty() && q.length < 2) return@withContext emptyList()
        val queries = if (terms.isEmpty()) listOf<String?>(null) else terms
        val merged = linkedMapOf<String, MarketItemHit>()
        queries.forEach { term ->
            val url = buildString {
                append("https://bitjita.com/api/market?hasOrders=true")
                if (!term.isNullOrBlank()) append("&q=").append(encode(term))
                if (!claimEntityId.isNullOrBlank()) append("&claimEntityId=").append(encode(claimEntityId))
            }
            runCatching { JsonParsers.parseMarketSearch(http.get(url)) }.getOrDefault(emptyList()).forEach { hit ->
                merged.putIfAbsent(hit.id, hit)
            }
        }
        merged.values.toList()
    }

    suspend fun hubItems(claimEntityId: String, query: String = ""): List<MarketItemHit> =
        searchMarket(query, claimEntityId)

    suspend fun marketOrders(itemId: String, itemType: Int = 0, claimEntityId: String? = null): MarketOrderBook =
        withContext(Dispatchers.IO) {
            val kind = if (itemType == 1) "cargo" else "item"
            val url = buildString {
                append("https://bitjita.com/api/market/$kind/$itemId")
                if (!claimEntityId.isNullOrBlank()) append("?claimEntityId=").append(encode(claimEntityId))
            }
            val parsed = JsonParsers.parseMarketOrderBook(http.get(url))
            fun enrich(list: List<MarketOrder>) = list.map { order ->
                val coords = marketplaces[order.claimEntityId]
                val claim = claims.find { it.entityId == order.claimEntityId }
                order.copy(
                    claimName = order.claimName ?: claim?.name,
                    x = order.x ?: coords?.first ?: claim?.x,
                    z = order.z ?: coords?.second ?: claim?.z,
                    regionId = order.regionId ?: claim?.regionId,
                    regionName = order.regionName ?: claim?.regionName,
                )
            }
            parsed.copy(sellOrders = enrich(parsed.sellOrders), buyOrders = enrich(parsed.buyOrders))
        }

    suspend fun claimDetail(id: String): Claim? = claimOverview(id)?.claim

    suspend fun claimOverview(id: String): ClaimOverview? = withContext(Dispatchers.IO) {
        runCatching { JsonParsers.parseClaimOverview(http.get("https://bitjita.com/api/claims/$id")) }.getOrNull()
            ?: claims.find { it.entityId == id }?.let { ClaimOverview(it, null, null, null, null) }
    }

    suspend fun claimCitizens(id: String): CitizensResponse = withContext(Dispatchers.IO) {
        JsonParsers.parseCitizens(http.get("https://bitjita.com/api/claims/$id/citizens"))
    }

    suspend fun claimInventories(id: String): ClaimInventories = withContext(Dispatchers.IO) {
        JsonParsers.parseInventories(http.get("https://bitjita.com/api/claims/$id/inventories"))
    }

    suspend fun resourceLocations(resourceId: Int, regionId: Int): List<io.bitcraftmap.ru.data.ResourcePoint> =
        withContext(Dispatchers.IO) {
            JsonParsers.parseResourceLocations(
                cachedGet(
                    "resloc-$resourceId-$regionId",
                    "https://bitjita.com/api/resources/$resourceId/locations?regionId=$regionId",
                    5 * 60_000,
                ),
                resourceId,
            )
        }

    suspend fun claimBuildings(id: String) = withContext(Dispatchers.IO) {
        JsonParsers.parseClaimBuildings(http.get("https://bitjita.com/api/claims/$id/buildings"))
    }

    suspend fun claimResearch(id: String) = withContext(Dispatchers.IO) {
        JsonParsers.parseClaimResearch(http.get("https://bitjita.com/api/claims/$id/research"))
    }

    suspend fun claimConstruction(id: String) = withContext(Dispatchers.IO) {
        JsonParsers.parseConstruction(http.get("https://bitjita.com/api/claims/$id/construction"))
    }

    suspend fun claimCrafts(id: String) = withContext(Dispatchers.IO) {
        JsonParsers.parsePublicCrafts(cachedGet("crafts", "https://bitjita.com/api/crafts", 2 * 60_000), id)
    }

    suspend fun claimMarketListings(id: String, side: String) = withContext(Dispatchers.IO) {
        JsonParsers.parseMarketListings(
            http.get("https://bitjita.com/api/claims/$id/market/listings?side=$side&limit=100"),
            side,
        )
    }

    suspend fun playerEquipment(playerId: String) = withContext(Dispatchers.IO) {
        JsonParsers.parsePlayerEquipment(http.get("https://bitjita.com/api/players/$playerId/equipment"))
    }

    fun resourceCategories(): List<String> =
        resources.mapNotNull { it.tag }.distinct().sorted()

    private suspend fun fetchClaims() {
        try {
            val all = mutableListOf<Claim>()
            var page = 1
            var total = Int.MAX_VALUE
            while (all.size < total && page <= 20) {
                val raw = cachedGet("claims-$page", "https://bitjita.com/api/claims?page=$page&limit=100", 10 * 60_000)
                val (chunk, count) = JsonParsers.parseClaimsResponse(raw)
                total = count
                if (chunk.isEmpty()) break
                all += chunk
                page++
            }
            if (all.isNotEmpty()) claims = overlayClaimFlags(all)
            status = status.copy(bitjitaOk = true)
        } catch (_: Exception) {
            status = status.copy(bitjitaOk = false)
        }
    }

    private suspend fun fetchEmpires() {
        try {
            empires = JsonParsers.parseEmpires(cachedGet("empires", "https://bitjita.com/api/empires", 10 * 60_000))
            status = status.copy(bitjitaOk = true)
        } catch (_: Exception) {
            status = status.copy(bitjitaOk = false)
        }
    }

    private suspend fun fetchResources() {
        val biomesByName = pandorumResources.associate { it.name.lowercase() to it.biomes }
        val merged = linkedMapOf<Int, ResourceEntry>()
        try {
            val bcc = JsonParsers.parseBccResources(
                cachedGet("bcc-resources", "https://bccodex.com/api/resources/all", 60 * 60_000),
            )
            bcc.forEach { merged[it.id] = it }
            status = status.copy(bccOk = true)
        } catch (_: Exception) {
            status = status.copy(bccOk = false)
        }
        try {
            val live = JsonParsers.parseBitjitaResources(
                cachedGet("bitjita-resources", "https://bitjita.com/api/resources", 60 * 60_000),
            )
            live.forEach { entry -> merged.putIfAbsent(entry.id, entry) }
            status = status.copy(bitjitaOk = true)
        } catch (_: Exception) {
            status = status.copy(bitjitaOk = false)
        }
        resources = if (merged.isNotEmpty()) {
            merged.values.map { it.copy(biomes = biomesByName[it.name.lowercase()].orEmpty()) }
        } else if (resources.isEmpty()) {
            pandorumResources
        } else {
            resources
        }
    }

    private suspend fun fetchItems() {
        try {
            items = JsonParsers.parseItems(cachedGet("items", "https://bitjita.com/api/items", 6 * 60 * 60_000))
        } catch (_: Exception) {
            if (items.isEmpty()) {
                items = recipeItemNames.entries.map { (key, name) ->
                    ItemEntry(id = key.removePrefix("item:"), name = name, tier = 0, tag = null, description = null)
                }
            }
        }
    }

    private suspend fun fetchCreatures() {
        try {
            creatures = JsonParsers.parseCreatures(cachedGet("creatures", "https://bitjita.com/api/creatures", 6 * 60 * 60_000))
        } catch (_: Exception) {
            status = status.copy(bitjitaOk = false)
        }
    }

    private suspend fun fetchGeoLayers() {
        suspend fun points(name: String, url: String, kind: PoiKind, setter: (List<MapPoi>) -> Unit) {
            try {
                setter(JsonParsers.parseGeoJsonPoints(cachedGet(name, url, 24 * 60 * 60_000), kind))
                status = status.copy(prismOk = true)
            } catch (_: Exception) {
                status = status.copy(prismOk = false)
            }
        }
        points("caves", "https://prism.brico.app/release/caves.geojson", PoiKind.CAVE) { caves = it }
        if (caves.isEmpty()) {
            runCatching {
                caves = JsonParsers.parseGeoJsonPoints(
                    BundledAssets.readText(context.assets, BundledAssets.CAVES),
                    PoiKind.CAVE,
                )
            }
        }
        points("dungeons", "https://prism.brico.app/release/dungeons.geojson", PoiKind.DUNGEON) { dungeons = it }
        points("temples", "https://prism.brico.app/release/temples.geojson", PoiKind.TEMPLE) { temples = it }
        points("npcs", "https://prism.brico.app/release/npcs.geojson", PoiKind.RUIN) { ruins = it }
        points("trees", "https://prism.brico.app/release/trees.geojson", PoiKind.TREE) { trees = it }
        points("empire-res", "https://prism.brico.app/release/empireResources.geojson", PoiKind.EMPIRE_RESOURCE) { empireResources = it }
        try {
            towers = JsonParsers.parseTowers(cachedGet("towers", "https://prism.brico.app/release/towers.geojson", 24 * 60 * 60_000))
        } catch (_: Exception) {
            status = status.copy(prismOk = false)
        }
        try {
            val liveClaims = cachedGet("claims-geo", "https://prism.brico.app/release/claims.geojson", 24 * 60 * 60_000)
            claimFlags = JsonParsers.parseClaimsGeoJson(liveClaims)
            claims = if (claims.isEmpty()) claimFlags else overlayClaimFlags(claims)
        } catch (_: Exception) {
            status = status.copy(prismOk = false)
        }
    }

    suspend fun searchPlayers(query: String): List<MapPlayer> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val found = runCatching {
            JsonParsers.parsePlayerSearch(http.get("https://bitjita.com/api/players?q=${encode(q)}"))
        }.getOrDefault(emptyList())
        found.take(4).mapNotNull { (id, _) ->
            runCatching { JsonParsers.parsePlayerDetail(http.get("https://bitjita.com/api/players/$id")) }.getOrNull()
        }
    }

    private fun overlayClaimFlags(source: List<Claim>): List<Claim> {
        if (claimFlags.isEmpty()) return source
        val flags = claimFlags.associateBy { it.entityId }
        return source.map { claim ->
            val geo = flags[claim.entityId] ?: return@map claim
            claim.copy(
                hasBank = geo.hasBank,
                hasMarket = geo.hasMarket,
                hasWaystone = geo.hasWaystone,
            )
        }
    }

    private suspend fun fetchTimers() {
        try {
            timers = JsonParsers.parseTimers(
                cachedGet("timers", "https://st.prism.brico.app/v1/database/prism-release/route/timers", 5 * 60_000),
            )
        } catch (_: Exception) {
            status = status.copy(prismOk = false)
        }
    }

    private suspend fun fetchMarketMeta() {
        try {
            val hubList = JsonParsers.parseMarketHubs(cachedGet("hubs", "https://bitjita.com/api/market/hubs", 10 * 60_000))
            marketplaces = JsonParsers.parseMarketplaces(
                cachedGet("places", "https://bitjita.com/api/market/marketplaces", 10 * 60_000),
            )
            hubs = hubList.map { hub ->
                val c = marketplaces[hub.claimId]
                hub.copy(x = c?.first, z = c?.second)
            }
        } catch (_: Exception) {
            status = status.copy(bitjitaOk = false)
        }
    }

    private fun cachedGet(name: String, url: String, ttlMs: Long): String {
        val file = File(cacheDir, "$name.json")
        val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < ttlMs
        if (fresh) return file.readText()
        return try {
            val body = http.get(url)
            file.writeText(body)
            body
        } catch (e: Exception) {
            if (file.exists()) file.readText() else throw e
        }
    }

    fun clearPayloadCache() {
        cacheDir.listFiles()?.forEach { it.delete() }
    }

    private fun encode(value: String): String = java.net.URLEncoder.encode(value, Charsets.UTF_8.name())
}
