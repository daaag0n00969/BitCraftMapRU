package io.bitcraftmap.ru.domain

import io.bitcraftmap.ru.data.RecipeEntry

data class CraftNeed(
    val key: String,
    val name: String,
    val quantity: Int,
)

data class CraftNode(
    val key: String,
    val name: String,
    val quantity: Int,
    val recipeId: String?,
    val children: List<CraftNode>,
)

data class CraftPlan(
    val tree: CraftNode,
    val gather: List<CraftNeed>,
)

object CraftCalculator {
    fun plan(
        outputKey: String,
        quantity: Int,
        recipes: List<RecipeEntry>,
        names: Map<String, String>,
        stock: Map<String, Int> = emptyMap(),
        useStock: Boolean = false,
        preferredRecipeIds: Map<String, String> = emptyMap(),
    ): CraftPlan {
        val byOutput = recipes.groupBy { recipe -> recipe.outputs.keys.firstOrNull().orEmpty() }
        val remainingStock = stock.toMutableMap()
        fun node(key: String, qty: Int, depth: Int): CraftNode {
            val name = names[key] ?: key
            if (depth > 8) return CraftNode(key, name, qty, null, emptyList())
            val options = byOutput[key].orEmpty()
            val recipe = preferredRecipeIds[key]?.let { id -> options.find { it.id == id } } ?: options.firstOrNull()
            if (recipe == null) return CraftNode(key, name, qty, null, emptyList())
            val produced = recipe.outputs[key]?.coerceAtLeast(1) ?: 1
            val crafts = (qty + produced - 1) / produced
            val children = recipe.inputs.map { (input, amount) ->
                node(input, amount * crafts, depth + 1)
            }
            return CraftNode(key, name, qty, recipe.id, children)
        }
        val tree = node(outputKey, quantity.coerceAtLeast(1), 0)
        val gather = linkedMapOf<String, Int>()
        fun collect(current: CraftNode) {
            if (current.children.isEmpty()) {
                gather[current.key] = (gather[current.key] ?: 0) + current.quantity
            } else {
                current.children.forEach(::collect)
            }
        }
        collect(tree)
        val needs = gather.map { (key, qty) ->
            val have = if (useStock) remainingStock[key] ?: 0 else 0
            val missing = (qty - have).coerceAtLeast(0)
            if (useStock) remainingStock[key] = (have - qty).coerceAtLeast(0)
            CraftNeed(key, names[key] ?: key, missing)
        }.filter { it.quantity > 0 }
        return CraftPlan(tree, needs)
    }
}
