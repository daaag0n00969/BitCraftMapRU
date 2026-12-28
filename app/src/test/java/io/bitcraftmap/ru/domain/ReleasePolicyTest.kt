package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import io.bitcraftmap.ru.data.JsonParsers
import org.junit.Test

class ReleasePolicyTest {
    private val current = AppVersion("0.1.0", 100)

    @Test
    fun parsesStableTagAndVersionCode() {
        val v = ReleasePolicy.parseTag("v0.1.0")
        assertThat(v).isNotNull()
        assertThat(v!!.versionName).isEqualTo("0.1.0")
        assertThat(v.versionCode).isEqualTo(100)
        assertThat(ReleasePolicy.parseTag("v1.2.3")!!.versionCode).isEqualTo(10203)
        assertThat(ReleasePolicy.parseTag("0.1.0")).isNull()
        assertThat(ReleasePolicy.parseTag("v0.1.0-rc1")).isNull()
    }

    @Test
    fun rejectsDraftPrereleaseAndWrongAsset() {
        val draft = GithubRelease("v0.2.0", "n", "c", draft = true, prerelease = false, assets = listOf(apk("0.2.0")))
        val pre = GithubRelease("v0.2.0", "n", "c", draft = false, prerelease = true, assets = listOf(apk("0.2.0")))
        val wrong = GithubRelease("v0.2.0", "n", "c", false, false, listOf(GithubAsset("app-release.apk", "https://x", "sha256:" + "a".repeat(64), 1)))
        assertThat(ReleasePolicy.candidate(draft, current)).isNull()
        assertThat(ReleasePolicy.candidate(pre, current)).isNull()
        assertThat(ReleasePolicy.candidate(wrong, current)).isNull()
    }

    @Test
    fun acceptsNewerStableReleaseWithDigest() {
        val digest = "sha256:" + "ab".repeat(32)
        val release = GithubRelease(
            tagName = "v0.2.0",
            name = "BitCraftMapRU v0.2.0",
            body = "Исправления карты",
            draft = false,
            prerelease = false,
            assets = listOf(GithubAsset("BitCraftMapRU-v0.2.0.apk", "https://example/apk", digest, 10)),
        )
        val candidate = ReleasePolicy.candidate(release, current)
        assertThat(candidate).isNotNull()
        assertThat(candidate!!.version.versionCode).isEqualTo(200)
        assertThat(candidate.sha256).isEqualTo("ab".repeat(32))
        assertThat(ReleasePolicy.hashesEqual(candidate.sha256!!, "AB".repeat(32))).isTrue()
    }

    @Test
    fun ignoresSameOrOlderVersion() {
        val release = GithubRelease("v0.1.0", null, null, false, false, listOf(apk("0.1.0")))
        assertThat(ReleasePolicy.candidate(release, current)).isNull()
    }

    @Test
    fun parsesGithubReleaseJson() {
        val raw = """
            {
              "tag_name": "v0.2.1",
              "name": "v0.2.1",
              "body": "fix",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "BitCraftMapRU-v0.2.1.apk",
                  "browser_download_url": "https://github.com/daaag0n00969/BitCraftMapRU/releases/download/v0.2.1/BitCraftMapRU-v0.2.1.apk",
                  "digest": "sha256:${"cd".repeat(32)}",
                  "size": 123
                }
              ]
            }
        """.trimIndent()
        val candidate = JsonParsers.eligibleUpdate(raw, 100, "0.1.0")
        assertThat(candidate).isNotNull()
        assertThat(candidate!!.apk.name).isEqualTo("BitCraftMapRU-v0.2.1.apk")
        assertThat(candidate.sha256).isEqualTo("cd".repeat(32))
    }

    private fun apk(version: String) = GithubAsset(
        name = "BitCraftMapRU-v$version.apk",
        downloadUrl = "https://example/$version",
        digest = "sha256:" + "11".repeat(32),
        size = 1,
    )
}
