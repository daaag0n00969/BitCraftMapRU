package io.bitcraftmap.ru.ui.settings

import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bitcraftmap.ru.AppContainer
import io.bitcraftmap.ru.BuildConfig
import io.bitcraftmap.ru.R
import io.bitcraftmap.ru.data.ThemeMode
import io.bitcraftmap.ru.update.UpdateCheckResult
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(container: AppContainer) {
    val theme by container.settings.theme.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    var about by remember { mutableStateOf(false) }
    var cacheLabel by remember { mutableStateOf(Formatter.formatFileSize(context, container.tiles.diskBytes())) }
    var message by remember { mutableStateOf<String?>(null) }

    if (about) {
        AboutScreen(container = container, onBack = { about = false })
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(theme == ThemeMode.SYSTEM, { scope.launch { container.settings.setTheme(ThemeMode.SYSTEM) } }, { Text(stringResource(R.string.theme_system)) })
            FilterChip(theme == ThemeMode.LIGHT, { scope.launch { container.settings.setTheme(ThemeMode.LIGHT) } }, { Text(stringResource(R.string.theme_light)) })
            FilterChip(theme == ThemeMode.DARK, { scope.launch { container.settings.setTheme(ThemeMode.DARK) } }, { Text(stringResource(R.string.theme_dark)) })
        }
        Text(stringResource(R.string.settings_cache), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.settings_cache_size, cacheLabel))
        OutlinedButton(onClick = {
            container.tiles.clear()
            container.repository.clearPayloadCache()
            cacheLabel = Formatter.formatFileSize(context, container.tiles.diskBytes())
            message = resources.getString(R.string.cache_cleared)
        }) { Text(stringResource(R.string.settings_clear_cache)) }
        OutlinedButton(onClick = {
            scope.launch {
                container.settings.resetFilters()
                message = resources.getString(R.string.filters_reset)
            }
        }) { Text(stringResource(R.string.settings_reset_filters)) }
        Button(onClick = { about = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_about))
        }
        message?.let { Text(it) }
    }
}

@Composable
private fun AboutScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var changelog by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<io.bitcraftmap.ru.domain.UpdateCandidate?>(null) }
    var progress by remember { mutableIntStateOf(-1) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.close)) }
        Text(stringResource(R.string.about_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
        TextButton(onClick = {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/daaag0n00969/BitCraftMapRU")))
        }) { Text(stringResource(R.string.about_repo)) }
        Text("https://github.com/daaag0n00969/BitCraftMapRU")
        Text(stringResource(R.string.about_sources), style = MaterialTheme.typography.bodySmall)
        Button(onClick = {
            scope.launch {
                status = resources.getString(R.string.update_checking)
                when (val result = container.updates.check()) {
                    UpdateCheckResult.UpToDate -> {
                        pending = null
                        status = resources.getString(R.string.update_none)
                    }
                    UpdateCheckResult.NoRelease -> {
                        pending = null
                        status = resources.getString(R.string.update_no_release)
                    }
                    is UpdateCheckResult.Available -> {
                        pending = result.candidate
                        changelog = result.candidate.changelog
                        status = resources.getString(R.string.update_available, result.candidate.version.versionName)
                    }
                    is UpdateCheckResult.Failed -> {
                        pending = null
                        status = resources.getString(R.string.update_failed, result.message)
                    }
                }
            }
        }) { Text(stringResource(R.string.about_check_updates)) }

        pending?.let { candidate ->
            Text(stringResource(R.string.update_changelog), style = MaterialTheme.typography.titleMedium)
            Text(changelog.orEmpty())
            Button(onClick = {
                scope.launch {
                    if (!container.updates.canInstall()) {
                        status = resources.getString(R.string.update_need_permission)
                        context.startActivity(container.updates.installPermissionIntent())
                        return@launch
                    }
                    try {
                        progress = 0
                        val apk = container.updates.download(candidate) { progress = it }
                        container.updates.install(apk)
                    } catch (e: Exception) {
                        status = resources.getString(R.string.update_failed, e.message ?: "")
                    }
                }
            }) { Text(stringResource(R.string.about_update_github)) }
        }
        if (progress >= 0) Text(stringResource(R.string.update_downloading, progress))
        status?.let { Text(it) }
    }
}
