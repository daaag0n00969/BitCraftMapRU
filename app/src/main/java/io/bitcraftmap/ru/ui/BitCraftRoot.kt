package io.bitcraftmap.ru.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import io.bitcraftmap.ru.ui.catalog.CatalogScreen
import io.bitcraftmap.ru.ui.claims.ClaimsScreen
import io.bitcraftmap.ru.ui.map.MapFocus
import io.bitcraftmap.ru.ui.map.MapScreen
import io.bitcraftmap.ru.ui.market.MarketScreen
import io.bitcraftmap.ru.ui.settings.SettingsScreen

private enum class Dest { MAP, CATALOG, CLAIMS, MARKET, SETTINGS }

@Composable
fun BitCraftRoot(container: AppContainer) {
    var dest by remember { mutableStateOf(Dest.MAP) }
    var dataTick by remember { mutableIntStateOf(0) }
    var focus by remember { mutableStateOf<MapFocus?>(null) }
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { container.repository.loadBundled() }
        ready = true
        dataTick++
        runCatching { container.repository.refreshAll() }
        dataTick++
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(dest == Dest.MAP, { dest = Dest.MAP }, { Icon(Icons.Default.Map, null) }, label = { Text(stringResource(R.string.nav_map)) })
                NavigationBarItem(dest == Dest.CATALOG, { dest = Dest.CATALOG }, { Icon(Icons.AutoMirrored.Filled.MenuBook, null) }, label = { Text(stringResource(R.string.nav_catalog)) })
                NavigationBarItem(dest == Dest.CLAIMS, { dest = Dest.CLAIMS }, { Icon(Icons.Default.AccountBalance, null) }, label = { Text(stringResource(R.string.nav_claims)) })
                NavigationBarItem(dest == Dest.MARKET, { dest = Dest.MARKET }, { Icon(Icons.Default.Storefront, null) }, label = { Text(stringResource(R.string.nav_market)) })
                NavigationBarItem(dest == Dest.SETTINGS, { dest = Dest.SETTINGS }, { Icon(Icons.Default.Settings, null) }, label = { Text(stringResource(R.string.nav_settings)) })
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (!ready) {
                Text(stringResource(R.string.loading), Modifier.padding(12.dp))
            }
            if (container.repository.status.anyOffline && dest != Dest.SETTINGS) {
                Text(stringResource(R.string.offline_banner), Modifier.padding(12.dp))
            }
            Column(Modifier.weight(1f).fillMaxSize()) {
            when (dest) {
                Dest.MAP -> MapScreen(container, focus, dataTick)
                Dest.CATALOG -> CatalogScreen(container, dataTick) {
                    focus = it
                    dest = Dest.MAP
                }
                Dest.CLAIMS -> ClaimsScreen(container, dataTick) {
                    focus = it
                    dest = Dest.MAP
                }
                Dest.MARKET -> MarketScreen(container, dataTick) {
                    focus = it
                    dest = Dest.MAP
                }
                Dest.SETTINGS -> SettingsScreen(container)
            }
            }
        }
    }
}
