package dev.lewandrade.zmkflasher.data

import android.content.Context
import dev.lewandrade.zmkflasher.usb.Uf2Validator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class RepoSettings(
    val repoSlug: String = DEFAULT_REPO,
    val releaseTag: String = DEFAULT_TAG,
    val githubToken: String = "",
) {
    companion object {
        const val DEFAULT_REPO = "LewAndrade/zmk-config"
        const val DEFAULT_TAG = "latest-build"
    }
}

class FirmwareRepository(context: Context) {
    private val prefs = context.getSharedPreferences("zmk_flasher_prefs", Context.MODE_PRIVATE)
    private val cacheDir = File(context.filesDir, "firmware").apply { mkdirs() }
    private val manifestCacheFile = File(cacheDir, "manifest.json")

    fun loadSettings(): RepoSettings = RepoSettings(
        repoSlug = prefs.getString("repo_slug", RepoSettings.DEFAULT_REPO)
            ?.ifBlank { RepoSettings.DEFAULT_REPO } ?: RepoSettings.DEFAULT_REPO,
        releaseTag = prefs.getString("release_tag", RepoSettings.DEFAULT_TAG)
            ?.ifBlank { RepoSettings.DEFAULT_TAG } ?: RepoSettings.DEFAULT_TAG,
        githubToken = prefs.getString("github_token", "") ?: "",
    )

    fun saveSettings(settings: RepoSettings) {
        prefs.edit()
            .putString("repo_slug", settings.repoSlug.trim())
            .putString("release_tag", settings.releaseTag.trim())
            .putString("github_token", settings.githubToken.trim())
            .apply()
    }

    fun getLastFlashedSha(halfKey: String): String? =
        prefs.getString("flashed_sha_$halfKey", null)

    fun setLastFlashedSha(halfKey: String, sha256: String) {
        prefs.edit().putString("flashed_sha_$halfKey", sha256).apply()
    }

    fun loadCachedManifest(): FirmwareManifest? {
        if (!manifestCacheFile.isFile) return null
        return runCatching { FirmwareManifest.parse(manifestCacheFile.readText()) }.getOrNull()
    }

    fun cachedFileFor(artifact: ArtifactInfo): File = File(cacheDir, artifact.file)

    fun isCachedAndValid(artifact: ArtifactInfo): Boolean {
        val file = cachedFileFor(artifact)
        if (!file.isFile || file.length() != artifact.size) return false
        return sha256Hex(file.readBytes()).equals(artifact.sha256, ignoreCase = true)
    }

    suspend fun syncLatest(
        settings: RepoSettings = loadSettings(),
        onStatus: (String) -> Unit = {},
    ): FirmwareManifest = withContext(Dispatchers.IO) {
        val assetUrls = resolveAssetUrls(settings)

        onStatus("Fetching manifest.json...")
        val manifestUrl = assetUrls["manifest.json"]
            ?: directReleaseUrl(settings, "manifest.json")
        val manifestBytes = httpGetBytes(manifestUrl, settings.githubToken, acceptOctet = false)
        val manifestText = manifestBytes.toString(Charsets.UTF_8)
        val manifest = FirmwareManifest.parse(manifestText)
        manifestCacheFile.writeText(manifestText)

        for ((_, artifact) in manifest.artifacts) {
            if (!isCachedAndValid(artifact)) {
                onStatus("Downloading ${artifact.file}...")
                val url = assetUrls[artifact.file] ?: directReleaseUrl(settings, artifact.file)
                val bytes = httpGetBytes(url, settings.githubToken, acceptOctet = settings.githubToken.isNotBlank())
                val actualHash = sha256Hex(bytes)
                require(actualHash.equals(artifact.sha256, ignoreCase = true)) {
                    "SHA-256 mismatch for ${artifact.file}: expected ${artifact.sha256.take(12)}, got ${actualHash.take(12)}"
                }
                val validation = Uf2Validator.validate(bytes)
                require(validation.isValid) {
                    "Invalid UF2 binary for ${artifact.file}: ${validation.error}"
                }
                val tmp = File(cacheDir, "${artifact.file}.tmp")
                tmp.writeBytes(bytes)
                tmp.renameTo(cachedFileFor(artifact))
            }
        }
        manifest
    }

    private fun directReleaseUrl(settings: RepoSettings, filename: String): String =
        "https://github.com/${settings.repoSlug}/releases/download/${settings.releaseTag}/$filename"

    private fun resolveAssetUrls(settings: RepoSettings): Map<String, String> {
        if (settings.githubToken.isBlank()) return emptyMap()
        val apiUrl = "https://api.github.com/repos/${settings.repoSlug}/releases/tags/${settings.releaseTag}"
        val json = JSONObject(httpGetBytes(apiUrl, settings.githubToken, acceptOctet = false).toString(Charsets.UTF_8))
        val assets = json.optJSONArray("assets") ?: return emptyMap()
        val map = mutableMapOf<String, String>()
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            map[a.getString("name")] = a.getString("url")
        }
        return map
    }

    private fun httpGetBytes(urlStr: String, token: String, acceptOctet: Boolean): ByteArray {
        var current = urlStr
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "ZMK-Flasher-Android/1.0")
                setRequestProperty("Cache-Control", "no-cache")
                if (acceptOctet) {
                    setRequestProperty("Accept", "application/octet-stream")
                }
                if (token.isNotBlank() && current.startsWith("https://api.github.com/")) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val loc = conn.getHeaderField("Location")
                    ?: error("Redirect ($code) without Location header for $current")
                conn.disconnect()
                current = loc
                redirects++
                continue
            }
            if (code !in 200..299) {
                val errBody = runCatching { conn.errorStream?.readBytes()?.toString(Charsets.UTF_8) }.getOrNull()
                conn.disconnect()
                error("HTTP $code fetching $urlStr${if (!errBody.isNullOrBlank()) ": ${errBody.take(160)}" else ""}")
            }
            return conn.inputStream.use { it.readBytes() }.also { conn.disconnect() }
        }
        error("Too many redirects for $urlStr")
    }

    companion object {
        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
