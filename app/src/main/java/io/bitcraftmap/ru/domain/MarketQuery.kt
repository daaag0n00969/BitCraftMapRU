package io.bitcraftmap.ru.domain

object MarketQuery {
    private val RU_HINTS = listOf(
        "руд" to "ore",
        "слит" to "ingot",
        "мед" to "copper",
        "желез" to "iron",
        "золот" to "auric",
        "серебр" to "argent",
        "угол" to "coal",
        "камн" to "stone",
        "дерев" to "wood",
        "бревн" to "log",
        "ткан" to "cloth",
        "кож" to "leather",
        "рыб" to "fish",
        "мяс" to "meat",
    )

    fun isRussian(query: String): Boolean =
        query.any { it in '\u0400'..'\u04FF' }

    fun englishSearchTerms(
        query: String,
        dictionary: RuDictionary,
        extraEnglishNames: List<String> = emptyList(),
    ): List<String> {
        val q = NameNormalizer.normalize(query)
        if (q.length < 2) return emptyList()
        if (!isRussian(q)) return listOf(q)

        val terms = linkedSetOf<String>()
        RU_HINTS.filter { q.contains(it.first, ignoreCase = true) }.forEach { terms += it.second }

        val matchedKeys = (dictionary.englishKeysMatchingRussian(q) + extraEnglishNames.filter { name ->
            dictionary.translate(name).contains(q, ignoreCase = true) || name.contains(q, ignoreCase = true)
        }).distinct()

        matchedKeys
            .flatMap { it.split(' ', '-', '/') }
            .map { it.trim() }
            .filter { it.length >= 3 && it.all { ch -> ch.isLetter() } }
            .groupingBy { it.lowercase() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(4)
            .forEach { terms += it.key }

        matchedKeys.take(4).forEach { terms += it }
        if (terms.isEmpty()) terms += q
        return terms.take(6)
    }
}
