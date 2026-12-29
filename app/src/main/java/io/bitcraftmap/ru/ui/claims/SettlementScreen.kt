package io.bitcraftmap.ru.ui.claims

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bitcraftmap.ru.AppContainer
import io.bitcraftmap.ru.R
import io.bitcraftmap.ru.data.Citizen
import io.bitcraftmap.ru.data.ClaimBuilding
import io.bitcraftmap.ru.data.ClaimConstruction
import io.bitcraftmap.ru.data.ClaimInventories
import io.bitcraftmap.ru.data.ClaimOverview
import io.bitcraftmap.ru.data.ClaimResearch
import io.bitcraftmap.ru.data.InventoryStack
import io.bitcraftmap.ru.data.MarketListing
import io.bitcraftmap.ru.data.PlayerEquipmentSlot
import io.bitcraftmap.ru.data.PublicCraft
import io.bitcraftmap.ru.domain.CraftCalculator
import io.bitcraftmap.ru.domain.Regions
import io.bitcraftmap.ru.domain.SearchQuery
import io.bitcraftmap.ru.domain.SkillsRu
import io.bitcraftmap.ru.ui.map.MapFocus
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SECTIONS = listOf(
    "Обзор", "Жители", "Склады", "Развитие", "Артефакты", "Станки", "Калькулятор", "Стройки", "Рынок",
)

