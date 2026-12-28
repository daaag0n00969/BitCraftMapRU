package io.bitcraftmap.ru.ui.claims

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bitcraftmap.ru.AppContainer
import io.bitcraftmap.ru.R
import io.bitcraftmap.ru.data.Citizen
import io.bitcraftmap.ru.data.ClaimInventories
import io.bitcraftmap.ru.data.ClaimOverview
import io.bitcraftmap.ru.data.InventoryStack
import io.bitcraftmap.ru.domain.Regions
import io.bitcraftmap.ru.domain.SearchQuery
import io.bitcraftmap.ru.domain.SkillsRu
import io.bitcraftmap.ru.ui.map.MapFocus
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    var tab by remember { mutableIntStateOf(0) }
    var overview by remember { mutableStateOf<ClaimOverview?>(null) }
    var citizens by remember { mutableStateOf<List<Citizen>>(emptyList()) }
    var skillNames by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var inventories by remember { mutableStateOf<ClaimInventories?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var citizenQuery by remember { mutableStateOf("") }
    var skillSort by remember { mutableStateOf<Int?>(null) }
    var expandedCitizen by remember { mutableStateOf<String?>(null) }
    var stockQuery by remember { mutableStateOf("") }
    var stockTier by remember { mutableStateOf<Int?>(null) }
    var byBuilding by remember { mutableStateOf(false) }

    LaunchedEffect(claimId) {
        error = null
        overview = runCatching { repo.claimOverview(claimId) }.getOrElse {
            error = it.message
            null
        }
        citizens = runCatching { repo.claimCitizens(claimId) }.getOrNull()?.also {
            skillNames = it.skillNames
        }?.citizens.orEmpty()
        inventories = runCatching { repo.claimInventories(claimId) }.getOrNull()
    }

    val claim = overview?.claim
    LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
        item {
            TextButton(onClick = onBack) { Text(stringResource(R.string.close)) }
            Text(claim?.name ?: claimId, style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    scope.launch {
                        container.settings.setFavoriteClaim(if (favoriteId == claimId) null else claimId)
                    }
                }) {
                    Text(
                        if (favoriteId == claimId) stringResource(R.string.settlement_unpin)
                        else stringResource(R.string.settlement_pin),
                    )
                }
                TextButton(onClick = {
                    claim?.let { onShowOnMap(MapFocus(it.x.toDouble(), it.z.toDouble())) }
                }) { Text(stringResource(R.string.on_map)) }
            }
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.settlement_overview)) })
                Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.settlement_citizens)) })
                Tab(tab == 2, { tab = 2 }, text = { Text(stringResource(R.string.settlement_storage)) })
            }
            error?.let { Text(stringResource(R.string.claims_offline), color = MaterialTheme.colorScheme.error) }
        }
        when (tab) {
            0 -> item { OverviewBlock(overview, onShowOnMap) }
            1 -> {
                item {
                    OutlinedTextField(
                        citizenQuery,
                        { citizenQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        placeholder = { Text(stringResource(R.string.settlement_citizen_search)) },
                        singleLine = true,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(skillSort == null, { skillSort = null }, { Text(stringResource(R.string.settlement_sort_total)) })
                        }
                        items(skillNames.keys.sorted()) { id ->
                            FilterChip(
                                skillSort == id,
                                { skillSort = id },
                                { Text(SkillsRu.name(id, skillNames[id], repo.dictionary)) },
                            )
                        }
                    }
                }
                val filtered = citizens
                    .filter { SearchQuery.matches(listOf(it.userName), citizenQuery) }
                    .sortedByDescending { citizen ->
                        skillSort?.let { citizen.skills[it] ?: 0 } ?: citizen.totalLevel
                    }
                items(filtered, key = { it.entityId }) { citizen ->
                    CitizenRow(
                        citizen = citizen,
                        skillNames = skillNames,
                        dictionary = repo.dictionary,
                        expanded = expandedCitizen == citizen.entityId,
                        onToggle = {
                            expandedCitizen = if (expandedCitizen == citizen.entityId) null else citizen.entityId
                        },
                    )
                }
            }
            else -> {
                item {
                    OutlinedTextField(
                        stockQuery,
                        { stockQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        placeholder = { Text(stringResource(R.string.catalog_search_hint)) },
                        singleLine = true,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(!byBuilding, { byBuilding = false }, { Text(stringResource(R.string.settlement_summary)) }) }
                        item { FilterChip(byBuilding, { byBuilding = true }, { Text(stringResource(R.string.settlement_by_building)) }) }
                        item { FilterChip(stockTier == null, { stockTier = null }, { Text(stringResource(R.string.all_tiers)) }) }
                        items((1..10).toList()) { t ->
                            FilterChip(stockTier == t, { stockTier = t }, { Text(stringResource(R.string.tier_named, t)) })
                        }
                    }
                }
                if (!byBuilding) {
                    val rows = inventories?.summary.orEmpty().filter { stack ->
                        (stockTier == null || stack.tier == stockTier) &&
                            SearchQuery.matches(listOf(stack.name, repo.dictionary.translate(stack.name), stack.tag), stockQuery)
                    }
                    items(rows, key = { "${it.itemType}-${it.itemId}" }) { stack ->
                        StockRow(stack, repo.dictionary.translate(stack.name))
                    }
                } else {
                    inventories?.buildings.orEmpty().forEach { building ->
                        val stacks = building.stacks.filter { stack ->
                            (stockTier == null || stack.tier == stockTier) &&
                                SearchQuery.matches(listOf(stack.name, repo.dictionary.translate(stack.name), building.buildingName, building.buildingNickname), stockQuery)
                        }
                        if (stacks.isNotEmpty()) {
                            item {
                                Text(
                                    building.buildingNickname?.takeIf { it.isNotBlank() } ?: building.buildingName,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                            }
                            items(stacks, key = { "${building.entityId}-${it.itemType}-${it.itemId}" }) { stack ->
                                StockRow(stack, repo.dictionary.translate(stack.name))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewBlock(overview: ClaimOverview?, onShowOnMap: (MapFocus) -> Unit) {
    val claim = overview?.claim
    if (claim == null) {
        Text(stringResource(R.string.loading), Modifier.padding(top = 12.dp))
        return
    }
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.claim_region, claim.regionName ?: Regions.displayName(claim.regionId ?: 0)))
        Text(stringResource(R.string.settlement_owner, overview.ownerPlayerUsername ?: "—"))
        Text(
            if (claim.empireName.isNullOrBlank()) stringResource(R.string.claim_no_empire)
            else stringResource(R.string.claim_empire, claim.empireName),
        )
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
    val top = ranked.take(3).joinToString(" · ") { (id, level) ->
        "${SkillsRu.name(id, skillNames[id], dictionary)} $level"
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp),
    ) {
        Text(citizen.userName, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.settlement_total_level, citizen.totalLevel), style = MaterialTheme.typography.bodySmall)
        Text(top, style = MaterialTheme.typography.bodySmall)
        if (expanded) {
            ranked.forEach { (id, level) ->
                Text("${SkillsRu.name(id, skillNames[id], dictionary)}: $level", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StockRow(stack: InventoryStack, ruName: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(ruName, style = MaterialTheme.typography.titleMedium)
        if (ruName != stack.name) Text(stack.name, style = MaterialTheme.typography.bodySmall)
        Text("T${stack.tier} · ${stack.quantity} · ${stack.buildings.joinToString()}", style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatRunOut(ms: Long?): String {
    if (ms == null || ms <= 0L) return "—"
    return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru")).format(Date(ms))
}
