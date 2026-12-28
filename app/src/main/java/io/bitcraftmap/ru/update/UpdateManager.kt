package io.bitcraftmap.ru.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import io.bitcraftmap.ru.BuildConfig
import io.bitcraftmap.ru.data.BitCraftHttp
import io.bitcraftmap.ru.data.JsonParsers
import io.bitcraftmap.ru.domain.AppVersion
import io.bitcraftmap.ru.domain.ReleasePolicy
import io.bitcraftmap.ru.domain.UpdateCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

sealed class UpdateCheckResult {
    data object UpToDate : UpdateCheckResult()
    data object NoRelease : UpdateCheckResult()
    data class Available(val candidate: UpdateCandidate) : UpdateCheckResult()
    data class Failed(val message: String) : UpdateCheckResult()
}

class UpdateManager(
    private val context: Context,
    private val http: BitCraftHttp,
) {
    private val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }

    suspend fun check(): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val raw = http.get("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
            val release = JsonParsers.parseGithubRelease(raw)
            val current = AppVersion(BuildConfig.VERSION_NAME.removeSuffix("-debug"), BuildConfig.VERSION_CODE)
            val candidate = ReleasePolicy.candidate(release, current)
            when {
                candidate != null -> UpdateCheckResult.Available(candidate)
                ReleasePolicy.parseTag(release.tagName) == null && !release.draft -> UpdateCheckResult.NoRelease
                else -> UpdateCheckResult.UpToDate
            }
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if (msg.contains("404")) UpdateCheckResult.NoRelease
            else UpdateCheckResult.Failed(msg.ifBlank { "сеть" })
        }
    }

    fun clearOldApks() {
        updatesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("bitcraftmap-update-") && file.name.endsWith(".apk")) {
                file.delete()
            }
        }
    }

    suspend fun download(
        candidate: UpdateCandidate,
        onProgress: (Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        clearOldApks()
        val expected = candidate.sha256
            ?: throw IllegalStateException("В релизе нет digest SHA-256")
        val target = File(updatesDir, "bitcraftmap-update-${candidate.version.versionName}.apk")
        val request = Request.Builder()
            .url(candidate.apk.downloadUrl)
            .header("User-Agent", BitCraftHttp.USER_AGENT)
            .header("Accept", "application/octet-stream")
            .build()
        http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body ?: error("Пустой ответ")
            val total = body.contentLength().takeIf { it > 0 } ?: candidate.apk.size
            val digest = MessageDigest.getInstance("SHA-256")
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        readTotal += n
                        if (total > 0) onProgress(((readTotal * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            val actual = digest.digest().joinToString("") { b -> "%02x".format(b) }
            if (!ReleasePolicy.hashesEqual(expected, actual)) {
                target.delete()
                error("SHA-256 не совпал")
            }
        }
        if (!verifyApkSignature(target)) {
            target.delete()
            error("Подпись APK не совпала с pin-сертификатом")
        }
        target
    }

    fun verifyApkSignature(apk: File): Boolean {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val info = pm.getPackageArchiveInfo(apk.absolutePath, flags) ?: return false
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return false
        val pin = BuildConfig.RELEASE_CERT_SHA256.lowercase()
        return signatures.any { sig ->
            val hash = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                .joinToString("") { b -> "%02x".format(b) }
            ReleasePolicy.hashesEqual(pin, hash)
        }
    }

    fun canInstall(): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun installPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
