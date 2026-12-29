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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bitcraftmap.ru.AppContainer
import io.bitcraftmap.ru.R
import io.bitcraftmap.ru.data.Claim
import io.bitcraftmap.ru.data.MapFilters
import io.bitcraftmap.ru.data.MapPoi
import io.bitcraftmap.ru.data.PoiKind
import io.bitcraftmap.ru.data.ResourcePoint
import io.bitcraftmap.ru.data.db.BookmarkEntity
import io.bitcraftmap.ru.domain.CaveLayer
import io.bitcraftmap.ru.domain.MapHitCandidate
import io.bitcraftmap.ru.domain.MapHitTest
import io.bitcraftmap.ru.domain.MapBookmark
import io.bitcraftmap.ru.domain.MapPlayer
import io.bitcraftmap.ru.domain.MapSearch
import io.bitcraftmap.ru.domain.MapSearchIndex
import io.bitcraftmap.ru.domain.PrismProjection
import io.bitcraftmap.ru.domain.Regions
import io.bitcraftmap.ru.domain.ResourcePoints
import io.bitcraftmap.ru.domain.SearchQuery
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

data class MapFocus(val x: Double, val z: Double, val zoom: Double = -1.2, val token: Long = System.currentTimeMillis())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
    container: AppContainer,
    focus: MapFocus?,
    dataTick: Int,
    onOpenSettlement: (String) -> Unit = {},
) {
    val camera = remember { MapCamera() }
    val scope = rememberCoroutineScope()
    val filters by container.settings.filters.collectAsStateWithLifecycle(MapFilters())
    val bookmarks by container.database.bookmarks().observeAll().collectAsStateWithLifecycle(emptyList())
    val trackedIds by container.settings.trackedResourceIds.collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var selectedClaim by remember { mutableStateOf<Claim?>(null) }
    var selectedCave by remember { mutableStateOf<MapPoi?>(null) }
    var selectedCluster by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var selectedResource by remember { mutableStateOf<Pair<Int, ResourcePoint>?>(null) }
    var selectedPoi by remember { mutableStateOf<MapPoi?>(null) }
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 40.dp.toPx() }
    var showResources by remember { mutableStateOf(false) }
    var resourceQuery by remember { mutableStateOf("") }
    var resourcePoints by remember { mutableStateOf<Map<Int, List<ResourcePoint>>>(emptyMap()) }
    var resourceError by remember { mutableStateOf<String?>(null) }
    var bookmarkDraft by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var bookmarkName by remember { mutableStateOf("") }
    var bookmarkNote by remember { mutableStateOf("") }
    var placing by remember { mutableStateOf(false) }
    var playerHits by remember { mutableStateOf<List<MapPlayer>>(emptyList()) }

    LaunchedEffect(focus) {
        focus?.let { camera.flyTo(it.x, it.z, it.zoom) }
    }

    val repo = container.repository
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            playerHits = emptyList()
            return@LaunchedEffect
        }
        delay(280)
        playerHits = runCatching { repo.searchPlayers(q) }.getOrDefault(emptyList())
    }
    val hits = remember(
        query,
        dataTick,
        bookmarks,
        playerHits,
        repo.claims,
        repo.empires,
        repo.resources,
        repo.caves,
        repo.dungeons,
        repo.temples,
        repo.ruins,
        repo.trees,
        repo.empireResources,
        repo.hubs,
        repo.timers,
    ) {
        MapSearch.search(
            query,
            MapSearchIndex(
                dictionary = repo.dictionary,
                claims = repo.claims,
                empires = repo.empires,
                resources = repo.resources,
                caves = repo.caves,
                dungeons = repo.dungeons,
                temples = repo.temples,
                ruins = repo.ruins,
                trees = repo.trees,
                empireResources = repo.empireResources,
                towers = repo.towers,
                hubs = repo.hubs,
                timers = repo.timers,
                biomeShapes = repo.biomeShapes,
                bookmarks = bookmarks.map { MapBookmark(it.name, it.note, it.x, it.z) },
                players = playerHits,
            ),
        )
    }
    val region = PrismProjection.regionIdAt(camera.centerX, camera.centerZ)
    val regionLabel = region?.let { Regions.displayName(it) }
    val visibleCaves = remember(repo.caves, filters.caves, filters.caveTier, filters.selectedRegionId, dataTick) {
        CaveLayer.filter(repo.caves, filters.caves, filters.caveTier, filters.selectedRegionId)
    }
    val mapPois = remember(repo.temples, repo.dungeons, repo.ruins, repo.claims, filters.selectedRegionId, filters.claims, dataTick) {
        val region = filters.selectedRegionId
        fun inRegion(x: Double, z: Double) = region == null || PrismProjection.regionIdAt(x, z) == region
        repo.temples.filter { inRegion(it.x, it.z) } +
            repo.dungeons.filter { inRegion(it.x, it.z) } +
            repo.ruins.filter { inRegion(it.x, it.z) } +
            repo.claims.filter { !filters.claims && it.hasBank && inRegion(it.x.toDouble(), it.z.toDouble()) }.map {
                MapPoi(it.entityId, it.name, it.x.toDouble(), it.z.toDouble(), PoiKind.BANK, it.tier)
            } +
            repo.claims.filter { !filters.claims && it.hasMarket && inRegion(it.x.toDouble(), it.z.toDouble()) }.map {
                MapPoi(it.entityId, it.name, it.x.toDouble(), it.z.toDouble(), PoiKind.MARKET, it.tier)
            }
    }
    val resourceRegion = filters.selectedRegionId ?: region
    LaunchedEffect(trackedIds, resourceRegion) {
        if (trackedIds.isEmpty() || resourceRegion == null) {
            resourcePoints = emptyMap()
            resourceError = if (trackedIds.isNotEmpty() && resourceRegion == null) {
                "Выберите регион, чтобы показать точки ресурсов"
            } else {
                null
            }
            return@LaunchedEffect
        }
        val loaded = mutableMapOf<Int, List<ResourcePoint>>()
        var failed = false
        trackedIds.forEach { id ->
            runCatching { repo.resourceLocations(id, resourceRegion) }
                .onSuccess { loaded[id] = it }
                .onFailure { failed = true }
        }
        resourcePoints = loaded
        resourceError = if (failed) "Не удалось загрузить точки ресурсов. Показаны сохранённые данные, если они есть." else null
    }

    Box(Modifier.fillMaxSize()) {
        MapCanvas(
            camera = camera,
            tiles = container.tiles,
            layers = MapLayers(
                claims = repo.claims,
                empires = repo.empires,
                caves = visibleCaves,
                timers = repo.timers,
                towers = repo.towers,
                biomes = repo.biomeShapes,
                bookmarks = bookmarks,
                resourceLayers = trackedIds.map { id -> id to resourcePoints[id].orEmpty() },
                pois = mapPois,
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
            onTapGame = { x, z, offset ->
                if (placing) {
                    bookmarkDraft = x to z
                    placing = false
                } else {
                    val viewport = cameraViewport(camera)
                    val candidates = mutableListOf<MapHitCandidate>()
                    val caveMarkers = CaveLayer.markers(visibleCaves, camera.zoom, viewport)
                    caveMarkers.forEachIndexed { index, marker ->
                        val p = camera.gameToScreen(marker.x, marker.z)
                        candidates += MapHitCandidate("cave:$index", p.x, p.y)
                    }
                    if (filters.claims) {
                        repo.claims.filter {
                            filters.selectedRegionId == null || it.regionId == null || it.regionId == filters.selectedRegionId
                        }.forEach { claim ->
                            val p = camera.gameToScreen(claim.x.toDouble(), claim.z.toDouble())
                            candidates += MapHitCandidate("claim:${claim.entityId}", p.x, p.y)
                        }
                    }
                    trackedIds.forEachIndexed { layerIndex, id ->
                        ResourcePoints.markers(resourcePoints[id].orEmpty(), camera.zoom, viewport, layerIndex).forEachIndexed { index, marker ->
                            val p = camera.gameToScreen(marker.x, marker.z)
                            candidates += MapHitCandidate("res:$id:$index", p.x, p.y)
                        }
                    }
                    mapPois.forEach { poi ->
                        if (filters.claims && (poi.kind == PoiKind.BANK || poi.kind == PoiKind.MARKET)) return@forEach
                        val p = camera.gameToScreen(poi.x, poi.z)
                        candidates += MapHitCandidate("poi:${poi.kind}:${poi.id}", p.x, p.y)
                    }
                    val hit = MapHitTest.nearest(candidates, offset.x, offset.y, hitRadiusPx)
                    when {
                        hit == null -> Unit
                        hit.id.startsWith("cave:") -> {
                            val marker = caveMarkers[hit.id.removePrefix("cave:").toInt()]
                            if (marker.cave != null) selectedCave = marker.cave
                            else selectedCluster = marker.x to marker.z
                        }
                        hit.id.startsWith("claim:") -> {
                            selectedClaim = repo.claims.find { it.entityId == hit.id.removePrefix("claim:") }
                        }
                        hit.id.startsWith("res:") -> {
                            val parts = hit.id.split(':')
                            val resourceId = parts[1].toInt()
                            val markerIndex = parts[2].toInt()
                            val marker = ResourcePoints.markers(resourcePoints[resourceId].orEmpty(), camera.zoom, viewport, 0)[markerIndex]
                            val point = resourcePoints[resourceId].orEmpty().minByOrNull {
                                hypot(it.x - marker.x, it.z - marker.z)
                            }
                            if (point != null) selectedResource = resourceId to point
                        }
                        hit.id.startsWith("poi:") -> {
                            selectedPoi = mapPois.find { "poi:${it.kind}:${it.id}" == hit.id }
                        }
                    }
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
                        items(hits.take(20)) { hit ->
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
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = showResources || trackedIds.isNotEmpty(),
                    onClick = { showResources = true },
                    label = { Text("Ресурсы · ${trackedIds.size}") },
                )
                trackedIds.forEach { id ->
                    val name = repo.resources.find { it.id == id }?.name ?: id.toString()
                    FilterChip(
                        selected = true,
                        onClick = {
                            scope.launch { container.settings.setTrackedResourceIds(trackedIds - id) }
                        },
                        label = { Text(repo.dictionary.translate(name), maxLines = 1) },
                    )
                }
            }
            resourceError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                item {
                    FilterChip(
                        selected = filters.selectedRegionId == null,
                        onClick = { scope.launch { container.settings.setFilters(filters.copy(selectedRegionId = null)) } },
                        label = { Text(stringResource(R.string.map_all_regions)) },
                    )
                }
                items(Regions.ALL) { r ->
                    FilterChip(
                        selected = filters.selectedRegionId == r.id,
                        onClick = {
                            scope.launch { container.settings.setFilters(filters.copy(selectedRegionId = r.id)) }
                            PrismProjection.regionCenter(r.id)?.let { (x, z) -> camera.flyTo(x, z, -2.4) }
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

    if (showResources) {
        ModalBottomSheet(onDismissRequest = { showResources = false }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Точки ресурсов", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    resourceQuery,
                    { resourceQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Поиск по-русски или по-английски") },
                    singleLine = true,
                )
                val filtered = repo.resources.filter { res ->
                    (filters.resourceTier == null || res.tier == filters.resourceTier) &&
                        (filters.resourceTag == null || res.tag == filters.resourceTag) &&
                        SearchQuery.matches(
                            listOf(res.name, repo.dictionary.translate(res.name), res.tag, res.tag?.let(repo.dictionary::translate)),
                            resourceQuery,
                        )
                }.take(40)
                LazyColumn(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                    items(filtered, key = { it.id }) { res ->
                        val selected = res.id in trackedIds
                        TextButton(onClick = {
                            scope.launch {
                                val next = if (selected) trackedIds - res.id else (trackedIds + res.id).take(6)
                                container.settings.setTrackedResourceIds(next)
                            }
                        }) {
                            Text(
                                "${if (selected) "✓ " else ""}${repo.dictionary.translate(res.name)} · T${res.tier}",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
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
                Text("Цвет шахт по тиру")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..10).forEach { tier ->
                        Text(
                            MapHitTest.tierLabel(tier),
                            color = androidx.compose.ui.graphics.Color(CaveLayer.tierColor(tier)),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Text(stringResource(R.string.cave_tier_filter))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filters.caveTier == null,
                        onClick = { scope.launch { container.settings.setFilters(filters.copy(caveTier = null)) } },
                        label = { Text(stringResource(R.string.all_tiers)) },
                    )
                    (1..10).forEach { tier ->
                        FilterChip(
                            selected = filters.caveTier == tier,
                            onClick = {
                                scope.launch {
                                    container.settings.setFilters(filters.copy(caveTier = tier, caves = true))
                                }
                            },
                            label = { Text(stringResource(R.string.tier_named, tier)) },
                        )
                    }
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

    selectedCave?.let { cave ->
        val (north, east) = CaveLayer.northEast(cave.x, cave.z)
        val ore = MapHitTest.caveOre(cave.name)
        val sizeLabel = MapHitTest.caveSizeLabel(cave.size)
        ModalBottomSheet(onDismissRequest = { selectedCave = null }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(MapHitTest.caveTitle(repo.dictionary.translate(cave.name)), style = MaterialTheme.typography.titleLarge)
                Text(cave.name, style = MaterialTheme.typography.bodySmall)
                ore?.let { Text("Руда: ${repo.dictionary.translate(it)}") }
                cave.tier?.let { Text("Тир металла: ${MapHitTest.tierLabel(it)}") }
                Text("Размер: $sizeLabel")
                Text(stringResource(R.string.claim_coords, cave.x.toInt(), cave.z.toInt()))
                Text(stringResource(R.string.cave_coords, north, east))
                PrismProjection.regionIdAt(cave.x, cave.z)?.let { Text(stringResource(R.string.claim_region, Regions.displayName(it))) }
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString("X ${cave.x.toInt()}, Z ${cave.z.toInt()} · N $north, E $east"))
                }) { Text("Скопировать координаты") }
                TextButton(onClick = { selectedCave = null }) { Text(stringResource(R.string.close)) }
            }
        }
    }

    selectedCluster?.let { (x, z) ->
        AlertDialog(
            onDismissRequest = { selectedCluster = null },
            title = { Text(stringResource(R.string.layer_caves)) },
            text = { Text(stringResource(R.string.cave_cluster, CaveLayer.markers(visibleCaves, camera.zoom, cameraViewport(camera)).find { it.x == x && it.z == z }?.count ?: 0)) },
            confirmButton = {
                TextButton(onClick = {
                    camera.flyTo(x, z, (camera.zoom + 1.2).coerceAtMost(-0.6))
                    selectedCluster = null
                }) { Text(stringResource(R.string.on_map)) }
            },
            dismissButton = { TextButton(onClick = { selectedCluster = null }) { Text(stringResource(R.string.close)) } },
        )
    }

    selectedClaim?.let { claim ->
        val (north, east) = CaveLayer.northEast(claim.x.toDouble(), claim.z.toDouble())
        ModalBottomSheet(onDismissRequest = { selectedClaim = null }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(claim.name, style = MaterialTheme.typography.titleLarge)
                Text("Тир поселения: ${MapHitTest.tierLabel(claim.tier)}")
                if (claim.hasBank) Text("Банк")
                if (claim.hasMarket) Text("Рынок")
                Text(stringResource(R.string.claim_region, claim.regionName ?: Regions.displayName(claim.regionId ?: -1)))
                Text(
                    if (claim.empireName.isNullOrBlank()) stringResource(R.string.claim_no_empire)
                    else stringResource(R.string.claim_empire, claim.empireName),
                )
                claim.memberCount?.let { Text(stringResource(R.string.claim_members, it)) }
                claim.numTiles?.let { Text("Тайлов: $it") }
                Text(stringResource(R.string.claim_coords, claim.x, claim.z))
                Text(stringResource(R.string.cave_coords, north, east))
                TextButton(onClick = {
                    onOpenSettlement(claim.entityId)
                    selectedClaim = null
                }) { Text(stringResource(R.string.settlement_open)) }
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString("X ${claim.x}, Z ${claim.z} · N $north, E $east"))
                }) { Text("Скопировать координаты") }
                TextButton(onClick = { selectedClaim = null }) { Text(stringResource(R.string.close)) }
            }
        }
    }

    selectedResource?.let { (resourceId, point) ->
        val resource = repo.resources.find { it.id == resourceId }
        val (north, east) = CaveLayer.northEast(point.x, point.z)
        ModalBottomSheet(onDismissRequest = { selectedResource = null }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(repo.dictionary.translate(resource?.name ?: "Ресурс"), style = MaterialTheme.typography.titleLarge)
                resource?.let { Text("Тир: ${MapHitTest.tierLabel(it.tier)}") }
                Text(stringResource(R.string.claim_coords, point.x.toInt(), point.z.toInt()))
                Text(stringResource(R.string.cave_coords, north, east))
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString("X ${point.x.toInt()}, Z ${point.z.toInt()}"))
                }) { Text("Скопировать координаты") }
                TextButton(onClick = { selectedResource = null }) { Text(stringResource(R.string.close)) }
            }
        }
    }

    selectedPoi?.let { poi ->
        val (north, east) = CaveLayer.northEast(poi.x, poi.z)
        ModalBottomSheet(onDismissRequest = { selectedPoi = null }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(repo.dictionary.translate(poi.name), style = MaterialTheme.typography.titleLarge)
                Text(MapHitTest.poiKindLabel(poi.kind))
                poi.tier?.let { Text("Тир: ${MapHitTest.tierLabel(it)}") }
                Text(stringResource(R.string.claim_coords, poi.x.toInt(), poi.z.toInt()))
                Text(stringResource(R.string.cave_coords, north, east))
                if (poi.kind == PoiKind.BANK || poi.kind == PoiKind.MARKET) {
                    TextButton(onClick = {
                        onOpenSettlement(poi.id)
                        selectedPoi = null
                    }) { Text(stringResource(R.string.settlement_open)) }
                }
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString("X ${poi.x.toInt()}, Z ${poi.z.toInt()}"))
                }) { Text("Скопировать координаты") }
                TextButton(onClick = { selectedPoi = null }) { Text(stringResource(R.string.close)) }
            }
        }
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
