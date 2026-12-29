package io.bitcraftmap.ru.domain

import io.bitcraftmap.ru.data.ClaimInventories
import io.bitcraftmap.ru.data.ClaimResearch
import io.bitcraftmap.ru.data.ClaimResearchTech
import io.bitcraftmap.ru.data.RecipeEntry
import io.bitcraftmap.ru.data.ResearchNeed

data class DevelopmentMaterial(
    val key: String,
    val name: String,
    val quantity: Int,
)

data class DevelopmentPlan(
    val currentTier: Int,
    val targetTier: Int,
    val selectableTiers: List<Int>,
    val goal: ClaimResearchTech?,
    val goalTitle: String,
    val chain: List<ClaimResearchTech>,
    val supplies: Int,
    val needs: List<ResearchNeed>,
    val coveragePercent: Double?,
    val ready: Int,
    val readyTotal: Int,
    val gather: List<DevelopmentMaterial>,
)

object SettlementDevelopment {
    private val recovery = Regex("unpack|recycle|salvage|disassemble|dismantle|split", RegexOption.IGNORE_CASE)

    fun pathType(path: String?): String =
        if (path.equals("homestead", ignoreCase = true)) "homestead" else "settlement"

    fun currentTier(claimTier: Int?, research: ClaimResearch?): Int {
        val path = pathType(research?.path)
        val researchedStage = research?.technologies
            ?.filter { it.researched && it.techType == path }
            ?.maxOfOrNull { it.tier }
            ?: 0
        return maxOf(claimTier ?: 0, researchedStage).coerceAtLeast(1)
    }

    fun selectableTiers(currentTier: Int, research: ClaimResearch?): List<Int> {
        val path = pathType(research?.path)
        val maxTier = research?.technologies
            ?.filter { it.techType == path && it.tier > currentTier }
            ?.maxOfOrNull { it.tier }
            ?: 10
        if (currentTier >= maxTier) return emptyList()
        return ((currentTier + 1)..maxTier).toList()
    }

    fun resolveTarget(currentTier: Int, savedTier: Int?, research: ClaimResearch?): Int? {
        val options = selectableTiers(currentTier, research)
        if (options.isEmpty()) return null
        return savedTier?.takeIf { it in options } ?: options.first()
    }

    fun goalTech(research: ClaimResearch?, targetTier: Int): ClaimResearchTech? {
        val path = pathType(research?.path)
        val techs = research?.technologies.orEmpty()
        return techs.find { it.techType == path && it.tier == targetTier }
            ?: techs.find { it.name.equals("Tier $targetTier ${path.replaceFirstChar { ch -> ch.uppercase() }}", ignoreCase = true) }
    }

    fun unresearchedChain(research: ClaimResearch?, targetTier: Int): List<ClaimResearchTech> {
        val goal = goalTech(research, targetTier) ?: return emptyList()
        val byId = research?.technologies.orEmpty().associateBy { it.id }
        val ordered = mutableListOf<ClaimResearchTech>()
        val visiting = mutableSetOf<String>()
        val visited = mutableSetOf<String>()
        fun visit(id: String) {
            if (!visited.add(id) || !visiting.add(id)) return
            val tech = byId[id] ?: return
            tech.requirements.forEach(::visit)
            visiting.remove(id)
            if (!tech.researched) ordered += tech
        }
        visit(goal.id)
        return ordered.sortedWith(compareBy({ it.tier }, { it.name }))
    }

    fun goalTitle(tech: ClaimResearchTech?, translate: (String) -> String): String {
        if (tech == null) return "нет открытой цели"
        val translated = translate(tech.name)
        return if (translated != tech.name) translated else "${tech.name} (тир ${tech.tier})"
    }

    fun plan(
        claimTier: Int?,
        research: ClaimResearch?,
        savedTier: Int?,
        inventories: ClaimInventories?,
        recipes: List<RecipeEntry>,
        names: Map<String, String>,
        professions: Map<String, String>,
        translate: (String) -> String,
    ): DevelopmentPlan {
        val current = currentTier(claimTier, research)
        val target = resolveTarget(current, savedTier, research) ?: current
        val goal = goalTech(research, target)
        val chain = if (goal == null) emptyList() else unresearchedChain(research, target)
        val needs = mergeNeeds(chain, names)
        val stock = stockMap(inventories, names)
        val materials = materialPlan(needs, stock, recipes, names, professions)
        return DevelopmentPlan(
            currentTier = current,
            targetTier = target,
            selectableTiers = selectableTiers(current, research),
            goal = goal,
            goalTitle = goalTitle(goal, translate),
            chain = chain,
            supplies = chain.sumOf { it.suppliesCost },
            needs = needs,
            coveragePercent = materials?.coveragePercent,
            ready = needs.count { need -> (stock[need.key ?: need.name] ?: 0) >= need.quantity },
            readyTotal = needs.size,
            gather = materials?.gather.orEmpty(),
        )
    }

