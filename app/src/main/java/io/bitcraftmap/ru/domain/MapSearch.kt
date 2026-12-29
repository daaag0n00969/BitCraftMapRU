package io.bitcraftmap.ru.domain

import io.bitcraftmap.ru.data.BiomeShape
import io.bitcraftmap.ru.data.Claim
import io.bitcraftmap.ru.data.Empire
import io.bitcraftmap.ru.data.GrowthTimer
import io.bitcraftmap.ru.data.MapPoi
import io.bitcraftmap.ru.data.MarketHub
import io.bitcraftmap.ru.data.ResourceEntry
import io.bitcraftmap.ru.data.TowerTerritory

data class MapSearchHit(
    val title: String,
    val subtitle: String,
    val x: Double,
    val z: Double,
)

data class MapBookmark(
    val name: String,
    val note: String,
    val x: Double,
    val z: Double,
)

data class MapPlayer(
    val entityId: String,
    val username: String,
    val x: Double,
    val z: Double,
)

data class MapSearchIndex(
    val dictionary: RuDictionary,
    val claims: List<Claim> = emptyList(),
    val empires: List<Empire> = emptyList(),
    val resources: List<ResourceEntry> = emptyList(),
    val caves: List<MapPoi> = emptyList(),
    val dungeons: List<MapPoi> = emptyList(),
    val temples: List<MapPoi> = emptyList(),
    val ruins: List<MapPoi> = emptyList(),
    val trees: List<MapPoi> = emptyList(),
    val empireResources: List<MapPoi> = emptyList(),
    val towers: List<TowerTerritory> = emptyList(),
    val hubs: List<MarketHub> = emptyList(),
    val timers: List<GrowthTimer> = emptyList(),
    val biomeShapes: List<BiomeShape> = emptyList(),
    val bookmarks: List<MapBookmark> = emptyList(),
    val players: List<MapPlayer> = emptyList(),
)

object MapSearch {
    private val SYNONYMS = listOf(
        Synonym(listOf("шахт", "пещер"), Category.CAVE_OR_ORE),
        Synonym(listOf("данж", "подзем"), Category.DUNGEON),
        Synonym(listOf("храм"), Category.TEMPLE),
        Synonym(listOf("руин"), Category.RUIN),
        Synonym(listOf("рынок", "торг"), Category.MARKET),
        Synonym(listOf("банк"), Category.BANK),
        Synonym(listOf("клейм", "посел"), Category.CLAIM),
        Synonym(listOf("дерев", "лес"), Category.FOREST),
        Synonym(listOf("руд"), Category.ORE),
        Synonym(listOf("путев", "вейстон", "waystone"), Category.WAYSTONE),
    )

