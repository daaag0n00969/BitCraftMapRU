package io.bitcraftmap.ru.ui.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.bitcraftmap.ru.AppContainer
import io.bitcraftmap.ru.R
import io.bitcraftmap.ru.domain.Biomes
import io.bitcraftmap.ru.domain.PrismProjection
import io.bitcraftmap.ru.domain.Regions
import io.bitcraftmap.ru.domain.SearchQuery
import io.bitcraftmap.ru.ui.map.MapFocus

internal data class CatalogCard(
    val title: String,
    val original: String,
    val subtitle: String,
    val body: String,
    val mapX: Double? = null,
    val mapZ: Double? = null,
)

@Composable
fun CatalogScreen(
    container: AppContainer,
    dataTick: Int,
    onShowOnMap: (MapFocus) -> Unit,
) {
    val repo = container.repository
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var tier by remember { mutableStateOf<Int?>(null) }
    var biome by remember { mutableStateOf<String?>(null) }
    var regionId by remember { mutableStateOf<Int?>(null) }
    var filtersOpen by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<CatalogCard?>(null) }
    val tabs = listOf(
        stringResource(R.string.tab_resources),
        stringResource(R.string.tab_items),
        stringResource(R.string.tab_recipes),
        stringResource(R.string.tab_creatures),
    )
    val activeFilters = listOfNotNull(tier, biome, regionId).size

    val cards = remember(tab, query, tier, biome, regionId, dataTick) {
        when (tab) {
            0 -> repo.resources.filter { res ->
                (tier == null || res.tier == tier) &&
                    (biome == null || res.biomes.any { it.equals(biome, true) }) &&
                    SearchQuery.matches(
                        listOf(res.name, repo.dictionary.translate(res.name), res.tag, res.tag?.let(repo.dictionary::translate)),
                        query,
                    )
            }.map { res ->
                val biomesRu = res.biomes.joinToString { Biomes.ru(it) }
                val point = repo.biomeShapes.find { it.biome == res.biomes.firstOrNull() }?.points?.firstOrNull()
                val game = point?.let { PrismProjection.atlasToGame(it.first, it.second) }
                CatalogCard(
                    title = repo.dictionary.translate(res.name),
                    original = res.name,
                    subtitle = "T${res.tier} · ${repo.dictionary.translate(res.tag.orEmpty())}",
                    body = buildString {
                        if (biomesRu.isNotBlank()) append("Биомы: $biomesRu")
                        if (regionId != null) {
                            if (isNotEmpty()) append('\n')
                            append("Регион: ${Regions.displayName(regionId!!)}")
                        }
                    },
                    mapX = game?.first,
                    mapZ = game?.second,
                )
            }
            1 -> repo.items.filter { item ->
                (tier == null || item.tier == tier) &&
                    SearchQuery.matches(listOf(item.name, repo.dictionary.translate(item.name), item.tag), query)
            }.take(200).map { item ->
                CatalogCard(
                    title = repo.dictionary.translate(item.name),
                    original = item.name,
                    subtitle = "T${item.tier} · ${repo.dictionary.translate(item.tag.orEmpty())}",
                    body = item.description.orEmpty(),
                )
            }
            2 -> repo.recipes.filter { recipe ->
                SearchQuery.matches(listOf(recipe.name, repo.dictionary.translate(recipe.name), recipe.profession), query)
            }.take(200).map { recipe ->
                val outputs = recipe.outputs.keys.joinToString { key ->
                    repo.dictionary.translate(repo.recipeItemNames[key] ?: key)
                }
                CatalogCard(
                    title = repo.dictionary.translate(recipe.name).replace("{0}", outputs.ifBlank { "предмет" }),
                    original = recipe.name,
                    subtitle = "${repo.dictionary.translate(recipe.profession.orEmpty())} · ур. ${recipe.level}",
                    body = "Результат: $outputs",
                )
            }
            else -> repo.creatures.filter { c ->
                (tier == null || c.tier == tier) &&
                    SearchQuery.matches(listOf(c.name, repo.dictionary.translate(c.name), c.tag), query)
            }.map { c ->
                CatalogCard(
                    title = repo.dictionary.translate(c.name),
                    original = c.name,
                    subtitle = "T${c.tier} · ${repo.dictionary.translate(c.tag.orEmpty())}",
                    body = c.description.orEmpty() + if (c.huntable) "\nМожно охотиться" else "",
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("catalog_list"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(stringResource(R.string.catalog_title), style = MaterialTheme.typography.headlineSmall)
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                placeholder = { Text(stringResource(R.string.catalog_search_hint)) },
                singleLine = true,
            )
        }
        item {
            TabRow(selectedTabIndex = tab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(title, maxLines = 1) },
                    )
                }
            }
        }
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                item {
                    FilterChip(
                        selected = filtersOpen || activeFilters > 0,
                        onClick = { filtersOpen = !filtersOpen },
                        label = {
                            Text(
                                if (activeFilters > 0) {
                                    stringResource(R.string.filters_with_count, activeFilters)
                                } else {
                                    stringResource(R.string.map_filters)
                                },
                            )
                        },
                    )
                }
                item {
                    FilterChip(
                        selected = tier == null,
                        onClick = { tier = null },
                        label = { Text(stringResource(R.string.all_tiers)) },
                    )
                }
                items((1..10).toList()) { t ->
                    FilterChip(
                        selected = tier == t,
                        onClick = { tier = t },
                        label = { Text(stringResource(R.string.tier_named, t)) },
                    )
                }
            }
        }
        if (filtersOpen && tab == 0) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = biome == null,
                            onClick = { biome = null },
                            label = { Text(stringResource(R.string.all_biomes)) },
                        )
                    }
                    items(Biomes.ALL.filter { it.nameEn != "Ocean" }) { b ->
                        FilterChip(
                            selected = biome == b.nameEn,
                            onClick = { biome = b.nameEn },
                            label = { Text(b.nameRu) },
                        )
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = regionId == null,
                            onClick = { regionId = null },
                            label = { Text(stringResource(R.string.map_all_regions)) },
                        )
                    }
                    items(Regions.ALL) { r ->
                        FilterChip(
                            selected = regionId == r.id,
                            onClick = { regionId = r.id },
                            label = { Text(stringResource(R.string.region_named, r.id, r.nameRu)) },
                        )
                    }
                }
            }
        }
        if (cards.isEmpty()) {
            item { Text(stringResource(R.string.empty_search), Modifier.padding(16.dp)) }
        }
        items(cards.take(300), key = { "${it.original}-${it.subtitle}-${it.title}" }) { card ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { selected = card }
                    .padding(vertical = 10.dp)
                    .testTag("catalog_card"),
            ) {
                Text(card.title, style = MaterialTheme.typography.titleMedium)
                if (card.title != card.original) {
                    Text(card.original, style = MaterialTheme.typography.bodySmall)
                }
                Text(card.subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    selected?.let { card ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(card.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.item_original, card.original))
                    Text(card.subtitle)
                    if (card.body.isNotBlank()) Text(card.body)
                }
            },
            confirmButton = {
                if (card.mapX != null && card.mapZ != null) {
                    TextButton(onClick = {
                        onShowOnMap(MapFocus(card.mapX, card.mapZ))
                        selected = null
                    }) { Text(stringResource(R.string.show_on_map)) }
                } else if (regionId != null) {
                    TextButton(onClick = {
                        PrismProjection.regionCenter(regionId!!)?.let { onShowOnMap(MapFocus(it.first, it.second, -2.4)) }
                        selected = null
                    }) { Text(stringResource(R.string.show_on_map)) }
                }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}
