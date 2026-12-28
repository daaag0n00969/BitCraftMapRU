package io.bitcraftmap.ru.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bitcraftmap.ru.AppContainer
import io.bitcraftmap.ru.R
import io.bitcraftmap.ru.data.Claim
import io.bitcraftmap.ru.data.MapFilters
import io.bitcraftmap.ru.data.db.BookmarkEntity
import io.bitcraftmap.ru.domain.Biomes
import io.bitcraftmap.ru.domain.PrismProjection
import io.bitcraftmap.ru.domain.Regions
import io.bitcraftmap.ru.domain.SearchQuery
import kotlinx.coroutines.launch
import kotlin.math.hypot

data class MapFocus(val x: Double, val z: Double, val zoom: Double = -1.2, val token: Long = System.currentTimeMillis())

private data class SearchHit(
    val title: String,
    val subtitle: String,
    val x: Double,
    val z: Double,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
    container: AppContainer,
    focus: MapFocus?,
    dataTick: Int,
) {
    val camera = remember { MapCamera() }
    val scope = rememberCoroutineScope()
    val filters by container.settings.filters.collectAsStateWithLifecycle(MapFilters())
    val bookmarks by container.database.bookmarks().observeAll().collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var selectedClaim by remember { mutableStateOf<Claim?>(null) }
    var bookmarkDraft by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var bookmarkName by remember { mutableStateOf("") }
    var bookmarkNote by remember { mutableStateOf("") }
    var placing by remember { mutableStateOf(false) }

    LaunchedEffect(focus) {
        focus?.let { camera.flyTo(it.x, it.z, it.zoom) }
    }

    val repo = container.repository
    val hits = remember(query, dataTick, bookmarks, repo.claims, repo.empires, repo.resources) {
        searchHits(query, repo, bookmarks)
    }
    val region = PrismProjection.regionIdAt(camera.centerX, camera.centerZ)
    val regionLabel = region?.let { Regions.displayName(it) }

    Box(Modifier.fillMaxSize()) {
        MapCanvas(
            camera = camera,
            tiles = container.tiles,
            layers = MapLayers(
                claims = repo.claims,
                empires = repo.empires,
                caves = repo.caves,
                timers = repo.timers,
                towers = repo.towers,
                biomes = repo.biomeShapes,
                bookmarks = bookmarks,
                showBiomes = filters.biomes,
                showClaims = filters.claims,
                showEmpires = filters.empires,
                showCaves = filters.caves,
                showTimers = filters.timers || filters.resources,
                showBookmarks = filters.bookmarks,
                showRoads = filters.roads,
                gameBase = filters.gameBase,
                selectedRegionId = filters.selectedRegionId,
            ),
            onTapGame = { x, z ->
                if (placing) {
                    bookmarkDraft = x to z
                    placing = false
                } else {
                    selectedClaim = nearestClaim(repo.claims, x, z, camera.zoom)
                }
            },
        )

        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(12.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showFilters = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = stringResource(R.string.map_filters))
                    }
                },
                placeholder = { Text(stringResource(R.string.map_search_hint)) },
            )
            if (query.isNotBlank()) {
                Card(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    LazyColumn(Modifier.padding(8.dp)) {
                        if (hits.isEmpty()) {
                            item { Text(stringResource(R.string.empty_search), Modifier.padding(8.dp)) }
                        }
                        items(hits.take(12)) { hit ->
                            TextButton(onClick = {
                                camera.flyTo(hit.x, hit.z, -0.8)
                                query = ""
                            }) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(hit.title)
                                    Text(hit.subtitle, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                FilterChip(
                    selected = filters.selectedRegionId == null,
                    onClick = { scope.launch { container.settings.setFilters(filters.copy(selectedRegionId = null)) } },
                    label = { Text(stringResource(R.string.map_all_regions)) },
                )
                Regions.ALL.forEach { r ->
                    FilterChip(
                        selected = filters.selectedRegionId == r.id,
                        onClick = {
                            scope.launch { container.settings.setFilters(filters.copy(selectedRegionId = r.id)) }
                            Regions.let {
                                PrismProjection.regionCenter(r.id)?.let { (x, z) -> camera.flyTo(x, z, -2.4) }
                            }
                        },
                        label = { Text(stringResource(R.string.region_named, r.id, r.nameRu)) },
                    )
                }
            }
        }

        Card(
            Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        ) {
            Text(
                text = if (regionLabel != null) {
                    stringResource(R.string.map_coords, camera.centerX.toInt(), camera.centerZ.toInt(), regionLabel)
                } else {
                    stringResource(R.string.map_coords_unknown, camera.centerX.toInt(), camera.centerZ.toInt())
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        FloatingActionButton(
            onClick = { placing = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            Icon(Icons.Default.AddLocationAlt, contentDescription = stringResource(R.string.bookmark_add))
        }
    }

    if (showFilters) {
        ModalBottomSheet(onDismissRequest = { showFilters = false }) {
            Column(
                Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.map_filters), style = MaterialTheme.typography.titleLarge)
                FilterSwitch(stringResource(R.string.map_base_game), filters.gameBase) {
                    scope.launch { container.settings.setFilters(filters.copy(gameBase = it)) }
                }
                FilterSwitch(stringResource(R.string.layer_roads), filters.roads) {
                    scope.launch { container.settings.setFilters(filters.copy(roads = it)) }
                }
                FilterSwitch(stringResource(R.string.layer_biomes), filters.biomes) {
                    scope.launch { container.settings.setFilters(filters.copy(biomes = it)) }
                }
                FilterSwitch(stringResource(R.string.layer_claims), filters.claims) {
                    scope.launch { container.settings.setFilters(filters.copy(claims = it)) }
                }
                FilterSwitch(stringResource(R.string.layer_empires), filters.empires) {
                    scope.launch { container.settings.setFilters(filters.copy(empires = it)) }
                }
                FilterSwitch(stringResource(R.string.layer_caves), filters.caves) {
                    scope.launch { container.settings.setFilters(filters.copy(caves = it)) }
                }
                FilterSwitch(stringResource(R.string.layer_resources), filters.resources) {
                    scope.launch { container.settings.setFilters(filters.copy(resources = it, timers = it)) }
                }
                FilterSwitch(stringResource(R.string.layer_bookmarks), filters.bookmarks) {
                    scope.launch { container.settings.setFilters(filters.copy(bookmarks = it)) }
                }
                Text(stringResource(R.string.resources_live_hint), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.tier_filter))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filters.resourceTier == null,
                        onClick = { scope.launch { container.settings.setFilters(filters.copy(resourceTier = null)) } },
                        label = { Text(stringResource(R.string.all_tiers)) },
                    )
                    (1..10).forEach { tier ->
                        FilterChip(
                            selected = filters.resourceTier == tier,
                            onClick = { scope.launch { container.settings.setFilters(filters.copy(resourceTier = tier, resources = true)) } },
                            label = { Text(stringResource(R.string.tier_named, tier)) },
                        )
                    }
                }
                TextButton(onClick = { showFilters = false }) { Text(stringResource(R.string.close)) }
            }
        }
    }

    selectedClaim?.let { claim ->
        AlertDialog(
            onDismissRequest = { selectedClaim = null },
            title = { Text(claim.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.claim_tier, claim.tier))
                    Text(stringResource(R.string.claim_region, claim.regionName ?: Regions.displayName(claim.regionId ?: -1)))
                    Text(stringResource(R.string.claim_coords, claim.x, claim.z))
                    claim.memberCount?.let { Text(stringResource(R.string.claim_members, it)) }
                    Text(
                        if (claim.empireName.isNullOrBlank()) stringResource(R.string.claim_no_empire)
                        else stringResource(R.string.claim_empire, claim.empireName),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    camera.flyTo(claim.x.toDouble(), claim.z.toDouble(), -0.5)
                    selectedClaim = null
                }) { Text(stringResource(R.string.on_map)) }
            },
            dismissButton = { TextButton(onClick = { selectedClaim = null }) { Text(stringResource(R.string.close)) } },
        )
    }

    bookmarkDraft?.let { (x, z) ->
        AlertDialog(
            onDismissRequest = { bookmarkDraft = null },
            title = { Text(stringResource(R.string.bookmark_add)) },
            text = {
                Column {
                    OutlinedTextField(bookmarkName, { bookmarkName = it }, label = { Text(stringResource(R.string.bookmark_name)) })
                    OutlinedTextField(bookmarkNote, { bookmarkNote = it }, label = { Text(stringResource(R.string.bookmark_note)) })
                    Text(stringResource(R.string.claim_coords, x.toInt(), z.toInt()))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        container.database.bookmarks().insert(
                            BookmarkEntity(
                                name = bookmarkName.ifBlank { "Метка" },
                                note = bookmarkNote,
                                x = x,
                                z = z,
                                createdAt = System.currentTimeMillis(),
                            ),
                        )
                    }
                    bookmarkDraft = null
                    bookmarkName = ""
                    bookmarkNote = ""
                }) { Text(stringResource(R.string.bookmark_save)) }
            },
            dismissButton = { TextButton(onClick = { bookmarkDraft = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun FilterSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label)
        Switch(checked, onChange)
    }
}