    fun search(query: String, index: MapSearchIndex, limit: Int = 24): List<MapSearchHit> {
        val q = NameNormalizer.normalize(query)
        if (q.isEmpty()) return emptyList()
        val hits = mutableListOf<MapSearchHit>()
        val categories = categoriesFor(q)

        SearchQuery.parseCoordinates(q)?.let { (x, z) ->
            hits += MapSearchHit("X ${x.toInt()}, Z ${z.toInt()}", "Координаты", x, z)
        }
        Regions.ALL.filter {
            matches(q, it.nameEn, it.nameRu, it.id.toString(), "R${it.id}")
        }.forEach { region ->
            val center = PrismProjection.regionCenter(region.id) ?: return@forEach
            hits += MapSearchHit("R${region.id} · ${region.nameRu}", region.nameEn, center.first, center.second)
        }
        Biomes.ALL.filter { matches(q, it.nameEn, it.nameRu) }.forEach { biome ->
            val shape = index.biomeShapes.find { it.biome == biome.nameEn }
            val point = shape?.points?.firstOrNull() ?: return@forEach
            val (gx, gz) = PrismProjection.atlasToGame(point.first, point.second)
            hits += MapSearchHit(biome.nameRu, biome.nameEn, gx, gz)
        }

        val claimLimit = if (Category.CLAIM in categories) 12 else 8
        index.claims.filter { claim ->
            matches(q, claim.name, claim.empireName, claim.regionName) ||
                Category.CLAIM in categories ||
                (Category.BANK in categories && claim.hasBank) ||
                (Category.MARKET in categories && claim.hasMarket) ||
                (Category.WAYSTONE in categories && claim.hasWaystone)
        }.take(claimLimit).forEach { claim ->
            val extra = buildList {
                if (claim.hasBank) add("банк")
                if (claim.hasMarket) add("рынок")
                if (claim.hasWaystone) add("путевой камень")
            }.joinToString(", ")
            val subtitle = if (extra.isBlank()) "Клейм · T${claim.tier}" else "Клейм · T${claim.tier} · $extra"
            hits += MapSearchHit(claim.name, subtitle, claim.x.toDouble(), claim.z.toDouble())
        }

        index.empires.filter { matches(q, it.name, it.capitalClaimName, it.leader) }.take(6).forEach { empire ->
            hits += MapSearchHit(empire.name, "Империя", empire.x.toDouble(), empire.z.toDouble())
        }

        addPois(hits, q, index, index.caves, "Пещера", categories, Category.CAVE_OR_ORE)
        addPois(hits, q, index, index.dungeons, "Подземелье", categories, Category.DUNGEON)
        addPois(hits, q, index, index.temples, "Храм", categories, Category.TEMPLE)
        addPois(hits, q, index, index.ruins, "Руины", categories, Category.RUIN)
        addPois(hits, q, index, index.trees, "Дерево", categories, Category.FOREST)
        addPois(hits, q, index, index.empireResources, "Имперский ресурс", categories, null)

        index.towers.filter { matches(q, it.name, it.owner, index.dictionary.translate(it.name)) }.take(6).forEach { tower ->
            hits += namedHit(index.dictionary, tower.name, "Башня", tower.x, tower.z)
        }

        index.hubs.filter { hub ->
            matches(q, hub.claimName, hub.regionName) || Category.MARKET in categories
        }.take(8).forEach { hub ->
            val x = hub.x?.toDouble() ?: return@forEach
            val z = hub.z?.toDouble() ?: return@forEach
            hits += MapSearchHit(hub.claimName, "Торговый центр · ${hub.regionName ?: "R${hub.regionId}"}", x, z)
        }

        val resourceById = index.resources.associateBy { it.id }
        index.timers.mapNotNull { timer ->
            val resource = resourceById[timer.resourceId] ?: return@mapNotNull null
            if (resourceMatches(q, resource, index.dictionary, categories)) timer to resource else null
        }.take(8).forEach { (timer, resource) ->
            hits += resourceHit(index.dictionary, resource, timer.x.toDouble(), timer.z.toDouble())
        }

        index.resources.filter { resourceMatches(q, it, index.dictionary, categories) }
            .take(12)
            .forEach { resource ->
                val (gx, gz) = resourceLocation(resource, index)
                hits += resourceHit(index.dictionary, resource, gx, gz)
            }

        index.players.filter { matches(q, it.username) }.take(6).forEach { player ->
            hits += MapSearchHit(player.username, "Игрок", player.x, player.z)
        }

        index.bookmarks.filter { matches(q, it.name, it.note) }.forEach { bookmark ->
            hits += MapSearchHit(bookmark.name, "Метка", bookmark.x, bookmark.z)
        }

        return hits.distinctBy { "${it.title}|${it.subtitle}|${it.x.toInt()}|${it.z.toInt()}" }.take(limit)
    }

    fun resourceSubtitle(resource: ResourceEntry, translated: String): String {
        val prefix = "Ресурс · T${resource.tier}"
        return if (translated.equals(resource.name, ignoreCase = true)) prefix else "$prefix · ${resource.name}"
    }

