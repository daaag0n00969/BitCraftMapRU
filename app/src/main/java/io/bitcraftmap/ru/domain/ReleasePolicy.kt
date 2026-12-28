package io.bitcraftmap.ru.domain

data class GithubAsset(
    val name: String,
    val downloadUrl: String,
    val digest: String?,
    val size: Long,
)

data class GithubRelease(
    val tagName: String,
    val name: String?,
    val body: String?,
    val draft: Boolean,
    val prerelease: Boolean,
    val assets: List<GithubAsset>,
)

data class AppVersion(
    val versionName: String,
    val versionCode: Int,
)

data class UpdateCandidate(
    val version: AppVersion,
    val tagName: String,
    val changelog: String,
    val apk: GithubAsset,
    val sha256: String?,
)

object ReleasePolicy {
    private val TAG_REGEX = Regex("^v(\\d+)\\.(\\d+)\\.(\\d+)$")
    private val APK_REGEX = Regex("^BitCraftMapRU-v(\\d+)\\.(\\d+)\\.(\\d+)\\.apk$")

    fun parseTag(tag: String): AppVersion? {
        val m = TAG_REGEX.matchEntire(tag.trim()) ?: return null
        val major = m.groupValues[1].toInt()
        val minor = m.groupValues[2].toInt()
        val patch = m.groupValues[3].toInt()
        return AppVersion("$major.$minor.$patch", versionCode(major, minor, patch))
    }

    fun versionCode(major: Int, minor: Int, patch: Int): Int = major * 10000 + minor * 100 + patch

    fun parseSha256Digest(digest: String?): String? {
        if (digest.isNullOrBlank()) return null
        val value = digest.trim()
        val hex = when {
            value.startsWith("sha256:", ignoreCase = true) -> value.substring(7)
            else -> value
        }.lowercase().replace(":", "")
        return hex.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
    }

    fun isEligible(release: GithubRelease): Boolean {
        if (release.draft || release.prerelease) return false
        return parseTag(release.tagName) != null
    }

    fun apkAsset(release: GithubRelease): GithubAsset? {
        val version = parseTag(release.tagName) ?: return null
        val expected = "BitCraftMapRU-v${version.versionName}.apk"
        return release.assets.find { it.name == expected && APK_REGEX.matches(it.name) }
    }

    fun candidate(release: GithubRelease, current: AppVersion): UpdateCandidate? {
        if (!isEligible(release)) return null
        val remote = parseTag(release.tagName) ?: return null
        if (remote.versionCode <= current.versionCode) return null
        val apk = apkAsset(release) ?: return null
        return UpdateCandidate(
            version = remote,
            tagName = release.tagName,
            changelog = release.body.orEmpty().ifBlank { release.name.orEmpty() },
            apk = apk,
            sha256 = parseSha256Digest(apk.digest),
        )
    }

    fun hashesEqual(expected: String, actual: String): Boolean =
        expected.trim().lowercase().replace(":", "") == actual.trim().lowercase().replace(":", "")
}