@Composable
fun SettlementScreen(
    container: AppContainer,
    claimId: String,
    onBack: () -> Unit,
    onShowOnMap: (MapFocus) -> Unit,
) {
    val repo = container.repository
    val scope = rememberCoroutineScope()
    val favoriteId by container.settings.favoriteClaimId.collectAsStateWithLifecycle(null)
    var section by remember { mutableIntStateOf(0) }
    var overview by remember { mutableStateOf<ClaimOverview?>(null) }
    var citizens by remember { mutableStateOf<List<Citizen>>(emptyList()) }
    var skillNames by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var inventories by remember { mutableStateOf<ClaimInventories?>(null) }
    var buildings by remember { mutableStateOf<List<ClaimBuilding>>(emptyList()) }
    var research by remember { mutableStateOf<ClaimResearch?>(null) }
    var crafts by remember { mutableStateOf<List<PublicCraft>>(emptyList()) }
    var construction by remember { mutableStateOf<ClaimConstruction?>(null) }
    var listings by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var updatedAt by remember { mutableStateOf<Long?>(null) }
    var citizenQuery by remember { mutableStateOf("") }
    var skillSort by remember { mutableStateOf<Int?>(null) }
    var expandedCitizen by remember { mutableStateOf<String?>(null) }
    var equipment by remember { mutableStateOf<List<PlayerEquipmentSlot>>(emptyList()) }
    var showEquipment by remember { mutableStateOf(false) }
    var stockQuery by remember { mutableStateOf("") }
    var stockTier by remember { mutableStateOf<Int?>(null) }
    var stockKind by remember { mutableStateOf("all") }
    var collapsed by remember { mutableStateOf(false) }
    var selectedStack by remember { mutableStateOf<InventoryStack?>(null) }
    var artifactQuery by remember { mutableStateOf("") }
    var craftQuery by remember { mutableStateOf("") }
    var craftQty by remember { mutableStateOf("1") }
    var useStock by remember { mutableStateOf(true) }
    var marketAll by remember { mutableStateOf(false) }
    var marketSide by remember { mutableStateOf("sell") }

    suspend fun refresh(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && updatedAt != null && now - updatedAt!! < 120_000) return
        error = null
        overview = runCatching { repo.claimOverview(claimId) }.getOrElse {
            error = it.message
            null
        }
        citizens = runCatching { repo.claimCitizens(claimId) }.getOrNull()?.also {
            skillNames = it.skillNames
        }?.citizens.orEmpty()
        inventories = runCatching { repo.claimInventories(claimId) }.getOrNull()
        buildings = runCatching { repo.claimBuildings(claimId) }.getOrDefault(emptyList())
        research = runCatching { repo.claimResearch(claimId) }.getOrNull()
        crafts = runCatching { repo.claimCrafts(claimId) }.getOrDefault(emptyList())
        construction = runCatching { repo.claimConstruction(claimId) }.getOrNull()
        listings = runCatching { repo.claimMarketListings(claimId, marketSide) }.getOrDefault(emptyList())
        updatedAt = now
    }

    LaunchedEffect(claimId) { refresh(force = true) }
    LaunchedEffect(marketSide, marketAll) {
        listings = if (marketAll) {
            runCatching {
                repo.searchMarket("", null).map {
                    MarketListing(it.name, (it.sellOrders + it.buyOrders).toString(), "—", marketSide, "Все поселения")
                }
            }.getOrDefault(emptyList())
        } else {
            runCatching { repo.claimMarketListings(claimId, marketSide) }.getOrDefault(emptyList())
        }
    }

    val claim = overview?.claim
    LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
        item {
            TextButton(onClick = onBack) { Text(stringResource(R.string.close)) }
            Text(claim?.name ?: claimId, style = MaterialTheme.typography.headlineSmall)
            Text(
                "Данные из Bitjita · Обновлено ${updatedAt?.let { formatTime(it) } ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { scope.launch { refresh(force = true) } }) { Text("Обновить") }
                TextButton(onClick = onBack) { Text("Выбрать поселение") }
                TextButton(onClick = {
                    scope.launch { container.settings.setFavoriteClaim(if (favoriteId == claimId) null else claimId) }
                }) {
                    Text(if (favoriteId == claimId) stringResource(R.string.settlement_unpin) else stringResource(R.string.settlement_pin))
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                items(SECTIONS.size) { index ->
                    FilterChip(section == index, { section = index }, { Text(SECTIONS[index]) })
                }
            }
            error?.let { Text(stringResource(R.string.claims_offline), color = MaterialTheme.colorScheme.error) }
        }
        when (section) {
            0 -> item { OverviewBlock(overview, onShowOnMap) }
            1 -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(!showEquipment, { showEquipment = false }, { Text("Навыки") })
                        FilterChip(showEquipment, { showEquipment = true }, { Text("Оснащение") })
                    }
                    OutlinedTextField(
                        citizenQuery, { citizenQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        placeholder = { Text(stringResource(R.string.settlement_citizen_search)) },
                        singleLine = true,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(skillSort == null, { skillSort = null }, { Text(stringResource(R.string.settlement_sort_total)) }) }
                        items(skillNames.keys.sorted()) { id ->
                            FilterChip(skillSort == id, { skillSort = id }, { Text(SkillsRu.name(id, skillNames[id], repo.dictionary)) })
                        }
                    }
                }
                val filtered = citizens.filter { SearchQuery.matches(listOf(it.userName), citizenQuery) }
                    .sortedByDescending { skillSort?.let { id -> it.skills[id] ?: 0 } ?: it.totalLevel }
                items(filtered, key = { it.entityId }) { citizen ->
                    CitizenRow(citizen, skillNames, repo.dictionary, expandedCitizen == citizen.entityId) {
                        expandedCitizen = if (expandedCitizen == citizen.entityId) null else citizen.entityId
                        if (expandedCitizen != null && showEquipment) {
                            scope.launch {
                                equipment = runCatching { repo.playerEquipment(citizen.entityId) }.getOrDefault(emptyList())
                            }
                        }
                    }
                    if (showEquipment && expandedCitizen == citizen.entityId) {
                        equipment.forEach { slot ->
                            Text("${slot.slot}: ${slot.itemName ?: "пусто"}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            2 -> {
                item {
                    OutlinedTextField(stockQuery, { stockQuery = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.catalog_search_hint)) }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        item { FilterChip(stockKind == "all", { stockKind = "all" }, { Text("Предметы и грузы") }) }
                        item { FilterChip(stockKind == "item", { stockKind = "item" }, { Text("Предметы") }) }
                        item { FilterChip(stockKind == "cargo", { stockKind = "cargo" }, { Text("Грузы") }) }
                        item { FilterChip(stockTier == null, { stockTier = null }, { Text(stringResource(R.string.all_tiers)) }) }
                        items((1..10).toList()) { t -> FilterChip(stockTier == t, { stockTier = t }, { Text("T$t") }) }
                        item { FilterChip(collapsed, { collapsed = !collapsed }, { Text(if (collapsed) "Развернуть всё" else "Свернуть всё") }) }
                    }
                }
                val rows = inventories?.summary.orEmpty().filter { stack ->
                    (stockKind == "all" || stack.itemType == stockKind) &&
                        (stockTier == null || stack.tier == stockTier) &&
                        SearchQuery.matches(listOf(stack.name, repo.dictionary.translate(stack.name), stack.tag), stockQuery)
                }
                val groups = rows.groupBy { professionGroup(it.tag) }
                groups.forEach { (group, stacks) ->
                    item { Text(group, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                    if (!collapsed) {
                        items(stacks, key = { "${it.itemType}-${it.itemId}" }) { stack ->
                            StockTile(stack, repo.dictionary.translate(stack.name)) { selectedStack = stack }
                        }
                    }
                }
            }
            3 -> item { DevelopmentBlock(research, inventories, repo.dictionary) }
            4 -> {
                item {
                    OutlinedTextField(artifactQuery, { artifactQuery = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Поиск артефакта") }, singleLine = true)
                }
                val artifacts = repo.items.filter { item ->
                    isArtifact(item.tag) && SearchQuery.matches(listOf(item.name, repo.dictionary.translate(item.name), item.tag), artifactQuery)
                }
                items(artifacts, key = { it.id }) { item ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(repo.dictionary.translate(item.name), style = MaterialTheme.typography.titleMedium)
                        Text("T${item.tier} · ${item.rarity ?: "—"} · ${item.tag}", style = MaterialTheme.typography.bodySmall)
                        Text(item.description?.ifBlank { "Способ получения: крафт или добыча профессии" } ?: "Способ получения: крафт или добыча профессии", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            5 -> {
                val craftByBuilding = crafts.associateBy { it.buildingEntityId }
                val stations = buildings.filter { it.craftingSlots > 0 }
                if (stations.isEmpty()) item { Text("Станки не найдены") }
                items(stations, key = { it.entityId }) { building ->
                    val craft = craftByBuilding[building.entityId]
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(building.name, style = MaterialTheme.typography.titleMedium)
                        if (craft == null) {
                            Text("Нет публичного крафта", style = MaterialTheme.typography.bodySmall)
                        } else {
                            val pct = if (craft.totalActionsRequired > 0) (craft.progress * 100 / craft.totalActionsRequired) else 0
                            Text("Рецепт ${craft.recipeId} · партия ${craft.craftCount} · ${craft.ownerUsername ?: "—"}")
                            Text("Прогресс ${craft.progress} / ${craft.totalActionsRequired} · $pct%")
                        }
                    }
                }
            }
            6 -> item {
                CraftCalculatorBlock(
                    query = craftQuery,
                    onQuery = { craftQuery = it },
                    qty = craftQty,
                    onQty = { craftQty = it },
                    useStock = useStock,
                    onUseStock = { useStock = it },
                    repoNames = repo.recipeItemNames,
                    recipes = repo.recipes,
                    inventories = inventories,
                    dictionaryTranslate = { repo.dictionary.translate(it) },
                )
            }
            7 -> {
                item { Text("Активные стройки", style = MaterialTheme.typography.titleMedium) }
                val projects = construction?.projects.orEmpty()
                if (projects.isEmpty()) item { Text("Активных строек нет") }
                items(projects) { project -> Text("${project.name} · ${project.progress ?: "—"}") }
                item { Text("Ресурсы для строек", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(construction?.items.orEmpty()) { (name, qty) -> Text("$name · $qty") }
                item { Text("Публичный крафт", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(crafts, key = { it.entityId }) { craft ->
                    val pct = if (craft.totalActionsRequired > 0) craft.progress * 100 / craft.totalActionsRequired else 0
                    Text("${craft.buildingName}: ${craft.progress}/${craft.totalActionsRequired} · $pct%")
                }
            }
            else -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(marketSide == "sell", { marketSide = "sell" }, { Text("Продажа") })
                        FilterChip(marketSide == "buy", { marketSide = "buy" }, { Text("Покупка") })
                        FilterChip(marketAll, { marketAll = !marketAll }, { Text("Все поселения") })
                    }
                }
                if (listings.isEmpty()) item { Text("Заявок нет") }
                items(listings) { listing ->
                    Text("${repo.dictionary.translate(listing.itemName)} · ${listing.quantity} · ${listing.price} · ${listing.claimName ?: ""}")
                }
            }
        }
    }

    selectedStack?.let { stack ->
        AlertDialog(
            onDismissRequest = { selectedStack = null },
            title = { Text(repo.dictionary.translate(stack.name)) },
            text = {
                Column {
                    Text("На складах ${stack.quantity}")
                    Text("Где хранится: ${stack.buildings.joinToString().ifBlank { "—" }}")
                    Text("Рассчитать крафт: откройте раздел «Калькулятор» и найдите предмет.")
                }
            },
            confirmButton = { TextButton(onClick = { selectedStack = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun OverviewBlock(overview: ClaimOverview?, onShowOnMap: (MapFocus) -> Unit) {
    val claim = overview?.claim ?: run {
        Text(stringResource(R.string.loading), Modifier.padding(top = 12.dp))
        return
    }
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.claim_region, claim.regionName ?: Regions.displayName(claim.regionId ?: 0)))
        Text(stringResource(R.string.settlement_owner, overview.ownerPlayerUsername ?: "—"))
        Text(if (claim.empireName.isNullOrBlank()) stringResource(R.string.claim_no_empire) else stringResource(R.string.claim_empire, claim.empireName))
        Text(stringResource(R.string.settlement_tiles, claim.numTiles ?: 0))
        Text(stringResource(R.string.settlement_supplies, claim.supplies ?: "0"))
        Text(stringResource(R.string.settlement_treasury, overview.treasury ?: "0"))
        Text(stringResource(R.string.settlement_upkeep, overview.upkeepCost ?: "0"))
        Text(stringResource(R.string.settlement_runout, formatRunOut(overview.suppliesRunOut)))
        Text(stringResource(R.string.claim_coords, claim.x, claim.z))
        TextButton(onClick = { onShowOnMap(MapFocus(claim.x.toDouble(), claim.z.toDouble())) }) {
            Text(stringResource(R.string.show_on_map))
        }
    }
}

@Composable
private fun CitizenRow(
    citizen: Citizen,
    skillNames: Map<Int, String>,
    dictionary: io.bitcraftmap.ru.domain.RuDictionary,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val ranked = citizen.skills.entries.sortedByDescending { it.value }
    val top = ranked.take(3).joinToString(" · ") { (id, level) -> "${SkillsRu.name(id, skillNames[id], dictionary)} $level" }
    Column(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 8.dp)) {
        Text(citizen.userName, style = MaterialTheme.typography.titleMedium)
        Text("Макс. уровень ${citizen.highestLevel} · Сумма уровней ${citizen.totalLevel}", style = MaterialTheme.typography.bodySmall)
        Text(top, style = MaterialTheme.typography.bodySmall)
        if (expanded) ranked.forEach { (id, level) -> Text("${SkillsRu.name(id, skillNames[id], dictionary)}: $level", style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun StockTile(stack: InventoryStack, ruName: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        stack.iconAssetName?.let { icon ->
            AsyncImage(
                model = "https://bitjita.com/${icon.removePrefix("/")}.webp",
                contentDescription = ruName,
                modifier = Modifier.size(36.dp),
            )
        }
        Column {
            Text(ruName, style = MaterialTheme.typography.titleMedium, color = if (stack.quantity == 0) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface)
            Text("T${stack.tier} · ${stack.quantity}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DevelopmentBlock(
    research: ClaimResearch?,
    inventories: ClaimInventories?,
    dictionary: io.bitcraftmap.ru.domain.RuDictionary,
) {
    val techs = research?.technologies.orEmpty()
    val next = techs.filter { !it.researched && it.techType == "tier_upgrade" }.minByOrNull { it.tier }
        ?: techs.filter { !it.researched }.minByOrNull { it.tier }
    val pending = techs.filter { !it.researched }
    val needed = pending.flatMap { it.items }.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
    val stock = inventories?.summary.orEmpty().associate { it.name to it.quantity }
    val covered = needed.count { (name, qty) -> (stock[name] ?: 0) >= qty }
    val ready = needed.count { (name, qty) -> (stock[name] ?: 0) >= qty }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Цель: ${next?.name ?: "нет открытой цели"} (тир ${next?.tier ?: "—"})", style = MaterialTheme.typography.titleMedium)
        Text("Неизученные технологии: ${pending.size}")
        Text("Обеспеченность материалами: ${if (needed.isEmpty()) 100 else covered * 100 / needed.size}%")
        Text("Готовые позиции: $ready/${needed.size}")
        Text("Нужно добыть: ${needed.count { (name, qty) -> (stock[name] ?: 0) < qty }} видов")
        Text("Снабжение на технологии: ${next?.supplies ?: "—"}")
        pending.take(12).forEach { tech ->
            Text("${dictionary.translate(tech.name)} · тир ${tech.tier} · ${tech.techType ?: ""}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CraftCalculatorBlock(
    query: String,
    onQuery: (String) -> Unit,
    qty: String,
    onQty: (String) -> Unit,
    useStock: Boolean,
    onUseStock: (Boolean) -> Unit,
    repoNames: Map<String, String>,
    recipes: List<io.bitcraftmap.ru.data.RecipeEntry>,
    inventories: ClaimInventories?,
    dictionaryTranslate: (String) -> String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(query, onQuery, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Результат, от 2 символов") }, singleLine = true)
        OutlinedTextField(qty, onQty, modifier = Modifier.fillMaxWidth(), label = { Text("Количество") }, singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(useStock, onUseStock)
            Text("Учитывать ресурсы на складе")
        }
        val match = if (query.trim().length < 2) null else repoNames.entries.firstOrNull { (key, name) ->
            SearchQuery.matches(listOf(name, dictionaryTranslate(name), key), query)
        }
        if (match == null) {
            Text(if (query.trim().length < 2) "Введите название результата" else "Рецепт не найден")
        } else {
            val stock = inventories?.summary.orEmpty().associate { "item:${it.itemId}" to it.quantity }
            val plan = CraftCalculator.plan(match.key, qty.toIntOrNull() ?: 1, recipes, repoNames, stock, useStock)
            Text("Цепочка: ${dictionaryTranslate(plan.tree.name)} × ${plan.tree.quantity}", style = MaterialTheme.typography.titleMedium)
            plan.tree.children.forEach { child ->
                Text("· ${dictionaryTranslate(child.name)} × ${child.quantity}")
            }
            Text("Добыть или приобрести", style = MaterialTheme.typography.titleMedium)
            if (plan.gather.isEmpty()) Text("Всё есть на складе")
            plan.gather.forEach { need -> Text("${dictionaryTranslate(need.name)} × ${need.quantity}") }
        }
    }
}

private fun professionGroup(tag: String?): String {
    val value = tag.orEmpty().lowercase()
    return when {
        "log" in value || "wood" in value || "forest" in value -> "Лесозаготовка"
        "plank" in value || "carpenter" in value -> "Плотничество"
        "ore" in value || "mining" in value -> "Горное дело"
        "stone" in value || "mason" in value -> "Каменное дело"
        "ingot" in value || "smith" in value -> "Кузнечное дело"
        "cloth" in value || "tailor" in value -> "Портняжное дело"
        "leather" in value -> "Кожевничество"
        "seed" in value || "farm" in value -> "Земледелие"
        "berry" in value || "forag" in value -> "Собирательство"
        "fish" in value -> "Рыбалка"
        "meal" in value || "food" in value -> "Кулинария"
        else -> "Прочее"
    }
}

private fun isArtifact(tag: String?): Boolean {
    val value = tag.orEmpty()
    return value.endsWith(" Tool") || value == "Trinket"
}

private fun formatTime(ms: Long): String =
    SimpleDateFormat("dd.MM HH:mm", Locale("ru")).format(Date(ms))

private fun formatRunOut(ms: Long?): String {
    if (ms == null || ms <= 0L) return "—"
    return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru")).format(Date(ms))
}
