package io.bitcraftmap.ru.domain

/**
 * Композиционный перевод узлов ресурсов: префикс + материал + тип узла.
 * Точные ключи словаря имеют приоритет; этот переводчик закрывает имена вроде
 * `Ferralith Vein`, которых нет в `ru.json`.
 */
object ResourceNameTranslator {
    private enum class Gender { M, F, N, P }

    private data class Forms(val m: String, val f: String, val n: String, val p: String) {
        fun of(gender: Gender): String = when (gender) {
            Gender.M -> m
            Gender.F -> f
            Gender.N -> n
            Gender.P -> p
        }
    }

    private data class Noun(val ru: String, val gender: Gender)

    private val STANDALONE = mapOf(
        "sticks" to "Ветки",
        "rocks" to "Камни",
        "boulders" to "Валуны",
        "boulder" to "Валун",
        "rock" to "Камень",
    )

    private val PREFIXES = mapOf(
        "rich" to Forms("Богатый", "Богатая", "Богатое", "Богатые"),
        "ancient" to Forms("Древний", "Древняя", "Древнее", "Древние"),
        "rare" to Forms("Редкий", "Редкая", "Редкое", "Редкие"),
        "large" to Forms("Большой", "Большая", "Большое", "Большие"),
        "small" to Forms("Малый", "Малая", "Малое", "Малые"),
        "medium" to Forms("Средний", "Средняя", "Среднее", "Средние"),
        "wild" to Forms("Дикий", "Дикая", "Дикое", "Дикие"),
        "rough" to Forms("Грубый", "Грубая", "Грубое", "Грубые"),
        "simple" to Forms("Простой", "Простая", "Простое", "Простые"),
        "sturdy" to Forms("Прочный", "Прочная", "Прочное", "Прочные"),
        "fine" to Forms("Тонкий", "Тонкая", "Тонкое", "Тонкие"),
        "exquisite" to Forms("Изысканный", "Изысканная", "Изысканное", "Изысканные"),
        "peerless" to Forms("Безупречный", "Безупречная", "Безупречное", "Безупречные"),
        "ornate" to Forms("Украшенный", "Украшенная", "Украшенное", "Украшенные"),
        "pristine" to Forms("Безупречный", "Безупречная", "Безупречное", "Безупречные"),
        "flawless" to Forms("Идеальный", "Идеальная", "Идеальное", "Идеальные"),
        "magnificent" to Forms("Великолепный", "Великолепная", "Великолепное", "Великолепные"),
        "depleted" to Forms("Истощённый", "Истощённая", "Истощённое", "Истощённые"),
    )

    private val MATERIALS = mapOf(
        "ferralith" to Forms("Ферралитовый", "Ферралитовая", "Ферралитовое", "Ферралитовые"),
        "pyrelite" to Forms("Пирелитовый", "Пирелитовая", "Пирелитовое", "Пирелитовые"),
        "emarium" to Forms("Эмариевый", "Эмариевая", "Эмариевое", "Эмариевые"),
        "elenvar" to Forms("Эленваровый", "Эленваровая", "Эленваровое", "Эленваровые"),
        "luminite" to Forms("Люминитовый", "Люминитовая", "Люминитовое", "Люминитовые"),
        "rathium" to Forms("Ратиевый", "Ратиевая", "Ратиевое", "Ратиевые"),
        "aurumite" to Forms("Аурумитовый", "Аурумитовая", "Аурумитовое", "Аурумитовые"),
        "celestium" to Forms("Целестиевый", "Целестиевая", "Целестиевое", "Целестиевые"),
        "umbracite" to Forms("Умбрацитовый", "Умбрацитовая", "Умбрацитовое", "Умбрацитовые"),
        "astralite" to Forms("Астралитовый", "Астралитовая", "Астралитовое", "Астралитовые"),
        "copper" to Forms("Медный", "Медная", "Медное", "Медные"),
        "iron" to Forms("Железный", "Железная", "Железное", "Железные"),
        "tin" to Forms("Оловянный", "Оловянная", "Оловянное", "Оловянные"),
        "silver" to Forms("Серебряный", "Серебряная", "Серебряное", "Серебряные"),
        "gold" to Forms("Золотой", "Золотая", "Золотое", "Золотые"),
        "argent" to Forms("Аргентовый", "Аргентовая", "Аргентовое", "Аргентовые"),
        "clay" to Forms("Глиняный", "Глиняная", "Глиняное", "Глиняные"),
        "sand" to Forms("Песчаный", "Песчаная", "Песчаное", "Песчаные"),
        "stone" to Forms("Каменный", "Каменная", "Каменное", "Каменные"),
        "flint" to Forms("Кремнёвый", "Кремнёвая", "Кремнёвое", "Кремнёвые"),
        "pebble" to Forms("Галечный", "Галечная", "Галечное", "Галечные"),
        "limestone" to Forms("Известняковый", "Известняковая", "Известняковое", "Известняковые"),
        "granite" to Forms("Гранитный", "Гранитная", "Гранитное", "Гранитные"),
        "marble" to Forms("Мраморный", "Мраморная", "Мраморное", "Мраморные"),
        "salt" to Forms("Соляной", "Соляная", "Соляное", "Соляные"),
        "coal" to Forms("Угольный", "Угольная", "Угольное", "Угольные"),
        "shale" to Forms("Сланцевый", "Сланцевая", "Сланцевое", "Сланцевые"),
        "sandstone" to Forms("Песчаниковый", "Песчаниковая", "Песчаниковое", "Песчаниковые"),
        "basalt" to Forms("Базальтовый", "Базальтовая", "Базальтовое", "Базальтовые"),
        "diorite" to Forms("Диоритовый", "Диоритовая", "Диоритовое", "Диоритовые"),
        "carnotite" to Forms("Карнотитовый", "Карнотитовая", "Карнотитовое", "Карнотитовые"),
    )

