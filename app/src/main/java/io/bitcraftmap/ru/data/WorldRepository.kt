package io.bitcraftmap.ru.data

import android.content.Context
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
    @Volatile var empireResources: List<MapPoi> = emptyList()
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
        }
        runCatching {
            claims = JsonParsers.parseClaimsGeoJson(
                BundledAssets.readText(context.assets, BundledAssets.CLAIMS),
            )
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

    suspend fun searchMarket(query: String): List<MarketItemHit> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val raw = http.get("https://bitjita.com/api/market?q=${encode(q)}&hasOrders=true")
        JsonParsers.parseMarketSearch(raw)
    }

    suspend fun marketOrders(itemId: String): Pair<List<MarketOrder>, List<MarketOrder>> = withContext(Dispatchers.IO) {
        val raw = http.get("https://bitjita.com/api/market/items/$itemId")
        val parsed = JsonParsers.parseMarketOrders(raw)
        fun enrich(list: List<MarketOrder>) = list.map { order ->
            val coords = marketplaces[order.claimEntityId]
            val claim = claims.find { it.entityId == order.claimEntityId }
            order.copy(
                claimName = order.claimName ?: claim?.name,
                x = order.x ?: coords?.first ?: claim?.x,
                z = order.z ?: coords?.second ?: claim?.z,
            )
        }
        enrich(parsed.first) to enrich(parsed.second)
    }

    suspend fun claimDetail(id: String): Claim? = withContext(Dispatchers.IO) {
        runCatching { JsonParsers.parseClaimDetail(http.get("https://bitjita.com/api/claims/$id")) }.getOrNull()
            ?: claims.find { it.entityId == id }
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
            if (all.isNotEmpty()) claims = all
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
        try {
            val bcc = JsonParsers.parseBccResources(
                cachedGet("bcc-resources", "https://bccodex.com/api/resources/all?excludeNonRespawning=true", 60 * 60_000),
            )
            resources = bcc.map { it.copy(biomes = biomesByName[it.name.lowercase()].orEmpty()) }
            status = status.copy(bccOk = true)
        } catch (_: Exception) {
            status = status.copy(bccOk = false)
            try {
                val live = JsonParsers.parseBitjitaResources(
                    cachedGet("bitjita-resources", "https://bitjita.com/api/resources", 60 * 60_000),
                )
                resources = live.map { it.copy(biomes = biomesByName[it.name.lowercase()].orEmpty()) }
            } catch (_: Exception) {
                if (resources.isEmpty()) resources = pandorumResources
            }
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
        points("dungeons", "https://prism.brico.app/release/dungeons.geojson", PoiKind.DUNGEON) { dungeons = it }
        points("temples", "https://prism.brico.app/release/temples.geojson", PoiKind.TEMPLE) { temples = it }
        points("npcs", "https://prism.brico.app/release/npcs.geojson", PoiKind.RUIN) { ruins = it }
        points("empire-res", "https://prism.brico.app/release/empireResources.geojson", PoiKind.EMPIRE_RESOURCE) { empireResources = it }
        try {
            towers = JsonParsers.parseTowers(cachedGet("towers", "https://prism.brico.app/release/towers.geojson", 24 * 60 * 60_000))
        } catch (_: Exception) {
            status = status.copy(prismOk = false)
        }
        try {
            val liveClaims = cachedGet("claims-geo", "https://prism.brico.app/release/claims.geojson", 24 * 60 * 60_000)
            if (claims.isEmpty()) claims = JsonParsers.parseClaimsGeoJson(liveClaims)
        } catch (_: Exception) {
            status = status.copy(prismOk = false)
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