private fun nearestClaim(claims: List<Claim>, x: Double, z: Double, zoom: Double): Claim? {
    val radius = (80.0 / PrismProjection.scale(zoom)).coerceAtLeast(40.0)
    return claims.minByOrNull { hypot(it.x - x, it.z - z) }?.takeIf { hypot(it.x - x, it.z - z) <= radius }
}

private fun searchHits(
    query: String,
    repo: io.bitcraftmap.ru.data.WorldRepository,
    bookmarks: List<BookmarkEntity>,
): List<SearchHit> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    val hits = mutableListOf<SearchHit>()
    SearchQuery.parseCoordinates(q)?.let { (x, z) ->
        hits += SearchHit("X ${x.toInt()}, Z ${z.toInt()}", "Координаты", x, z)
    }
    Regions.ALL.filter {
        SearchQuery.matches(listOf(it.nameEn, it.nameRu, it.id.toString(), "R${it.id}"), q)
    }.forEach { r ->
        val c = PrismProjection.regionCenter(r.id) ?: return@forEach
        hits += SearchHit("R${r.id} · ${r.nameRu}", r.nameEn, c.first, c.second)
    }
    Biomes.ALL.filter { SearchQuery.matches(listOf(it.nameEn, it.nameRu), q) }.forEach { b ->
        val shape = repo.biomeShapes.find { it.biome == b.nameEn }
        if (shape != null && shape.points.isNotEmpty()) {
            val (gx, gz) = PrismProjection.atlasToGame(shape.points.first().first, shape.points.first().second)
            hits += SearchHit(b.nameRu, b.nameEn, gx, gz)
        }
    }
    repo.claims.filter { SearchQuery.matches(listOf(it.name, it.empireName, it.regionName), q) }.take(8).forEach {
        hits += SearchHit(it.name, "Клейм · T${it.tier}", it.x.toDouble(), it.z.toDouble())
    }
    repo.empires.filter { SearchQuery.matches(listOf(it.name, it.capitalClaimName, it.leader), q) }.take(6).forEach {
        hits += SearchHit(it.name, "Империя", it.x.toDouble(), it.z.toDouble())
    }
    repo.resources.filter {
        SearchQuery.matches(listOf(it.name, repo.dictionary.translate(it.name), it.tag, it.tag?.let(repo.dictionary::translate)), q)
    }.take(6).forEach { res ->
        val biome = res.biomes.firstOrNull()
        val shape = repo.biomeShapes.find { it.biome == biome }
        val point = shape?.points?.firstOrNull()
        val (gx, gz) = if (point != null) PrismProjection.atlasToGame(point.first, point.second) else 19200.0 to 19200.0
        hits += SearchHit(repo.dictionary.translate(res.name), "Ресурс · T${res.tier} · ${res.name}", gx, gz)
    }
    bookmarks.filter { SearchQuery.matches(listOf(it.name, it.note), q) }.forEach {
        hits += SearchHit(it.name, "Метка", it.x, it.z)
    }
    return hits
}