    private val NODES = mapOf(
        "vein" to Noun("жила", Gender.F),
        "outcrop" to Noun("выход породы", Gender.M),
        "deposit" to Noun("месторождение", Gender.N),
        "cluster" to Noun("скопление", Gender.N),
        "node" to Noun("узел", Gender.M),
        "mine" to Noun("шахта", Gender.F),
        "cave" to Noun("пещера", Gender.F),
        "cavern" to Noun("пещера", Gender.F),
        "quarry" to Noun("карьер", Gender.M),
        "pit" to Noun("яма", Gender.F),
        "tree" to Noun("дерево", Gender.N),
        "sapling" to Noun("саженец", Gender.M),
        "log" to Noun("бревно", Gender.N),
        "stump" to Noun("пень", Gender.M),
        "bush" to Noun("куст", Gender.M),
        "shrub" to Noun("кустарник", Gender.M),
        "patch" to Noun("заросли", Gender.P),
        "herb" to Noun("трава", Gender.F),
        "flower" to Noun("цветок", Gender.M),
        "mushroom" to Noun("гриб", Gender.M),
        "reed" to Noun("тростник", Gender.M),
        "fiber" to Noun("волокно", Gender.N),
        "berry" to Noun("ягоды", Gender.P),
        "fish" to Noun("рыба", Gender.F),
        "shoal" to Noun("косяк рыбы", Gender.M),
        "school" to Noun("косяк", Gender.M),
        "pond" to Noun("пруд", Gender.M),
        "nest" to Noun("гнездо", Gender.N),
        "den" to Noun("логово", Gender.N),
        "burrow" to Noun("нора", Gender.F),
        "sticks" to Noun("ветки", Gender.P),
        "rocks" to Noun("камни", Gender.P),
        "boulders" to Noun("валуны", Gender.P),
    )

    private val SUFFIXES = mapOf(
        "interior" to Forms("внутренний", "внутренняя", "внутреннее", "внутренние"),
        "depleted" to Forms("истощённый", "истощённая", "истощённое", "истощённые"),
    )

    fun translate(english: String): String? {
        val raw = NameNormalizer.normalize(english)
        if (raw.isEmpty()) return null
        STANDALONE[raw.lowercase()]?.let { return it }

        val tokens = raw.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null

        val prefixes = mutableListOf<Forms>()
        val materials = mutableListOf<Forms>()
        var noun: Noun? = null
        val suffixes = mutableListOf<Forms>()
        var index = 0
        while (index < tokens.size) {
            val key = tokens[index].lowercase().trim(',', '.', '(', ')')
            when {
                noun == null && PREFIXES.containsKey(key) && materials.isEmpty() -> prefixes += PREFIXES.getValue(key)
                noun == null && MATERIALS.containsKey(key) -> materials += MATERIALS.getValue(key)
                noun == null && NODES.containsKey(key) -> noun = NODES.getValue(key)
                noun != null && SUFFIXES.containsKey(key) -> suffixes += SUFFIXES.getValue(key)
                else -> return null
            }
            index++
        }
        val head = noun ?: return null
        val parts = mutableListOf<String>()
        prefixes.forEach { parts += it.of(head.gender) }
        materials.forEach { parts += it.of(head.gender) }
        parts += head.ru
        suffixes.forEach { parts += it.of(head.gender) }
        val joined = parts.mapIndexed { i, part ->
            if (i == 0) part.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
            else part.replaceFirstChar { ch -> ch.lowercase() }
        }.joinToString(" ")
        return joined
    }
}
