package io.bitcraftmap.ru.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.bitcraftmap.ru.BitCraftApp
import io.bitcraftmap.ru.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = BitCraftApp::class, qualifiers = "w360dp-h800dp-xhdpi")
class CatalogScrollTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun catalogListIsVisibleAndScrollableOnPhoneScreen() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.activity.let { activity ->
                (activity.application as BitCraftApp).container.repository.resources.isNotEmpty() ||
                    (activity.application as BitCraftApp).container.repository.claims.isNotEmpty()
            }
        }
        composeRule.onNodeWithText("Справочник").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag("catalog_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("catalog_list").assertIsDisplayed()
        val visibleCards = composeRule.onAllNodesWithTag("catalog_card").fetchSemanticsNodes()
        assertTrue("На экране 360x800 должны быть видны карточки справочника", visibleCards.isNotEmpty())
        composeRule.onNodeWithTag("catalog_list").performScrollToIndex(8)
        composeRule.onAllNodes(hasTestTag("catalog_card")).fetchSemanticsNodes().also {
            assertTrue(it.isNotEmpty())
        }
    }
}
