package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RuDictionaryTest {
    private val dictionary = RuDictionary(
        mapOf(
            "Stick" to "Палка",
            "Iron Ore" to "Железная руда",
        ),
    )

    @Test
    fun translatesExactAndPluralResourceNames() {
        assertThat(dictionary.translate("Stick")).isEqualTo("Палка")
        assertThat(dictionary.translate("Iron Ore")).isEqualTo("Железная руда")
        assertThat(dictionary.hasTranslation("Sticks")).isTrue()
    }

    @Test
    fun translatesCompositeResourceNodes() {
        assertThat(dictionary.translate("Ferralith Vein")).isEqualTo("Ферралитовая жила")
        assertThat(dictionary.translate("Rich Ferralith Vein")).isEqualTo("Богатая ферралитовая жила")
        assertThat(dictionary.translate("Sticks")).isEqualTo("Ветки")
        assertThat(dictionary.translate("Ferralith Outcrop")).isEqualTo("Ферралитовый выход породы")
        assertThat(dictionary.translate("Large Luminite Cave")).isEqualTo("Большая люминитовая пещера")
        assertThat(dictionary.translate("Pyrelite Vein")).isEqualTo("Пирелитовая жила")
        assertThat(dictionary.translate("Emarium Vein")).isEqualTo("Эмариевая жила")
        assertThat(dictionary.translate("Elenvar Vein")).isEqualTo("Эленваровая жила")
    }

    @Test
    fun keepsUnknownEnglishName() {
        assertThat(dictionary.translate("Unknown Node")).isEqualTo("Unknown Node")
        assertThat(dictionary.hasTranslation("Unknown Node")).isFalse()
    }

    @Test
    fun doesNotOverrideExistingDictionaryEntries() {
        assertThat(dictionary.translate("Stick")).isEqualTo("Палка")
        assertThat(dictionary.translate("Iron Ore")).isEqualTo("Железная руда")
    }
}
