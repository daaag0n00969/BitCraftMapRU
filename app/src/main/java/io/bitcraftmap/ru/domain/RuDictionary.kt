package io.bitcraftmap.ru.domain

class RuDictionary(entries: Map<String, String>) {
    private val entries = entries.entries.associate { NameNormalizer.normalize(it.key) to it.value }
    private val lower = this.entries.entries.associate { it.key.lowercase() to it.value }

    fun translate(english: String): String {
        if (english.isBlank()) return english
        val normalized = NameNormalizer.normalize(english)
        lookup(normalized)?.let { return it }
        ResourceNameTranslator.translate(normalized)?.let { return it }
        ExtraNameTranslations.lookup(normalized)?.let { return it }
        pluralCandidates(normalized).forEach { candidate ->
            lookup(candidate)?.let { return it }
            ResourceNameTranslator.translate(candidate)?.let { return it }
            ExtraNameTranslations.lookup(candidate)?.let { return it }
        }
        return english
    }

    fun hasTranslation(english: String): Boolean {
        val translated = translate(english)
        return translated != english && translated != NameNormalizer.normalize(english)
    }

    fun englishKeysMatchingRussian(query: String): List<String> {
        val q = NameNormalizer.normalize(query)
        if (q.length < 2) return emptyList()
        val fromDictionary = entries.entries
            .filter { it.value.contains(q, ignoreCase = true) }
            .map { it.key }
        return (fromDictionary + ExtraNameTranslations.keysMatchingRussian(q)).distinct()
    }

    private fun lookup(english: String): String? {
        entries[english]?.let { return it }
        lower[english.lowercase()]?.let { return it }
        TAGS[english]?.let { return it }
        TAGS_LOWER[english.lowercase()]?.let { return it }
        return null
    }

    private fun pluralCandidates(english: String): List<String> {
        val value = NameNormalizer.normalize(english)
        val out = mutableListOf<String>()
        if (value.endsWith("ies") && value.length > 3) out += value.dropLast(3) + "y"
        if (value.endsWith("ses") && value.length > 3) out += value.dropLast(2)
        if (value.endsWith("s") && !value.endsWith("ss") && value.length > 1) out += value.dropLast(1)
        if (!value.endsWith("s")) out += value + "s"
        return out
    }

    fun searchBlob(english: String): String {
        val ru = translate(english)
        return if (ru == english) english else "$ru $english"
    }

    companion object {
        val TAGS = mapOf(
            "Ancient Loot" to "Древняя добыча",
            "Baitfish" to "Наживка",
            "Bait Fish" to "Наживка",
            "Berry" to "Ягоды",
            "Clay" to "Глина",
            "Fiber Plant" to "Волокнистое растение",
            "Flower" to "Цветы",
            "Ore Vein" to "Рудная жила",
            "Tree" to "Дерево",
            "Hexite Meteor" to "Гекситовый метеорит",
            "Monster Den" to "Логово монстров",
            "Huntable Animal" to "Охотничье животное",
            "Stick" to "Палки",
            "Wood Logs" to "Брёвна",
            "Fruit" to "Фрукты",
            "Fruit Tree" to "Фруктовое дерево",
            "Mushroom" to "Грибы",
            "Lake Fish School" to "Озёрный косяк",
            "Ocean Fish School" to "Океанический косяк",
            "Lake Fish" to "Озёрная рыба",
            "Ocean Fish" to "Океаническая рыба",
            "Metal Outcrop" to "Металлический выход",
            "Hardened Ore Node" to "Закалённая руда",
            "Hexite" to "Гексит",
            "Den" to "Логово",
            "Carpentry" to "Столярное дело",
            "Mining" to "Горное дело",
            "Forestry" to "Лесничество",
            "Smithing" to "Кузнечное дело",
            "Tailoring" to "Портняжное дело",
            "Leatherworking" to "Кожевничество",
            "Masonry" to "Каменное дело",
            "Cooking" to "Кулинария",
            "Farming" to "Фермерство",
            "Fishing" to "Рыбалка",
            "Hunting" to "Охота",
            "Foraging" to "Собирательство",
            "Scholar" to "Учёность",
            "ANY" to "Любая",
        )
        private val TAGS_LOWER = TAGS.entries.associate { it.key.lowercase() to it.value }
    }
}
