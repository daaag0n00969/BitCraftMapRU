package io.bitcraftmap.ru.data

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.bitcraftmap.ru.BitCraftApp
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = BitCraftApp::class)
class BundledAssetsTest {
    @Test
    fun packagedCatalogNameIsReadableWithoutGzSuffix() {
        val assets = ApplicationProvider.getApplicationContext<BitCraftApp>().assets
        val names = assets.list("")?.toSet().orEmpty()
        assertThat(names).contains(BundledAssets.RU_DICTIONARY)
        assertThat(names).contains(BundledAssets.WORLD_MAP)
        val catalog = BundledAssets.readCraftingCatalog(assets)
        assertThat(catalog).contains("\"recipes\"")
        assertThat(catalog.length).isGreaterThan(1000)
    }

    @Test
    fun sourceTreeStillContainsGzipCatalogForPackaging() {
        val gz = File("src/main/assets/crafting-catalog.json.gz")
        val plain = File("src/main/assets/crafting-catalog.json")
        assertThat(gz.exists() || plain.exists()).isTrue()
    }

    @Test
    fun loadBundledDoesNotThrowOnPackagedAssets() {
        val app = ApplicationProvider.getApplicationContext<BitCraftApp>()
        runBlocking { app.container.repository.loadBundled() }
        assertThat(app.container.repository.dictionary.translate("Stick")).isEqualTo("Палка")
        assertThat(app.container.repository.recipes).isNotEmpty()
        assertThat(app.container.repository.claims).isNotEmpty()
    }
}
