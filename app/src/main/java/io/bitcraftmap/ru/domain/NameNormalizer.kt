package io.bitcraftmap.ru.domain

object NameNormalizer {
    private val SPACES = Regex("\\s+")

    fun normalize(value: String): String = value.trim().replace(SPACES, " ")
}
