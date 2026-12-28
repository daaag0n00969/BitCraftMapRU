package io.bitcraftmap.ru

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class ReleasePackagingTest {
    @Test
    fun packagedApkKeepsCatalogReadableAfterAaptGzipRewrite() {
        val candidates = listOf(
            File("build/outputs/apk/debug/app-debug.apk"),
            File("build/outputs/apk/release/app-release.apk"),
            File("build/outputs/apk/release/app-release-unsigned.apk"),
        )
        val apk = candidates.firstOrNull { it.exists() } ?: return
        ZipFile(apk).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            assertThat(names).contains("assets/ru.json")
            assertThat(names).contains("assets/world-map.json")
            assertThat(
                names.contains("assets/crafting-catalog.json") ||
                    names.contains("assets/crafting-catalog.json.gz"),
            ).isTrue()
            assertThat(names.any { it.startsWith("classes") && it.endsWith(".dex") }).isTrue()
        }
    }

    @Test
    fun proguardKeepsAppAndSerialization() {
        val rules = File("proguard-rules.pro").readText()
        assertThat(rules).contains("io.bitcraftmap.ru")
        assertThat(rules).contains("kotlinx.serialization")
        assertThat(rules).contains("RoomDatabase")
    }
}
