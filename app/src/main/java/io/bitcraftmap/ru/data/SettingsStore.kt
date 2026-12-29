package io.bitcraftmap.ru.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class MapFilters(
    val biomes: Boolean = true,
    val claims: Boolean = true,
    val empires: Boolean = false,
    val resources: Boolean = false,
    val caves: Boolean = false,
    val roads: Boolean = false,
    val bookmarks: Boolean = true,
    val timers: Boolean = false,
    val gameBase: Boolean = false,
    val resourceTier: Int? = null,
    val caveTier: Int? = null,
    val resourceTag: String? = null,
    val selectedRegionId: Int? = null,
)

class SettingsStore(private val context: Context) {
    val theme: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        runCatching { ThemeMode.valueOf(prefs[THEME] ?: ThemeMode.SYSTEM.name) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val favoriteClaimId: Flow<String?> = context.dataStore.data.map { prefs -> prefs[FAVORITE_CLAIM] }

    fun developmentGoal(claimId: String): Flow<Int?> = context.dataStore.data.map { prefs ->
        prefs[intPreferencesKey("dev_goal_$claimId")]
    }

    val trackedResourceIds: Flow<List<Int>> = context.dataStore.data.map { prefs ->
        prefs[TRACKED_RESOURCES].orEmpty().split(',').mapNotNull { it.toIntOrNull() }
    }

    val filters: Flow<MapFilters> = context.dataStore.data.map { prefs ->
        MapFilters(
            biomes = prefs[BIOMES] ?: true,
            claims = prefs[CLAIMS] ?: true,
            empires = prefs[EMPIRES] ?: false,
            resources = prefs[RESOURCES] ?: false,
            caves = prefs[CAVES] ?: false,
            roads = prefs[ROADS] ?: false,
            bookmarks = prefs[BOOKMARKS] ?: true,
            timers = prefs[TIMERS] ?: false,
            gameBase = prefs[GAME_BASE] ?: false,
            resourceTier = prefs[TIER],
            caveTier = prefs[CAVE_TIER],
            resourceTag = prefs[TAG],
            selectedRegionId = prefs[REGION],
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.dataStore.edit { it[THEME] = mode.name }
    }

    suspend fun setTrackedResourceIds(ids: List<Int>) {
        context.dataStore.edit { prefs ->
            if (ids.isEmpty()) prefs.remove(TRACKED_RESOURCES) else prefs[TRACKED_RESOURCES] = ids.distinct().joinToString(",")
        }
    }

    suspend fun setFavoriteClaim(id: String?) {
        context.dataStore.edit { prefs ->
            if (id.isNullOrBlank()) prefs.remove(FAVORITE_CLAIM) else prefs[FAVORITE_CLAIM] = id
        }
    }

    suspend fun setDevelopmentGoal(claimId: String, tier: Int) {
        context.dataStore.edit { prefs ->
            prefs[intPreferencesKey("dev_goal_$claimId")] = tier
        }
    }

    suspend fun setFilters(filters: MapFilters) {
        context.dataStore.edit { prefs ->
            prefs[BIOMES] = filters.biomes
            prefs[CLAIMS] = filters.claims
            prefs[EMPIRES] = filters.empires
            prefs[RESOURCES] = filters.resources
            prefs[CAVES] = filters.caves
            prefs[ROADS] = filters.roads
            prefs[BOOKMARKS] = filters.bookmarks
            prefs[TIMERS] = filters.timers
            prefs[GAME_BASE] = filters.gameBase
            if (filters.resourceTier == null) prefs.remove(TIER) else prefs[TIER] = filters.resourceTier
            if (filters.caveTier == null) prefs.remove(CAVE_TIER) else prefs[CAVE_TIER] = filters.caveTier
            if (filters.resourceTag == null) prefs.remove(TAG) else prefs[TAG] = filters.resourceTag
            if (filters.selectedRegionId == null) prefs.remove(REGION) else prefs[REGION] = filters.selectedRegionId
        }
    }

    suspend fun resetFilters() {
        setFilters(MapFilters())
    }

    companion object {
        private val THEME = stringPreferencesKey("theme")
        private val FAVORITE_CLAIM = stringPreferencesKey("favorite_claim")
        private val TRACKED_RESOURCES = stringPreferencesKey("tracked_resources")
        private val BIOMES = booleanPreferencesKey("biomes")
        private val CLAIMS = booleanPreferencesKey("claims")
        private val EMPIRES = booleanPreferencesKey("empires")
        private val RESOURCES = booleanPreferencesKey("resources")
        private val CAVES = booleanPreferencesKey("caves")
        private val ROADS = booleanPreferencesKey("roads")
        private val BOOKMARKS = booleanPreferencesKey("bookmarks")
        private val TIMERS = booleanPreferencesKey("timers")
        private val GAME_BASE = booleanPreferencesKey("game_base")
        private val TIER = intPreferencesKey("tier")
        private val CAVE_TIER = intPreferencesKey("cave_tier")
        private val TAG = stringPreferencesKey("tag")
        private val REGION = intPreferencesKey("region")
    }
}
