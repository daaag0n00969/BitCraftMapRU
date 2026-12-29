package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import io.bitcraftmap.ru.data.JsonParsers
import io.bitcraftmap.ru.data.RecipeEntry
import org.junit.Test

class CraftCalculatorTest {
    private val recipes = listOf(
        RecipeEntry("r1", "Доска", "Carpentry", 1, mapOf("item:1" to 2), mapOf("item:2" to 1)),
        RecipeEntry("r2", "Ящик", "Carpentry", 1, mapOf("item:2" to 3), mapOf("item:3" to 1)),
    )
    private val names = mapOf("item:1" to "Бревно", "item:2" to "Доска", "item:3" to "Ящик")

    @Test
    fun expandsRecipeTreeAndSubtractsStock() {
        val plan = CraftCalculator.plan("item:3", 2, recipes, names, mapOf("item:1" to 5), useStock = true)
        assertThat(plan.tree.children).isNotEmpty()
        assertThat(plan.gather.single { it.key == "item:1" }.quantity).isEqualTo(7)
    }

    @Test
    fun parsesNewBitjitaPayloads() {
        val points = JsonParsers.parseResourceLocations(
            """{"locations":[{"location":{"x":12871,"z":25943}}],"count":1}""",
            1,
        )
        assertThat(points.single().x).isEqualTo(12871.0)
        val buildings = JsonParsers.parseClaimBuildings(
            """[{"entityId":"b1","buildingName":"Rough Well","buildingTypeName":"Well","iconAssetName":"x","functions":[{"crafting_slots":12}]}]""",
        )
        assertThat(buildings.single().craftingSlots).isEqualTo(12)
        val research = JsonParsers.parseClaimResearch(
            """{"path":"township","technologies":[{"id":"1","name":"Claim Upgrades","tier":0,"techType":"undefined","isResearched":true,"items":[]}]}""",
        )
        assertThat(research.technologies.single().researched).isTrue()
        val chained = JsonParsers.parseClaimResearch(
            """{"path":"township","technologies":[{"id":"60","name":"Tier 6 Township","tier":6,"techType":"settlement","isResearched":false,"requirements":[600,50],"suppliesCost":"11250","input":[{"item_id":828972621,"quantity":5625,"item_type":"item"}],"items":[{"itemId":828972621,"name":"Hexite Energy","quantity":5625}]}]}""",
        )
        assertThat(chained.technologies.single().requirements).containsExactly("600", "50")
        assertThat(chained.technologies.single().suppliesCost).isEqualTo(11250)
        assertThat(chained.technologies.single().needs.single().key).isEqualTo("item:828972621")
        val crafts = JsonParsers.parsePublicCrafts(
            """{"craftResults":[{"entityId":"c1","buildingEntityId":"b1","buildingName":"Station","recipeId":1,"progress":10,"totalActionsRequired":100,"craftCount":2,"claimEntityId":"claim","isPublic":true,"craftedItem":[{"item_id":5}]}]}""",
            "claim",
        )
        assertThat(crafts.single().progress).isEqualTo(10)
        val listings = JsonParsers.parseMarketListings(
            """{"listings":[{"itemName":"Sticks","quantity":"3","price":"2"}],"claim":{"name":"Town"}}""",
            "sell",
        )
        assertThat(listings.single().itemName).isEqualTo("Sticks")
        val equipment = JsonParsers.parsePlayerEquipment(
            """{"equipment":[{"primary":"head_artifact","item":{"name":"Heart","tier":4}}]}""",
        )
        assertThat(equipment.single().itemName).isEqualTo("Heart")
    }
}
