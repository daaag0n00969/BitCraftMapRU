package io.bitcraftmap.ru.ui.market

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.bitcraftmap.ru.AppContainer
import io.bitcraftmap.ru.R
import io.bitcraftmap.ru.data.MarketHub
import io.bitcraftmap.ru.data.MarketItemHit
import io.bitcraftmap.ru.data.MarketOrder
import io.bitcraftmap.ru.data.MarketOrderBook
import io.bitcraftmap.ru.domain.Regions
import io.bitcraftmap.ru.ui.map.MapFocus
import kotlinx.coroutines.delay

@Composable
fun MarketScreen(
    container: AppContainer,
    dataTick: Int,
    onShowOnMap: (MapFocus) -> Unit,
) {
    val repo = container.repository
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<MarketItemHit>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var hub by remember { mutableStateOf<MarketHub?>(null) }
    var selected by remember { mutableStateOf<MarketItemHit?>(null) }
    var book by remember { mutableStateOf<MarketOrderBook?>(null) }
    var orderTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(query, hub?.claimId) {
        val q = query.trim()
        if (hub == null && q.length < 2) {
            hits = emptyList()
            return@LaunchedEffect
        }
        delay(380)
        loading = true
        error = null
        hits = runCatching {
            if (hub != null) repo.hubItems(hub!!.claimId, q) else repo.searchMarket(q)
        }.getOrElse {
            error = it.message
            emptyList()
        }
        loading = false
    }

    LaunchedEffect(selected?.id, hub?.claimId) {
        val item = selected ?: return@LaunchedEffect
        book = runCatching { repo.marketOrders(item.id, item.itemType, hub?.claimId) }.getOrNull()
    }

    if (selected != null) {
        OrderBookScreen(
            item = selected!!,
            book = book,
            dictionaryTranslate = { repo.dictionary.translate(it) },
            onBack = {
                selected = null
                book = null
            },
            onShowOnMap = onShowOnMap,
            orderTab = orderTab,
            onTab = { orderTab = it },
        )
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
        item {
            if (hub != null) {
                TextButton(onClick = {
                    hub = null
                    query = ""
                    hits = emptyList()
                }) { Text(stringResource(R.string.market_back_hubs)) }
                Text(hub!!.claimName, style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.market_hub_goods),
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text(stringResource(R.string.market_title), style = MaterialTheme.typography.headlineSmall)
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                placeholder = {
                    Text(
                        if (hub != null) stringResource(R.string.market_hub_search_hint)
                        else stringResource(R.string.market_search_hint),
                    )
                },
                singleLine = true,
            )
        }
        if (error != null) {
            item { Text(stringResource(R.string.market_offline), color = MaterialTheme.colorScheme.error) }
        }
        if (loading) {
            item { Text(stringResource(R.string.loading)) }
        }
        if (hub == null && query.trim().length < 2) {
            item {
                Text(
                    stringResource(R.string.market_hubs),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            items(repo.hubs, key = { "hub-${it.claimId}-$dataTick" }) { item ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { hub = item }
                        .padding(vertical = 8.dp),
                ) {
                    Text(item.claimName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${Regions.displayName(item.regionId, item.regionName)} · оборот ${item.tradedValue}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = {
                        val x = item.x ?: repo.claims.find { it.entityId == item.claimId }?.x
                        val z = item.z ?: repo.claims.find { it.entityId == item.claimId }?.z
                        if (x != null && z != null) onShowOnMap(MapFocus(x.toDouble(), z.toDouble()))
                    }) { Text(stringResource(R.string.on_map)) }
                }
            }
            item { Text(stringResource(R.string.market_empty), Modifier.padding(vertical = 12.dp)) }
        }
        items(hits, key = { it.id }) { item ->
            val ru = repo.dictionary.translate(item.name)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { selected = item }
                    .padding(vertical = 8.dp),
            ) {
                Text(ru, style = MaterialTheme.typography.titleMedium)
                if (ru != item.name) Text(item.name, style = MaterialTheme.typography.bodySmall)
                Text(
                    "T${item.tier} · продажа ${item.sellOrders} · покупка ${item.buyOrders}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if ((hub != null || query.trim().length >= 2) && hits.isEmpty() && !loading) {
            item { Text(stringResource(R.string.empty_search), Modifier.padding(vertical = 12.dp)) }
        }
    }
}

@Composable
private fun OrderBookScreen(
    item: MarketItemHit,
    book: MarketOrderBook?,
    dictionaryTranslate: (String) -> String,
    onBack: () -> Unit,
    onShowOnMap: (MapFocus) -> Unit,
    orderTab: Int,
    onTab: (Int) -> Unit,
) {
    val ru = dictionaryTranslate(item.name)
    val orders = if (orderTab == 0) book?.sellOrders.orEmpty() else book?.buyOrders.orEmpty()
    LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
        item {
            TextButton(onClick = onBack) { Text(stringResource(R.string.market_back_hubs)) }
            Text(ru, style = MaterialTheme.typography.headlineSmall)
            if (ru != item.name) Text(item.name, style = MaterialTheme.typography.bodySmall)
            book?.lowestSell?.let { Text(stringResource(R.string.market_lowest_sell, it)) }
            book?.highestBuy?.let { Text(stringResource(R.string.market_highest_buy, it)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                FilterChip(orderTab == 0, { onTab(0) }, { Text(stringResource(R.string.market_sell)) })
                FilterChip(orderTab == 1, { onTab(1) }, { Text(stringResource(R.string.market_buy)) })
            }
        }
        if (book == null) {
            item { Text(stringResource(R.string.loading)) }
        }
        items(orders, key = { it.entityId }) { order ->
            OrderRow(order, onShowOnMap)
        }
        if (book != null && orders.isEmpty()) {
            item { Text(stringResource(R.string.market_no_orders)) }
        }
    }
}

@Composable
private fun OrderRow(order: MarketOrder, onShowOnMap: (MapFocus) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(stringResource(R.string.market_price, order.price) + " · " + stringResource(R.string.market_qty, order.quantity))
        Text(stringResource(R.string.market_claim, order.claimName ?: order.claimEntityId))
        order.regionId?.let {
            Text(Regions.displayName(it, order.regionName), style = MaterialTheme.typography.bodySmall)
        }
        order.ownerUsername?.let {
            Text(stringResource(R.string.market_seller, it), style = MaterialTheme.typography.bodySmall)
        }
        if (order.x != null && order.z != null) {
            TextButton(onClick = { onShowOnMap(MapFocus(order.x.toDouble(), order.z.toDouble())) }) {
                Text(stringResource(R.string.on_map))
            }
        }
    }
}
