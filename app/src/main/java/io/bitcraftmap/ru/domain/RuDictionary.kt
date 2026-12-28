package io.bitcraftmap.ru.domain

class RuDictionary(private val entries: Map<String, String>) {
    private val lower = entries.entries.associate { it.key.lowercase() to it.value }

    fun translate(english: String): String {
        if (english.isBlank()) return english
        entries[english]?.let { return it }
        lower[english.lowercase()]?.let { return it }
        TAGS[english]?.let { return it }
        TAGS_LOWER[english.lowercase()]?.let { return it }
        return english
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