    private fun addPois(
        hits: MutableList<MapSearchHit>,
        query: String,
        index: MapSearchIndex,
        pois: List<MapPoi>,
        kindLabel: String,
        categories: Set<Category>,
        category: Category?,
    ) {
        val matched = pois.filter { poi ->
            val translated = index.dictionary.translate(poi.name)
            matches(query, poi.name, translated, poi.extra, kindLabel) ||
                (category != null && category in categories)
        }
        val uniqueFirst = matched.distinctBy { it.name }.take(6) + matched.take(6)
        uniqueFirst.distinctBy { it.id }.take(8).forEach { poi ->
            val translated = index.dictionary.translate(poi.name)
            val tier = poi.tier?.let { " · T$it" }.orEmpty()
            val subtitle = if (translated.equals(poi.name, ignoreCase = true)) {
                "$kindLabel$tier"
            } else {
                "$kindLabel$tier · ${poi.name}"
            }
            hits += MapSearchHit(translated, subtitle, poi.x, poi.z)
        }
    }

    private fun resourceMatches(
        query: String,
        resource: ResourceEntry,
        dictionary: RuDictionary,
        categories: Set<Category>,
    ): Boolean {
        val translated = dictionary.translate(resource.name)
        val tagRu = resource.tag?.let(dictionary::translate)
        if (matches(query, resource.name, translated, resource.tag, tagRu)) return true
        if (Category.ORE in categories && isOre(resource, translated)) return true
        if (Category.CAVE_OR_ORE in categories && (isOre(resource, translated) || isCaveOrMine(resource, translated))) return true
        if (Category.FOREST in categories && isForest(resource, translated)) return true
        return false
    }

    private fun isOre(resource: ResourceEntry, translated: String): Boolean {
        val blob = "${resource.name} ${resource.tag.orEmpty()} $translated".lowercase()
        return listOf("vein", "outcrop", "ore", "deposit", "жила", "выход породы", "руд", "месторождение").any { it in blob }
    }

    private fun isCaveOrMine(resource: ResourceEntry, translated: String): Boolean {
        val blob = "${resource.name} ${resource.tag.orEmpty()} $translated".lowercase()
        return listOf("cave", "cavern", "mine", "quarry", "пещер", "шахт", "карьер").any { it in blob }
    }

    private fun isForest(resource: ResourceEntry, translated: String): Boolean {
        val blob = "${resource.name} ${resource.tag.orEmpty()} $translated".lowercase()
        return listOf("tree", "sapling", "log", "wood", "forest", "дерев", "саженец", "бревно", "лес").any { it in blob }
    }

    private fun resourceHit(dictionary: RuDictionary, resource: ResourceEntry, x: Double, z: Double): MapSearchHit {
        val translated = dictionary.translate(resource.name)
        return MapSearchHit(translated, resourceSubtitle(resource, translated), x, z)
    }

    private fun namedHit(dictionary: RuDictionary, english: String, kind: String, x: Double, z: Double): MapSearchHit {
        val translated = dictionary.translate(english)
        val subtitle = if (translated.equals(english, ignoreCase = true)) kind else "$kind · $english"
        return MapSearchHit(translated, subtitle, x, z)
    }

    private fun resourceLocation(resource: ResourceEntry, index: MapSearchIndex): Pair<Double, Double> {
        index.timers.find { it.resourceId == resource.id }?.let { return it.x.toDouble() to it.z.toDouble() }
        val biome = resource.biomes.firstOrNull()
        val shape = index.biomeShapes.find { it.biome == biome }
        val point = shape?.points?.firstOrNull()
        return if (point != null) PrismProjection.atlasToGame(point.first, point.second) else 19200.0 to 19200.0
    }

    private fun matches(query: String, vararg haystacks: String?): Boolean =
        SearchQuery.matches(haystacks.toList(), query)

    private fun categoriesFor(query: String): Set<Category> {
        val q = query.trim().lowercase()
        if (q.length < 3) return emptySet()
        return SYNONYMS.filter { synonym -> synonym.keys.any { key -> q.contains(key) || key.startsWith(q) } }
            .map { it.category }
            .toSet()
    }

    private data class Synonym(val keys: List<String>, val category: Category)

    private enum class Category { CAVE_OR_ORE, DUNGEON, TEMPLE, RUIN, MARKET, BANK, CLAIM, FOREST, ORE, WAYSTONE }
}
