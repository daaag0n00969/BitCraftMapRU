package io.bitcraftmap.ru.ui.claims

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
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import io.bitcraftmap.ru.data.Claim
import io.bitcraftmap.ru.data.Empire
import io.bitcraftmap.ru.domain.Regions
import io.bitcraftmap.ru.domain.SearchQuery
import io.bitcraftmap.ru.ui.map.MapFocus

@Composable
fun ClaimsScreen(
    container: AppContainer,
    dataTick: Int,
    onShowOnMap: (MapFocus) -> Unit,
) {
    val repo = container.repository
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var claim by remember { mutableStateOf<Claim?>(null) }
    var empire by remember { mutableStateOf<Empire?>(null) }

    val claims = remember(query, dataTick) {
        repo.claims.filter { SearchQuery.matches(listOf(it.name, it.empireName, it.regionName), query) }
    }
    val empires = remember(query, dataTick) {
        repo.empires.filter { SearchQuery.matches(listOf(it.name, it.capitalClaimName, it.leader), query) }
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text(stringResource(R.string.claims_title), style = MaterialTheme.typography.headlineSmall)
        if (!repo.status.bitjitaOk) {
            Text(stringResource(R.string.claims_offline), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 6.dp))
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.claims_search_hint)) },
            singleLine = true,
        )
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.tab_claims)) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.tab_empires)) })
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (tab == 0) {
                items(claims.take(400), key = { it.entityId }) { item ->
                    Column(Modifier.fillMaxWidth().clickable { claim = item }.padding(vertical = 10.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "T${item.tier} · ${item.regionName ?: Regions.displayName(item.regionId ?: 0)} · X ${item.x}, Z ${item.z}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            } else {
                items(empires.take(400), key = { it.entityId }) { item ->
                    Column(Modifier.fillMaxWidth().clickable { empire = item }.padding(vertical = 10.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${item.capitalClaimName.orEmpty()} · клеймов ${item.numClaims}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }

    claim?.let { item ->
        AlertDialog(
            onDismissRequest = { claim = null },
            title = { Text(item.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.claim_tier, item.tier))
                    Text(stringResource(R.string.claim_region, item.regionName ?: Regions.displayName(item.regionId ?: 0)))
                    Text(stringResource(R.string.claim_coords, item.x, item.z))
                    item.memberCount?.let { Text(stringResource(R.string.claim_members, it)) }
                    Text(if (item.empireName.isNullOrBlank()) stringResource(R.string.claim_no_empire) else stringResource(R.string.claim_empire, item.empireName))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onShowOnMap(MapFocus(item.x.toDouble(), item.z.toDouble()))
                    claim = null
                }) { Text(stringResource(R.string.on_map)) }
            },
            dismissButton = { TextButton(onClick = { claim = null }) { Text(stringResource(R.string.close)) } },
        )
    }

    empire?.let { item ->
        AlertDialog(
            onDismissRequest = { empire = null },
            title = { Text(item.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.empire_claims, item.numClaims))
                    item.capitalClaimName?.let { Text(stringResource(R.string.empire_capital, it)) }
                    item.leader?.let { Text(stringResource(R.string.empire_leader, it)) }
                    Text(stringResource(R.string.claim_coords, item.x, item.z))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onShowOnMap(MapFocus(item.x.toDouble(), item.z.toDouble()))
                    empire = null
                }) { Text(stringResource(R.string.on_map)) }
            },
            dismissButton = { TextButton(onClick = { empire = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}
