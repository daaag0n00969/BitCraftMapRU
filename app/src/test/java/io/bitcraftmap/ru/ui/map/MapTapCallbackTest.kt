package io.bitcraftmap.ru.ui.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import io.bitcraftmap.ru.BitCraftApp
import io.bitcraftmap.ru.data.BitCraftHttp
import io.bitcraftmap.ru.data.MapPoi
import io.bitcraftmap.ru.data.PoiKind
import io.bitcraftmap.ru.data.TileCache
import io.bitcraftmap.ru.domain.MapHitTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = BitCraftApp::class, qualifiers = "w360dp-h800dp-xhdpi")
class MapTapCallbackTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tapUsesCavesAddedAfterTheFirstTouch() {
        val app = ApplicationProvider.getApplicationContext<BitCraftApp>()
        val tiles = TileCache(BitCraftHttp(app.cacheDir), app.cacheDir)
        val caves = mutableStateOf(emptyList<MapPoi>())
        var hit by mutableStateOf("нет")
        val cave = MapPoi("cave-1", "Large Luminite Cave", 19200.0, 19200.0, PoiKind.CAVE, tier = 5, size = 2)

        composeRule.setContent {
            val camera = remember {
                MapCamera(initialX = 19200.0, initialZ = 19200.0, initialZoom = -1.2)
            }
            Box(Modifier.fillMaxSize()) {
                MapCanvas(
                    camera = camera,
                    tiles = tiles,
                    layers = MapLayers(
                        claims = emptyList(),
                        empires = emptyList(),
                        caves = caves.value,
                        timers = emptyList(),
                        towers = emptyList(),
                        biomes = emptyList(),
                        bookmarks = emptyList(),
                        showBiomes = false,
                        showClaims = false,
                        showEmpires = false,
                        showCaves = true,
                        showTimers = false,
                        showBookmarks = false,
                        showRoads = false,
                        gameBase = false,
                        selectedRegionId = null,
                    ),
                    onTapGame = run {
                        val visible = caves.value
                        ;{ _, _, offset ->
                            val target = visible.singleOrNull()
                            hit = if (target == null) {
                                "нет"
                            } else {
                                val point = camera.gameToScreen(target.x, target.z)
                                if (hypot(point.x - offset.x, point.y - offset.y) <= 80f) target.id else "мимо"
                            }
                        }
                    },
                )
                Text(hit, Modifier.testTag("map_hit"))
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("map_canvas").performTouchInput { click(center) }
        composeRule.waitForIdle()
        assertEquals("нет", hit)

        caves.value = listOf(cave)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("map_canvas").performTouchInput { click(center) }
        composeRule.waitForIdle()
        assertEquals("cave-1", hit)
        assertEquals("Большая", MapHitTest.caveSizeLabel(cave.size))
    }
}
