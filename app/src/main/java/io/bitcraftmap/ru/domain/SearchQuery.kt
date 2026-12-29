package io.bitcraftmap.ru.domain

object SearchQuery {
    private val COORD = Regex(
        """^\s*(?:x\s*[:=]?\s*)?(-?\d+(?:\.\d+)?)\s*[,;\s]\s*(?:z\s*[:=]?\s*)?(-?\d+(?:\.\d+)?)\s*$""",
        RegexOption.IGNORE_CASE,
    )

    fun parseCoordinates(raw: String): Pair<Double, Double>? {
        val m = COORD.matchEntire(raw.trim()) ?: return null
        val x = m.groupValues[1].toDouble()
        val z = m.groupValues[2].toDouble()
        if (x < -100 || z < -100 || x > PrismProjection.MAP_WIDTH + 100 || z > PrismProjection.MAP_HEIGHT + 100) {
            return null
        }
        return x to z
    }

    fun matches(haystacks: List<String?>, query: String): Boolean {
        val q = NameNormalizer.normalize(query)
        if (q.isEmpty()) return true
        return haystacks.any { haystack ->
            haystack != null && NameNormalizer.normalize(haystack).contains(q, ignoreCase = true)
        }
    }
}