    private fun mergeNeeds(chain: List<ClaimResearchTech>, names: Map<String, String>): List<ResearchNeed> {
        val merged = linkedMapOf<String, ResearchNeed>()
        chain.forEach { tech ->
            val rows = tech.needs.ifEmpty { tech.items.map { ResearchNeed(null, it.first, it.second) } }
            rows.forEach { need ->
                val key = need.key ?: names.entries.firstOrNull { it.value.equals(need.name, ignoreCase = true) }?.key ?: need.name
                val prev = merged[key]
                val label = names[key] ?: need.name.takeIf { it.isNotBlank() && it != key.substringAfter(':') } ?: names[key] ?: need.name
                merged[key] = ResearchNeed(key, label, (prev?.quantity ?: 0) + need.quantity)
            }
        }
        return merged.values.toList()
    }

    private fun stockMap(inventories: ClaimInventories?, names: Map<String, String>): Map<String, Int> {
        val stock = mutableMapOf<String, Int>()
        inventories?.summary.orEmpty().forEach { stack ->
            val prefix = if (stack.itemType.equals("cargo", true)) "cargo" else "item"
            val key = "$prefix:${stack.itemId}"
            stock[key] = (stock[key] ?: 0) + stack.quantity
            stock[stack.name] = (stock[stack.name] ?: 0) + stack.quantity
        }
        names.forEach { (key, name) ->
            if (key !in stock) stock[name]?.let { stock[key] = it }
        }
        return stock
    }

    private data class MaterialResult(
        val coveragePercent: Double,
        val gather: List<DevelopmentMaterial>,
    )

    private fun materialPlan(
        needs: List<ResearchNeed>,
        stock: Map<String, Int>,
        recipes: List<RecipeEntry>,
        names: Map<String, String>,
        professions: Map<String, String>,
    ): MaterialResult? {
        if (needs.isEmpty()) return MaterialResult(100.0, emptyList())
        val byOutput = recipes.groupBy { recipe -> recipe.outputs.keys.firstOrNull().orEmpty() }
        val graph = linkedMapOf<String, Node>()
        val order = mutableListOf<String>()
        fun visit(key: String, depth: Int) {
            if (graph.containsKey(key) || depth > 100) return
            val recipe = preferredRecipe(key, byOutput, professions)
            graph[key] = Node(key, recipe)
            recipe?.inputs?.keys?.forEach { visit(it, depth + 1) }
            order += key
        }
        needs.forEach { need -> visit(need.key ?: need.name, 0) }
        needs.forEach { need ->
            val key = need.key ?: need.name
            graph.getOrPut(key) { Node(key, null) }.needed += need.quantity
        }
        order.asReversed().forEach { key ->
            val node = graph[key] ?: return@forEach
            val heldName = names[key]?.let { stock[it] } ?: 0
            node.held = minOf(node.needed, stock[key] ?: heldName)
            node.missing = node.needed - node.held
            val recipe = node.recipe ?: return@forEach
            if (node.missing <= 0) return@forEach
            val output = recipe.outputs[key]?.coerceAtLeast(1) ?: 1
            node.batches = (node.missing + output - 1) / output
            recipe.inputs.forEach { (child, qty) ->
                graph[child]?.let { it.needed += node.batches * qty }
            }
        }
        order.forEach { key ->
            val node = graph[key] ?: return@forEach
            val inputs = node.recipe?.inputs.orEmpty()
            val available = if (node.needed <= 0) 1.0 else node.held.toDouble() / node.needed
            val material = if (inputs.isEmpty()) 0.0 else inputs.keys.map { graph[it]?.coverage ?: 0.0 }.average()
            node.coverage = if (node.needed <= 0) 1.0 else minOf(1.0, available + (1.0 - available) * material)
        }
        val coverage = needs.map { need ->
            graph[need.key ?: need.name]?.coverage ?: 0.0
        }.average() * 100.0
        val gather = graph.values
            .filter { it.needed > 0 && it.recipe == null && it.missing > 0 }
            .map { DevelopmentMaterial(it.key, names[it.key] ?: it.key, it.missing) }
            .sortedByDescending { it.quantity }
        return MaterialResult(coverage, gather)
    }

    private fun preferredRecipe(
        key: String,
        byOutput: Map<String, List<RecipeEntry>>,
        professions: Map<String, String>,
    ): RecipeEntry? {
        if (!professions[key].isNullOrBlank()) return null
        return byOutput[key].orEmpty()
            .filter { !recovery.containsMatchIn(it.name) }
            .minWithOrNull(
                compareBy<RecipeEntry> { it.level }
                    .thenBy { if ((it.id.toIntOrNull() ?: Int.MAX_VALUE) < 1_000_000) 0 else 1 }
                    .thenBy { if (it.name.startsWith("Fill ")) 0 else 1 }
                    .thenBy { it.inputs.size }
                    .thenBy { it.id.toIntOrNull() ?: Int.MAX_VALUE },
            )
    }

    private class Node(
        val key: String,
        val recipe: RecipeEntry?,
        var needed: Int = 0,
        var held: Int = 0,
        var missing: Int = 0,
        var batches: Int = 0,
        var coverage: Double = 0.0,
    )
}
