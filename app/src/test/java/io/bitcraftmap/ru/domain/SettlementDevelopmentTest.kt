package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import io.bitcraftmap.ru.data.JsonParsers
import org.junit.Test

class SettlementDevelopmentTest {
    private val research = JsonParsers.parseClaimResearch(
        """
        {"path":"township","technologies":[
          {"id":"500","name":"Tier 5","tier":5,"techType":"tier_upgrade","isResearched":true,"requirements":[],"suppliesCost":"0","items":[]},
          {"id":"50","name":"Tier 5 Township","tier":5,"techType":"settlement","isResearched":true,"requirements":["500"],"suppliesCost":"9000","items":[]},
          {"id":"600","name":"Tier 6","tier":6,"techType":"tier_upgrade","isResearched":true,"requirements":["500"],"suppliesCost":"3750","items":[]},
          {"id":"60","name":"Tier 6 Township","tier":6,"techType":"settlement","isResearched":false,"requirements":["600","50"],"suppliesCost":"11250","input":[{"item_id":828972621,"quantity":5625,"item_type":"item"},{"item_id":1837081278,"quantity":70,"item_type":"item"}],"items":[{"itemId":828972621,"name":"Hexite Energy","quantity":5625},{"itemId":1837081278,"name":"Advanced Settlement Research","quantity":70}]},
          {"id":"61","name":"Tier 6 Carpentry","tier":6,"techType":"carpentry","isResearched":false,"requirements":["600"],"suppliesCost":"1250","items":[]},
          {"id":"700","name":"Tier 7","tier":7,"techType":"tier_upgrade","isResearched":false,"requirements":["600"],"suppliesCost":"0","items":[]},
          {"id":"70","name":"Tier 7 Township","tier":7,"techType":"settlement","isResearched":false,"requirements":["700","60"],"suppliesCost":"13500","items":[]}
        ]}
        """.trimIndent(),
    )

    @Test
    fun defaultsToNextTownshipAndKeepsOnlyUnresearchedPrerequisites() {
        assertThat(SettlementDevelopment.currentTier(5, research)).isEqualTo(5)
        assertThat(SettlementDevelopment.resolveTarget(5, null, research)).isEqualTo(6)
        assertThat(SettlementDevelopment.selectableTiers(5, research)).containsExactly(6, 7).inOrder()

        val tier6 = SettlementDevelopment.unresearchedChain(research, 6)
        assertThat(tier6.map { it.name }).containsExactly("Tier 6 Township")
        assertThat(tier6.single().suppliesCost).isEqualTo(11250)
        assertThat(tier6.single().needs.map { it.quantity }).containsExactly(5625, 70)

        val tier7 = SettlementDevelopment.unresearchedChain(research, 7)
        assertThat(tier7.map { it.name }).containsExactly("Tier 6 Township", "Tier 7", "Tier 7 Township").inOrder()
        assertThat(tier7.none { it.researched }).isTrue()
        assertThat(tier7.none { it.techType == "carpentry" }).isTrue()
    }

    @Test
    fun savedGoalOutsideAvailableRangeFallsBackToNextTier() {
        assertThat(SettlementDevelopment.resolveTarget(5, 7, research)).isEqualTo(7)
        assertThat(SettlementDevelopment.resolveTarget(5, 4, research)).isEqualTo(6)
        assertThat(SettlementDevelopment.goalTitle(SettlementDevelopment.goalTech(research, 6)) { name ->
            if (name == "Tier 6 Township") "Посёлок (тир 6)" else name
        }).isEqualTo("Посёлок (тир 6)")
    }
}
