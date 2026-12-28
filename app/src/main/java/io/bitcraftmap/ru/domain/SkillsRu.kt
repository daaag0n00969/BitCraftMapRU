package io.bitcraftmap.ru.domain

object SkillsRu {
    val NAMES = mapOf(
        2 to "Лесное дело",
        3 to "Плотницкое дело",
        4 to "Каменная кладка",
        5 to "Горное дело",
        6 to "Кузнечное дело",
        7 to "Учёность",
        8 to "Кожевничество",
        9 to "Охота",
        10 to "Портняжное дело",
        11 to "Фермерство",
        12 to "Рыбалка",
        13 to "Кулинария",
        14 to "Собирательство",
        15 to "Строительство",
        17 to "Приручение",
        18 to "Истребление",
        19 to "Торговля",
        21 to "Мореплавание",
    )

    fun name(id: Int, english: String?, dictionary: RuDictionary): String {
        NAMES[id]?.let { return it }
        if (!english.isNullOrBlank()) return dictionary.translate(english)
        return "Навык $id"
    }
}
