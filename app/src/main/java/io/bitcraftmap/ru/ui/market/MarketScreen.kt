package io.bitcraftmap.ru.ui.market

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.bitcraftmap.ru.AppContainer
import io.bitcraftmap.ru.R
import io.bitcraftmap.ru.data.MarketItemHit
import io.bitcraftmap.ru.data.MarketOrder
import io.bitcraftmap.ru.domain.Regions
import io.bitcraftmap.ru.ui.map.MapFocus
import kotlinx.coroutines.launch

@Composable
fun MarketScreen(
    container: AppContainer,
    dataTick: Int,
    onShowOnMap: (MapFocus) -> Unit,
) {
    val repo = container.repository
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<MarketItemHit>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<MarketItemHit?>(null) }
    var sells by remember { mutableStateOf<List<MarketOrder>>(emptyList()) }
    var buys by remember { mutableStateOf<List<MarketOrder>>(emptyList()) }

    LaunchedEffect(query) {
        if (query.trim().length < 2) {
            hits = emptyList()
            return@LaunchedEffect
        }
        error = null
        hits = runCatching { repo.searchMarket(query) }.getOrElse {
            error = it.message
            emptyList()
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text(stringResource(R.string.market_title), style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.market_search_hint)) },
            singleLine = true,
        )
        if (error != null) Text(stringResource(R.string.market_offline), color = MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.fillMaxSize()) {
            item { Text(stringResource(R.string.market_hubs), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp)) }
            items(repo.hubs, key = { "hub-${it.claimId}-$dataTick" }) { hub ->
                Column(
                    Modifier.fillMaxWidth().clickable {
                        val x = hub.x ?: repo.claims.find { it.entityId == hub.claimId }?.x
                        val z = hub.z ?: repo.claims.find { it.entityId == hub.claimId }?.z
                        if (x != null && z != null) onShowOnMap(MapFocus(x.toDouble(), z.toDouble()))
                    }.padding(vertical = 8.dp),
                ) {
                    Text(hub.claimName)
                    Text(
                        "${Regions.displayName(hub.regionId, hub.regionName)} · оборот ${hub.tradedValue}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (query.trim().length < 2) {
                item { Text(stringResource(R.string.market_empty), Modifier.padding(vertical = 12.dp)) }
            }
            items(hits, key = { it.id }) { item ->
                Column(
                    Modifier.fillMaxWidth().clickable {
                        selected = item
                        scope.launch {
                            val orders = runCatching { repo.marketOrders(item.id) }.getOrNull()
                            sells = orders?.first.orEmpty()
                            buys = orders?.second.orEmpty()
                        }
                    }.padding(vertical = 8.dp),
                ) {
                    Text(repo.dictionary.translate(item.name), style = MaterialTheme.typography.titleMedium)
                    Text("T${item.tier} · продажа ${item.sellOrders} · покупка ${item.buyOrders}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    selected?.let { item ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(repo.dictionary.translate(item.name)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.item_original, item.name))
                    Text(stringResource(R.string.market_sell))
                    sells.take(8).forEach { order ->
                        TextButton(onClick = {
                            if (order.x != null && order.z != null) onShowOnMap(MapFocus(order.x.toDouble(), order.z.toDouble()))
                            selected = null
                        }) {
                            Text("${order.claimName ?: order.claimEntityId}: ${order.price} × ${order.quantity}")
                        }
                    }
                    Text(stringResource(R.string.market_buy))
                    buys.take(8).forEach { order ->
                        TextButton(onClick = {
                            if (order.x != null && order.z != null) onShowOnMap(MapFocus(order.x.toDouble(), order.z.toDouble()))
                            selected = null
                        }) {
                            Text("${order.claimName ?: order.claimEntityId}: ${order.price} × ${order.quantity}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}
